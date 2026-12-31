// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Aba
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.Ordem
import com.music.yrrc.data.contagem
import com.music.yrrc.data.ordenar
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraPilula
import com.music.yrrc.ui.common.BarraTopo
import com.music.yrrc.ui.common.Bolinha
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.CabecalhoTitulo
import com.music.yrrc.ui.common.EspacoRolagem
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.ItemBarra
import com.music.yrrc.ui.common.LocalContorno
import com.music.yrrc.ui.common.LocalVidro
import com.music.yrrc.ui.common.Menu
import com.music.yrrc.ui.common.MenuTela
import com.music.yrrc.ui.common.Pilula
import com.music.yrrc.ui.common.Pontilhado
import com.music.yrrc.ui.common.fonteVidro
import com.music.yrrc.ui.common.margemLateral
import com.music.yrrc.ui.common.tamanhoJanela
import dev.chrisbanes.haze.rememberHazeState

/** Tela inicial: Biblioteca, Playlists e Pastas na barra de vidro, com o miniplayer em cima dela. */
@Composable
fun Inicio(vm: AppViewModel) {
    val contorno = LocalContorno.current
    val haze = rememberHazeState()
    CompositionLocalProvider(LocalVidro provides haze) {
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(vm.aba, transitionSpec = {
                val lado = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(280)) { lado * it / 8 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(220)) { -lado * it / 8 } + fadeOut(tween(140)))
            }, label = "abas") { aba ->
                when (aba) {
                    0 -> AbaBiblioteca(vm)
                    1 -> AbaPlaylists(vm)
                    else -> AbaPastas(vm)
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                AnimatedVisibility(!vm.selecionando, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        MiniPlayer(vm, Modifier.padding(bottom = 10.dp))
                        // No tablet o menu fica ao lado da biblioteca
                        if (contorno == null || contorno.menu == MenuTela.PILULA) BarraPilula(
                            listOf(ItemBarra(G.Nota, "Biblioteca"), ItemBarra(G.Playlist, "Playlists"), ItemBarra(G.Pasta, "Pastas")),
                            vm.aba, { vm.aba = it }, largItem = if (contorno == null) 104.dp else ((contorno.largura - 42.dp) / 3).coerceAtMost(104.dp),
                        )
                    }
                }
                if (vm.selecionando) BarraSelecao(vm)
            }
        }
    }
}

/** Espaço no fim das listas para o miniplayer e a barra de baixo. Nas telas grandes o player fica fora da lista. */
@Composable
fun espacoDoPe(comBarra: Boolean = false): Dp {
    val contorno = LocalContorno.current ?: return 190.dp
    return if (comBarra && contorno.menu == MenuTela.PILULA) 120.dp else 40.dp
}

