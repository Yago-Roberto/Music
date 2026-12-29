// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

import android.content.Context
import android.provider.MediaStore
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Playlist(val id: Long, val nome: String, val faixas: List<Long>, val criada: Long)

/** Fila guardada para o app voltar onde parou. Com a ordem aleatória ligada, [original] é a ordem de antes dela. */
data class FilaSalva(val ids: List<Long>, val indice: Int, val posicao: Long, val original: List<Long>? = null)

/**
 * O que é só do app: playlists, favoritas, quantas vezes cada faixa tocou e letras editadas.
 * Tudo fica num arquivo JSON na pasta do app, no próprio aparelho.
 */
object Dados {
    val playlists = mutableStateListOf<Playlist>()
    val favoritas = mutableStateMapOf<Long, Boolean>()
    val tocadas = mutableStateMapOf<Long, Int>()
    val ultimaVez = mutableStateMapOf<Long, Long>()
    val letras = mutableStateMapOf<Long, String>()
    var fila = mutableStateOf<FilaSalva?>(null)
    /** Banco de músicas do sistema a que os números das faixas pertencem, e onde cada faixa usada aqui está. */
    private var banco: String? = null
    private var enderecos: Map<Long, String> = emptyMap()
    private var biblioteca: Map<Long, String> = emptyMap()
    private var arquivo: File? = null
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var gravacao: Job? = null

    fun abrir(ctx: Context) {
        if (arquivo != null) return
        val f = File(ctx.filesDir, "dados.json")
        arquivo = f
        if (!f.exists()) return
        runCatching {
            val j = JSONObject(f.readText())
            j.optJSONArray("playlists")?.let { a ->
                for (i in 0 until a.length()) {
                    val p = a.getJSONObject(i)
                    val ids = p.getJSONArray("faixas")
                    playlists += Playlist(p.getLong("id"), p.getString("nome"), List(ids.length()) { ids.getLong(it) }, p.optLong("criada"))
                }
            }
            j.optJSONArray("favoritas")?.let { a -> for (i in 0 until a.length()) favoritas[a.getLong(i)] = true }
            j.optJSONObject("tocadas")?.let { o -> o.keys().forEach { tocadas[it.toLong()] = o.getInt(it) } }
            j.optJSONObject("ultimaVez")?.let { o -> o.keys().forEach { ultimaVez[it.toLong()] = o.getLong(it) } }
            j.optJSONObject("letras")?.let { o -> o.keys().forEach { letras[it.toLong()] = o.getString(it) } }
            j.optJSONObject("fila")?.let { o ->
                val ids = o.getJSONArray("ids")
                val original = o.optJSONArray("original")?.let { a -> List(a.length()) { a.getLong(it) } }
                fila.value = FilaSalva(List(ids.length()) { ids.getLong(it) }, o.getInt("indice"), o.getLong("posicao"), original)
            }
            banco = j.optString("banco").ifEmpty { null }
            enderecos = j.optJSONObject("enderecos")?.let { o -> o.keys().asSequence().associate { it.toLong() to o.getString(it) } }.orEmpty()
        }
    }

    /** Todas as faixas que as listas do app citam. */
    private fun usados(): Set<Long> = HashSet<Long>().apply {
        playlists.forEach { addAll(it.faixas) }
        addAll(favoritas.keys); addAll(tocadas.keys); addAll(ultimaVez.keys); addAll(letras.keys)
        fila.value?.let { addAll(it.ids); it.original?.let(::addAll) }
    }

    /**
     * Compara o que o app guardou com a biblioteca que acabou de ser lida. Se os dados vieram de outro aparelho,
     * acerta os números das faixas (ver [conferirNumeros]). Chamar antes de usar as listas com [faixas].
     */
    fun conferir(ctx: Context, faixas: List<Faixa>) {
        if (faixas.isEmpty()) return
        val atual = runCatching { MediaStore.getVersion(ctx) }.getOrNull() ?: banco
        biblioteca = faixas.associate { it.id to it.endereco }
        val r = conferirNumeros(usados(), enderecos, biblioteca, outroBanco = banco != null && banco != atual)
        val mudou = r.troca.isNotEmpty() || r.enderecos != enderecos || banco != atual
        banco = atual
        enderecos = r.enderecos
        if (r.troca.isNotEmpty()) {
            fun List<Long>.trocar() = map { r.troca[it] ?: it }
            fun <V> SnapshotStateMap<Long, V>.trocar() { val n = entries.associate { (id, v) -> (r.troca[id] ?: id) to v }; clear(); putAll(n) }
            for (i in playlists.indices) playlists[i] = playlists[i].let { it.copy(faixas = it.faixas.trocar().distinct()) }
            favoritas.trocar(); tocadas.trocar(); ultimaVez.trocar(); letras.trocar()
            fila.value = fila.value?.let { it.copy(ids = it.ids.trocar(), original = it.original?.trocar()) }
        }
        if (mudou) gravar()
    }

