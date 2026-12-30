// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.PERMISSAO_MUSICAS
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.LocalCena
import com.music.yrrc.ui.common.LocalCompartilhado
import com.music.yrrc.ui.common.LocalJanela
import kotlinx.coroutines.CancellationException

@Composable
fun App(vm: AppViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalJanela provides IntSize(constraints.maxWidth, constraints.maxHeight)) { NaJanela(vm, DpSize(maxWidth, maxHeight)) }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun NaJanela(vm: AppViewModel, janela: DpSize) {
    val arranjo = arranjo(janela.width, janela.height)
    if (!vm.permitido) { Permissao(vm, if (arranjo == Arranjo.CELULAR) Dp.Unspecified else 480.dp); return }
    var progresso by remember { mutableFloatStateOf(0f) }
    val dobra = dobraAtual()
    val doPlayer = arranjoPlayer(janela.width, janela.height, dobra)
    val emPaginas = doPlayer == ArranjoPlayer.PAGINAS || doPlayer == ArranjoPlayer.MESA

    PredictiveBackHandler(enabled = vm.pilha.size > 1 || vm.selecionando || vm.aba != 0) { eventos ->
        try {
            eventos.collect { progresso = it.progress }
            // Com a letra, a fila e o som ao lado da capa, o voltar fecha o player inteiro
            if (emPaginas && vm.cobre && vm.tela.doPlayer && vm.tela != Tela.Equalizador) vm.fecharPlayer() else vm.voltar()
        } catch (e: CancellationException) {
            progresso = 0f
            throw e
        } finally {
            progresso = 0f
        }
    }

    val guarda = rememberSaveableStateHolder()
    val telas = remember(vm) { Telas(vm, guarda) }
    LaunchedEffect(vm) { snapshotFlow { vm.pilha.toList() }.collect(telas::esquecerFora) }

    SharedTransitionLayout(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CompositionLocalProvider(LocalCompartilhado provides this, LocalMeiaDobra provides dobra.takeIf { doPlayer == ArranjoPlayer.FLIP },
            LocalDeitado provides if (doPlayer == ArranjoPlayer.DEITADO) paginas(janela.width, dobra) else null) {
            if (arranjo == Arranjo.CELULAR) Pilha(vm.pilha.size to vm.pilha.last(), telas, vm.pilha.size > 1) { progresso }
            else {
                val cobre = vm.cobre
                // Coberta, a biblioteca continua montada para não perder o lugar, mas o leitor de tela não entra nela
                Box(if (cobre) Modifier.clearAndSetSemantics {} else Modifier) {
                    val nivel = if (cobre) vm.pilha.indexOfLast { !it.doPlayer && it !is Tela.EditarLetra } else vm.pilha.lastIndex
                    BibliotecaGrande(vm, arranjo, janela, dobra) {
                        CompositionLocalProvider(LocalCompartilhado provides null) { Pilha(nivel + 1 to vm.pilha[nivel], telas, !cobre && nivel > 0) { progresso } }
                    }
                }
                PorCima(if (!cobre) null else if (emPaginas && vm.tela.doPlayer) Tela.Tocando else vm.tela, { progresso }) { t ->
                    when {
                        t is Tela.EditarLetra -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Box(Modifier.widthIn(max = 720.dp)) { telas.de(vm.pilha.size, t)() } }
                        doPlayer == ArranjoPlayer.MESA -> PlayerMesa(vm, dobra!!)
                        doPlayer == ArranjoPlayer.PAGINAS -> PlayerPaginas(vm, janela, dobra)
                        else -> Conteudo(vm, t)
                    }
                }
            }
        }
    }
}

/**
 * As telas da pilha. Cada uma leva junto a rolagem e o texto digitado quando o aparelho dobra ou gira e ela muda de
 * lugar, e os recupera quando a pessoa volta para ela.
 */
private class Telas(private val vm: AppViewModel, private val guarda: SaveableStateHolder) {
    private val prontas = HashMap<String, @Composable () -> Unit>()
    private fun chave(nivel: Int, t: Tela) = "$nivel $t"

    fun de(nivel: Int, t: Tela): @Composable () -> Unit {
        val k = chave(nivel, t)
        return prontas.getOrPut(k) { movableContentOf { guarda.SaveableStateProvider(k) { Conteudo(vm, t) } } }
    }

    /** O que saiu da pilha recomeça do zero na próxima vez. */
    fun esquecerFora(pilha: List<Tela>) {
        val vivas = pilha.mapIndexed { i, t -> chave(i + 1, t) }.toSet()
        (prontas.keys - vivas).forEach { prontas.remove(it); guarda.removeState(it) }
    }
}