@Composable
private fun AbaBiblioteca(vm: AppViewModel) {
    val estado = rememberLazyListState()
    val lateral = margemLateral()
    val sel = rememberSelecionar(vm)
    var menu by remember { mutableStateOf(false) }
    var ordem by remember { mutableStateOf(false) }
    var opcoes by remember { mutableStateOf<Faixa?>(null) }
    val abas = Ajustes.abas
    val aba = vm.abaBiblioteca.takeIf { it in abas } ?: abas.first()
    val contorno = LocalContorno.current
    val menuDoLado = contorno?.menu?.takeIf { it != MenuTela.PILULA }
    val janela = tamanhoJanela()
    val colunas = when {
        contorno != null -> (contorno.largura / 215.dp).toInt().coerceIn(2, 6)
        // Deitado, duas capas por linha não caberiam na altura
        janela.width > janela.height -> with(LocalDensity.current) { ((janela.width.toDp() - lateral * 2) / 170.dp).toInt().coerceIn(2, 6) }
        else -> 2
    }
    val faixas = remember(vm.faixas, Ajustes.ordem, Ajustes.crescente) { vm.faixas.ordenar(Ajustes.ordem, Ajustes.crescente) }

    opcoes?.let { f -> MenuFaixa(vm, f, { opcoes = null }) }
    if (ordem) EscolherOrdem { ordem = false }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().fonteVidro(), state = estado, contentPadding = PaddingValues(start = lateral, end = lateral, bottom = espacoDoPe(comBarra = true))) {
            item { CabecalhoTitulo(estado) }
            if (abas.size > 1) item {
                LazyRow(Modifier.padding(top = 2.dp, bottom = 8.dp), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(abas) { a -> Pilula(a.rotulo, a == aba) { vm.abaBiblioteca = a; vm.selecao.clear() } }
                }
            }
            if (vm.faixas.isEmpty() && !vm.carregando) item { Vazio("Nenhuma música no aparelho ainda.", "As músicas que estão no armazenamento aparecem aqui sozinhas.") }
            when (aba) {
                Aba.Faixas -> {
                    items(faixas, key = { it.id }) { f ->
                        LinhaFaixa(f, { sel.tocar(f) { Motor.tocar(faixas, faixas.indexOf(f), "Faixas") } }, { sel.segurar(f) }, { opcoes = f },
                            selecionando = vm.selecionando, marcada = f.id in vm.selecao, modifier = Modifier.animateItem())
                    }
                }
                Aba.Albuns -> gradeAlbuns(vm, colunas)
                Aba.Artistas -> items(vm.artistas, key = { "a_" + it.nome }) { g ->
                    LinhaGrupo(g.faixas.firstOrNull(), g.nome, "${contagem(g.albuns, "álbum", "álbuns")} · ${contagem(g.faixas.size, "faixa", "faixas")}", redonda = true) {
                        vm.ir(Tela.Lista(TipoLista.Artista, g.nome))
                    }
                }
                Aba.Generos -> items(vm.generos, key = { "g_" + it.nome }) { g ->
                    LinhaGrupo(g.faixas.firstOrNull(), g.nome, contagem(g.faixas.size, "faixa", "faixas")) { vm.ir(Tela.Lista(TipoLista.Genero, g.nome)) }
                }
            }
            item { EspacoRolagem(estado) }
        }

        if (vm.selecionando) TopoSelecao(vm, faixas, estado)
        else BarraAba(
            "Música",
            if (vm.carregando) "" else "${contagem(vm.faixas.size, "faixa", "faixas")} · ${contagem(vm.albuns.size, "álbum", "álbuns")}",
            estado, aoBuscar = { vm.ir(Tela.Pesquisa) },
            acoes = {
                if (aba == Aba.Faixas) BotaoIcone(G.Ordenar, { ordem = true })
                // Com o menu do lado as configurações estão nele, e segurar uma faixa já começa a seleção
                if (menuDoLado == null) Box {
                    BotaoIcone(G.More, { menu = true })
                    Menu(menu, { menu = false }) {
                        if (aba == Aba.Faixas && faixas.isNotEmpty()) {
                            DropdownMenuItem({ Text("Selecionar") }, { menu = false; vm.selecao.add(faixas.first().id) })
                            Pontilhado()
                        }
                        DropdownMenuItem({ Text("Configurações") }, { menu = false; vm.ir(Tela.Configuracoes) })
                    }
                }
            },
        )
    }
}

/** O topo de uma aba. No tablet deitado o menu ao lado já diz onde a pessoa está, e a contagem fica no lugar do título. */
@Composable
private fun BarraAba(titulo: String, apoio: String, estado: LazyListState, aoBuscar: () -> Unit, acoes: (@Composable RowScope.() -> Unit)?) {
    val lateral = LocalContorno.current?.menu == MenuTela.LATERAL
    BarraTopo(if (lateral) apoio else titulo, if (lateral) null else apoio, estado, aoBuscar = aoBuscar, acoes = acoes)
}

