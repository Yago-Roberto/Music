// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.LocalContorno
import com.music.yrrc.ui.common.vidro

/** Faixa atual em pílula de vidro, acima da barra de baixo. Tocar abre o player. Nas telas grandes o player já está à vista. */
@Composable
fun MiniPlayer(vm: AppViewModel, modifier: Modifier = Modifier) {
    if (LocalContorno.current != null) return
    // Guarda a última faixa para a pílula ainda ter o que mostrar enquanto sai
    var ultima by remember { mutableStateOf(Motor.atual) }
    val atual = Motor.atual
    LaunchedEffect(atual) { if (atual != null) ultima = atual }
    AnimatedVisibility(atual != null, enter = fadeIn() + slideInVertically { it / 2 } + expandVertically(clip = false), exit = fadeOut() + slideOutVertically { it / 2 } + shrinkVertically(clip = false)) {
        (atual ?: ultima)?.let { PilulaMini(vm, it, modifier) }
    }
}

@Composable
private fun PilulaMini(vm: AppViewModel, f: Faixa, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    @Suppress("UNUSED_VARIABLE") val t = Motor.tique
    val dur = Motor.player.duration.takeIf { it > 0 } ?: f.duracao
    val progresso = if (dur > 0) (Motor.player.currentPosition.toFloat() / dur).coerceIn(0f, 1f) else 0f
    Box(
        modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .shadow(8.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
            .vidro(RoundedCornerShape(26.dp), tom = cs.surfaceContainerLowest, opacidade = 0.86f)
            .clickable { vm.ir(Tela.Tocando) },
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.titulo, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(f.artista, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            BotaoIcone(G.Anterior, Motor::anterior)
            BotaoIcone(if (Motor.tocando) G.Pause else G.Play, Motor::alternarPlay)
            BotaoIcone(G.Proxima, Motor::proxima)
        }
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 4.dp).fillMaxWidth().height(3.dp)
            .clip(RoundedCornerShape(2.dp)).background(cs.onBackground.copy(alpha = 0.1f))) {
            Box(Modifier.fillMaxWidth(progresso).height(3.dp).background(cs.primary))
        }
    }
}
