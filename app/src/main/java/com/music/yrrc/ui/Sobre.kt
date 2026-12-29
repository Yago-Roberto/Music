// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Página de informações do app, no estilo das telas "Sobre" da One UI. */
@Composable
fun TelaSobre(vm: AppViewModel) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val versao = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoIcone(G.Back, { vm.voltar() })
            Spacer(Modifier.weight(1f))
            BotaoIcone(G.Info, {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }, descricao = "Informações do app no Android")
        }
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(72.dp))
            Text("Música", fontSize = 40.sp, fontWeight = FontWeight.Light, color = cs.onBackground, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Text("Versão $versao", fontSize = 16.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text("Player de música livre, sem internet: as músicas, as letras e as playlists ficam no aparelho.",
                fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            PilulaSobre("Licenças de código aberto") { vm.ir(Tela.Licencas) }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PilulaSobre(texto: String, aoTocar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.clip(RoundedCornerShape(30.dp)).background(cs.surfaceContainerHighest).clickable(onClick = aoTocar).padding(horizontal = 30.dp, vertical = 17.dp),
        contentAlignment = Alignment.Center) { Text(texto, fontSize = 15.sp, color = cs.onBackground) }
}

private const val REPOSITORIO = "https://github.com/Yago-Roberto/music"

private data class Componente(val nome: String, val autor: String, val licenca: String, val arquivo: String)

private val componentes = listOf(
    Componente("Música", "Yago Roberto Reis Costa", "Apache 2.0", "apache-2.0.txt"),
    Componente("AndroidX Media3 (ExoPlayer e sessão de mídia)", "The Android Open Source Project", "Apache 2.0", "apache-2.0.txt"),
    Componente("Jetpack Compose e AndroidX", "The Android Open Source Project e JetBrains", "Apache 2.0", "apache-2.0.txt"),
    Componente("Kotlin, kotlinx.coroutines e kotlinx.serialization", "JetBrains", "Apache 2.0", "apache-2.0.txt"),
    Componente("Haze", "Chris Banes", "Apache 2.0", "apache-2.0.txt"),
    Componente("Reorderable", "Calvin Liang", "Apache 2.0", "apache-2.0.txt"),
    Componente("Guava", "Google", "Apache 2.0", "apache-2.0.txt"),
    Componente("JSpecify", "The JSpecify Authors", "Apache 2.0", "apache-2.0.txt"),
    Componente("Blur Widget Demo (atributos do widget na One UI)", "Josh Skinner", "MIT", "mit-blur-widget-demo.txt"),
)

@Composable
fun TelaLicencas(vm: AppViewModel) {
    val uri = LocalUriHandler.current
    val cs = MaterialTheme.colorScheme
    var aberto by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoIcone(G.Back, { vm.voltar() })
            Text("Licenças de código aberto", Modifier.padding(start = 4.dp), fontSize = 19.sp, color = cs.onBackground)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(componentes, key = { it.nome }) { c ->
                val estaAberto = aberto == c.nome
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer)) {
                    Row(Modifier.fillMaxWidth().clickable { aberto = if (estaAberto) null else c.nome }.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.nome, fontSize = 18.sp, color = cs.onBackground)
                            Text("${c.autor}  ·  ${c.licenca}", fontSize = 13.sp, color = cs.onSurfaceVariant)
                        }
                        Glyph(if (estaAberto) G.ChevronUp else G.ChevronDown, cs.onSurfaceVariant, size = 20.dp)
                    }
                    if (estaAberto) TextoLicenca(c.arquivo)
                }
            }
            item {
                Box(Modifier.fillMaxWidth().padding(top = 20.dp).navigationBarsPadding(), contentAlignment = Alignment.Center) {
                    PilulaSobre("Código-fonte no GitHub") { runCatching { uri.openUri(REPOSITORIO) } }
                }
            }
        }
    }
}

@Composable
private fun TextoLicenca(arquivo: String) {
    val ctx = LocalContext.current
    val texto by produceState("", arquivo) {
        value = withContext(Dispatchers.IO) { runCatching { ctx.assets.open("licencas/$arquivo").bufferedReader().use { it.readText() } }.getOrDefault("") }
    }
    Text(texto, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 20.dp), fontSize = 11.sp, lineHeight = 15.sp,
        fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
