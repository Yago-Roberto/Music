// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.Letra
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.FormaCapa
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.LocalNaPagina
import com.music.yrrc.ui.common.desvanece
import com.music.yrrc.ui.common.viaja
import com.music.yrrc.ui.common.vidro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** A letra da faixa, lida do arquivo ou da edição guardada no app. */
@Composable
fun letraDe(f: Faixa): Letra? {
    val ctx = LocalContext.current
    val letra by produceState<Letra?>(null, f.id, Dados.letras[f.id], Ajustes.pastaLetras) { value = withContext(Dispatchers.IO) { Arquivos.letra(ctx, f) } }
    return letra
}

@Composable
fun TelaLetra(vm: AppViewModel) {
    val f = Motor.atual
    if (f == null) { LaunchedEffect(Unit) { vm.fecharPlayer() }; return }
    val letra = letraDe(f)
    val estado = when { letra == null -> "Sem letra"; letra.sincronizada -> "Sincronizada"; else -> "Sem sincronização" }
    val versos = @Composable { m: Modifier ->
        TopoPlayer("Letra", estado, vm::fecharPlayer)
        FaixaLetra(f, letra)
        CorpoLetra(vm, f, letra, m)
    }
    val lados = LocalDeitado.current
    FundoPlayer {
        if (lados != null) LadoALado(lados, {
            TopoPlayer(if (letra == null) estado else "Letra · $estado", f.titulo, vm::fecharPlayer)
            // A capa fica com o que sobra e some aos poucos quando a pílula abre e não deixa lugar para ela
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val lado = maxHeight - 16.dp
                if (lado >= 32.dp) Box(Modifier.graphicsLayer { alpha = ((lado - 32.dp) / 24.dp).coerceIn(0f, 1f) }) { CapaGrande(f, lado) }
            }
            Progresso(Modifier.padding(horizontal = 24.dp))
            PainelPlayer(vm, Pagina.LETRA)
        }) { CorpoLetra(vm, f, letra, Modifier.fillMaxSize()) }
        else MeioAberto(
            emCima = { Column(Modifier.fillMaxSize()) { versos(Modifier.weight(1f)) } },
            embaixo = { aberta, aoAbrir -> Progresso(Modifier.padding(horizontal = 24.dp)); PainelPlayer(vm, Pagina.LETRA, aberta = aberta, aoAbrir = aoAbrir) },
        ) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                versos(Modifier.weight(1f))
                Progresso(Modifier.padding(horizontal = 24.dp))
                PainelPlayer(vm, Pagina.LETRA)
            }
        }
    }
}

@Composable
private fun FaixaLetra(f: Faixa, letra: Letra?) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Capa(f, 48.dp, Modifier.viaja("capa"), forma = FormaCapa)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.titulo, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, maxLines = 1)
            Text(f.artista, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
        }
        letra?.let { Selo(it.selo) }
    }
}

/** Os versos, que seguem a música, e os botões de editar e do tamanho do texto. */
@Composable
fun CorpoLetra(vm: AppViewModel, f: Faixa, letra: Letra?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val estado = rememberLazyListState()
    @Suppress("UNUSED_VARIABLE") val t = Motor.tique
    val pos = Motor.player.currentPosition
    val atual = letra?.linhaEm(pos) ?: -1
    // Numa página ou num painel a altura varia muito, então a linha atual fica numa fração dela
    val naPagina = LocalNaPagina.current || LocalMeiaDobra.current != null
    val metade = with(LocalDensity.current) { 200.dp.roundToPx() }
    var tocouNaLista by remember { mutableStateOf(0L) }

    // Segue a linha atual, a não ser que a pessoa esteja rolando a letra
    LaunchedEffect(atual, letra) {
        if (atual >= 0 && !estado.isScrollInProgress && System.currentTimeMillis() - tocouNaLista > 3000)
            // Logo depois de girar ou dobrar a lista ainda não foi medida
            estado.animateScrollToItem(atual, if (naPagina) -snapshotFlow { estado.layoutInfo.viewportSize.height }.first { it > 0 } * 2 / 5 else -metade)
    }

    Box(modifier.fillMaxWidth()) {
        val l = letra
        if (l == null) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("Esta faixa não tem letra", fontSize = 20.sp, color = cs.onBackground)
                Spacer(Modifier.height(8.dp))
                Text("O app procura a letra embutida no arquivo e um .lrc com o mesmo nome da música. Você também pode escrever uma.",
                    fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                if (f.id >= 0) BotaoPilula("Escrever letra", G.Pen, { vm.ir(Tela.EditarLetra(f.id)) }, cor = corDestaque())
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().then(if (naPagina) Modifier.desvanece() else Modifier), state = estado, contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 220.dp)) {
                itemsIndexed(l.linhas) { i, linha ->
                    val ativa = i == atual
                    val passada = l.sincronizada && i < atual
                    val cor by animateColorAsState(when {
                        !l.sincronizada -> cs.onBackground
                        ativa -> cs.onBackground
                        passada -> cs.onBackground.copy(alpha = 0.32f)
                        else -> cs.onBackground.copy(alpha = 0.45f)
                    }, label = "linha")
                    val texto = if (ativa && linha.palavras.size > 1) buildAnnotatedString {
                        linha.palavras.forEachIndexed { k, p ->
                            withStyle(SpanStyle(color = if (p.inicio <= pos) cs.onBackground else cs.onBackground.copy(alpha = 0.45f))) { append(p.texto) }
                            if (k < linha.palavras.lastIndex) append(' ')
                        }
                    } else buildAnnotatedString { append(linha.texto.ifEmpty { "♪" }) }
                    Text(
                        texto,
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = l.sincronizada) { tocouNaLista = 0; Motor.ir(linha.inicio) }
                            .padding(vertical = 8.dp),
                        color = cor,
                        fontSize = (if (l.sincronizada) Ajustes.tamanhoLetra else Ajustes.tamanhoLetra - 6).sp,
                        lineHeight = ((if (l.sincronizada) Ajustes.tamanhoLetra else Ajustes.tamanhoLetra - 6) * 1.25f).sp,
                        fontWeight = if (ativa) FontWeight.Bold else FontWeight.SemiBold,
                    )
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (f.id >= 0) BotaoIcone(G.Pen, { vm.ir(Tela.EditarLetra(f.id)) }, Modifier.vidro(androidx.compose.foundation.shape.CircleShape, opacidade = 0.6f), descricao = "Editar letra")
            BotaoIcone(G.Fonte, {
                Ajustes.mudarTamanhoLetra(when (Ajustes.tamanhoLetra) { in 0..23 -> 28; in 24..29 -> 34; else -> 22 })
            }, Modifier.vidro(androidx.compose.foundation.shape.CircleShape, opacidade = 0.6f), descricao = "Tamanho do texto")
        }
    }
}

