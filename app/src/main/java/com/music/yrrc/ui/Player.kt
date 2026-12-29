// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.tempo
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.common.BarraValor
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.FormaCapa
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.common.Glyph
import com.music.yrrc.ui.common.GlyphVivo
import com.music.yrrc.ui.common.ItemPilula
import com.music.yrrc.ui.common.cede
import com.music.yrrc.ui.common.pulsa
import com.music.yrrc.ui.common.rememberVolta
import com.music.yrrc.ui.common.viaja
import com.music.yrrc.ui.common.vidro
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cor de destaque do player: a da capa, escurecida ou clareada até dar para ler sobre o fundo. */
@Composable
fun corDestaque(): Color {
    val cs = MaterialTheme.colorScheme
    val capa = corDaCapa(Motor.atual) ?: cs.primary
    val escuro = cs.background.luminance() < 0.5f
    val alvo = remember(capa, escuro) {
        var c = capa
        repeat(12) { if (if (escuro) c.luminance() < 0.3f else c.luminance() > 0.17f) c = lerp(c, if (escuro) Color.White else Color.Black, 0.12f) }
        c
    }
    val cor by animateColorAsState(alvo, tween(600), label = "destaque")
    return cor
}

/** Fundo das telas do player: a cor da capa no alto e, com a música tocando, um brilho atrás dos botões. */
@Composable
fun FundoPlayer(conteudo: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val escuro = cs.background.luminance() < 0.5f
    val capa = corDaCapa(Motor.atual) ?: cs.primary
    val tom by animateColorAsState(lerp(cs.background, capa, if (escuro) 0.3f else 0.26f), tween(600), label = "fundo")
    val brilho by animateColorAsState(capa, tween(600), label = "brilho")
    val forca = animateFloatAsState(if (Motor.tocando) 1f else 0f, tween(if (Motor.tocando) 700 else 450), label = "forca")
    // Some da tela quando apaga, para o app não desenhar à toa com a música pausada
    val aceso by remember { derivedStateOf { forca.value > 0.01f } }
    Box(Modifier.fillMaxSize().background(cs.background).background(Brush.verticalGradient(0f to tom, 0.5f to cs.background))) {
        if (aceso) Brilho(brilho, if (escuro) 0.34f else 0.4f) { forca.value }
        conteudo()
    }
}

/** Duas manchas de luz que se mexem devagar no pé da tela, como no Gravador de voz. */
@Composable
private fun Brilho(cor: Color, alfa: Float, forca: () -> Float) {
    val t = rememberVolta(9000, 45)
    val vizinha = remember(cor) { cor.vizinha() }
    Canvas(Modifier.fillMaxSize()) {
        val a = 2 * PI.toFloat() * t.floatValue
        fun mancha(c: Color, x: Float, y: Float, r: Float) {
            val centro = Offset(size.width * x, size.height * y)
            val raio = size.width * r
            drawCircle(Brush.radialGradient(0f to c.copy(alpha = alfa * forca()), 0.55f to c.copy(alpha = alfa * 0.45f * forca()), 1f to c.copy(alpha = 0f), center = centro, radius = raio), raio, centro)
        }
        mancha(cor, 0.72f + 0.1f * cos(a), 0.92f + 0.02f * sin(a), 0.72f + 0.05f * sin(a))
        mancha(vizinha, 0.26f + 0.08f * sin(a), 0.95f + 0.02f * cos(a), 0.64f + 0.05f * cos(a))
    }
}

/** Um tom ao lado no círculo de cores, para o brilho não ficar chapado. */
private fun Color.vizinha(): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    return Color.hsv((hsv[0] + 38f) % 360f, hsv[1] * 0.8f, hsv[2])
}

