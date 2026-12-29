// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.Abas
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.Contorno
import com.music.yrrc.ui.common.FormaCapa
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.ItemPilula
import com.music.yrrc.ui.common.LocalContorno
import com.music.yrrc.ui.common.LocalNaPagina
import com.music.yrrc.ui.common.MenuTela

private val LARGURA_MENU = 236.dp
private val LARGURA_TRILHO = 92.dp
private val LARGURA_PAINEL = 364.dp
private val ALTURA_BARRA = 104.dp
private val MARGEM = 14.dp

/**
 * A biblioteca nas telas grandes, com o player sempre à vista: na outra página do dobrável ou na barra de baixo
 * do tablet. As [telas] abrem no espaço que sobra.
 */
@Composable
fun BibliotecaGrande(vm: AppViewModel, arranjo: Arranjo, janela: DpSize, dobra: Dobra?, telas: @Composable () -> Unit) {
    if (arranjo == Arranjo.LIVRO) Livro(vm, janela, dobra, telas) else Tablet(vm, arranjo == Arranjo.TABLET_EM_PE, janela, telas)
}

/** Dobrável aberto: a lista numa página e o player na outra. */
@Composable
private fun Livro(vm: AppViewModel, janela: DpSize, dobra: Dobra?, telas: @Composable () -> Unit) {
    val (esquerda, vao) = paginas(janela.width, dobra)
    Row(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalContorno provides Contorno(esquerda, MenuTela.PILULA)) {
            Box(Modifier.width(esquerda).fillMaxHeight()) { telas() }
        }
        Spacer(Modifier.width(vao))
        Cartao(Modifier.weight(1f).statusBarsPadding().navigationBarsPadding().padding(start = 12.dp, end = MARGEM, top = 6.dp, bottom = MARGEM)) {
            val f = Motor.atual
            if (f == null) NadaTocando() else FundoPlayer {
                ColunaPlayer(vm, f, null, Modifier.fillMaxSize(), aoTocarCapa = { vm.ir(Tela.Tocando) }) { PainelPlayer(vm, aoPagina = vm::mostrar) }
            }
        }
    }
}

@Composable
private fun NadaTocando() {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(cs.surfaceContainer).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) { Glyph(G.Nota, cs.onSurfaceVariant, size = 30.dp) }
        Spacer(Modifier.height(16.dp))
        Text("Nada tocando", fontSize = 17.sp, color = cs.onBackground)
        Spacer(Modifier.height(6.dp))
        Text("Toque numa música da lista para ouvir aqui.", fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Cartão de cantos largos que guarda o player do dobrável e o painel do tablet. */
@Composable
private fun Cartao(modifier: Modifier, conteudo: @Composable () -> Unit) {
    val forma = RoundedCornerShape(32.dp)
    Box(modifier.fillMaxHeight().clip(forma).border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f), forma)) { conteudo() }
}

/** Tablet: menu, biblioteca e a barra do player de ponta a ponta. Deitado, a fila ou a letra fica à direita. */
@Composable
private fun Tablet(vm: AppViewModel, emPe: Boolean, janela: DpSize, telas: @Composable () -> Unit) {
    val f = Motor.atual
    val menu = if (emPe) LARGURA_TRILHO else LARGURA_MENU
    val painel = if (emPe || f == null) 0.dp else LARGURA_PAINEL
    val pe = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barra = if (f == null) 0.dp else ALTURA_BARRA + MARGEM * 2 + pe
    Column(Modifier.fillMaxSize()) {
        // As barras do sistema e o teclado contam a partir do pé da janela, onde está a barra do player
        Row(Modifier.weight(1f).consumeWindowInsets(PaddingValues(bottom = barra))) {
            if (emPe) MenuTrilho(vm) else MenuLateral(vm)
            CompositionLocalProvider(LocalContorno provides Contorno(janela.width - menu - painel, if (emPe) MenuTela.TRILHO else MenuTela.LATERAL)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { telas() }
            }
            if (!emPe) AnimatedVisibility(f != null, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                if (f != null) PainelLateral(vm, f)
            }
        }
        AnimatedVisibility(f != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) { if (f != null) BarraTablet(vm, f, emPe) }
    }
}

private class Destino(val g: G, val rotulo: String, val curto: String, val aqui: Boolean, val abrir: () -> Unit)

/** Os mesmos destinos da barra em pílula do celular e as configurações. */
private fun destinos(vm: AppViewModel, lateral: Boolean): List<Destino> {
    val configuracoes = vm.pilha.any { it is Tela.Configuracoes }
    val playlist = lateral && (vm.pilha.getOrNull(1) as? Tela.Lista)?.naLateral == true
    fun aba(i: Int, g: G, nome: String) = Destino(g, nome, nome, !configuracoes && !playlist && vm.aba == i) { vm.abrirDoMenu(i) }
    return listOf(aba(0, G.Nota, "Biblioteca"), aba(1, G.Playlist, "Playlists"), aba(2, G.Pasta, "Pastas"),
        Destino(G.Ajustes, "Configurações", "Ajustes", configuracoes) { vm.abrirDoMenu(t = Tela.Configuracoes) })
}

