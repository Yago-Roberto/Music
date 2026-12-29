// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.player.CurvaEq
import com.music.yrrc.player.Equalizacao
import com.music.yrrc.player.FiltroEq
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraValor
import com.music.yrrc.ui.common.Cartao
import com.music.yrrc.ui.common.Divisoria
import com.music.yrrc.ui.common.LinhaChave
import com.music.yrrc.ui.common.Pilula
import com.music.yrrc.ui.common.RotuloSecao
import kotlin.math.abs

/** Ganho escrito curto: "+3", "-1,5", "0". */
private fun ganho(db: Float): String {
    val n = if (db == db.toInt().toFloat()) "${db.toInt()}" else "%.1f".format(db).replace('.', ',')
    return if (db > 0) "+$n" else n
}

/** De meio em meio dB. */
private fun meio(db: Float) = Math.round(db * 2) / 2f

@Composable
fun TelaEqualizador(vm: AppViewModel) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val temPainel = remember { Motor.temPainelEfeitos(ctx) }
    Column(Modifier.fillMaxSize().background(cs.background).navigationBarsPadding()) {
        TopoSimples("Equalizador", { vm.voltar() }) { TextButton({ Equalizacao.zerar() }) { Text("Zerar") } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Cartao(Modifier.padding(top = 6.dp)) { LinhaChave("Usar o equalizador", "Processado pelo próprio app, em qualquer aparelho", Equalizacao.ligado) { Equalizacao.ligar(it) } }
            RotuloSecao("Predefinições")
            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Equalizacao.minha != null) item { Pilula("Minha", Equalizacao.curva == null) { Equalizacao.usarMinha() } }
                items(CurvaEq.entries) { c -> Pilula(c.rotulo, c == Equalizacao.curva) { Equalizacao.usar(c) } }
            }
            RotuloSecao("Bandas")
            // Desligado, continua mexendo: tocar em uma banda já liga
            val vivo = Modifier.alpha(if (Equalizacao.ligado) 1f else 0.45f)
            Cartao {
                Row(vivo.padding(horizontal = 8.dp, vertical = 14.dp)) {
                    FiltroEq.FREQUENCIAS.forEachIndexed { i, hz -> Banda(i, hz, Modifier.weight(1f)) }
                }
            }
            RotuloSecao("Volume de entrada")
            Cartao {
                Column {
                    Row(vivo.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        BarraValor(Equalizacao.pre, { Equalizacao.mudarPre(meio(it)) }, "Volume de entrada", Modifier.weight(1f),
                            faixa = Equalizacao.FAIXA, marca = 0f, falado = "${ganho(Equalizacao.pre)} dB")
                        Text("${ganho(Equalizacao.pre)} dB", Modifier.padding(start = 12.dp).width(56.dp), fontSize = 13.sp, color = cs.onSurfaceVariant)
                    }
                    Divisoria(12.dp)
                    LinhaChave("Evitar distorção", "Abaixa um pouco o volume quando o reforço passaria do limite", Equalizacao.proteger) { Equalizacao.mudarProteger(it) }
                }
            }
            if (temPainel) Text("Para o som não ficar alterado em dobro, use este ou os efeitos do aparelho, não os dois.",
                Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp), fontSize = 13.sp, color = cs.onSurfaceVariant)
        }
    }
}

/** Uma banda: o ganho, a barra em pé e a frequência. */
@Composable
private fun Banda(i: Int, hz: Int, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val db = Equalizacao.niveis[i]
    val nome = if (hz >= 1000) "${hz / 1000}k" else "$hz"
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(ganho(db), Modifier.clearAndSetSemantics {}, fontSize = 10.5.sp, maxLines = 1, softWrap = false, color = if (db == 0f) cs.onSurfaceVariant else cs.onBackground)
        BarraEmPe(db, { Equalizacao.nivel(i, it) }, if (hz >= 1000) "${hz / 1000} quilohertz" else "$hz hertz", "${ganho(db)} decibéis")
        Text(nome, Modifier.clearAndSetSemantics {}, fontSize = 10.5.sp, maxLines = 1, softWrap = false, color = cs.onSurfaceVariant)
    }
}

/** A [BarraValor] em pé, com o zero no meio: a cor vai do zero até o valor. */
@Composable
private fun BarraEmPe(valor: Float, aoMudar: (Float) -> Unit, descricao: String, falado: String) {
    val cs = MaterialTheme.colorScheme
    val lim = FiltroEq.LIMITE
    val trilha = cs.onBackground.copy(alpha = 0.14f)
    val miolo = if (cs.background.luminance() < 0.5f) cs.surfaceContainerHigh else Color.White
    val toque = LocalHapticFeedback.current
    val agora by rememberUpdatedState(valor)
    val mudar by rememberUpdatedState(aoMudar)
    var tocada by remember { mutableStateOf(false) }
    val linha by animateDpAsState(if (tocada) 10.dp else 3.5.dp, label = "linha")
    fun ir(v: Float) {
        // O zero segura um pouco o dedo, para ser fácil voltar a ele
        val novo = meio(v.coerceIn(-lim, lim)).let { if (abs(it) < 0.6f) 0f else it }
        if (novo == agora) return
        if (novo == 0f) toque.performHapticFeedback(HapticFeedbackType.SegmentTick)
        mudar(novo)
    }
    Canvas(
        Modifier.fillMaxWidth().height(210.dp)
            .semantics {
                contentDescription = descricao
                stateDescription = falado
                progressBarRangeInfo = ProgressBarRangeInfo(valor, -lim..lim)
                setProgress { v -> ir(v); true }
            }
            .pointerInput(Unit) {
                val margem = 14.dp.toPx()
                fun emY(y: Float) = ir(lim - ((y - margem) / (size.height - 2 * margem)).coerceIn(0f, 1f) * 2 * lim)
                awaitEachGesture {
                    val dedo = awaitFirstDown()
                    tocada = true
                    try {
                        val arrasto = awaitVerticalTouchSlopOrCancellation(dedo.id) { c, _ -> c.consume(); emY(c.position.y) }
                        if (arrasto != null) verticalDrag(arrasto.id) { it.consume(); emY(it.position.y) }
                        else currentEvent.changes.firstOrNull { it.id == dedo.id }?.let { if (it.changedToUpIgnoreConsumed() && !it.isConsumed) { it.consume(); emY(dedo.position.y) } }
                    } finally {
                        tocada = false
                    }
                }
            },
    ) {
        val margem = 14.dp.toPx()
        val x = size.width / 2
        val meio = size.height / 2
        val y = meio - (meio - margem) * valor / lim
        val g = linha.toPx()
        drawLine(trilha, Offset(x, margem), Offset(x, size.height - margem), g, StrokeCap.Round)
        drawLine(cs.onBackground.copy(alpha = 0.3f), Offset(x - 6.dp.toPx(), meio), Offset(x + 6.dp.toPx(), meio), 1.dp.toPx())
        if (valor != 0f) drawLine(cs.primary, Offset(x, meio), Offset(x, y), g, StrokeCap.Round)
        val r = (if (tocada) 8.dp else 7.dp).toPx()
        drawCircle(miolo, r, Offset(x, y))
        drawCircle(cs.primary, r, Offset(x, y), style = Stroke(2.2.dp.toPx()))
    }
}