/** Linha de cima das telas do player: fechar, de onde toca e o menu. */
@Composable
fun TopoPlayer(sobre: String, titulo: String, aoFechar: () -> Unit, acao: (@Composable () -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        BotaoIcone(G.ChevronDown, aoFechar, descricao = "Fechar")
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(sobre, fontSize = 12.sp, color = cs.onSurfaceVariant, maxLines = 1)
            Text(titulo, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (acao != null) acao() else Spacer(Modifier.width(44.dp))
    }
}

/** Progresso da faixa que está no player do app. */
@Composable
fun Progresso(modifier: Modifier = Modifier) {
    @Suppress("UNUSED_VARIABLE") val t = Motor.tique
    BarraTempo(Motor.player.currentPosition, Motor.player.duration.takeIf { it > 0 } ?: Motor.atual?.duracao ?: 0L, corDestaque(), Motor::ir, modifier)
}

/** Barra de progresso com os tempos. Arrastar só busca ao soltar. */
@Composable
fun BarraTempo(agora: Long, dur: Long, cor: Color, aoBuscar: (Long) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    var arrastando by remember { mutableStateOf(false) }
    var valor by remember { mutableFloatStateOf(0f) }
    val pos = if (arrastando) (valor * dur).toLong() else agora
    Column(modifier) {
        BarraValor(
            if (arrastando) valor else if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f,
            { arrastando = true; valor = it }, "Posição na faixa",
            aoSoltar = { aoBuscar((valor * dur).toLong()); arrastando = false },
            cor = cor, falado = "${tempo(pos)} de ${tempo(dur)}",
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp)) {
            Text(tempo(pos), fontSize = 12.sp, color = cs.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(tempo(dur), fontSize = 12.sp, color = cs.onSurfaceVariant)
        }
    }
}

/**
 * Botões do player no desenho do Gravador de voz: o de tocar é branco e a setinha abre a pílula com as outras
 * ações logo acima. "Velocidade" troca as ações pela barra ali mesmo.
 */
@Composable
fun PainelPlayer(vm: AppViewModel, naLetra: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val aberta = vm.acoesAbertas
    var velocidade by remember { mutableStateOf(false) }
    BackHandler(aberta && velocidade) { velocidade = false }
    val giro by animateFloatAsState(if (aberta) 180f else 0f, spring(0.7f, Spring.StiffnessMediumLow), label = "giro")
    // A pílula nasce da setinha, no canto de baixo
    val canto = TransformOrigin(0.92f, 1f)
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(
            aberta,
            enter = expandVertically(spring(0.85f, Spring.StiffnessMediumLow), clip = false) + scaleIn(spring(0.75f, Spring.StiffnessMediumLow), 0.4f, canto) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(240), clip = false) + scaleOut(tween(220), 0.4f, canto) + fadeOut(tween(160)),
        ) {
            Box(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).widthIn(max = 420.dp).fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(33.dp), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                    .clip(RoundedCornerShape(33.dp)).background(superficiePlayer()).padding(7.dp),
            ) {
                AnimatedContent(velocidade, transitionSpec = {
                    (fadeIn(tween(200, 60)) + scaleIn(tween(240), 0.92f)) togetherWith fadeOut(tween(120))
                }, label = "acoes") { v -> if (v) BarraVelocidade() else AcoesPlayer(vm, naLetra) { velocidade = true } }
            }
        }
        Spacer(Modifier.height(12.dp))
        val destaque = corDestaque()
        Row(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BotaoIcone(G.Aleatorio, Motor::alternarAleatorio, tint = if (Motor.aleatorio) destaque else cs.onBackground.copy(alpha = 0.5f), tamanho = 48.dp,
                descricao = if (Motor.aleatorio) "Ordem aleatória ligada" else "Ordem aleatória desligada")
            BotaoIcone(G.Anterior, Motor::anterior, tamanho = 52.dp)
            BotaoTocar()
            BotaoIcone(G.Proxima, Motor::proxima, tamanho = 52.dp)
            BotaoIcone(G.ChevronUp, { velocidade = false; vm.acoesAbertas = !aberta }, Modifier.graphicsLayer { rotationZ = giro }, tamanho = 48.dp,
                descricao = if (aberta) "Fechar as ações" else "Abrir as ações")
        }
    }
}

/** Cor do botão de tocar e da pílula: branca no claro, cinza elevado no escuro. */
@Composable
private fun superficiePlayer(): Color {
    val cs = MaterialTheme.colorScheme
    return if (cs.background.luminance() < 0.5f) cs.surfaceContainerHigh else Color.White
}

