// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.music.yrrc.R
import com.music.yrrc.ui.common.AtrasDoVidro
import com.music.yrrc.ui.common.BarraNiveis
import com.music.yrrc.ui.common.Cartao
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.Divisoria
import com.music.yrrc.ui.theme.MusicaTheme

/** Aparência do widget: cores e opacidade, com uma amostra do resultado. */
class ConfigurarWidget : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val resposta = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, resposta)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        setContent {
            MusicaTheme {
                AtrasDoVidro {
                    TelaAparencia(Aparencia.de(this, id), aoCancelar = ::finish) { a ->
                        Aparencia.guardar(this, id, a)
                        Widgets.mudou(applicationContext)
                        setResult(RESULT_OK, resposta)
                        finish()
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }
}

@Composable
private fun TelaAparencia(inicial: Aparencia, aoCancelar: () -> Unit, aoSalvar: (Aparencia) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var a by remember { mutableStateOf(inicial) }
    var cores by remember { mutableStateOf(false) }
    if (cores) Dialogo({ cores = false }, title = { Text("Cores") }, confirmButton = { TextButton({ cores = false }) { Text("Cancelar") } }, text = {
        Column {
            CorWidget.entries.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().selectable(a.cor == c, role = Role.RadioButton) { a = a.copy(cor = c); cores = false }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(a.cor == c, null)
                    Spacer(Modifier.width(14.dp))
                    Text(c.rotulo, fontSize = 17.sp, color = cs.onBackground)
                }
            }
        }
    })
    Box(Modifier.fillMaxSize().background(cs.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 24.dp, bottom = 120.dp)) {
            Text("Aparência do widget", Modifier.padding(start = 28.dp, end = 28.dp, bottom = 16.dp), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = cs.onBackground)
            Amostra(a)
            Cartao(Modifier.padding(top = 20.dp)) {
                Column {
                    Text("Opacidade", Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp), fontSize = 18.sp, color = cs.onBackground)
                    Row(Modifier.padding(start = 22.dp, end = 34.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Xadrez()
                        Spacer(Modifier.width(20.dp))
                        BarraNiveis(a.nivel, Aparencia.NIVEIS.size, { a = a.copy(nivel = it) }, "Opacidade", Aparencia.NIVEIS[a.nivel], Modifier.weight(1f))
                    }
                    Divisoria(18.dp)
                    Column(Modifier.fillMaxWidth().clickable { cores = true }.padding(horizontal = 18.dp, vertical = 15.dp)) {
                        Text("Cores", fontSize = 18.sp, color = cs.onBackground)
                        Text(a.cor.rotulo, fontSize = 14.sp, color = cs.primary)
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)
                .shadow(8.dp, RoundedCornerShape(50)).background(cs.surfaceContainerLowest, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(aoCancelar) { Text("Cancelar", fontSize = 17.sp, color = cs.onBackground) }
            Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(20.dp).background(cs.outlineVariant))
            TextButton({ aoSalvar(a) }) { Text("Salvar", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = cs.onBackground) }
        }
    }
}

/** Bolinha quadriculada, o sinal de transparência da One UI. */
@Composable
private fun Xadrez() {
    val cs = MaterialTheme.colorScheme
    Canvas(Modifier.size(22.dp).clip(CircleShape)) {
        drawRect(cs.onBackground.copy(alpha = 0.16f))
        val l = size.width / 5
        for (i in 0 until 5) for (k in 0 until 5) if ((i + k) % 2 == 0) drawRect(cs.onBackground.copy(alpha = 0.3f), Offset(i * l, k * l), Size(l, l))
        drawCircle(cs.onBackground.copy(alpha = 0.45f), size.width / 2 - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
    }
}

/** O widget de verdade sobre um fundo colorido, já que o papel de parede da pessoa exigiria outra permissão. */
@Composable
private fun Amostra(a: Aparencia) {
    val ctx = LocalContext.current
    val config = LocalConfiguration.current
    val estado by produceState<EstadoWidget?>(null) { value = Widgets.estado(ctx) }
    Box(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(230.dp).clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2B2E7A), Color(0xFF7D2BE6), Color(0xFFE0568F), Color(0xFFF2B263)))),
        contentAlignment = Alignment.Center,
    ) {
        val e = estado ?: return@Box
        AndroidView(::FrameLayout, Modifier.size(172.dp)) { q ->
            q.removeAllViews()
            q.addView(Widgets.vista(ctx, R.layout.widget_medio, a, e).apply(ctx.createConfigurationContext(config), q))
        }
        // Só mostra: os botões da amostra não respondem
        Box(Modifier.size(172.dp).selectable(false, interactionSource = null, indication = null) {})
    }
}
