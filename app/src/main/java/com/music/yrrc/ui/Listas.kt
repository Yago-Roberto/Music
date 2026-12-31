// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Dados
import com.music.yrrc.data.contagem
import com.music.yrrc.data.duracaoTotal
import com.music.yrrc.data.tempo
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraTopo
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.EspacoRolagem
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.LocalVidro
import com.music.yrrc.ui.common.Menu
import com.music.yrrc.ui.common.fonteVidro
import com.music.yrrc.ui.common.margemLateral
import dev.chrisbanes.haze.rememberHazeState

/** Álbum, artista, gênero, pasta ou playlist: capa grande, Tocar e Aleatório, e as faixas. */
@Composable
fun TelaLista(vm: AppViewModel, t: Tela.Lista) {
    val cs = MaterialTheme.colorScheme
    val c = vm.conteudo(t)
    val estado = rememberLazyListState()
    val lateral = margemLateral()
    val sel = rememberSelecionar(vm)
    var opcoes by remember { mutableStateOf<com.music.yrrc.data.Faixa?>(null) }
    var menu by remember { mutableStateOf(false) }
    var renomear by remember { mutableStateOf(false) }
    var apagar by remember { mutableStateOf(false) }
    val playlist = if (t.tipo == TipoLista.Playlist) Dados.playlists.firstOrNull { it.id.toString() == t.chave } else null
    val numerar = t.tipo == TipoLista.Album
    val haze = rememberHazeState()

    opcoes?.let { f ->
        MenuFaixa(vm, f, { opcoes = null }, extra = if (playlist != null) {
            { ItemFolha(G.Close, "Tirar da playlist") { Dados.tirar(playlist.id, setOf(f.id)); opcoes = null } }
        } else null)
    }
    if (renomear && playlist != null) NomePlaylist("Renomear playlist", playlist.nome, { renomear = false }) { Dados.renomear(playlist.id, it); renomear = false }
    if (apagar && playlist != null) Dialogo(
        onDismissRequest = { apagar = false },
        title = { Text("Excluir \"${playlist.nome}\"?") },
        text = { Text("Só a playlist sai. As músicas continuam no aparelho.") },
        dismissButton = { TextButton({ apagar = false }) { Text("Cancelar") } },
        confirmButton = { TextButton({ apagar = false; Dados.apagarPlaylist(playlist.id); vm.voltar() }) { Text("Excluir", color = cs.error) } },
    )

    CompositionLocalProvider(LocalVidro provides haze) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize().fonteVidro(), state = estado, contentPadding = PaddingValues(start = lateral, end = lateral, bottom = espacoDoPe())) {
                item { com.music.yrrc.ui.common.CabecalhoTitulo(estado) }
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Capa(c.capa, 168.dp, canto = 28.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("${contagem(c.faixas.size, "faixa", "faixas")} · ${duracaoTotal(c.faixas.sumOf { it.duracao })}", fontSize = 13.sp, color = cs.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        if (c.faixas.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BotaoPilula("Tocar", G.Play, { Motor.tocar(c.faixas, 0, c.titulo, embaralhar = false) }, Modifier.weight(1f))
                            BotaoPilula("Aleatório", G.Aleatorio, { Motor.tocar(c.faixas, -1, c.titulo, embaralhar = true) }, Modifier.weight(1f), destaque = false)
                        }
                    }
                }
                if (c.faixas.isEmpty()) item {
                    Vazio(if (playlist != null) "Playlist vazia" else "Nada aqui", if (playlist != null) "Segure uma faixa na biblioteca e escolha Adicionar." else "As faixas desta lista saíram do aparelho.")
                }
                itemsIndexed(c.faixas, key = { i, f -> "${f.id}_$i" }) { i, f ->
                    LinhaFaixa(
                        f, { sel.tocar(f) { Motor.tocar(c.faixas, i, c.titulo) } }, { sel.segurar(f) }, { opcoes = f },
                        selecionando = vm.selecionando, marcada = f.id in vm.selecao,
                        modifier = Modifier.animateItem(),
                        apoio = if (numerar) "${f.numero.takeIf { it > 0 }?.let { "$it · " } ?: ""}${f.artista} · ${tempo(f.duracao)}" else null,
                    )
                }
                item { EspacoRolagem(estado) }
            }

            if (vm.selecionando) TopoSelecao(vm, c.faixas, estado)
            else BarraTopo(
                c.titulo, c.apoio.ifEmpty { null }, estado, aoVoltar = { vm.voltar() },
                acoes = if (playlist == null) null else {
                    {
                        Box {
                            BotaoIcone(G.More, { menu = true })
                            Menu(menu, { menu = false }) {
                                DropdownMenuItem({ Text("Renomear") }, { menu = false; renomear = true })
                                DropdownMenuItem({ Text("Excluir playlist") }, { menu = false; apagar = true })
                            }
                        }
                    }
                },
            )
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                if (vm.selecionando) BarraSelecao(vm, deOnde = c.titulo, extraMais = if (playlist != null) { fechar ->
                    DropdownMenuItem({ Text("Tirar da playlist") }, { fechar(); Dados.tirar(playlist.id, vm.selecao.toSet()); vm.selecao.clear() })
                } else null)
                else MiniPlayer(vm, Modifier.navigationBarsPadding().padding(bottom = 14.dp))
            }
        }
    }
}