/**
 * Editor da letra, guardada só no app (o arquivo da música não muda). "Marcar tempo" põe o instante da
 * música no começo da linha do cursor e passa para a próxima, para sincronizar ouvindo.
 */
@Composable
fun EditarLetra(vm: AppViewModel, t: Tela.EditarLetra) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val f = vm.porId[t.id] ?: Motor.fila.firstOrNull { it.id == t.id }
    if (f == null) { LaunchedEffect(Unit) { vm.voltar() }; return }
    var valor by remember { mutableStateOf<TextFieldValue?>(null) }
    var inicial by remember { mutableStateOf("") }
    var descartar by remember { mutableStateOf(false) }
    var sair by remember { mutableStateOf(false) }
    LaunchedEffect(f.id) {
        inicial = withContext(Dispatchers.IO) { Arquivos.textoDaLetra(ctx, f) }.orEmpty()
        valor = TextFieldValue(inicial)
    }
    val tocandoEsta = Motor.atual?.id == f.id
    val mudou = valor?.let { it.text != inicial } == true
    BackHandler(mudou) { sair = true }
    if (sair) Dialogo(
        onDismissRequest = { sair = false },
        title = { Text("Sair sem salvar?") },
        text = { Text("O que você mudou na letra se perde.") },
        dismissButton = { TextButton({ sair = false }) { Text("Continuar editando") } },
        confirmButton = { TextButton({ sair = false; vm.voltar() }) { Text("Sair", color = cs.error) } },
    )
    if (descartar) Dialogo(
        onDismissRequest = { descartar = false },
        title = { Text("Voltar para a letra do arquivo?") },
        text = { Text("A letra editada no app é apagada. O arquivo da música não muda.") },
        dismissButton = { TextButton({ descartar = false }) { Text("Cancelar") } },
        confirmButton = { TextButton({ descartar = false; Dados.guardarLetra(f.id, null); vm.voltar() }) { Text("Voltar", color = cs.error) } },
    )
    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoIcone(G.Back, { if (mudou) sair = true else vm.voltar() })
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text("Editar letra", fontSize = 19.sp, color = cs.onBackground)
                Text(f.titulo, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1)
            }
            if (Dados.letras.containsKey(f.id)) TextButton({ descartar = true }) { Text("Descartar") }
            TextButton({ Dados.guardarLetra(f.id, valor?.text); avisar(ctx, "Letra salva no app"); vm.voltar() }) { Text("Salvar") }
        }
        Text("Escreva uma linha por verso. Para sincronizar, toque a música e use Marcar tempo no começo de cada verso.",
            Modifier.padding(horizontal = 24.dp, vertical = 4.dp), fontSize = 13.sp, color = cs.onSurfaceVariant)
        val v = valor
        Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainer).padding(16.dp)) {
            if (v != null) BasicTextField(
                v, { valor = it }, Modifier.fillMaxSize(),
                textStyle = TextStyle(fontSize = 16.sp, color = cs.onBackground, fontFamily = FontFamily.Monospace, lineHeight = 24.sp),
                cursorBrush = SolidColor(cs.primary),
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BotaoPilula(if (Motor.tocando && tocandoEsta) "Pausar" else "Tocar", if (Motor.tocando && tocandoEsta) G.Pause else G.Play, {
                if (tocandoEsta) Motor.alternarPlay() else Motor.tocar(listOf(f), 0, "Editar letra")
            }, Modifier.weight(1f), destaque = false)
            BotaoPilula("Marcar tempo", G.Clock, {
                // O tempo é o do player, que pode estar com outra música
                if (tocandoEsta) valor = valor?.let { marcar(it, Motor.player.currentPosition) } else avisar(ctx, "Toque esta música para marcar o tempo")
            }, Modifier.weight(1f))
        }
    }
}

/** Põe "[mm:ss.cc]" no começo da linha do cursor, trocando um tempo que já estiver lá, e desce uma linha. */
fun marcar(v: TextFieldValue, ms: Long): TextFieldValue {
    val s = v.text
    val c = v.selection.start.coerceIn(0, s.length)
    val ini = s.lastIndexOf('\n', c - 1) + 1
    val fimLinha = s.indexOf('\n', ini).let { if (it < 0) s.length else it }
    val linha = s.substring(ini, fimLinha).replace(Regex("""^\[\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?]"""), "")
    val tag = "[%02d:%02d.%02d]".format(ms / 60000, (ms / 1000) % 60, (ms % 1000) / 10)
    val nova = s.substring(0, ini) + tag + linha + s.substring(fimLinha)
    val proxima = (ini + tag.length + linha.length).let { if (it < nova.length) it + 1 else it }
    return TextFieldValue(nova, TextRange(proxima))
}
