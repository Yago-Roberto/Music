// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * Barra de valor da One UI, como a do Gravador de voz: linha fina com a bolinha vazada, que engrossa enquanto o
 * dedo está nela. Tocar em um ponto também leva até ele. [marca] é um valor de referência, com um risquinho.
 */
@Composable
fun BarraValor(
    valor: Float, aoMudar: (Float) -> Unit, descricao: String, modifier: Modifier = Modifier,
    faixa: ClosedFloatingPointRange<Float> = 0f..1f, aoSoltar: () -> Unit = {},
    cor: Color = MaterialTheme.colorScheme.primary, marca: Float? = null, falado: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val trilha = cs.onBackground.copy(alpha = 0.14f)
    val miolo = if (cs.background.luminance() < 0.5f) cs.surfaceContainerHigh else Color.White
    val mudar by rememberUpdatedState(aoMudar)
    val soltar by rememberUpdatedState(aoSoltar)
    val tamanho = faixa.endInclusive - faixa.start
    var tocada by remember { mutableStateOf(false) }
    val linha by animateDpAsState(if (tocada) 12.dp else 3.5.dp, label = "linha")
    val bolinha by animateFloatAsState(if (tocada) 1.12f else 1f, label = "bolinha")
    fun fracao(v: Float) = if (tamanho > 0f) ((v - faixa.start) / tamanho).coerceIn(0f, 1f) else 0f

    Canvas(
        modifier.fillMaxWidth().height(40.dp)
            .semantics {
                contentDescription = descricao
                if (falado != null) stateDescription = falado
                progressBarRangeInfo = ProgressBarRangeInfo(valor.coerceIn(faixa.start, faixa.endInclusive), faixa)
                setProgress { v -> mudar(v.coerceIn(faixa.start, faixa.endInclusive)); soltar(); true }
            }
            .pointerInput(faixa.start, faixa.endInclusive) {
                val margem = 9.dp.toPx()
                fun emX(x: Float) = mudar(faixa.start + ((x - margem) / (size.width - 2 * margem)).coerceIn(0f, 1f) * tamanho)
                awaitEachGesture {
                    val dedo = awaitFirstDown()
                    tocada = true
                    try {
                        // Só pega o arrasto para os lados, para a tela continuar rolando para cima e para baixo
                        val arrasto = awaitHorizontalTouchSlopOrCancellation(dedo.id) { c, _ -> c.consume(); emX(c.position.x) }
                        if (arrasto != null) {
                            horizontalDrag(arrasto.id) { it.consume(); emX(it.position.x) }
                            soltar()
                        } else {
                            val fim = currentEvent.changes.firstOrNull { it.id == dedo.id }
                            if (fim != null && fim.changedToUpIgnoreConsumed() && !fim.isConsumed) { fim.consume(); emX(dedo.position.x); soltar() }
                        }
                    } finally {
                        tocada = false
                    }
                }
            },
    ) {
        val margem = 9.dp.toPx()
        val y = size.height / 2
        val fim = size.width - margem
        val x = margem + (fim - margem) * fracao(valor)
        val g = linha.toPx()
        drawLine(trilha, Offset(margem, y), Offset(fim, y), g, StrokeCap.Round)
        if (marca != null) {
            val m = margem + (fim - margem) * fracao(marca)
            drawLine(cs.onBackground.copy(alpha = 0.3f), Offset(m, y - 8.dp.toPx()), Offset(m, y + 8.dp.toPx()), 1.dp.toPx())
        }
        drawLine(cor, Offset(margem, y), Offset(x, y), g, StrokeCap.Round)
        val r = 7.dp.toPx() * bolinha
        drawCircle(miolo, r, Offset(x, y))
        drawCircle(cor, r, Offset(x, y), style = Stroke(2.2.dp.toPx()))
    }
}
