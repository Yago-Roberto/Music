// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import android.graphics.Bitmap
import android.media.RingtoneManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.tempo
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.Barrinhas
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.CampoLinha
import com.music.yrrc.ui.common.CoresNoVidro
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.LocalContorno
import com.music.yrrc.ui.common.Marca
import com.music.yrrc.ui.common.MenuTela
import com.music.yrrc.ui.common.Pontilhado
import com.music.yrrc.ui.common.combinedClickableCompat
import com.music.yrrc.ui.common.vidroDeJanela
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun avisar(ctx: android.content.Context, t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

/** Capa carregada fora da linha principal. */
@Composable
fun capaDe(f: Faixa?, px: Int): Bitmap? {
    val ctx = LocalContext.current
    // Começa pela que já está na memória, para a capa não piscar ao mudar de tela ou de faixa
    val b by produceState(f?.let { Arquivos.capaPronta(it, px) }, f?.id, px) {
        value = if (f == null) null else withContext(Dispatchers.IO) { Arquivos.capa(ctx, f, px) }
    }
    return b
}

/** Tons para a capa que falta, derivados do álbum, para cada álbum ter a sua cor. */
@Composable
private fun tonsVazios(f: Faixa?): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    val opcoes = listOf(cs.primaryContainer to cs.primary, cs.secondaryContainer to cs.secondary, cs.tertiaryContainer to cs.tertiary)
    val (a, b) = opcoes[((f?.albumId ?: 0L) % 3).toInt().let { if (it < 0) -it else it }]
    return a to lerp(a, b, 0.45f)
}

@Composable
fun Capa(f: Faixa?, tamanho: Dp, modifier: Modifier = Modifier, canto: Dp = tamanho * 0.22f, forma: Shape = RoundedCornerShape(canto)) {
    val px = with(LocalDensity.current) { tamanho.roundToPx() }.coerceAtLeast(64)
    val b = capaDe(f, if (px > 300) 720 else 256)
    val (a, c) = tonsVazios(f)
    Box(modifier.size(tamanho).clip(forma), contentAlignment = Alignment.Center) {
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(a, c))))
            Glyph(G.Nota, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f), size = tamanho * 0.42f)
        }
    }
}

private val cores = HashMap<Long, Color>()

/** Cor da capa para tingir o fundo do player: a média dos tons mais vivos. */
@Composable
fun corDaCapa(f: Faixa?): Color? {
    val b = capaDe(f, 256)
    val c by produceState(f?.let { cores[it.chaveCapa] }, b) {
        value = b?.let { bm ->
            withContext(Dispatchers.Default) {
                val p = Bitmap.createScaledBitmap(bm, 24, 24, true)
                var r = 0f; var g = 0f; var bl = 0f; var peso = 0f
                for (y in 0 until 24) for (x in 0 until 24) {
                    val px = p.getPixel(x, y)
                    val rr = (px shr 16 and 0xff) / 255f; val gg = (px shr 8 and 0xff) / 255f; val bb = (px and 0xff) / 255f
                    val mx = maxOf(rr, gg, bb); val mn = minOf(rr, gg, bb)
                    val w = 0.05f + (mx - mn) * (mx - mn) * 4f
                    r += rr * w; g += gg * w; bl += bb * w; peso += w
                }
                Color(r / peso, g / peso, bl / peso)
            }.also { cor -> if (f != null && Arquivos.capaPronta(f, 256) === bm) cores[f.chaveCapa] = cor }
        }
    }
    return c
}

