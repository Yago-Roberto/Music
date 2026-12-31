// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Margem dos dois lados do conteúdo em telas largas: 5% a partir de 600dp e 12,5% a partir de
 * 960dp, como o guia da One UI pede para listas em tablets e dobráveis.
 */
@Composable
fun margemLateral(): Dp {
    if (LocalContorno.current != null) return 0.dp
    val w = with(LocalDensity.current) { tamanhoJanela().width.toDp() }
    return when { w >= 960.dp -> w * 0.125f; w >= 600.dp -> w * 0.05f; else -> 0.dp }
}

/** Escurece ou clareia aos poucos o conteúdo que passa atrás da barra de baixo. */
@Composable
fun SombraDoPe(modifier: Modifier = Modifier, altura: Dp = 150.dp) {
    val f = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxWidth().height(altura).background(Brush.verticalGradient(0f to f.copy(alpha = 0f), 0.55f to f.copy(alpha = 0.82f), 1f to f)))
}

/** O mesmo no alto: a One UI não põe fundo no cabeçalho, só apaga o que passa atrás do título. */
@Composable
fun Modifier.sombraDoTopo(ate: Float = 0.72f, forca: Float = 0.96f): Modifier {
    val f = MaterialTheme.colorScheme.background
    return background(Brush.verticalGradient(0f to f, ate to f.copy(alpha = forca), 1f to f.copy(alpha = 0f)))
}

/** Menu de vidro fosco, com os cantos bem arredondados da One UI. Entre grupos de itens vai um [Pontilhado]. */
@Composable
fun Menu(aberto: Boolean, aoFechar: () -> Unit, conteudo: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(aberto, aoFechar, Modifier.vidroDeJanela(), shape = CantoVidro, containerColor = Color.Transparent,
        tonalElevation = 0.dp, shadowElevation = 0.dp) { CoresNoVidro { conteudo() } }
}

