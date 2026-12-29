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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.PERMISSAO_MUSICAS
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.LocalCena
import com.music.yrrc.ui.common.LocalCompartilhado
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun App(vm: AppViewModel) {
    if (!vm.permitido) { Permissao(vm); return }
    var progresso by remember { mutableFloatStateOf(0f) }
    val profundidade = vm.pilha.size

    PredictiveBackHandler(enabled = profundidade > 1 || vm.selecionando || vm.aba != 0) { eventos ->
        try {
            eventos.collect { progresso = it.progress }
            vm.voltar()
        } catch (e: CancellationException) {
            progresso = 0f
            throw e
        } finally {
            progresso = 0f
        }
    }

    SharedTransitionLayout(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = vm.pilha.size to vm.pilha.last(),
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
            val topo = nivel == vm.pilha.size && profundidade > 1
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    if (topo && progresso > 0f) {
                        val s = 1f - 0.1f * progresso
                        scaleX = s; scaleY = s
                        translationY = size.height * 0.06f * progresso
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        shape = androidx.compose.foundation.shape.RoundedCornerShape((32 * progresso).dp)
                        clip = true
                    }
                }.background(MaterialTheme.colorScheme.background)
            ) {
                CompositionLocalProvider(LocalCompartilhado provides this@SharedTransitionLayout, LocalCena provides this@AnimatedContent) { when (tela) {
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
                } }
            }
        }
    }
}

/** Primeira abertura: o app pede para ler as músicas e mostrar os controles na notificação. */
@Composable
private fun Permissao(vm: AppViewModel) {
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
            fontSize = 16.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        BotaoPilula("Permitir acesso às músicas", null, {
            // Depois de duas recusas o Android não mostra mais o pedido: a saída são as configurações do app
            if (pedidos >= 2) runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else pedir.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(PERMISSAO_MUSICAS, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(PERMISSAO_MUSICAS))
        }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(28.dp))
    }
}
