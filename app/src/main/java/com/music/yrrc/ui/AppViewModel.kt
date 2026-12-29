// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.music.yrrc.data.Aba
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Album
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.Grupo
import com.music.yrrc.data.PERMISSAO_MUSICAS
import com.music.yrrc.player.Motor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TipoLista { Album, Artista, Genero, Pasta, Playlist, Favoritas, Recentes, MaisTocadas }

sealed interface Tela {
    data object Inicio : Tela
    data class Lista(val tipo: TipoLista, val chave: String = "") : Tela
    data object Pesquisa : Tela
    data object Tocando : Tela
    data object Letra : Tela
    data object Fila : Tela
    data object Som : Tela
    data object Equalizador : Tela
    data class Detalhes(val id: Long) : Tela
    data class EditarLetra(val id: Long) : Tela
    data object Configuracoes : Tela
    data object Pastas : Tela
    data object Sobre : Tela
    data object Licencas : Tela
}

/** Telas que sobem de baixo, como parte do player. */
val Tela.doPlayer: Boolean get() = this is Tela.Tocando || this is Tela.Letra || this is Tela.Fila || this is Tela.Som || this is Tela.Equalizador

/** O que a tela grande mostra ao lado da capa. */
enum class Pagina(val rotulo: String, val tela: Tela) { LETRA("Letra", Tela.Letra), FILA("Fila", Tela.Fila), SOM("Som", Tela.Som) }

