// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.Acao
import com.music.yrrc.ui.common.BarraAcoes
import com.music.yrrc.ui.common.BarraTopo
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.MarcarTudo
import com.music.yrrc.ui.common.Pontilhado

/** Toque normal abre, segurar começa a seleção, e com a seleção aberta o toque marca. */
class Selecionar(private val vm: AppViewModel, private val haptico: () -> Unit) {
    fun tocar(f: Faixa, senao: () -> Unit) {
        if (vm.selecionando) { if (f.id in vm.selecao) vm.selecao.remove(f.id) else vm.selecao.add(f.id) } else senao()
    }
    fun segurar(f: Faixa) { haptico(); if (f.id !in vm.selecao) vm.selecao.add(f.id) }
}

@Composable
fun rememberSelecionar(vm: AppViewModel): Selecionar {
    val h = LocalHapticFeedback.current
    return remember(vm) { Selecionar(vm) { h.performHapticFeedback(HapticFeedbackType.LongPress) } }
}

/** Cabeçalho do modo de seleção, no lugar da barra do título: "2 selecionadas" e a caixa Tudo. */
@Composable
fun TopoSelecao(vm: AppViewModel, visiveis: List<Faixa>, estado: LazyListState) {
    val n = vm.selecao.size
    val todas = visiveis.isNotEmpty() && visiveis.all { it.id in vm.selecao }
    BarraTopo(
        if (n == 1) "1 selecionada" else "$n selecionadas", null, estado,
        inicio = {
            MarcarTudo(todas) {
                if (todas) vm.selecao.clear() else { vm.selecao.clear(); vm.selecao.addAll(visiveis.map { it.id }) }
            }
        },
    )
}

/** Barra de ações da seleção, como no Meus Arquivos: Tocar, Adicionar, Compartilhar e Mais. */
@Composable
fun BarraSelecao(vm: AppViewModel, modifier: Modifier = Modifier, deOnde: String = "Seleção", extraMais: (@Composable (fechar: () -> Unit) -> Unit)? = null) {
    val ctx = LocalContext.current
    var playlist by remember { mutableStateOf(false) }
    var excluir by remember { mutableStateOf(false) }
    val pedirExclusao = rememberExcluir(vm)
    val fs = vm.selecionadas()
    if (playlist) EscolherPlaylist(fs) { playlist = false; vm.selecao.clear() }
    if (excluir) {
        Dialogo(
            onDismissRequest = { excluir = false },
            title = { Text(if (fs.size == 1) "Excluir 1 faixa?" else "Excluir ${fs.size} faixas?") },
            text = { Text("Os arquivos saem do aparelho. O sistema ainda vai pedir a sua confirmação.") },
            dismissButton = { TextButton({ excluir = false }) { Text("Cancelar") } },
            confirmButton = { TextButton({ excluir = false; pedirExclusao(fs) }) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
        )
    }
    BarraAcoes(
        listOf(
            Acao(G.Play, "Tocar") { Motor.tocar(fs, 0, deOnde); vm.selecao.clear() },
            Acao(G.Plus, "Adicionar") { playlist = true },
            Acao(G.Share, "Compartilhar") { vm.compartilhar(ctx, fs) },
        ),
        modifier.navigationBarsPadding().padding(bottom = 12.dp),
        mais = { fechar ->
            DropdownMenuItem({ Text("Tocar a seguir") }, { fechar(); Motor.aSeguir(fs); avisar(ctx, "Tocam depois da atual"); vm.selecao.clear() })
            DropdownMenuItem({ Text("Adicionar à fila") }, { fechar(); val k = Motor.adicionarAFila(fs); avisar(ctx, if (k == 1) "1 faixa na fila" else "$k faixas na fila"); vm.selecao.clear() })
            extraMais?.invoke(fechar)
            Pontilhado()
            DropdownMenuItem({ Text("Excluir") }, { fechar(); excluir = true })
        },
    )
}
