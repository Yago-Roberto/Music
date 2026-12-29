// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val prontos = HashMap<G, List<Pair<Path, DrawStyle>>>()

/** Converte os traços uma vez só; o desenho sempre acontece na linha principal. */
private fun tracosDe(g: G) = prontos.getOrPut(g) {
    Desenhos.tracos(g).map { t ->
        val p = PathParser().parsePathString(t.d).toPath()
        p to if (t.espessura <= 0f) Fill else Stroke(t.espessura, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
}

/** Ícone do app, com os desenhos que estão em [Desenhos]. */
@Composable
fun Glyph(g: G, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        scale(this.size.minDimension / Desenhos.LADO, Offset.Zero) {
            tracosDe(g).forEach { (p, estilo) -> drawPath(p, tint, style = estilo) }
        }
    }
}