/** Uma lista pronta para a tela: título, linha de apoio e faixas. */
data class Conteudo(val titulo: String, val apoio: String, val faixas: List<Faixa>, val capa: Faixa?)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication()

    val pilha = mutableStateListOf<Tela>(Tela.Inicio)
    /** Aba da barra de baixo: Biblioteca, Playlists e Pastas. */
    var aba by mutableIntStateOf(0)
    var abaBiblioteca by mutableStateOf(Aba.Faixas)
    /** A pílula do player com letra, fila, som e velocidade. Começa fechada toda vez que o player abre. */
    var acoesAbertas by mutableStateOf(false)
    /** Página ao lado da capa nas telas grandes, e a do painel à direita da biblioteca no tablet. */
    private var pagina by mutableStateOf(Pagina.LETRA)
    var painel by mutableStateOf(Pagina.FILA)

    var permitido by mutableStateOf(temPermissao()); private set
    var carregando by mutableStateOf(true); private set
    var faixas by mutableStateOf(emptyList<Faixa>()); private set
    var porId by mutableStateOf(emptyMap<Long, Faixa>()); private set
    var albuns by mutableStateOf(emptyList<Album>()); private set
    var artistas by mutableStateOf(emptyList<Grupo>()); private set
    var generos by mutableStateOf(emptyList<Grupo>()); private set
    var pastas by mutableStateOf(emptyList<Grupo>()); private set
    /** Todas as pastas com música, até as que a pessoa tirou da biblioteca. */
    var todasPastas by mutableStateOf(emptyList<String>()); private set

    /** Faixas marcadas no modo de seleção. */
    val selecao = mutableStateListOf<Long>()
    val selecionando: Boolean get() = selecao.isNotEmpty()

    private class Grupos(val albuns: List<Album>, val artistas: List<Grupo>, val generos: List<Grupo>, val pastas: List<Grupo>)

    private var recarga: Job? = null
    private val observador = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = carregar(atraso = 800)
    }

    init {
        ctx.contentResolver.registerContentObserver(Biblioteca.colecao, true, observador)
        carregar()
    }

    override fun onCleared() {
        ctx.contentResolver.unregisterContentObserver(observador)
    }

    fun temPermissao() = ctx.checkSelfPermission(PERMISSAO_MUSICAS) == PackageManager.PERMISSION_GRANTED

    fun aoMudarPermissao() {
        permitido = temPermissao()
        carregar()
    }

    fun carregar(atraso: Long = 0) {
        recarga?.cancel()
        recarga = viewModelScope.launch {
            delay(atraso)
            val curtos = if (Ajustes.ignorarCurtos) Ajustes.CURTO_MS else 0L
            val (lista, todas) = withContext(Dispatchers.IO) {
                val l = runCatching { Biblioteca.carregar(ctx, curtos, Ajustes.pastasExcluidas) }.getOrDefault(emptyList())
                val t = if (Ajustes.pastasExcluidas.isEmpty()) l.map { it.pasta }.distinct()
                else runCatching { Biblioteca.carregar(ctx, curtos, emptySet()).map { it.pasta }.distinct() }.getOrDefault(emptyList())
                l to t.sortedWith(Biblioteca.comparaTexto)
            }
            // Agrupar milhares de faixas leva tempo de tela: fica fora da linha principal
            val g = withContext(Dispatchers.Default) { Grupos(Biblioteca.albuns(lista), Biblioteca.artistas(lista), Biblioteca.generos(lista), Biblioteca.pastas(lista)) }
            Dados.conferir(ctx, lista)
            faixas = lista
            porId = lista.associateBy { it.id }
            albuns = g.albuns
            artistas = g.artistas
            generos = g.generos
            pastas = g.pastas
            todasPastas = todas
            carregando = false
            Motor.biblioteca(porId)
            Motor.restaurar(porId)
        }
    }

    // ---------- Navegação ----------

    val tela: Tela get() = pilha.last()

    fun ir(t: Tela) {
        selecao.clear()
        // O equalizador abre a partir do Som e volta para ele
        if (t.doPlayer) pilha.removeAll { it.doPlayer && it !is Tela.Tocando && !(t is Tela.Equalizador && it is Tela.Som) }
        if (t is Tela.Tocando) acoesAbertas = false
        if (pilha.last() != t) pilha += t
    }

    fun voltar(): Boolean {
        if (selecao.isNotEmpty()) { selecao.clear(); return true }
        if (pilha.size <= 1) {
            if (aba != 0) { aba = 0; return true }
            return false
        }
        pilha.removeAt(pilha.lastIndex)
        return true
    }

    /** Nas telas grandes o player e o editor de letra cobrem a tela toda; o resto abre dentro da biblioteca. */
    val cobre: Boolean get() = when (tela) {
        Tela.Tocando, Tela.Letra, Tela.Fila, is Tela.EditarLetra -> true
        Tela.Som, Tela.Equalizador -> Tela.Tocando in pilha
        else -> false
    }

    /** A página à vista. Uma tela do player aberta antes de o aparelho desdobrar vira a página dela. */
    val paginaAtual: Pagina get() = when (tela) {
        Tela.Letra -> Pagina.LETRA
        Tela.Fila -> Pagina.FILA
        Tela.Som, Tela.Equalizador -> Pagina.SOM
        else -> pagina
    }

    /** Abre o player na página [p], sem empilhar telas: o voltar fecha tudo de uma vez. */
    fun mostrar(p: Pagina) {
        pagina = p
        if (Tela.Tocando !in pilha) acoesAbertas = false
        while (pilha.last().doPlayer && pilha.last() != Tela.Tocando) pilha.removeAt(pilha.lastIndex)
        if (tela != Tela.Tocando) pilha += Tela.Tocando
    }

    /** O menu das telas grandes sempre parte da raiz, para as telas não se amontoarem. */
    fun abrirDoMenu(novaAba: Int = aba, t: Tela? = null) {
        selecao.clear()
        while (pilha.size > 1) pilha.removeAt(pilha.lastIndex)
        aba = novaAba
        if (t != null) pilha += t
    }

    /** Fecha o player e as telas dele de uma vez. */
    fun fecharPlayer() { while (pilha.size > 1 && pilha.last().doPlayer) pilha.removeAt(pilha.lastIndex) }

    // ---------- Listas ----------

    fun conteudo(t: Tela.Lista): Conteudo = when (t.tipo) {
        TipoLista.Album -> albuns.firstOrNull { it.id.toString() == t.chave }.let { a ->
            Conteudo(a?.titulo ?: "Álbum", listOfNotNull(a?.artista, a?.ano?.takeIf { it > 0 }?.toString()).joinToString(" · "), a?.faixas.orEmpty(), a?.faixas?.firstOrNull())
        }
        TipoLista.Artista -> grupo(artistas, t.chave, "Artista")
        TipoLista.Genero -> grupo(generos, t.chave, "Gênero")
        TipoLista.Pasta -> pastas.firstOrNull { it.nome == t.chave }.let { g ->
            Conteudo(Biblioteca.nomePasta(t.chave), t.chave.trimEnd('/'), g?.faixas.orEmpty(), g?.faixas?.firstOrNull())
        }
        TipoLista.Playlist -> Dados.playlists.firstOrNull { it.id.toString() == t.chave }.let { p ->
            val fs = p?.faixas.orEmpty().mapNotNull { porId[it] }
            Conteudo(p?.nome ?: "Playlist", "Playlist", fs, fs.firstOrNull())
        }
        TipoLista.Favoritas -> faixas.filter { Dados.favorita(it.id) }.let { Conteudo("Favoritas", "Lista automática", it, it.firstOrNull()) }
        TipoLista.Recentes -> faixas.sortedByDescending { it.adicionada }.take(100).let { Conteudo("Adicionadas recentemente", "Lista automática", it, it.firstOrNull()) }
        TipoLista.MaisTocadas -> Dados.maisTocadas(faixas).let { Conteudo("Mais tocadas", "Lista automática", it, it.firstOrNull()) }
    }

    private fun grupo(gs: List<Grupo>, chave: String, tipo: String) = gs.firstOrNull { it.nome == chave }.let { g ->
        Conteudo(chave, tipo, g?.faixas.orEmpty(), g?.faixas?.firstOrNull())
    }

    fun selecionadas(): List<Faixa> = selecao.mapNotNull { porId[it] }

    // ---------- Ações sobre faixas ----------

    fun compartilhar(c: Context, fs: List<Faixa>) {
        if (fs.isEmpty() || !cabe(c, fs)) return
        val i = if (fs.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, fs[0].uri)
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(fs.map { it.uri }))
        i.type = fs.map { it.mime }.distinct().singleOrNull() ?: "audio/*"
        i.clipData = ClipData.newRawUri(null, fs[0].uri).apply { fs.drop(1).forEach { addItem(ClipData.Item(it.uri)) } }
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { c.startActivity(Intent.createChooser(i, null)) }.onFailure { avisar(c, "O sistema não abriu o compartilhamento") }
    }

    /** O Android limita o tamanho de um pedido entre apps; passar dele fecharia o app. */
    private fun cabe(c: Context, fs: List<Faixa>): Boolean = (fs.size <= MAXIMO_PEDIDO).also { if (!it) avisar(c, "Escolha até $MAXIMO_PEDIDO faixas por vez") }

    /** Pedido de exclusão do próprio sistema: o Android mostra a confirmação e apaga os arquivos. */
    fun pedidoExcluir(c: Context, fs: List<Faixa>): IntentSender? {
        if (!cabe(c, fs)) return null
        return runCatching { MediaStore.createDeleteRequest(ctx.contentResolver, fs.map { it.uri }).intentSender }
            .onFailure { avisar(c, "O sistema não abriu a exclusão") }.getOrNull()
    }

    fun excluidas(fs: List<Faixa>) {
        Dados.esquecer(fs.map { it.id }.toSet())
        selecao.clear()
        carregar(atraso = 300)
    }

    /** Toque de chamada, notificação ou alarme. Sem a permissão do sistema, abre a tela que a concede. */
    fun definirComo(c: Context, f: Faixa, tipo: Int): Boolean {
        if (!Settings.System.canWrite(c)) {
            c.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        return runCatching { RingtoneManager.setActualDefaultRingtoneUri(c, tipo, f.uri) }.isSuccess
    }
}

private const val MAXIMO_PEDIDO = 500