    /** Grava pouco depois da última mudança, fora da linha principal. */
    fun gravar() {
        val f = arquivo ?: return
        val j = JSONObject()
        j.put("playlists", JSONArray().apply {
            playlists.forEach { p ->
                put(JSONObject().put("id", p.id).put("nome", p.nome).put("criada", p.criada).put("faixas", JSONArray(p.faixas)))
            }
        })
        j.put("favoritas", JSONArray(favoritas.keys.toList()))
        j.put("tocadas", JSONObject().apply { tocadas.forEach { (k, v) -> put(k.toString(), v) } })
        j.put("ultimaVez", JSONObject().apply { ultimaVez.forEach { (k, v) -> put(k.toString(), v) } })
        j.put("letras", JSONObject().apply { letras.forEach { (k, v) -> put(k.toString(), v) } })
        fila.value?.let { q ->
            j.put("fila", JSONObject().put("ids", JSONArray(q.ids)).put("indice", q.indice).put("posicao", q.posicao).apply { q.original?.let { put("original", JSONArray(it)) } })
        }
        enderecos = HashMap<Long, String>().apply { usados().forEach { id -> (biblioteca[id] ?: enderecos[id])?.let { put(id, it) } } }
        banco?.let { j.put("banco", it) }
        j.put("enderecos", JSONObject().apply { enderecos.forEach { (k, v) -> put(k.toString(), v) } })
        val texto = j.toString()
        gravacao?.cancel()
        gravacao = escopo.launch {
            delay(400)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(texto)
            tmp.renameTo(f)
        }
    }

    fun favorita(id: Long) = favoritas[id] == true

    fun maisTocadas(fs: List<Faixa>) = fs.filter { (tocadas[it.id] ?: 0) > 0 }
        .sortedWith(compareByDescending<Faixa> { tocadas[it.id] ?: 0 }.thenByDescending { ultimaVez[it.id] ?: 0 }).take(100)

    fun alternarFavorita(id: Long) {
        if (favorita(id)) favoritas.remove(id) else favoritas[id] = true
        gravar()
    }

    fun contarTocada(id: Long) {
        tocadas[id] = (tocadas[id] ?: 0) + 1
        ultimaVez[id] = System.currentTimeMillis()
        gravar()
    }

    fun novaPlaylist(nome: String, faixas: List<Long> = emptyList()): Playlist {
        val agora = System.currentTimeMillis()
        // O id é a hora da criação; duas playlists no mesmo milissegundo ganham ids seguidos, sem repetir
        val id = maxOf(agora, (playlists.maxOfOrNull { it.id } ?: 0L) + 1)
        val p = Playlist(id, nome.trim(), faixas.distinct(), agora)
        playlists += p
        gravar()
        return p
    }

    /** Adiciona sem repetir o que a playlist já tem. Devolve quantas entraram. */
    fun adicionar(playlistId: Long, faixas: List<Long>): Int {
        val i = playlists.indexOfFirst { it.id == playlistId }
        if (i < 0) return 0
        val p = playlists[i]
        val novas = faixas.distinct().filter { it !in p.faixas }
        playlists[i] = p.copy(faixas = p.faixas + novas)
        gravar()
        return novas.size
    }

    fun tirar(playlistId: Long, faixas: Set<Long>) {
        val i = playlists.indexOfFirst { it.id == playlistId }
        if (i < 0) return
        playlists[i] = playlists[i].let { it.copy(faixas = it.faixas.filter { f -> f !in faixas }) }
        gravar()
    }

    fun mover(playlistId: Long, de: Int, para: Int) {
        val i = playlists.indexOfFirst { it.id == playlistId }
        if (i < 0) return
        val l = playlists[i].faixas.toMutableList()
        if (de !in l.indices || para !in l.indices) return
        l.add(para, l.removeAt(de))
        playlists[i] = playlists[i].copy(faixas = l)
        gravar()
    }

    fun renomear(playlistId: Long, nome: String) {
        val i = playlists.indexOfFirst { it.id == playlistId }
        if (i < 0 || nome.isBlank()) return
        playlists[i] = playlists[i].copy(nome = nome.trim())
        gravar()
    }

    fun apagarPlaylist(playlistId: Long) {
        playlists.removeAll { it.id == playlistId }
        gravar()
    }

    fun guardarLetra(id: Long, texto: String?) {
        if (texto.isNullOrBlank()) letras.remove(id) else letras[id] = texto
        gravar()
    }

    fun guardarFila(q: FilaSalva?) {
        fila.value = q
        gravar()
    }

    /** Tira das listas do app as faixas que saíram do aparelho. */
    fun esquecer(ids: Set<Long>) {
        if (ids.isEmpty()) return
        ids.forEach { favoritas.remove(it); tocadas.remove(it); ultimaVez.remove(it); letras.remove(it) }
        for (i in playlists.indices) playlists[i] = playlists[i].let { p -> p.copy(faixas = p.faixas.filter { it !in ids }) }
        gravar()
    }
}
