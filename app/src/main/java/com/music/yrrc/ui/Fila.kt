// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.contagem
import com.music.yrrc.data.duracaoTotal
import com.music.yrrc.data.tempo
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.FormaCapa
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.Menu
import com.music.yrrc.ui.common.combinedClickableCompat
import com.music.yrrc.ui.common.viaja
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** "A seguir": a faixa atual no alto e o que vem depois, para reordenar arrastando pela alça. */
@Composable
fun TelaFila(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val atual = Motor.atual
    if (atual == null) { LaunchedEffect(Unit) { vm.fecharPlayer() }; return }
    var menu by remember { mutableStateOf(false) }
    var salvar by remember { mutableStateOf(false) }
    var adicionar by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(false) }
    if (salvar) SalvarFila { salvar = false }
    if (adicionar) EscolherPlaylist(Motor.fila.filter { it.id >= 0 }) { adicionar = false }
    if (timer) TimerDialogo { timer = false }

    val alto = @Composable {
        TopoPlayer("Tocando de ${Motor.origem}", "A seguir", vm::fecharPlayer) {
            Box {
                BotaoIcone(G.More, { menu = true })
                Menu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Salvar como playlist") }, { menu = false; salvar = true })
                    DropdownMenuItem({ Text("Limpar o que vem depois") }, { menu = false; Motor.limparDepois() })
                }
            }
        }
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(cs.primaryContainer.copy(alpha = 0.85f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Capa(atual, 52.dp, Modifier.viaja("capa"), forma = FormaCapa)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(atual.titulo, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = cs.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                @Suppress("UNUSED_VARIABLE") val t = Motor.tique
                Text("Tocando agora · ${tempo(Motor.player.currentPosition)} de ${tempo(Motor.player.duration.takeIf { it > 0 } ?: atual.duracao)}",
                    fontSize = 13.sp, color = cs.onPrimaryContainer.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BotaoIcone(if (Motor.tocando) G.Pause else G.Play, Motor::alternarPlay, tint = cs.onPrimaryContainer)
        }
    }
    val acoes = @Composable { m: Modifier ->
        BarraPlayer(listOf(
            Triple(G.Aleatorio, if (Motor.aleatorio) "Aleatória" else "Em ordem") { Motor.alternarAleatorio() },
            Triple(if (Motor.repeticao == Player.REPEAT_MODE_ONE) G.RepetirUma else G.Repetir,
                when (Motor.repeticao) { Player.REPEAT_MODE_ONE -> "Esta faixa"; Player.REPEAT_MODE_ALL -> "Repetir"; else -> "Não repete" }) { Motor.alternarRepeticao() },
            Triple(G.Timer, if (Motor.timerFim != null || Motor.timerFimDaFaixa) "Ligado" else "Desligar") { timer = true },
            Triple(G.Plus, "Adicionar") { adicionar = true },
        ), ativo = -1, modifier = m.padding(horizontal = 12.dp, vertical = 12.dp))
    }
    val lados = LocalDeitado.current
    FundoPlayer {
        if (lados != null) LadoALado(lados, {
            alto()
            Spacer(Modifier.weight(1f))
            acoes(Modifier.align(Alignment.CenterHorizontally))
        }) { CorpoFila(vm, Modifier.fillMaxSize()) }
        else Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            alto()
            CorpoFila(vm, Modifier.weight(1f))
            acoes(Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun SalvarFila(aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    NomePlaylist("Salvar fila como playlist", "", aoFechar) { nome ->
        Dados.novaPlaylist(nome, Motor.fila.map { it.id }.filter { it >= 0 })
        avisar(ctx, "Playlist \"$nome\" criada"); aoFechar()
    }
}

/** O que vem depois da faixa atual, com a linha que conta e salva: serve à tela da fila, à página do player e ao painel do tablet. */
@Composable
fun CorpoFila(vm: AppViewModel, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val haptico = LocalHapticFeedback.current
    var salvar by remember { mutableStateOf(false) }
    var opcoes by remember { mutableStateOf<Pair<Int, Faixa>?>(null) }
    if (salvar) SalvarFila { salvar = false }

    // Chave estável mesmo com a mesma faixa duas vezes na fila
    val vistas = HashMap<Long, Int>()
    val proximas = Motor.fila.withIndex().map { (i, f) -> Triple(i, f, "${f.id}#${vistas.merge(f.id, 1, Int::plus)}") }.drop(Motor.indice + 1)
    val estado = rememberLazyListState()
    val reordenar = rememberReorderableLazyListState(estado) { de, para ->
        val a = proximas.firstOrNull { it.third == de.key }?.first
        val b = proximas.firstOrNull { it.third == para.key }?.first
        if (a != null && b != null) { Motor.mover(a, b); haptico.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }

    opcoes?.let { (i, f) ->
        MenuFaixa(vm, f, { opcoes = null }) { ItemFolha(G.Close, "Tirar da fila") { Motor.remover(i); opcoes = null } }
    }

    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${contagem(proximas.size, "faixa", "faixas")} · ${duracaoTotal(proximas.sumOf { it.second.duracao })}",
                fontSize = 14.sp, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("Salvar como playlist", Modifier.clip(RoundedCornerShape(12.dp)).clickable { salvar = true }.padding(horizontal = 12.dp, vertical = 6.dp),
                fontSize = 14.sp, fontWeight = FontWeight.Medium, color = cs.primary)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = estado, contentPadding = PaddingValues(bottom = 24.dp)) {
            if (proximas.isEmpty()) item {
                Text(if (Motor.repeticao == Player.REPEAT_MODE_ALL) "A fila recomeça depois desta faixa." else "Nada depois desta faixa.",
                    Modifier.padding(24.dp), fontSize = 15.sp, color = cs.onSurfaceVariant)
            }
            items(proximas, key = { it.third }) { (i, f, chave) ->
                ReorderableItem(reordenar, key = chave) { arrastando ->
                    Row(
                        Modifier.fillMaxWidth()
                            .then(if (arrastando) Modifier.shadow(10.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerHigh) else Modifier)
                            .combinedClickableCompat({ Motor.irPara(i) }, { opcoes = i to f })
                            .padding(start = 24.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Capa(f, 48.dp, canto = 12.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.titulo, fontSize = 17.sp, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${f.artista} · ${tempo(f.duracao)}", fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(Modifier.size(44.dp).draggableHandle(onDragStarted = { haptico.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }),
                            contentAlignment = Alignment.Center) {
                            Glyph(G.Handle, cs.onSurfaceVariant, size = 22.dp)
                        }
                    }
                }
            }
        }
    }
}