private fun LazyListScope.gradeAlbuns(vm: AppViewModel, colunas: Int) {
    items(vm.albuns.chunked(colunas), key = { "al_" + it.first().id }) { par ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            par.forEach { a ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { vm.ir(Tela.Lista(TipoLista.Album, a.id.toString())) }.padding(6.dp)) {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        Capa(a.faixas.firstOrNull(), maxWidth, canto = 20.dp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(a.titulo, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(a.artista, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat(colunas - par.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
fun LinhaGrupo(f: Faixa?, titulo: String, apoio: String, redonda: Boolean = false, glyph: G? = null, aoTocar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = aoTocar).padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (glyph != null) Bolinha(cs.secondaryContainer, cs.onSecondaryContainer, 52.dp, glyph)
        else Capa(f, 52.dp, canto = if (redonda) 26.dp else 12.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 17.sp, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(apoio, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Glyph(G.ChevronRight, cs.onSurfaceVariant, size = 20.dp)
    }
}

@Composable
fun Vazio(t: String, apoio: String) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(64.dp).height(64.dp).clip(CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Glyph(G.Nota, cs.onSurfaceVariant, size = 30.dp)
        }
        Spacer(Modifier.height(16.dp))
        Text(t, fontSize = 17.sp, color = cs.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(apoio, fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun EscolherOrdem(aoFechar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Folha(aoFechar, cabecalho = { Text("Ordenar faixas por", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = cs.onBackground) }) {
        Ordem.entries.forEach { o ->
            Row(Modifier.fillMaxWidth().clickable { Ajustes.mudarOrdem(o, if (o == Ajustes.ordem) !Ajustes.crescente else true); aoFechar() }
                .padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(o == Ajustes.ordem, null)
                Spacer(Modifier.width(10.dp))
                Text(o.rotulo, fontSize = 17.sp, color = cs.onBackground, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                if (o == Ajustes.ordem && o != Ordem.Adicionada) Text(if (Ajustes.crescente) "Crescente" else "Decrescente", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("Toque de novo na ordem escolhida para inverter.", Modifier.padding(horizontal = 22.dp, vertical = 8.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AbaPlaylists(vm: AppViewModel) {
    val estado = rememberLazyListState()
    val lateral = margemLateral()
    var nova by remember { mutableStateOf(false) }
    if (nova) NomePlaylist("Nova playlist", "", { nova = false }) { nome -> Dados.novaPlaylist(nome); nova = false }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().fonteVidro(), state = estado, contentPadding = PaddingValues(start = lateral, end = lateral, bottom = espacoDoPe(comBarra = true))) {
            item { CabecalhoTitulo(estado) }
            item { com.music.yrrc.ui.common.RotuloSecao("Listas automáticas") }
            item {
                val n = vm.faixas.count { Dados.favorita(it.id) }
                LinhaGrupo(null, "Favoritas", contagem(n, "faixa", "faixas"), glyph = G.CoracaoCheio) { vm.ir(Tela.Lista(TipoLista.Favoritas)) }
            }
            item { LinhaGrupo(null, "Adicionadas recentemente", "As últimas que entraram no aparelho", glyph = G.Clock) { vm.ir(Tela.Lista(TipoLista.Recentes)) } }
            item { LinhaGrupo(null, "Mais tocadas", "Pelo que você ouve no app", glyph = G.Velocidade) { vm.ir(Tela.Lista(TipoLista.MaisTocadas)) } }
            item { com.music.yrrc.ui.common.RotuloSecao("Minhas playlists") }
            if (Dados.playlists.isEmpty()) item {
                Text("Crie uma playlist pelo + ou segurando uma faixa.", Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(Dados.playlists.toList(), key = { "p_" + it.id }) { p ->
                val primeira = p.faixas.firstNotNullOfOrNull { vm.porId[it] }
                LinhaGrupo(primeira, p.nome, contagem(p.faixas.count { it in vm.porId }, "faixa", "faixas"), glyph = if (primeira == null) G.Playlist else null) {
                    vm.ir(Tela.Lista(TipoLista.Playlist, p.id.toString()))
                }
            }
            item { EspacoRolagem(estado) }
        }
        BarraAba("Playlists", contagem(Dados.playlists.size, "playlist", "playlists"), estado, aoBuscar = { vm.ir(Tela.Pesquisa) },
            acoes = { BotaoIcone(G.Plus, { nova = true }, descricao = "Nova playlist") })
    }
}

@Composable
private fun AbaPastas(vm: AppViewModel) {
    val estado: LazyListState = rememberLazyListState()
    val lateral = margemLateral()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().fonteVidro(), state = estado, contentPadding = PaddingValues(start = lateral, end = lateral, bottom = espacoDoPe(comBarra = true))) {
            item { CabecalhoTitulo(estado) }
            items(vm.pastas, key = { "d_" + it.nome }) { g ->
                LinhaGrupo(null, Biblioteca.nomePasta(g.nome), "${contagem(g.faixas.size, "faixa", "faixas")} · ${g.nome.trimEnd('/')}", glyph = G.Pasta) {
                    vm.ir(Tela.Lista(TipoLista.Pasta, g.nome))
                }
            }
            item { EspacoRolagem(estado) }
        }
        BarraAba("Pastas", contagem(vm.pastas.size, "pasta", "pastas"), estado, aoBuscar = { vm.ir(Tela.Pesquisa) },
            acoes = { BotaoIcone(G.Ajustes, { vm.ir(Tela.Pastas) }, descricao = "Escolher pastas") })
    }
}