@Composable
private fun BotaoTocar() {
    val toque = remember { MutableInteractionSource() }
    val nome = if (Motor.tocando) "Pausar" else "Tocar"
    Box(
        Modifier.cede(toque, 0.92f).size(72.dp)
            .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(CircleShape).background(superficiePlayer())
            .clickable(toque, LocalIndication.current, role = Role.Button, onClick = Motor::alternarPlay)
            .semantics { contentDescription = nome },
        contentAlignment = Alignment.Center,
    ) { GlyphVivo(if (Motor.tocando) G.Pause else G.Play, MaterialTheme.colorScheme.onBackground, 30.dp) }
}

@Composable
private fun AcoesPlayer(vm: AppViewModel, naLetra: Boolean, aoVelocidade: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val destaque = corDestaque()
    @Composable
    fun RowScope.Item(g: G, rotulo: String, ligado: Boolean = false, aqui: Boolean = false, texto: String? = null, largura: Float = 1f, f: () -> Unit) =
        ItemPilula(g, rotulo, aqui, if (ligado) destaque else cs.onBackground, Modifier.weight(largura), Modifier.clickable(role = Role.Button, onClick = f), texto = texto)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Item(G.Letra, "Letra", aqui = naLetra) { if (naLetra) vm.voltar() else vm.ir(Tela.Letra) }
        Item(G.Playlist, "Fila") { vm.ir(Tela.Fila) }
        Item(G.Equalizador, "Som") { vm.ir(Tela.Som) }
        Item(
            if (Motor.repeticao == Player.REPEAT_MODE_ONE) G.RepetirUma else G.Repetir,
            when (Motor.repeticao) { Player.REPEAT_MODE_ONE -> "Esta faixa"; Player.REPEAT_MODE_ALL -> "A fila"; else -> "Repetir" },
            ligado = Motor.repeticao != Player.REPEAT_MODE_OFF, f = Motor::alternarRepeticao,
        )
        Item(G.Velocidade, "Velocidade", ligado = Ajustes.velocidade != 1f, texto = textoVelocidade(), largura = 1.3f, f = aoVelocidade)
    }
}

private fun textoVelocidade() = (if (Math.round(Ajustes.velocidade * 100) % 10 == 0) "%.1fx" else "%.2fx").format(Ajustes.velocidade).replace('.', ',')

/** Velocidade na própria pílula. Tocar no valor volta ao normal. */
@Composable
private fun BarraVelocidade() {
    val cs = MaterialTheme.colorScheme
    fun mudar(v: Float) { if (v != Ajustes.velocidade) { Ajustes.mudarVelocidade(v, Ajustes.tom); Motor.aplicarAjustes() } }
    Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BarraValor(Ajustes.velocidade, { mudar(Math.round(it * 10) / 10f) }, "Velocidade", Modifier.weight(1f), faixa = 0.5f..2f,
            cor = corDestaque(), marca = 1f, falado = textoVelocidade())
        Box(Modifier.width(64.dp).height(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Voltar ao normal") { mudar(1f) }, contentAlignment = Alignment.Center) {
            Text(textoVelocidade(), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = cs.onBackground)
        }
    }
}

