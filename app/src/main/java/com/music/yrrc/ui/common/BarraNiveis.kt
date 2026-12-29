// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Barra de poucos níveis fixos, como a opacidade dos widgets da One UI: trilha grossa, um ponto por nível e o anel no escolhido. */
@Composable
fun BarraNiveis(nivel: Int, quantos: Int, aoMudar: (Int) -> Unit, descricao: String, falado: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val trilha = cs.primary.copy(alpha = 0.32f)
    val ponto = cs.primary.copy(alpha = 0.5f)
    val fundo = cs.surfaceContainer
    val mudar by rememberUpdatedState(aoMudar)
    val onde by animateFloatAsState(nivel.toFloat() / (quantos - 1), label = "nivel")
    Canvas(
        modifier.fillMaxWidth().height(40.dp)
            .semantics {
                contentDescription = descricao
                stateDescription = falado
                progressBarRangeInfo = ProgressBarRangeInfo(nivel.toFloat(), 0f..(quantos - 1).toFloat(), quantos - 2)
                setProgress { v -> mudar(v.roundToInt().coerceIn(0, quantos - 1)); true }
            }
            .pointerInput(quantos) {
                val margem = 7.dp.toPx()
                fun emX(x: Float) = mudar(((x - margem) / (size.width - 2 * margem) * (quantos - 1)).roundToInt().coerceIn(0, quantos - 1))
                awaitEachGesture {
                    val dedo = awaitFirstDown()
                    val arrasto = awaitHorizontalTouchSlopOrCancellation(dedo.id) { c, _ -> c.consume(); emX(c.position.x) }
                    if (arrasto != null) horizontalDrag(arrasto.id) { it.consume(); emX(it.position.x) }
                    else currentEvent.changes.firstOrNull { it.id == dedo.id }?.let { if (it.changedToUpIgnoreConsumed() && !it.isConsumed) { it.consume(); emX(dedo.position.x) } }
                }
            },
    ) {
        val margem = 7.dp.toPx()
        val y = size.height / 2
        val largura = size.width - 2 * margem
        drawLine(trilha, Offset(margem, y), Offset(margem + largura, y), 14.dp.toPx(), StrokeCap.Round)
        for (k in 0 until quantos) drawCircle(ponto, 4.dp.toPx(), Offset(margem + largura * k / (quantos - 1), y))
        val c = Offset(margem + largura * onde, y)
        drawCircle(fundo, 9.dp.toPx(), c)
        drawCircle(cs.primary, 9.dp.toPx(), c, style = Stroke(2.dp.toPx()))
    }
}