/** Linha de faixa das listas: capa, título, artista e duração, com a marca no modo de seleção. */
@Composable
fun LinhaFaixa(
    f: Faixa, aoTocar: () -> Unit, aoSegurar: () -> Unit, aoMais: (() -> Unit)?,
    selecionando: Boolean = false, marcada: Boolean = false, apoio: String? = null, fim: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tocando = Motor.atual?.id == f.id
    val corTitulo by animateColorAsState(if (tocando) cs.primary else cs.onBackground, label = "titulo")
    // No tablet a lista é larga: a faixa que toca ganha um fundo, para achar de longe
    val realce by animateColorAsState(if (tocando && LocalContorno.current?.menu == MenuTela.LATERAL) cs.primaryContainer.copy(alpha = 0.45f) else Color.Transparent, label = "realce")
    Row(
        modifier.fillMaxWidth().drawBehind { drawRoundRect(realce, Offset(12.dp.toPx(), 0f), Size(size.width - 16.dp.toPx(), size.height), CornerRadius(18.dp.toPx())) }
            .combinedClickableCompat(aoTocar, aoSegurar).padding(start = 24.dp, end = if (aoMais != null || fim != null) 10.dp else 24.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecionando) { Marca(marcada); Spacer(Modifier.width(14.dp)) }
        Box(contentAlignment = Alignment.Center) {
            Capa(f, 48.dp, canto = 12.dp)
            androidx.compose.animation.AnimatedVisibility(tocando, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.42f)), contentAlignment = Alignment.Center) {
                    Barrinhas(Motor.tocando, Color.White, 22.dp)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.titulo, fontSize = 17.sp, color = corTitulo,
                fontWeight = if (tocando) FontWeight.Medium else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(apoio ?: "${f.artista} · ${tempo(f.duracao)}", fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (fim != null) fim()
        else if (aoMais != null && !selecionando) BotaoIcone(G.More, aoMais, tint = cs.onSurfaceVariant, descricao = "Opções de ${f.titulo}")
    }
}

/**
 * Folha de opções da One UI: sobe da parte de baixo, ao alcance do polegar, com a largura da tela
 * no celular em pé e no meio dela nas telas largas. [cabecalho] mostra do que se trata, como a capa e o nome da faixa.
 */
@Composable
fun Folha(aoFechar: () -> Unit, cabecalho: (@Composable () -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    val entrada = remember { MutableTransitionState(false).apply { targetState = true } }
    Dialog(aoFechar, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = aoFechar), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(entrada, enter = slideInVertically { it / 2 } + fadeIn()) {
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().navigationBarsPadding().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                        .vidroDeJanela()
                        .clickable(interactionSource = null, indication = null) {}
                        .heightIn(max = 620.dp).verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                ) {
                    CoresNoVidro {
                        if (cabecalho != null) {
                            Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) { cabecalho() }
                            Pontilhado()
                        }
                        conteudo()
                    }
                }
            }
        }
    }
}

@Composable
fun ItemFolha(g: G, t: String, aoTocar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = aoTocar).padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(g, cs.onBackground, size = 22.dp)
        Spacer(Modifier.width(18.dp))
        Text(t, fontSize = 17.sp, color = cs.onBackground)
    }
}

@Composable
fun CabecalhoFaixa(f: Faixa) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Capa(f, 52.dp, canto = 12.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(f.titulo, fontSize = 18.sp, color = cs.onBackground, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${f.artista} · ${f.album}", fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Abre a confirmação de exclusão do sistema e avisa o app quando os arquivos saírem. */
@Composable
fun rememberExcluir(vm: AppViewModel): (List<Faixa>) -> Unit {
    val ctx = LocalContext.current
    var pendentes by remember { mutableStateOf(emptyList<Faixa>()) }
    val lancar = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            vm.excluidas(pendentes)
            avisar(ctx, if (pendentes.size == 1) "Faixa excluída" else "${pendentes.size} faixas excluídas")
        }
        pendentes = emptyList()
    }
    return { fs ->
        if (fs.isNotEmpty()) vm.pedidoExcluir(ctx, fs)?.let { pendentes = fs; lancar.launch(IntentSenderRequest.Builder(it).build()) }
    }
}

/** Escolhe a playlist para onde vão as faixas, ou cria uma nova. */
@Composable
fun EscolherPlaylist(faixas: List<Faixa>, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    var nova by remember { mutableStateOf(false) }
    if (nova) {
        NomePlaylist("Nova playlist", "", aoFechar) { nome ->
            Dados.novaPlaylist(nome, faixas.map { it.id })
            avisar(ctx, "Playlist \"$nome\" criada")
            aoFechar()
        }
        return
    }
    Folha(aoFechar, cabecalho = { Text("Adicionar à playlist", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground) }) {
        ItemFolha(G.Plus, "Nova playlist") { nova = true }
        Dados.playlists.forEach { p ->
            ItemFolha(G.Playlist, "${p.nome}  ·  ${p.faixas.size}") {
                val n = Dados.adicionar(p.id, faixas.map { it.id })
                avisar(ctx, when (n) { 0 -> "Já estava em ${p.nome}"; 1 -> "Adicionada a ${p.nome}"; else -> "$n faixas adicionadas a ${p.nome}" })
                aoFechar()
            }
        }
    }
}

@Composable
fun NomePlaylist(titulo: String, inicial: String, aoFechar: () -> Unit, aoConfirmar: (String) -> Unit) {
    var nome by remember { mutableStateOf(inicial.ifEmpty { "Playlist ${Dados.playlists.size + 1}" }) }
    Dialogo(
        onDismissRequest = aoFechar,
        title = { Text(titulo) },
        text = {
            CampoLinha(nome, { nome = it }, dica = "Nome da playlist", focar = true,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                acoes = KeyboardActions(onDone = { if (nome.isNotBlank()) aoConfirmar(nome.trim()) }))
        },
        dismissButton = { TextButton(aoFechar) { Text("Cancelar") } },
        confirmButton = { TextButton({ if (nome.isNotBlank()) aoConfirmar(nome.trim()) }, enabled = nome.isNotBlank()) { Text("Salvar") } },
    )
}

