// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Por onde se anda entre Biblioteca, Playlists e Pastas. */
enum class MenuTela { PILULA, TRILHO, LATERAL }

/**
 * O que a tela grande já mostra em volta da biblioteca, para as telas de dentro não repetirem: o [menu] e o
 * player. [largura] é a do espaço que sobrou para elas.
 */
data class Contorno(val largura: Dp, val menu: MenuTela)

/** Nulo no celular, onde cada tela ocupa a janela toda. */
val LocalContorno = staticCompositionLocalOf<Contorno?> { null }

/**
 * O tamanho da janela, em pixels, medido pelo espaço que o app ocupa. O do `LocalWindowInfo` depende de um aviso que,
 * em Androids mais antigos como o 12, passa pelo aplicativo e não pela tela: ao dobrar ou girar, ele poderia ficar com a medida antiga.
 */
val LocalJanela = compositionLocalOf<IntSize?> { null }

@Composable
fun tamanhoJanela(): IntSize = LocalJanela.current ?: LocalWindowInfo.current.containerSize

/** Verdadeiro nas telas que aparecem dentro de uma página do player. */
val LocalNaPagina = staticCompositionLocalOf { false }

/** Fundo das telas comuns. Dentro do player quem pinta o fundo é ele, com a cor da capa. */
@Composable
fun Modifier.fundoTela(): Modifier = if (LocalNaPagina.current) this else background(MaterialTheme.colorScheme.background)

/** Apaga aos poucos o que passa pelas pontas de cima e de baixo, para o texto não ser cortado no meio. */
fun Modifier.desvanece(ponta: Dp = 28.dp): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val p = (ponta.toPx() / size.height).coerceIn(0f, 0.5f)
    drawRect(Brush.verticalGradient(0f to Color.Transparent, p to Color.Black, 1f - p to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}