/** Listas que têm um lugar próprio no menu lateral. */
private val Tela.Lista.naLateral: Boolean get() = tipo == TipoLista.Playlist || tipo == TipoLista.Favoritas

@Composable
private fun MenuLateral(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val itens = destinos(vm, lateral = true)
    val aberta = vm.pilha.getOrNull(1) as? Tela.Lista
    Column(Modifier.width(LARGURA_MENU).fillMaxHeight().statusBarsPadding().navigationBarsPadding().padding(start = MARGEM)) {
        Text("Música", Modifier.padding(start = 10.dp, top = 12.dp, bottom = 16.dp), fontSize = 22.sp, color = cs.onBackground)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
            items(itens.dropLast(1)) { d -> ItemMenu(d.rotulo, d.aqui, d.abrir) { Glyph(d.g, cs.onBackground, size = 24.dp) } }
            item { Text("Minhas playlists", Modifier.padding(start = 12.dp, top = 22.dp, bottom = 8.dp), fontSize = 13.sp, color = cs.onSurfaceVariant) }
            items(Dados.playlists.toList(), key = { it.id }) { p ->
                val t = Tela.Lista(TipoLista.Playlist, p.id.toString())
                val primeira = p.faixas.firstNotNullOfOrNull { vm.porId[it] }
                ItemMenu(p.nome, aberta == t, { vm.abrirDoMenu(t = t) }) {
                    if (primeira != null) Capa(primeira, 36.dp, canto = 9.dp) else Glyph(G.Playlist, cs.onBackground, size = 24.dp)
                }
            }
            item {
                val t = Tela.Lista(TipoLista.Favoritas)
                ItemMenu("Favoritas", aberta == t, { vm.abrirDoMenu(t = t) }) { Glyph(G.Coracao, cs.onBackground, size = 24.dp) }
            }
        }
        itens.last().let { d -> ItemMenu(d.rotulo, d.aqui, d.abrir) { Glyph(d.g, cs.onBackground, size = 24.dp) } }
        Spacer(Modifier.height(MARGEM))
    }
}