/** Barra em pílula de vidro com as ações do player. */
@Composable
fun BarraPlayer(itens: List<Triple<G, String, () -> Unit>>, ativo: Int = -1, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(modifier.vidro(RoundedCornerShape(33.dp), tom = cs.surfaceContainerLowest, opacidade = 0.7f).padding(7.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        itens.forEachIndexed { i, (g, r, f) ->
            ItemPilula(g, r, i == ativo, if (i == ativo) cs.onBackground else cs.onBackground.copy(alpha = 0.8f), Modifier.width(76.dp), Modifier.clickable(onClick = f))
        }
    }
}

@Composable
fun Tocando(vm: AppViewModel) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val f = Motor.atual
    var menu by remember { mutableStateOf(false) }
    var velocidade by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(false) }
    var saida by remember { mutableStateOf(false) }
    if (f == null) { androidx.compose.runtime.LaunchedEffect(Unit) { vm.fecharPlayer() }; return }
    val formato by produceState("", f.id) { value = if (f.id < 0) f.formato else withContext(Dispatchers.IO) { Arquivos.formato(ctx, f) } }

    if (menu) MenuFaixa(vm, f, { menu = false }) {
        ItemFolha(G.Velocidade, "Velocidade e tom") { menu = false; velocidade = true }
        ItemFolha(G.Timer, "Desligar depois de") { menu = false; timer = true }
    }
    if (velocidade) VelocidadeDialogo { velocidade = false }
    if (timer) TimerDialogo { timer = false }
    if (saida) SaidaDialogo { saida = false }

    FundoPlayer {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            TopoPlayer("Tocando de", Motor.origem, vm::fecharPlayer) { BotaoIcone(G.More, { menu = true }) }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CapaGrande(f, minOf(maxWidth - 48.dp, maxHeight - 16.dp))
            }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(f, Modifier.weight(1f), transitionSpec = { fadeIn(tween(260, 80)) togetherWith fadeOut(tween(120)) }, contentKey = { it.id }, label = "titulo") { x ->
                        Column {
                            Text(x.titulo, Modifier.basicMarquee(), fontSize = 24.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, maxLines = 1)
                            Text(listOf(x.artista, x.album).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 15.sp, color = cs.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    BotaoIcone(G.Saida, { saida = true })
                    if (f.id >= 0) {
                        val fav = Dados.favorita(f.id)
                        BotaoIcone(if (fav) G.CoracaoCheio else G.Coracao, { Dados.alternarFavorita(f.id) }, Modifier.pulsa(fav, f.id), tint = if (fav) corDestaque() else cs.onBackground)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Progresso()
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    if (formato.isNotEmpty()) Selo(formato)
                    if (Motor.timerFim != null || Motor.timerFimDaFaixa) { Spacer(Modifier.width(6.dp)); Selo(if (Motor.timerFimDaFaixa) "Para no fim da faixa" else "Desliga ${relogio(Motor.timerFim!!)}") }
                    // Com a pílula fechada, a velocidade diferente da normal aparece aqui
                    if (!vm.acoesAbertas && Ajustes.velocidade != 1f) { Spacer(Modifier.width(6.dp)); Selo(textoVelocidade()) }
                }
            }
            PainelPlayer(vm)
        }
    }
}

/** Capa do player: acompanha o dedo para trocar de faixa, entra pelo lado certo e encolhe um pouco na pausa. */
@Composable
private fun CapaGrande(f: Faixa, lado: Dp) {
    val escopo = rememberCoroutineScope()
    val arrasto = remember { Animatable(0f) }
    val escala by animateFloatAsState(if (Motor.tocando) 1f else 0.93f, spring(0.7f, Spring.StiffnessLow), label = "escala")
    Box(
        Modifier.viaja("capa").size(lado).graphicsLayer { translationX = arrasto.value; scaleX = escala; scaleY = escala }
            .pointerInput(Unit) {
                val limite = 56.dp.toPx()
                fun soltar(trocar: Boolean) {
                    if (trocar && arrasto.value < -limite) Motor.proxima() else if (trocar && arrasto.value > limite) Motor.anterior()
                    escopo.launch { arrasto.animateTo(0f, spring(0.8f, Spring.StiffnessMediumLow)) }
                }
                detectHorizontalDragGestures(onDragEnd = { soltar(true) }, onDragCancel = { soltar(false) }) { c, d ->
                    c.consume()
                    escopo.launch { arrasto.snapTo(arrasto.value + d * 0.8f) }
                }
            },
        propagateMinConstraints = true,
    ) {
        AnimatedContent(f to Motor.indice, transitionSpec = {
            val sentido = if (targetState.second >= initialState.second) 1 else -1
            (slideInHorizontally(tween(380)) { sentido * it * 5 / 4 } + fadeIn(tween(260))) togetherWith
                (slideOutHorizontally(tween(380)) { -sentido * it * 5 / 4 } + fadeOut(tween(300))) using SizeTransform(clip = false)
        }, contentKey = { it.first.id }, label = "capa") { (x, _) ->
            Capa(x, lado, Modifier.shadow(18.dp, FormaCapa, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f)), forma = FormaCapa)
        }
    }
}

@Composable
fun Selo(t: String) {
    val cs = MaterialTheme.colorScheme
    Text(t, Modifier.clip(RoundedCornerShape(10.dp)).background(cs.onBackground.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 4.dp),
        fontSize = 11.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
}

/** Hora do relógio em que o temporizador para. */
fun relogio(elapsed: Long): String {
    val ms = System.currentTimeMillis() + (elapsed - android.os.SystemClock.elapsedRealtime())
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    return "às %02d:%02d".format(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
}

