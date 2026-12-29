// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource

/** Estado do desfoque da tela atual. O conteúdo marca com `hazeSource` e as barras desenham por cima. */
val LocalVidro = staticCompositionLocalOf<HazeState?> { null }

/**
 * Vidro fosco da One UI: o que passa por trás fica desfocado e levemente tingido com a cor da superfície.
 * Sem estado de desfoque, desenha a superfície translúcida.
 */
@Composable
fun Modifier.vidro(forma: Shape = RectangleShape, tom: Color = MaterialTheme.colorScheme.surfaceContainer,
                   opacidade: Float = 0.66f, raio: Dp = 26.dp, borda: Boolean = true): Modifier {
    val haze = LocalVidro.current
    val contorno = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val estilo = remember(tom, opacidade, raio) {
        HazeBlurStyle {
            blurRadius(raio)
            backgroundColor(tom)
            colorEffects(listOf(HazeColorEffect.tint(tom.copy(alpha = opacidade))))
            noiseFactor(0.05f)
        }
    }
    val base = this.clip(forma)
    val efeito = if (haze != null) base.hazeBlur(HazeInput.Sources(haze), estilo) else base.background(tom.copy(alpha = 0.94f))
    return if (borda) efeito.border(0.6.dp, contorno, forma) else efeito
}

/** Marca o conteúdo que passa por trás das barras de vidro. */
@Composable
fun Modifier.fonteVidro(): Modifier {
    val haze = LocalVidro.current ?: return this
    return this.then(Modifier.hazeSource(haze))
}
