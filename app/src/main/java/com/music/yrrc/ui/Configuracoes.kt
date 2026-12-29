// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Aba
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.contagem
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraTopo
import com.music.yrrc.ui.common.CabecalhoTitulo
import com.music.yrrc.ui.common.Cartao
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.Divisoria
import com.music.yrrc.ui.common.EspacoRolagem
import com.music.yrrc.ui.common.LinhaChave
import com.music.yrrc.ui.common.Marca
import com.music.yrrc.ui.common.RotuloSecao
import com.music.yrrc.ui.common.margemLateral

/** Configurações no estilo do app Configurações da One UI: título grande e cartões por assunto. */
@Composable
fun TelaConfiguracoes(vm: AppViewModel) {
    val ctx = LocalContext.current
    val estado = rememberLazyListState()
    var fade by remember { mutableStateOf(false) }
    var velocidade by remember { mutableStateOf(false) }
    var abas by remember { mutableStateOf(false) }
    var aoTocar by remember { mutableStateOf(false) }
    val pastaLetras = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u ->
        if (u != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            Ajustes.mudarPastaLetras(u.toString())
        }
    }
    if (fade) FadeDialogo { fade = false }
    if (velocidade) VelocidadeDialogo { velocidade = false }
    if (abas) EscolherAbas { abas = false }
    if (aoTocar) EscolherAoTocar { aoTocar = false }
    val nomeLetras = Ajustes.pastaLetras?.let { runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(it)).substringAfter(':').ifEmpty { "Armazenamento interno" } }.getOrNull() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(Modifier.fillMaxSize(), state = estado, contentPadding = PaddingValues(start = margemLateral(), end = margemLateral(), bottom = 40.dp)) {
            item { CabecalhoTitulo(estado) }
            item { RotuloSecao("Reprodução") }
            item {
                Cartao {
                    Column {
                        LinhaAjuste(null, "Som", "Equalizador, efeitos e saída de som") { vm.ir(Tela.Som) }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Fade entre faixas", textoFade()) { fade = true }
                        Divisoria(16.dp)
                        LinhaChave("Ignorar silêncio", "Pula os trechos sem som", Ajustes.ignorarSilencio) { Ajustes.mudarIgnorarSilencio(it); Motor.aplicarAjustes() }
                        Divisoria(16.dp)
                        LinhaChave("Normalizar volume", "ReplayGain das etiquetas", Ajustes.normalizar) { Ajustes.mudarNormalizar(it); Motor.aplicarAjustes() }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Velocidade e tom", "%.2fx".format(Ajustes.velocidade).replace('.', ',')) { velocidade = true }
                    }
                }
            }
            item { RotuloSecao("Biblioteca") }
            item {
                Cartao {
                    Column {
                        LinhaAjuste(null, "Pastas de música", "${contagem(vm.todasPastas.count { p -> Ajustes.pastasExcluidas.none { p.startsWith(it) } }, "pasta", "pastas")} na biblioteca") { vm.ir(Tela.Pastas) }
                        Divisoria(16.dp)
                        LinhaChave("Ignorar áudios curtos", "Menos de 30 s, como sons de mensagem", Ajustes.ignorarCurtos) { Ajustes.mudarIgnorarCurtos(it); vm.carregar() }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Abas da biblioteca", Ajustes.abas.joinToString(", ") { it.rotulo }) { abas = true }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Pasta de letras .lrc", nomeLetras ?: "Nenhuma · as letras ao lado da música já são lidas") { pastaLetras.launch(null) }
                    }
                }
            }
            item { RotuloSecao("Fila") }
            item {
                Cartao {
                    Column {
                        LinhaChave("Não repetir faixas na fila", null, Ajustes.semDuplicadas) { Ajustes.mudarSemDuplicadas(it) }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Ao tocar uma faixa", if (Ajustes.tocarListaInteira) "Tocar a lista inteira" else "Tocar só a faixa") { aoTocar = true }
                    }
                }
            }
            item { RotuloSecao("Geral") }
            item {
                Cartao {
                    Column {
                        LinhaChave("Aparelhos externos iniciam a reprodução", "Ao ligar fone ou Bluetooth, com o app aberto ou na notificação", Ajustes.externosIniciam) { Ajustes.mudarExternosIniciam(it) }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Notificações", "Controles na notificação e na tela de bloqueio") {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
                        }
                        Divisoria(16.dp)
                        LinhaAjuste(null, "Sobre o Música", null) { vm.ir(Tela.Sobre) }
                    }
                }
            }
            item { EspacoRolagem(estado) }
        }
        BarraTopo("Configurações", null, estado, aoVoltar = { vm.voltar() })
    }
}

@Composable
private fun EscolherAbas(aoFechar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val escolhidas = remember { mutableStateListOf<Aba>().apply { addAll(Ajustes.abas) } }
    Dialogo(
        onDismissRequest = aoFechar,
        title = { Text("Abas da biblioteca") },
        text = {
            Column {
                Aba.entries.forEach { a ->
                    Row(Modifier.fillMaxWidth().clickable { if (a in escolhidas) { if (escolhidas.size > 1) escolhidas.remove(a) } else escolhidas.add(a) }
                        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Marca(a in escolhidas)
                        Spacer(Modifier.width(14.dp))
                        Text(a.rotulo, fontSize = 17.sp, color = cs.onBackground)
                    }
                }
            }
        },
        dismissButton = { TextButton(aoFechar) { Text("Cancelar") } },
        confirmButton = { TextButton({ Ajustes.mudarAbas(Aba.entries.filter { it in escolhidas }); aoFechar() }) { Text("Salvar") } },
    )
}

@Composable
private fun EscolherAoTocar(aoFechar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Folha(aoFechar, cabecalho = { Text("Ao tocar uma faixa", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = cs.onBackground) }) {
        listOf(true to "Tocar a lista inteira", false to "Tocar só a faixa").forEach { (v, t) ->
            Row(Modifier.fillMaxWidth().clickable { Ajustes.mudarTocarListaInteira(v); aoFechar() }.padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(Ajustes.tocarListaInteira == v, null)
                Spacer(Modifier.width(10.dp))
                Text(t, fontSize = 17.sp, color = cs.onBackground, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }
}

/** Pastas com música no aparelho: desmarcar tira a pasta da biblioteca, sem apagar nada. */
@Composable
fun TelaPastas(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    val estado = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(cs.background)) {
        LazyColumn(Modifier.fillMaxSize(), state = estado, contentPadding = PaddingValues(bottom = 40.dp)) {
            item { CabecalhoTitulo(estado) }
            item {
                Text("Desmarque uma pasta para ela sair da biblioteca. Os arquivos continuam no aparelho.",
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp), fontSize = 14.sp, color = cs.onSurfaceVariant)
            }
            items(vm.todasPastas, key = { it }) { p ->
                val incluida = Ajustes.pastasExcluidas.none { p.startsWith(it) }
                Row(Modifier.fillMaxWidth().clickable {
                    Ajustes.mudarPastasExcluidas(if (incluida) Ajustes.pastasExcluidas + p else Ajustes.pastasExcluidas - p)
                    vm.carregar()
                }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Marca(incluida)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Biblioteca.nomePasta(p), fontSize = 17.sp, color = cs.onBackground)
                        Text(p.trimEnd('/'), fontSize = 13.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
            item { EspacoRolagem(estado) }
        }
        BarraTopo("Pastas de música", contagem(vm.todasPastas.size, "pasta", "pastas"), estado, aoVoltar = { vm.voltar() })
    }
}
