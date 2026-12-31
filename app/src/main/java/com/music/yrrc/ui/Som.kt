// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Ajustes
import com.music.yrrc.player.Equalizacao
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraValor
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.Cartao
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.Divisoria
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.fundoTela
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.LinhaChave
import com.music.yrrc.ui.common.RotuloSecao

/** Cabeçalho simples das telas de ajuste: voltar e o título. */
@Composable
fun TopoSimples(titulo: String, aoVoltar: () -> Unit, acao: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BotaoIcone(G.Back, aoVoltar)
        Text(titulo, fontSize = 19.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).padding(start = 6.dp))
        acao?.invoke()
    }
}

/** Linha tocável de um cartão, com ícone, texto, apoio e valor à direita. */
@Composable
fun LinhaAjuste(g: G?, titulo: String, apoio: String?, valor: String? = null, aoTocar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = aoTocar).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        if (g != null) { Glyph(g, cs.onBackground, size = 22.dp); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 17.sp, color = cs.onBackground)
            if (apoio != null) Text(apoio, fontSize = 13.sp, color = cs.primary)
        }
        if (valor != null) Text(valor, fontSize = 14.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    }
}

fun textoTimer(): String = when {
    Motor.timerFimDaFaixa -> "No fim da faixa"
    Motor.timerFim != null -> relogio(Motor.timerFim!!).replaceFirstChar { it.uppercase() }
    else -> "Desligado"
}

fun textoFade(): String = if (Ajustes.fade == 0) "Desligado" else "${Ajustes.fade} s"

@Composable
fun TelaSom(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().fundoTela().navigationBarsPadding()) {
        TopoSimples("Som", { vm.voltar() })
        CorpoSom(vm, Modifier.weight(1f))
    }
}

/** Os ajustes de som, sem o cabeçalho: servem à tela e à página ao lado da capa. */
@Composable
fun CorpoSom(vm: AppViewModel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val temPainel = remember { Motor.temPainelEfeitos(ctx) }
    val painel = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    var velocidade by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(false) }
    var fade by remember { mutableStateOf(false) }
    var saida by remember { mutableStateOf(false) }
    if (saida) SaidaDialogo { saida = false }
    if (velocidade) VelocidadeDialogo { velocidade = false }
    if (timer) TimerDialogo { timer = false }
    if (fade) FadeDialogo { fade = false }

    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Cartao(Modifier.padding(top = 6.dp)) {
            Column {
                LinhaAjuste(G.Saida, "Saída de som", "Fone, alto-falante ou Bluetooth") { saida = true }
                Divisoria(54.dp)
                if (temPainel) {
                    LinhaAjuste(G.Volume, "Efeitos do aparelho", "Equalizador e efeitos do próprio sistema") {
                        runCatching { painel.launch(Motor.painelEfeitos()) }.onFailure { vm.ir(Tela.Equalizador) }
                    }
                    Divisoria(54.dp)
                }
                LinhaAjuste(G.Equalizador, "Equalizador do app", "Dez bandas, processadas pelo próprio app", if (Equalizacao.ligado) Equalizacao.curva?.rotulo ?: "Minha" else "Desligado") { vm.ir(Tela.Equalizador) }
            }
        }
        RotuloSecao("Reprodução")
        Cartao {
            Column {
                LinhaChave("Normalizar volume", "ReplayGain das etiquetas, só para baixar o volume", Ajustes.normalizar) { Ajustes.mudarNormalizar(it); Motor.aplicarAjustes() }
                Divisoria(16.dp)
                LinhaAjuste(G.Velocidade, "Velocidade e tom", null, "%.2fx".format(Ajustes.velocidade).replace('.', ',')) { velocidade = true }
                Divisoria(54.dp)
                LinhaAjuste(G.Timer, "Desligar depois de", null, textoTimer()) { timer = true }
                Divisoria(54.dp)
                LinhaAjuste(G.Volume, "Fade entre faixas", "Abaixa no fim e sobe no começo da próxima", textoFade()) { fade = true }
            }
        }
        if (temPainel) Row(Modifier.padding(horizontal = 24.dp, vertical = 14.dp)) {
            Glyph(G.Info, cs.onSurfaceVariant, size = 18.dp)
            Spacer(Modifier.width(10.dp))
            Text("Use um equalizador de cada vez, para o som não ficar alterado em dobro.",
                fontSize = 13.sp, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
fun VelocidadeDialogo(aoFechar: () -> Unit) {
    var v by remember { mutableFloatStateOf(Ajustes.velocidade) }
    var t by remember { mutableFloatStateOf(Ajustes.tom) }
    fun aplicar() { Ajustes.mudarVelocidade(v, t); Motor.aplicarAjustes() }
    Dialogo(
        onDismissRequest = aoFechar,
        title = { Text("Velocidade e tom") },
        text = {
            Column {
                Text("Velocidade: ${"%.2f".format(v).replace('.', ',')}x", fontSize = 15.sp)
                BarraValor(v, { v = (Math.round(it * 20) / 20f); aplicar() }, "Velocidade", faixa = 0.5f..2f, marca = 1f)
                Text("Tom: ${"%.2f".format(t).replace('.', ',')}x", fontSize = 15.sp)
                BarraValor(t, { t = (Math.round(it * 20) / 20f); aplicar() }, "Tom", faixa = 0.5f..2f, marca = 1f)
            }
        },
        dismissButton = { TextButton({ v = 1f; t = 1f; aplicar() }) { Text("Normal") } },
        confirmButton = { TextButton(aoFechar) { Text("Pronto") } },
    )
}

@Composable
fun TimerDialogo(aoFechar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Folha(aoFechar, cabecalho = {
        Column {
            Text("Desligar depois de", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = cs.onBackground)
            Text(textoTimer(), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }) {
        listOf(15, 30, 45, 60, 90).forEach { m -> ItemFolha(G.Timer, if (m < 60) "$m minutos" else if (m == 60) "1 hora" else "1 hora e 30 minutos") { Motor.desligarEm(m); aoFechar() } }
        ItemFolha(G.Nota, "No fim desta faixa") { Motor.desligarNoFimDaFaixa(); aoFechar() }
        if (Motor.timerFim != null || Motor.timerFimDaFaixa) ItemFolha(G.Close, "Desligar o temporizador") { Motor.cancelarTimer(); aoFechar() }
    }
}

@Composable
fun FadeDialogo(aoFechar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Folha(aoFechar, cabecalho = { Text("Fade entre faixas", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = cs.onBackground) }) {
        listOf(0, 2, 4, 6, 8, 12).forEach { s ->
            Row(Modifier.fillMaxWidth().clickable { Ajustes.mudarFade(s); aoFechar() }.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(Ajustes.fade == s, null)
                Spacer(Modifier.width(10.dp))
                Text(if (s == 0) "Desligado" else "$s segundos", fontSize = 17.sp, color = cs.onBackground, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }
}