/** Opções de uma faixa: as do player e as das listas são as mesmas. */
@Composable
fun MenuFaixa(vm: AppViewModel, f: Faixa, aoFechar: () -> Unit, extra: (@Composable ColumnScope.() -> Unit)? = null) {
    val ctx = LocalContext.current
    var playlist by remember { mutableStateOf(false) }
    var toque by remember { mutableStateOf(false) }
    var excluir by remember { mutableStateOf(false) }
    val pedirExclusao = rememberExcluir(vm)
    when {
        playlist -> { EscolherPlaylist(listOf(f), aoFechar); return }
        toque -> { DefinirComo(vm, f, aoFechar); return }
        excluir -> {
            Dialogo(
                onDismissRequest = aoFechar,
                title = { Text("Excluir \"${f.titulo}\"?") },
                text = { Text("O arquivo sai do aparelho. O sistema ainda vai pedir a sua confirmação.") },
                dismissButton = { TextButton(aoFechar) { Text("Cancelar") } },
                confirmButton = { TextButton({ pedirExclusao(listOf(f)); aoFechar() }) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
            )
            return
        }
    }
    Folha(aoFechar, cabecalho = { CabecalhoFaixa(f) }) {
        if (f.id >= 0) {
            ItemFolha(G.Proxima, "Tocar a seguir") { Motor.aSeguir(listOf(f)); avisar(ctx, "Toca depois da atual"); aoFechar() }
            ItemFolha(G.Fila, "Adicionar à fila") { val n = Motor.adicionarAFila(listOf(f)); avisar(ctx, if (n == 0) "Já está na fila" else "Adicionada à fila"); aoFechar() }
            ItemFolha(G.Playlist, "Adicionar à playlist") { playlist = true }
            ItemFolha(if (Dados.favorita(f.id)) G.CoracaoCheio else G.Coracao, if (Dados.favorita(f.id)) "Tirar das favoritas" else "Favoritar") { Dados.alternarFavorita(f.id); aoFechar() }
            Pontilhado()
            ItemFolha(G.Grade, "Ir para o álbum") { aoFechar(); vm.fecharPlayer(); vm.ir(Tela.Lista(TipoLista.Album, f.albumId.toString())) }
            ItemFolha(G.Pessoa, "Ir para o artista") { aoFechar(); vm.fecharPlayer(); vm.ir(Tela.Lista(TipoLista.Artista, f.artista)) }
            Pontilhado()
        }
        extra?.invoke(this)
        if (f.id >= 0) {
            ItemFolha(G.Share, "Compartilhar") { vm.compartilhar(ctx, listOf(f)); aoFechar() }
            ItemFolha(G.Info, "Detalhes da faixa") { aoFechar(); vm.ir(Tela.Detalhes(f.id)) }
            ItemFolha(G.Alarme, "Definir como toque ou alarme") { toque = true }
            ItemFolha(G.Trash, "Excluir") { excluir = true }
        }
    }
}

@Composable
fun DefinirComo(vm: AppViewModel, f: Faixa, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    fun definir(tipo: Int, nome: String) {
        if (vm.definirComo(ctx, f, tipo)) avisar(ctx, "\"${f.titulo}\" agora é o $nome")
        else avisar(ctx, "Permita que o Música altere as configurações e tente de novo")
        aoFechar()
    }
    Folha(aoFechar, cabecalho = { CabecalhoFaixa(f) }) {
        ItemFolha(G.Volume, "Toque de chamada") { definir(RingtoneManager.TYPE_RINGTONE, "toque de chamada") }
        ItemFolha(G.Info, "Som de notificação") { definir(RingtoneManager.TYPE_NOTIFICATION, "som de notificação") }
        ItemFolha(G.Alarme, "Som do alarme") { definir(RingtoneManager.TYPE_ALARM, "som do alarme") }
        Text(
            "O Android pede uma permissão a mais na primeira vez, para o app poder mudar os sons do aparelho.",
            Modifier.padding(horizontal = 22.dp, vertical = 10.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Botão cheio de ação principal, no formato de pílula da One UI. */
@Composable
fun BotaoPilula(t: String, g: G?, aoTocar: () -> Unit, modifier: Modifier = Modifier, destaque: Boolean = true, cor: Color? = null) {
    val cs = MaterialTheme.colorScheme
    val fundo = cor ?: if (destaque) cs.primary else cs.surfaceContainerHigh
    val frente = if (cor != null) cs.background else if (destaque) cs.onPrimary else cs.onBackground
    Row(
        modifier.height(46.dp).clip(RoundedCornerShape(23.dp)).background(fundo).clickable(onClick = aoTocar).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (g != null) { Glyph(g, frente, size = 20.dp); Spacer(Modifier.width(8.dp)) }
        Text(t, color = frente, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