/** Escolha única dentro de um bloco de foco. */
@Composable
fun <T> GrupoOpcoes(opcoes: List<Pair<T, String>>, escolhida: T, modifier: Modifier = Modifier, aoEscolher: (T) -> Unit) {
    Cartao(modifier) {
        Column(Modifier.padding(vertical = 6.dp)) {
            opcoes.forEachIndexed { i, (v, t) ->
                if (i > 0) Divisoria(50.dp)
                Row(
                    Modifier.fillMaxWidth().selectable(v == escolhida, role = Role.RadioButton) { aoEscolher(v) }
                        .padding(horizontal = 12.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(v == escolhida, null)
                    Spacer(Modifier.width(14.dp))
                    Text(t, fontSize = 17.sp, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }
}

/** Linha com título, explicação e chave, para usar dentro de um [Cartao]. A linha inteira é tocável. */
@Composable
fun LinhaChave(titulo: String, apoio: String?, ligada: Boolean, aoMudar: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().toggleable(ligada, role = Role.Switch, onValueChange = aoMudar).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titulo, color = cs.onBackground, fontSize = 17.sp)
            if (apoio != null) Text(apoio, color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
        Chave(ligada)
    }
}

/** Chave da One UI: 32 × 20 dp, com a bolinha branca. O toque fica com a linha em volta. */
@Composable
private fun Chave(ligada: Boolean) {
    val cs = MaterialTheme.colorScheme
    val escuro = cs.background.luminance() < 0.5f
    // No escuro a cor de destaque é clara demais para a bolinha branca aparecer
    val cor = if (escuro) lerp(cs.primary, cs.inversePrimary, 0.35f) else cs.primary
    val trilha by animateColorAsState(if (ligada) cor else cs.onSurface.copy(alpha = if (escuro) 0.3f else 0.24f), label = "trilha")
    val x by animateDpAsState(if (ligada) 14.dp else 2.dp, label = "bolinha")
    Box(Modifier.size(32.dp, 20.dp).background(trilha, CircleShape)) {
        Box(Modifier.offset { IntOffset(x.roundToPx(), 2.dp.roundToPx()) }.size(16.dp).background(Color.White, CircleShape))
    }
}

/** Cartão branco (claro) ou cinza-escuro (escuro) com cantos bem arredondados. */
@Composable
fun Cartao(modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
    ) { conteudo() }
}

/**
 * Linha fina entre os itens de um [Cartao], como nas Configurações da One UI: começa onde começa o
 * texto do item e para antes da borda. O recuo padrão é o de um item com ícone de 40dp.
 */
@Composable
fun Divisoria(inicio: Dp = 68.dp) {
    Box(Modifier.padding(start = inicio, end = 18.dp).fillMaxWidth().height(1.dp)
        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)))
}

@Composable
fun RotuloSecao(t: String, modifier: Modifier = Modifier) {
    Text(
        t, modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp),
        fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Círculo tonal com um ícone ou uma etiqueta curta. */
@Composable
fun Bolinha(fundo: Color, frente: Color, tamanho: Dp = 44.dp, glyph: G? = null, etiqueta: String? = null) {
    Box(Modifier.size(tamanho).clip(CircleShape).background(fundo), contentAlignment = Alignment.Center) {
        if (glyph != null) Glyph(glyph, frente, size = tamanho * 0.6f)
        else if (etiqueta != null) Text(
            etiqueta, color = frente, fontWeight = FontWeight.ExtraBold,
            fontSize = if (etiqueta.length > 3) 10.sp else 12.sp, letterSpacing = 0.3.sp,
        )
    }
}

/** Botão redondo só com ícone. Segurar mostra o nome dele, como o guia da One UI pede. */
@Composable
fun BotaoIcone(g: G, aoTocar: () -> Unit, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onBackground,
               fundo: Color = Color.Transparent, tamanho: Dp = 44.dp, descricao: String? = null) {
    val nome = descricao ?: descricaoPadrao(g)
    val toque = remember { MutableInteractionSource() }
    val ctx = LocalContext.current
    val haptico = LocalHapticFeedback.current
    Box(
        modifier.cede(toque).size(tamanho).clip(CircleShape).background(fundo)
            .combinedClickable(toque, LocalIndication.current, role = Role.Button, onClick = aoTocar, onLongClick = {
                haptico.performHapticFeedback(HapticFeedbackType.LongPress)
                Toast.makeText(ctx, nome, Toast.LENGTH_SHORT).show()
            })
            .semantics { contentDescription = nome },
        contentAlignment = Alignment.Center,
    ) { GlyphVivo(g, tint) }
}

/** Nome falado pelo leitor de tela quando o botão não traz um próprio. */
fun descricaoPadrao(g: G): String = when (g) {
    G.Search -> "Pesquisar"; G.More -> "Mais opções"; G.Plus -> "Adicionar"; G.Back -> "Voltar"
    G.Close -> "Fechar"; G.Check -> "Concluir"; G.Trash -> "Excluir"; G.Share -> "Compartilhar"
    G.Pen -> "Editar"; G.Info -> "Informações"; G.Mic -> "Falar"; G.ChevronDown -> "Recolher"
    G.Play -> "Tocar"; G.Pause -> "Pausar"; G.Anterior -> "Faixa anterior"; G.Proxima -> "Próxima faixa"
    G.Aleatorio -> "Ordem aleatória"; G.Repetir, G.RepetirUma -> "Repetir"; G.Coracao -> "Favoritar"
    G.CoracaoCheio -> "Tirar das favoritas"; G.Ordenar -> "Ordenar"; G.Fonte -> "Tamanho do texto"
    G.Letra -> "Letra"; G.Equalizador -> "Som"; G.Saida -> "Saída de som"; G.Playlist -> "Fila"
    G.Volta5 -> "Voltar 5 segundos"; G.Avanca5 -> "Avançar 5 segundos"
    else -> g.name
}

/** Pílula de filtro. */
@Composable
fun Pilula(t: String, selecionada: Boolean, aoTocar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fundo by animateColorAsState(if (selecionada) cs.onBackground else cs.surfaceContainerHigh, label = "pilula")
    val frente by animateColorAsState(if (selecionada) cs.background else cs.onBackground, label = "texto")
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
            .background(fundo)
            .clickable(onClick = aoTocar).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(t, color = frente, fontWeight = FontWeight.Normal, fontSize = 15.sp)
    }
}

data class ItemBarra(val g: G, val rotulo: String)

/** Barra inferior em pílula, de vidro fosco, com o item selecionado em destaque leve. */
@Composable
fun BarraPilula(itens: List<ItemBarra>, selecionado: Int, aoTocar: (Int) -> Unit, modifier: Modifier = Modifier,
                largItem: Dp = 96.dp) {
    val cs = MaterialTheme.colorScheme
    // O destaque é um só e desliza de um item para o outro
    val x by animateDpAsState((largItem + 2.dp) * selecionado, spring(0.8f, Spring.StiffnessMediumLow), label = "destaque")
    Row(
        modifier.vidro(RoundedCornerShape(33.dp)).padding(7.dp).drawBehind {
            drawRoundRect(cs.onBackground.copy(alpha = 0.08f), Offset(x.toPx(), 0f), Size(largItem.toPx(), size.height), CornerRadius(size.height / 2))
        },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itens.forEachIndexed { i, it ->
            val sel = i == selecionado
            ItemPilula(it.g, it.rotulo, sel, if (sel) cs.onBackground else cs.onSurfaceVariant,
                Modifier.width(largItem), Modifier.selectable(sel, role = Role.Tab) { aoTocar(i) }, destaque = false)
        }
    }
}

/** Abas em pílula que dividem a largura por igual, com o destaque que desliza. */
@Composable
fun Abas(nomes: List<String>, escolhida: Int, modifier: Modifier = Modifier, aoTocar: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val x by animateFloatAsState(escolhida.toFloat(), spring(0.8f, Spring.StiffnessMediumLow), label = "aba")
    val fundo = if (cs.background.luminance() < 0.5f) cs.onBackground.copy(alpha = 0.2f) else cs.surfaceContainerLowest
    Row(modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(cs.onBackground.copy(alpha = 0.08f)).padding(4.dp).drawBehind {
        val l = size.width / nomes.size
        drawRoundRect(fundo, Offset(l * x, 0f), Size(l, size.height), CornerRadius(size.height / 2))
    }) {
        nomes.forEachIndexed { i, n ->
            val sel = i == escolhida
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).selectable(sel, role = Role.Tab) { aoTocar(i) }, contentAlignment = Alignment.Center) {
                Text(n, fontSize = 15.sp, fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal, color = if (sel) cs.onBackground else cs.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Ícone com rótulo das barras em pílula. Selecionado, ganha o destaque leve. [texto] entra no lugar do ícone. */
@Composable
fun ItemPilula(g: G, rotulo: String, sel: Boolean, cor: Color, modifier: Modifier, toque: Modifier, destaque: Boolean = sel, texto: String? = null) {
    Column(
        modifier.height(52.dp).clip(RoundedCornerShape(26.dp))
            .background(if (destaque) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f) else Color.Transparent).then(toque),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (texto == null) GlyphVivo(g, cor)
        else Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) { Text(texto, color = cor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        Spacer(Modifier.height(3.dp))
        // Fontes mais largas ou aumentadas no sistema: a letra diminui antes de o nome ser cortado
        Text(rotulo, color = cor, autoSize = TextAutoSize.StepBased(8.sp, 11.5.sp, 0.5.sp), fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

// Medidas da barra expansível da One UI
private val ALTURA_BARRA = 56.dp
private const val FRACAO_EXPANDIDA = 0.3967f // 39,67% da altura da tela no celular em pé
private const val FONTE_GRANDE = 40f          // Extend title: Light 40sp
private const val FONTE_PEQUENA = 19f         // Title da barra recolhida: Regular 19sp

/** Alturas em pixels: barra de status, barra recolhida, cabeçalho inteiro e faixa que recolhe. */
class MedidasTopo(val topo: Float, val barra: Float, val total: Float) {
    val faixa get() = (total - topo - barra).coerceAtLeast(0f)
}

/**
 * A barra só expande quando a tela tem mais de 580dp de altura e não é um celular deitado,
 * como manda o guia da One UI. Ao lado do player a lista tem menos espaço, e a barra já nasce recolhida.
 */
@Composable
fun medidasTopo(): MedidasTopo {
    val dens = LocalDensity.current
    val janela = tamanhoJanela()
    val topo = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val inteira = LocalContorno.current == null
    return remember(janela, topo, dens, inteira) {
        with(dens) {
            val hDp = janela.height / density
            val wDp = janela.width / density
            val expande = inteira && hDp >= 580f && (hDp > wDp || wDp >= 840f)
            val t = topo.toPx(); val b = ALTURA_BARRA.toPx()
            val total = if (expande) maxOf(janela.height * FRACAO_EXPANDIDA, t + b) else t + b
            MedidasTopo(t, b, total)
        }
    }
}

/** De 0 (barra expandida) a 1 (barra recolhida), seguindo a rolagem da lista. */
@Composable
fun progressoTitulo(estado: LazyListState): State<Float> {
    val faixa = medidasTopo().faixa
    return remember(estado, faixa) {
        derivedStateOf {
            when {
                faixa <= 0f || estado.firstVisibleItemIndex > 0 -> 1f
                else -> (estado.firstVisibleItemScrollOffset / faixa).coerceIn(0f, 1f)
            }
        }
    }
}

/** Primeiro item da lista: reserva a altura da barra expandida. */
@Composable
fun CabecalhoTitulo(estado: LazyListState) {
    @Suppress("UNUSED_VARIABLE") val e = estado
    val total = with(LocalDensity.current) { medidasTopo().total.toDp() }
    Spacer(Modifier.fillMaxWidth().height(total))
}

/**
 * Barra expansível da One UI. Expandida, mostra o título grande centralizado na área de cima da
 * tela, com os botões logo abaixo dele e a pesquisa presa no canto de cima; ao rolar, título e botões sobem juntos e o título encolhe
 * até a barra recolhida, sem fundo próprio: a lista some aos poucos atrás dela e só os botões são de vidro. Ao soltar no meio, ela trava no estado mais perto.
 * Use com [CabecalhoTitulo] como primeiro item da mesma lista.
 */
@Composable
fun BarraTopo(titulo: String, apoio: String?, estado: LazyListState, modifier: Modifier = Modifier,
              aoVoltar: (() -> Unit)? = null, aoBuscar: (() -> Unit)? = null,
              inicio: (@Composable () -> Unit)? = null,
              acoes: (@Composable RowScope.() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val m = medidasTopo()
    val progresso = progressoTitulo(estado)
    val dens = LocalDensity.current
    LaunchedEffect(estado, m.faixa) {
        val faixa = m.faixa
        if (faixa <= 0f) return@LaunchedEffect
        snapshotFlow { estado.isScrollInProgress }.collect { rolando ->
            if (rolando || estado.firstVisibleItemIndex != 0) return@collect
            val o = estado.firstVisibleItemScrollOffset.toFloat()
            if (o <= 0f || o >= faixa) return@collect
            if (o < faixa / 2) estado.animateScrollBy(-o)
            else if (estado.canScrollForward) estado.animateScrollBy(faixa - o)
        }
    }
    val alturaBarraDp = with(dens) { (m.topo + m.barra).toDp() + 20.dp }
    val alturaTotalDp = with(dens) { m.total.toDp() }
    Layout(
        content = {
            Box(Modifier.fillMaxWidth().height(alturaBarraDp).graphicsLayer {
                // Ao lado do player e no celular deitado a barra já nasce recolhida: a sombra só aparece quando algo passa atrás dela
                alpha = if (m.faixa > 0f) progresso.value else if (estado.firstVisibleItemIndex > 0) 1f else (estado.firstVisibleItemScrollOffset / 24.dp.toPx()).coerceIn(0f, 1f)
            }.sombraDoTopo())
            Row(
                Modifier.fillMaxWidth().height(ALTURA_BARRA).padding(start = 14.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    inicio != null -> inicio()
                    aoVoltar != null -> BotaoIcone(G.Back, aoVoltar, descricao = "Voltar")
                }
                Spacer(Modifier.weight(1f))
                // + e ⋮ juntos numa pílula, que ganha fundo de vidro quando a barra recolhe
                if (acoes != null) Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.matchParentSize()
                            .graphicsLayer { alpha = ((progresso.value - 0.5f) / 0.45f).coerceIn(0f, 1f) }
                            .shadow(6.dp, RoundedCornerShape(50), clip = false, ambientColor = Color.Black.copy(alpha = 0.18f),
                                spotColor = Color.Black.copy(alpha = 0.18f))
                            .vidro(RoundedCornerShape(50), tom = cs.surfaceContainerLowest, opacidade = 0.82f)
                    )
                    // Com um botão só a pílula vira um círculo, igual ao da pesquisa
                    Row(Modifier.layout { m, c ->
                        val p = m.measure(c)
                        val folga = if (p.width > p.height * 1.3f) 4.dp.roundToPx() else 0
                        layout(p.width + 2 * folga, p.height) { p.placeRelative(folga, 0) }
                    }, verticalAlignment = Alignment.CenterVertically) { acoes() }
                }
            }
            Text(titulo, fontSize = FONTE_GRANDE.sp, fontWeight = FontWeight.Light, color = cs.onBackground,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 46.sp)
            Text(apoio ?: "", fontSize = 16.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
            Text(titulo, fontSize = FONTE_PEQUENA.sp, fontWeight = FontWeight.Normal, color = cs.onBackground,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Pesquisa: presa no canto de cima, à direita, sempre de vidro
            if (aoBuscar != null) BotaoIcone(G.Search, aoBuscar, Modifier.vidro(CircleShape, opacidade = 0.5f), descricao = "Pesquisar")
        },
        modifier = modifier.fillMaxWidth().height(alturaTotalDp),
    ) { ms, c ->
        val w = c.maxWidth
        val margem = 24.dp.roundToPx()
        val xPequeno = (if (aoVoltar != null || inicio != null) 66.dp else 24.dp).toPx()
        val fundo = ms[0].measure(Constraints.fixedWidth(w))
        val linha = ms[1].measure(Constraints.fixedWidth(w))
        val grande = ms[2].measure(Constraints(maxWidth = (w - 2 * margem).coerceAtLeast(0)))
        val sub = ms[3].measure(Constraints(maxWidth = (w - 2 * margem).coerceAtLeast(0)))
        val pequeno = ms[4].measure(Constraints(maxWidth = (w - xPequeno.toInt() - 160.dp.roundToPx()).coerceAtLeast(0)))
        val busca = ms.getOrNull(5)?.measure(Constraints())
        layout(w, m.total.toInt()) {
            val p = progresso.value
            val f = p * p * (3f - 2f * p)
            fun faixaAlfa(de: Float, ate: Float) = ((f - de) / (ate - de)).coerceIn(0f, 1f)
            fundo.place(0, 0)
            // Botões: sobem junto com a lista, do pé da área expandida até a barra recolhida
            // e, perto do topo, abrem espaço para a pesquisa, que não sai do canto
            val vaga = if (busca != null && acoes != null) busca.width + 8.dp.roundToPx() else 0
            linha.place(-(vaga * f).toInt(), (m.topo + m.faixa * (1f - p)).toInt())
            busca?.place(w - busca.width - 14.dp.roundToPx(), (m.topo + (m.barra - busca.height) / 2f).toInt())
            // Título grande centralizado na área de visualização, com a linha de apoio embaixo
            val vao = if (apoio.isNullOrEmpty()) 0 else 8.dp.roundToPx()
            val bloco = grande.height + vao + (if (apoio.isNullOrEmpty()) 0 else sub.height)
            val xG = (w - grande.width) / 2f
            val yG = m.topo + (m.faixa - bloco) / 2f
            val escalaFinal = FONTE_PEQUENA / FONTE_GRANDE
            val escala = 1f + (escalaFinal - 1f) * f
            val yFinal = m.topo + (m.barra - pequeno.height) / 2f
            val x = xG + (xPequeno - xG) * f
            val y = yG + (yFinal - yG) * f
            grande.placeWithLayer(x.toInt(), y.toInt()) {
                scaleX = escala; scaleY = escala; transformOrigin = TransformOrigin(0f, 0f)
                alpha = 1f - faixaAlfa(0.55f, 0.9f)
            }
            if (!apoio.isNullOrEmpty()) sub.placeWithLayer(((w - sub.width) / 2f).toInt(), (y + grande.height * escala + vao).toInt()) {
                alpha = (1f - p * 2f).coerceIn(0f, 1f)
            }
            val escalaPequeno = escala / escalaFinal
            pequeno.placeWithLayer(x.toInt(), y.toInt()) {
                scaleX = escalaPequeno; scaleY = escalaPequeno; transformOrigin = TransformOrigin(0f, 0f)
                alpha = faixaAlfa(0.55f, 0.9f)
            }
        }
    }
}

/**
 * Último item da lista: completa a altura quando há poucos itens, para a barra sempre poder
 * recolher ao deslizar.
 */
@Composable
fun EspacoRolagem(estado: LazyListState) {
    val faixa = medidasTopo().faixa
    val ultimo = remember { IntArray(1) }
    val falta by remember(estado, faixa) {
        derivedStateOf {
            val info = estado.layoutInfo
            val itens = info.visibleItemsInfo
            val total = info.totalItemsCount
            if (itens.isNotEmpty() && itens.first().index == 0 && itens.last().index >= total - 2) {
                val outros = itens.filter { it.index < total - 1 }.sumOf { it.size }
                ultimo[0] = (info.viewportSize.height + faixa.toInt() - outros -
                    info.beforeContentPadding - info.afterContentPadding).coerceAtLeast(0)
            }
            ultimo[0]
        }
    }
    val altura = with(LocalDensity.current) { falta.toDp() }
    Spacer(Modifier.fillMaxWidth().height(altura))
}

/**
 * Diálogo da One UI: aparece na parte de baixo da tela, ao alcance do polegar, com a largura
 * inteira no celular em pé, título Medium 20sp e botões planos lado a lado.
 */
@Composable
fun Dialogo(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    /** Terceira ação, entre as outras duas. */
    outroBotao: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val janela = tamanhoJanela()
    val dens = LocalDensity.current
    val emPe = janela.height >= janela.width
    val telaGrande = with(dens) { minOf(janela.width, janela.height) / density } >= 600f
    val fracao = when { !telaGrande && emPe -> 1f; !telaGrande -> 0.6f; emPe -> 0.6f; else -> 0.375f }
    // Num dobrável aberto a fração sozinha deixaria o diálogo estreito demais
    val largura = with(dens) { maxOf(janela.width.toDp() * fracao, minOf(janela.width.toDp(), 380.dp)) }
    val entrada = remember { MutableTransitionState(false).apply { targetState = true } }
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onDismissRequest),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(entrada, enter = slideInVertically { it / 2 } + fadeIn()) {
                Column(
                    modifier.width(largura).navigationBarsPadding().imePadding().padding(bottom = 8.dp)
                        .vidroDeJanela()
                        .clickable(interactionSource = null, indication = null) {}
                        .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 10.dp),
                ) {
                    CoresNoVidro {
                        if (title != null) {
                            ProvideTextStyle(TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = cs.onBackground)) { title() }
                            Spacer(Modifier.height(14.dp))
                        }
                        if (text != null) {
                            Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                                ProvideTextStyle(TextStyle(fontSize = 16.sp, color = cs.onBackground)) { text() }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        MaterialTheme(typography = MaterialTheme.typography.copy(
                            labelLarge = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.Normal),
                        )) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (dismissButton != null) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { dismissButton() }
                                    Box(Modifier.width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant))
                                }
                                if (outroBotao != null) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { outroBotao() }
                                    Box(Modifier.width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant))
                                }
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { confirmButton() }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Caixa de seleção redonda da One UI: contorno vazio ou círculo cheio com o visto. */
@Composable
fun Marca(marcada: Boolean, modifier: Modifier = Modifier, tamanho: Dp = 24.dp) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.Canvas(modifier.size(tamanho).semantics {
        contentDescription = if (marcada) "Selecionado" else "Não selecionado"
    }) {
        val r = size.minDimension / 2f
        if (marcada) {
            drawCircle(cs.primary, r)
            val k = size.minDimension / 24f
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(7f * k, 12.5f * k); lineTo(10.5f * k, 16f * k); lineTo(17f * k, 8.5f * k)
            }
            drawPath(p, cs.onPrimary, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f * k,
                cap = androidx.compose.ui.graphics.StrokeCap.Round))
        } else {
            drawCircle(cs.outline, r - 1.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()))
        }
    }
}

/** Caixa "Tudo" da barra no modo de seleção, com o rótulo embaixo como na One UI. */
@Composable
fun MarcarTudo(marcada: Boolean, aoTocar: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Checkbox, onClick = aoTocar).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Marca(marcada, tamanho = 22.dp)
        Text("Tudo", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

data class Acao(val g: G, val rotulo: String, val ativa: Boolean = true, val aoTocar: () -> Unit)

/**
 * Barra de ações do modo de seleção, em pílula de vidro no pé da tela, com até cinco botões de
 * ícone e texto. [mais] desenha os itens do menu do botão Mais, quando houver.
 */
@Composable
fun BarraAcoes(acoes: List<Acao>, modifier: Modifier = Modifier,
               mais: (@Composable ColumnScope.(fechar: () -> Unit) -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .shadow(8.dp, RoundedCornerShape(36.dp), ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
            .vidro(RoundedCornerShape(36.dp), tom = cs.surfaceContainerLowest, opacidade = 0.86f)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun RowScope.Item(g: G, rotulo: String, ativa: Boolean, tocar: () -> Unit) {
            val cor = if (ativa) cs.onBackground else cs.onBackground.copy(alpha = 0.38f)
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).clickable(enabled = ativa, role = Role.Button, onClick = tocar)
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Glyph(g, cor, size = 24.dp)
                Spacer(Modifier.height(4.dp))
                Text(rotulo, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = cor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        acoes.take(if (mais != null) 4 else 5).forEach { Item(it.g, it.rotulo, it.ativa, it.aoTocar) }
        if (mais != null) Box(Modifier.weight(1f)) {
            Row { Item(G.More, "Mais", true) { menu = true } }
            Menu(menu, { menu = false }) { mais { menu = false } }
        }
    }
}

/** Linha de lista em dois níveis. */
@Composable
fun Linha(
    titulo: String, apoio: String?, aoTocar: () -> Unit, modifier: Modifier = Modifier,
    aoSegurar: (() -> Unit)? = null, margem: Dp = 24.dp,
    inicio: @Composable () -> Unit = {}, fim: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth()
            .then(
                if (aoSegurar != null) Modifier.combinedClickableCompat(aoTocar, aoSegurar) else Modifier.clickable(onClick = aoTocar)
            )
            .padding(horizontal = margem, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        inicio()
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 18.sp, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!apoio.isNullOrEmpty()) Text(apoio, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        fim()
    }
}

fun Modifier.combinedClickableCompat(tocar: () -> Unit, segurar: () -> Unit): Modifier =
    this.combinedClickable(onClick = tocar, onLongClick = segurar)
