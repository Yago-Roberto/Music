// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraValor
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.Pontilhado
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private fun nomeDaSaida(d: AudioDeviceInfo): String = when (d.type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Este telefone"
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_LINE_ANALOG -> "Fone com fio"
    else -> d.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Outro aparelho"
}

/** Por onde o som sai, e o volume. O painel do sistema continua à mão para o que só ele faz. */
@Composable
fun SaidaDialogo(aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val audio = remember { ctx.getSystemService(AudioManager::class.java) }
    var saidas by remember { mutableStateOf(Motor.saidas()) }
    var atual by remember { mutableStateOf(Motor.saidaAtual()?.id) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    fun ler() { saidas = Motor.saidas(); atual = Motor.saidaAtual()?.id; volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC) }
    // Com a folha aberta, acompanha os botões de volume e os fones que entram e saem
    LaunchedEffect(Unit) { while (true) { delay(400); ler() } }

    Folha(aoFechar, cabecalho = {
        Column {
            Text("Saída de som", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = cs.onBackground)
            Motor.atual?.let { Text("${it.titulo} · ${it.artista}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }) {
        saidas.forEach { d ->
            // O sistema pode dar ao mesmo alto-falante mais de um número
            val sel = d.id == atual || (saidas.size == 1)
            Row(
                Modifier.fillMaxWidth().selectable(sel, role = Role.RadioButton) { Motor.usarSaida(d); ler() }.padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(sel, null)
                Spacer(Modifier.width(16.dp))
                Text(nomeDaSaida(d), fontSize = 17.sp, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (Motor.volumeVale) Row(Modifier.padding(start = 22.dp, end = 22.dp, top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(G.Volume, cs.onBackground, size = 22.dp)
            Spacer(Modifier.width(9.dp))
            val maximo = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
            BarraValor(volume.toFloat(), { v ->
                val n = v.roundToInt()
                // Em "Não perturbe", o sistema pode recusar a mudança
                if (n != volume) runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, n, 0); volume = n }
            }, "Volume", Modifier.weight(1f), faixa = 0f..maximo.toFloat(), falado = "$volume de $maximo")
        }
        Pontilhado()
        ItemFolha(G.Plus, "Conectar aparelho") {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }.onFailure { avisar(ctx, "O sistema não abriu o Bluetooth") }
            aoFechar()
        }
        if (Motor.temPainelDeSaida) ItemFolha(G.Saida, "Painel do sistema") {
            if (!Motor.painelDeSaida(ctx)) avisar(ctx, "O sistema não abriu o seletor de saída")
            aoFechar()
        }
    }
}
