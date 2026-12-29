// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Album
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.Grupo
import com.music.yrrc.data.contagem
import com.music.yrrc.data.procurar
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.RotuloSecao
import com.music.yrrc.data.simples
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Achados(val busca: String = "", val faixas: List<Faixa> = emptyList(), val albuns: List<Album> = emptyList(), val artistas: List<Grupo> = emptyList())

@Composable
fun TelaPesquisa(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    var busca by rememberSaveable { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    val sel = rememberSelecionar(vm)
    var opcoes by remember { mutableStateOf<Faixa?>(null) }
    LaunchedEffect(Unit) { foco.requestFocus() }
    val q = simples(busca.trim())
    // Fora da linha principal, para o teclado não engasgar numa biblioteca grande
    val achados by produceState(Achados(), q, vm.faixas) {
        value = if (q.isEmpty()) Achados() else withContext(Dispatchers.Default) {
            Achados(q, vm.faixas.procurar(q), vm.albuns.filter { simples(it.titulo).contains(q) || simples(it.artista).contains(q) }, vm.artistas.filter { simples(it.nome).contains(q) })
        }
    }
    val (procurado, faixas, albuns, artistas) = achados
    opcoes?.let { f -> MenuFaixa(vm, f, { opcoes = null }) }

    Box(Modifier.fillMaxSize().background(cs.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BotaoIcone(G.Back, { vm.voltar() })
                Row(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(cs.surfaceContainerHigh).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Glyph(G.Search, cs.onSurfaceVariant, size = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (busca.isEmpty()) Text("Pesquisar músicas, álbuns e artistas", fontSize = 16.sp, color = cs.onSurfaceVariant, maxLines = 1)
                        BasicTextField(busca, { busca = it }, Modifier.fillMaxWidth().focusRequester(foco), singleLine = true,
                            textStyle = TextStyle(fontSize = 16.sp, color = cs.onBackground), cursorBrush = SolidColor(cs.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search))
                    }
                    if (busca.isNotEmpty()) BotaoIcone(G.Close, { busca = "" }, tamanho = 36.dp, tint = cs.onSurfaceVariant, descricao = "Limpar")
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 140.dp)) {
                if (q.isNotEmpty() && procurado == q && faixas.isEmpty() && albuns.isEmpty() && artistas.isEmpty()) item { Vazio("Nada encontrado", "Tente outra palavra.") }
                if (artistas.isNotEmpty()) {
                    item { RotuloSecao("Artistas") }
                    items(artistas.take(5), key = { "a_" + it.nome }) { g ->
                        LinhaGrupo(g.faixas.firstOrNull(), g.nome, contagem(g.faixas.size, "faixa", "faixas"), redonda = true) { vm.ir(Tela.Lista(TipoLista.Artista, g.nome)) }
                    }
                }
                if (albuns.isNotEmpty()) {
                    item { RotuloSecao("Álbuns") }
                    items(albuns.take(6), key = { "al_" + it.id }) { a ->
                        LinhaGrupo(a.faixas.firstOrNull(), a.titulo, a.artista) { vm.ir(Tela.Lista(TipoLista.Album, a.id.toString())) }
                    }
                }
                if (faixas.isNotEmpty()) {
                    item { RotuloSecao("Faixas") }
                    items(faixas, key = { "f_" + it.id }) { f ->
                        LinhaFaixa(f, { sel.tocar(f) { Motor.tocar(faixas, faixas.indexOf(f), "Pesquisa") } }, { sel.segurar(f) }, { opcoes = f },
                            selecionando = vm.selecionando, marcada = f.id in vm.selecao)
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (vm.selecionando) BarraSelecao(vm, deOnde = "Pesquisa")
            else MiniPlayer(vm, Modifier.navigationBarsPadding().padding(bottom = 14.dp))
        }
    }
}