/** A tela de cima da pilha, com a passagem de uma para a outra e o recuo do gesto de voltar. */
@Composable
private fun Pilha(alvo: Pair<Int, Tela>, telas: Telas, volta: Boolean, progresso: () -> Float) {
    AnimatedContent(
        targetState = alvo,
        transitionSpec = {
            val (n0, t0) = initialState
            val (n1, t1) = targetState
            when {
                // O player sobe de baixo e desce ao fechar
                t1.doPlayer && !t0.doPlayer -> (slideInVertically(tween(360)) { it } + fadeIn(tween(200))) togetherWith fadeOut(tween(300))
                t0.doPlayer && !t1.doPlayer -> fadeIn(tween(200)) togetherWith (slideOutVertically(tween(320)) { it } + fadeOut(tween(260)))
                t0.doPlayer && t1.doPlayer -> fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                n1 > n0 -> (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(220))) togetherWith fadeOut(tween(180))
                else -> fadeIn(tween(220)) togetherWith (slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(200)))
            }
        },
        contentKey = { it },
        label = "telas",
    ) { (nivel, tela) ->
        val conteudo = remember { telas.de(nivel, tela) }
        Box(Modifier.fillMaxSize().recua { if (volta && nivel == alvo.first) progresso() else 0f }.background(MaterialTheme.colorScheme.background)) {
            CompositionLocalProvider(LocalCena provides this@AnimatedContent) { conteudo() }
        }
    }
}

/** O que cobre a biblioteca nas telas grandes: sobe de baixo e desce ao fechar. */
@Composable
private fun PorCima(alvo: Tela?, progresso: () -> Float, conteudo: @Composable (Tela) -> Unit) {
    AnimatedContent(alvo, Modifier.fillMaxSize(), transitionSpec = {
        when {
            initialState == null -> (slideInVertically(tween(360)) { it } + fadeIn(tween(200))) togetherWith fadeOut(tween(300))
            targetState == null -> fadeIn(tween(200)) togetherWith (slideOutVertically(tween(320)) { it } + fadeOut(tween(260)))
            else -> fadeIn(tween(220)) togetherWith fadeOut(tween(180))
        }
    }, label = "por cima") { t ->
        // O toque pára aqui: não passa para a biblioteca que está embaixo
        if (t != null) Box(Modifier.fillMaxSize().recua { if (t == alvo) progresso() else 0f }.background(MaterialTheme.colorScheme.background).pointerInput(Unit) {}) {
            CompositionLocalProvider(LocalCena provides this@AnimatedContent) { conteudo(t) }
        }
    }
}

/** Encolhe para o pé da tela enquanto o dedo faz o gesto de voltar. */
private fun Modifier.recua(progresso: () -> Float) = graphicsLayer {
    val p = progresso()
    if (p > 0f) {
        val s = 1f - 0.1f * p
        scaleX = s; scaleY = s
        translationY = size.height * 0.06f * p
        transformOrigin = TransformOrigin(0.5f, 1f)
        shape = RoundedCornerShape((32 * p).dp)
        clip = true
    }
}

@Composable
private fun Conteudo(vm: AppViewModel, tela: Tela) = when (tela) {
    Tela.Inicio -> Inicio(vm)
    is Tela.Lista -> TelaLista(vm, tela)
    Tela.Pesquisa -> TelaPesquisa(vm)
    Tela.Tocando -> Tocando(vm)
    Tela.Letra -> TelaLetra(vm)
    Tela.Fila -> TelaFila(vm)
    Tela.Som -> TelaSom(vm)
    Tela.Equalizador -> TelaEqualizador(vm)
    is Tela.Detalhes -> TelaDetalhes(vm, tela)
    is Tela.EditarLetra -> EditarLetra(vm, tela)
    Tela.Configuracoes -> TelaConfiguracoes(vm)
    Tela.Pastas -> TelaPastas(vm)
    Tela.Sobre -> TelaSobre(vm)
    Tela.Licencas -> TelaLicencas(vm)
}

/** Primeira abertura: o app pede para ler as músicas e mostrar os controles na notificação. */
@Composable
private fun Permissao(vm: AppViewModel, largura: Dp) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var pedidos by remember { mutableIntStateOf(0) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { pedidos++; vm.aoMudarPermissao() }
    Column(Modifier.fillMaxSize().background(cs.background).navigationBarsPadding().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        androidx.compose.foundation.layout.Box(Modifier.size(88.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Glyph(G.Nota, cs.onPrimaryContainer, size = 44.dp)
        }
        Spacer(Modifier.height(24.dp))
        Text("Música", fontSize = 40.sp, fontWeight = FontWeight.Light, color = cs.onBackground)
        Spacer(Modifier.height(14.dp))
        Text("Para mostrar as suas músicas, o app precisa de acesso aos arquivos de áudio do aparelho. Nada sai do celular: o app não usa a internet.",
            Modifier.widthIn(max = largura), fontSize = 16.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        BotaoPilula("Permitir acesso às músicas", null, {
            // Depois de duas recusas o Android não mostra mais o pedido: a saída são as configurações do app
            if (pedidos >= 2) runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else pedir.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(PERMISSAO_MUSICAS, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(PERMISSAO_MUSICAS))
        }, Modifier.widthIn(max = largura).fillMaxWidth())
        Spacer(Modifier.height(28.dp))
    }
}
