// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.map

/**
 * Dobra da tela, medida na janela. [vertical]: desce pelo meio, como a lombada de um livro.
 * [meioAberta]: o aparelho está meio aberto e a dobra separa a tela em duas partes.
 */
data class Dobra(val vertical: Boolean, val meioAberta: Boolean, val inicio: Dp, val fim: Dp)

/** Arrumação da biblioteca. */
enum class Arranjo {
    /** Uma tela por vez, com o miniplayer e a barra em pílula. */
    CELULAR,
    /** Dobrável aberto: a biblioteca numa página e o player na outra. */
    LIVRO,
    /** Tablet deitado: menu à esquerda, biblioteca no meio, fila ou letra à direita e o player embaixo. */
    TABLET,
    /** Tablet em pé: coluna de ícones, biblioteca e o player embaixo. */
    TABLET_EM_PE,
}

/** Arrumação do player aberto. */
enum class ArranjoPlayer {
    /** Celular em pé e tablet em pé: a capa em cima dos botões, e a letra e a fila em telas próprias. */
    INTEIRO,
    /** Celular deitado: não há altura para tudo numa coluna só, e cada tela do player se divide em dois lados. */
    DEITADO,
    /** Capa e botões numa página; letra, fila ou som na outra. */
    PAGINAS,
    /** Dobrável grande meio aberto na mesa: capa e letra em cima da dobra, botões embaixo. */
    MESA,
    /** Tipo flip meio aberto: a capa, ou a letra, em cima da dobra e os botões embaixo. */
    FLIP,
}

fun arranjo(largura: Dp, altura: Dp): Arranjo {
    val emPe = altura >= largura * 1.3f
    return when {
        emPe && largura >= 700.dp -> Arranjo.TABLET_EM_PE
        !emPe && largura >= 1000.dp && altura >= 600.dp -> Arranjo.TABLET
        !emPe && largura >= 600.dp && altura >= 600.dp -> Arranjo.LIVRO
        else -> Arranjo.CELULAR
    }
}

fun arranjoPlayer(largura: Dp, altura: Dp, dobra: Dobra?): ArranjoPlayer {
    val biblioteca = arranjo(largura, altura)
    if (dobra != null && dobra.meioAberta && !dobra.vertical && dobra.inicio >= 240.dp) {
        val embaixo = altura - dobra.fim
        if (biblioteca != Arranjo.CELULAR && embaixo >= 300.dp) return ArranjoPlayer.MESA
        if (biblioteca == Arranjo.CELULAR && largura < 600.dp && embaixo >= 330.dp) return ArranjoPlayer.FLIP
    }
    return when (biblioteca) {
        Arranjo.LIVRO, Arranjo.TABLET -> ArranjoPlayer.PAGINAS
        Arranjo.CELULAR if largura >= 560.dp && largura > altura -> ArranjoPlayer.DEITADO
        else -> ArranjoPlayer.INTEIRO
    }
}

/** Largura da página da esquerda e do vão entre as duas: seguem a dobra, se ela desce perto do meio. */
fun paginas(largura: Dp, dobra: Dobra?): Pair<Dp, Dp> =
    if (dobra != null && dobra.vertical && dobra.inicio >= largura * 0.35f && dobra.fim <= largura * 0.65f) dobra.inicio to dobra.fim - dobra.inicio
    else largura / 2 to 0.dp

/** A dobra do aparelho tipo flip que está meio aberto; nulo em todos os outros casos. */
val LocalMeiaDobra = staticCompositionLocalOf<Dobra?> { null }

/** No celular deitado, a largura do lado esquerdo e o vão entre os dois lados do player; nulo em todos os outros casos. */
val LocalDeitado = staticCompositionLocalOf<Pair<Dp, Dp>?> { null }

/** A dobra da janela, ou nulo nos aparelhos sem dobra. */
@Composable
fun dobraAtual(): Dobra? {
    val tela = LocalActivity.current ?: return null
    val achada by remember(tela) {
        WindowInfoTracker.getOrCreate(tela).windowLayoutInfo(tela)
            .map { info -> info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull() }
    }.collectAsState(null)
    val d = achada ?: return null
    val vertical = d.orientation == FoldingFeature.Orientation.VERTICAL
    return with(LocalDensity.current) {
        if (vertical) Dobra(true, d.isSeparating, d.bounds.left.toDp(), d.bounds.right.toDp())
        else Dobra(false, d.isSeparating, d.bounds.top.toDp(), d.bounds.bottom.toDp())
    }
}