@Composable
private fun ItemMenu(nome: String, aqui: Boolean, aoTocar: () -> Unit, icone: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fundo by animateColorAsState(if (aqui) cs.onBackground.copy(alpha = 0.1f) else Color.Transparent, label = "item")
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(fundo).selectable(aqui, role = Role.Tab, onClick = aoTocar).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { icone() }
        Text(nome, Modifier.padding(start = 12.dp), fontSize = 16.sp, fontWeight = if (aqui) FontWeight.Medium else FontWeight.Normal, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** O menu do tablet em pé: uma coluna de ícones com o nome embaixo. */
@Composable
private fun MenuTrilho(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.width(LARGURA_TRILHO).fillMaxHeight().statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        destinos(vm, lateral = false).forEach { d ->
            ItemPilula(d.g, d.curto, d.aqui, if (d.aqui) cs.onBackground else cs.onSurfaceVariant, Modifier.width(76.dp), Modifier.selectable(d.aqui, role = Role.Tab, onClick = d.abrir))
        }
    }
}

/** À direita da biblioteca no tablet deitado: o que vem depois ou a letra do que toca. */
@Composable
private fun PainelLateral(vm: AppViewModel, f: Faixa) {
    val paginas = listOf(Pagina.FILA, Pagina.LETRA)
    Cartao(Modifier.width(LARGURA_PAINEL).statusBarsPadding().padding(end = MARGEM, top = 6.dp)) {
        FundoPlayer(comBrilho = false) {
            Column(Modifier.fillMaxSize()) {
                Abas(paginas.map { it.rotulo }, paginas.indexOf(vm.painel), Modifier.padding(start = MARGEM, end = MARGEM, top = MARGEM, bottom = 4.dp)) { vm.painel = paginas[it] }
                PaginaPlayer(vm, f, vm.painel, Modifier.weight(1f))
            }
        }
    }
}

/** O player de ponta a ponta no pé do tablet. Tocar na capa ou no nome abre a tela cheia. */
@Composable
private fun BarraTablet(vm: AppViewModel, f: Faixa, emPe: Boolean) {
    val cs = MaterialTheme.colorScheme
    val forma = RoundedCornerShape(32.dp)
    Row(
        Modifier.navigationBarsPadding().padding(MARGEM).fillMaxWidth().height(ALTURA_BARRA).clip(forma).background(cs.surfaceContainer)
            .border(1.dp, cs.onBackground.copy(alpha = 0.08f), forma).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable(onClickLabel = "Abrir o player") { vm.ir(Tela.Tocando) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Capa(f, 76.dp, forma = FormaCapa)
            Column(Modifier.padding(start = 14.dp, end = 8.dp)) {
                Text(f.titulo, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(f.artista, fontSize = 14.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.weight(if (emPe) 1.35f else 2f).padding(horizontal = if (emPe) 4.dp else 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(if (emPe) 4.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                BotaoAleatorio(44.dp)
                BotaoIcone(G.Anterior, Motor::anterior)
                BotaoTocar(50.dp)
                BotaoIcone(G.Proxima, Motor::proxima)
                BotaoRepetir()
            }
            Progresso(Modifier.height(28.dp), emLinha = true)
        }
        if (emPe) {
            BotaoIcone(G.Letra, { vm.ir(Tela.Letra) })
            BotaoIcone(G.Playlist, { vm.ir(Tela.Fila) })
        } else {
            BotaoFavorita(f)
            BotaoIcone(G.Letra, { vm.painel = if (vm.painel == Pagina.LETRA) Pagina.FILA else Pagina.LETRA }, tint = if (vm.painel == Pagina.LETRA) corDestaque() else cs.onBackground,
                descricao = if (vm.painel == Pagina.LETRA) "Mostrar a fila" else "Mostrar a letra")
            BotaoIcone(G.Equalizador, { vm.ir(Tela.Som) })
            BotaoSaida()
        }
    }
}

@Composable
private fun BotaoRepetir() = BotaoIcone(
    if (Motor.repeticao == Player.REPEAT_MODE_ONE) G.RepetirUma else G.Repetir, Motor::alternarRepeticao,
    tint = if (Motor.repeticao != Player.REPEAT_MODE_OFF) corDestaque() else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
    descricao = when (Motor.repeticao) { Player.REPEAT_MODE_ONE -> "Repetindo esta faixa"; Player.REPEAT_MODE_ALL -> "Repetindo a fila"; else -> "Repetição desligada" },
)

/** O player em tela cheia, em duas páginas: a capa e os botões numa, e na outra a letra, a fila ou o som. */
@Composable
fun PlayerPaginas(vm: AppViewModel, janela: DpSize, dobra: Dobra?) {
    val f = Motor.atual
    if (f == null) { LaunchedEffect(Unit) { vm.fecharPlayer() }; return }
    val (esquerda, vao) = paginas(janela.width, dobra)
    FundoPlayer {
        Row(Modifier.fillMaxSize()) {
            ColunaPlayer(vm, f, vm::fecharPlayer, Modifier.width(esquerda).fillMaxHeight().navigationBarsPadding()) { PainelPlayer(vm, vm.paginaAtual, vm::mostrar) }
            Spacer(Modifier.width(vao))
            Column(Modifier.weight(1f).statusBarsPadding().navigationBarsPadding()) {
                Abas(Pagina.entries.map { it.rotulo }, vm.paginaAtual.ordinal, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)) { vm.mostrar(Pagina.entries[it]) }
                PaginaPlayer(vm, f, vm.paginaAtual, Modifier.weight(1f))
            }
        }
    }
}

/** Dobrável grande meio aberto na mesa: a parte de cima fica de pé, com a capa e a letra, e os botões vão para a de baixo. */
@Composable
fun PlayerMesa(vm: AppViewModel, dobra: Dobra) {
    val f = Motor.atual
    if (f == null) { LaunchedEffect(Unit) { vm.fecharPlayer() }; return }
    var aberta by remember { mutableStateOf(true) }
    FundoPlayer {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(dobra.inicio).statusBarsPadding().padding(start = 30.dp, end = 12.dp, top = 12.dp, bottom = 24.dp)) {
                BoxWithConstraints(Modifier.fillMaxHeight()) { CapaGrande(f, maxHeight.coerceAtMost(360.dp)) }
                PaginaPlayer(vm, f, vm.paginaAtual, Modifier.weight(1f).padding(start = 6.dp))
            }
            Spacer(Modifier.height(dobra.fim - dobra.inicio))
            Column(Modifier.fillMaxWidth().weight(1f).navigationBarsPadding().padding(horizontal = 36.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                FaixaPlayer(vm, f, selos = false)
                PainelPlayer(vm, vm.paginaAtual, vm::mostrar, aberta, { aberta = it }, mesa = true)
            }
        }
    }
}

/** Letra, fila ou som, sem cabeçalho nem botões do player, que já estão à vista ao lado. */
@Composable
private fun PaginaPlayer(vm: AppViewModel, f: Faixa, pagina: Pagina, modifier: Modifier) {
    CompositionLocalProvider(LocalNaPagina provides true) {
        AnimatedContent(
            pagina to (vm.tela == Tela.Equalizador && vm.cobre), modifier.fillMaxWidth().consumeWindowInsets(WindowInsets.statusBars),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "pagina",
        ) { (p, equalizador) ->
            when (p) {
                Pagina.LETRA -> CorpoLetra(vm, f, letraDe(f), Modifier.fillMaxSize())
                Pagina.FILA -> CorpoFila(vm, Modifier.fillMaxSize())
                Pagina.SOM -> if (equalizador) TelaEqualizador(vm) else CorpoSom(vm, Modifier.fillMaxSize())
            }
        }
    }
}
