// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.DESCONHECIDO
import com.music.yrrc.data.Dados
import com.music.yrrc.data.tempo
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.Cartao
import com.music.yrrc.ui.common.Divisoria
import com.music.yrrc.ui.common.G
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TelaDetalhes(vm: AppViewModel, t: Tela.Detalhes) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val f = vm.porId[t.id]
    if (f == null) { LaunchedEffect(Unit) { vm.voltar() }; return }
    val formato by produceState("…", f.id) { value = withContext(Dispatchers.IO) { Arquivos.formato(ctx, f) } }
    val letra by produceState("…", f.id, Dados.letras[f.id]) {
        value = withContext(Dispatchers.IO) { Arquivos.letra(ctx, f)?.descricao ?: "Nenhuma" }
    }
    var toque by remember { mutableStateOf(false) }
    if (toque) DefinirComo(vm, f) { toque = false }

    Column(Modifier.fillMaxSize().background(cs.background).navigationBarsPadding()) {
        TopoSimples("Detalhes", { vm.voltar() }) { BotaoIcone(G.Share, { vm.compartilhar(ctx, listOf(f)) }) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp))
            Capa(f, 112.dp, canto = 26.dp)
            Spacer(Modifier.height(12.dp))
            Text(f.titulo, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            Text(f.artista, fontSize = 15.sp, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            val linhas = listOfNotNull(
                "Álbum" to f.album,
                ("Artista do álbum" to f.artistaAlbum).takeIf { f.artistaAlbum != f.artista },
                ("Gênero" to f.genero).takeIf { f.genero != DESCONHECIDO },
                ("Ano" to f.ano.toString()).takeIf { f.ano > 0 },
                ("Faixa" to (if (f.disco > 0) "${f.numero} · disco ${f.disco}" else f.numero.toString())).takeIf { f.numero > 0 },
                "Duração" to tempo(f.duracao),
                "Formato" to formato,
                "Tamanho" to Formatter.formatFileSize(ctx, f.tamanho),
                "Letra" to letra,
                "Tocada no app" to (Dados.tocadas[f.id] ?: 0).let { if (it == 1) "1 vez" else "$it vezes" },
                "Caminho" to "/" + (f.pasta + f.arquivo).trimStart('/'),
            )
            Cartao {
                Column(Modifier.padding(vertical = 6.dp)) {
                    linhas.forEachIndexed { i, (k, v) ->
                        if (i > 0) Divisoria(16.dp)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text(k, fontSize = 13.sp, color = cs.onSurfaceVariant)
                            Text(v, fontSize = 17.sp, color = cs.onBackground)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Cartao { LinhaAjuste(G.Alarme, "Definir como toque ou alarme", null) { toque = true } }
            Spacer(Modifier.height(12.dp))
            Cartao { LinhaAjuste(G.Pen, "Editar letra", "Fica guardada só no app") { vm.ir(Tela.EditarLetra(f.id)) } }
        }
    }
}
