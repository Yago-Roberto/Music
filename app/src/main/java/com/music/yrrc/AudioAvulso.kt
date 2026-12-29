// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.Intent
import android.graphics.Color as CorAndroid
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.BarraTempo
import com.music.yrrc.ui.BotaoPilula
import com.music.yrrc.ui.Capa
import com.music.yrrc.ui.avisar
import com.music.yrrc.ui.common.BotaoIcone
import com.music.yrrc.ui.common.G
import com.music.yrrc.ui.theme.MusicaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Abrir com" de outro app: um cartão por cima dele, só para ouvir o arquivo. Tem o próprio player, para a fila
 * do app ficar como estava. Fora da tela ele pausa, porque não tem serviço nem notificação: para continuar
 * ouvindo, "Abrir no Música" leva o arquivo para o app, no ponto em que estava.
 */
class AudioAvulso : ComponentActivity() {
    internal var player: ExoPlayer? = null; private set
    internal var faixa by mutableStateOf<Faixa?>(null); private set
    /** Só começa sozinho na primeira vez que aparece. */
    private var comecar = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Por trás do cartão a tela escurece, então os ícones das barras são claros nos dois temas
        enableEdgeToEdge(SystemBarStyle.dark(CorAndroid.TRANSPARENT), SystemBarStyle.dark(CorAndroid.TRANSPARENT))
        volumeControlStream = AudioManager.STREAM_MUSIC
        val uri = intent.data ?: run { finish(); return }
        comecar = savedInstanceState == null
        val p = Motor.criarPlayer(this).also { player = it }
        p.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { avisar(applicationContext, "Não deu para tocar este áudio"); finish() }
        })
        p.setMediaItem(MediaItem.fromUri(uri))
        p.prepare()
        lifecycleScope.launch { faixa = withContext(Dispatchers.IO) { Arquivos.deFora(applicationContext, uri) } }
        setContent { MusicaTheme { CartaoAvulso(p, faixa, aoFechar = ::finish, aoAbrir = ::abrirNoApp) } }
    }

    override fun onResume() {
        super.onResume()
        if (comecar) { comecar = false; player?.play() }
    }

    override fun onStop() {
        if (!isChangingConfigurations) player?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    internal fun abrirNoApp() {
        val p = player ?: return
        p.pause()
        // A licença para ler o arquivo é desta tela; vai junto para continuar valendo no app
        startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(intent.data, intent.type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra(MainActivity.POSICAO, p.currentPosition))
        finish()
    }
}

private const val SALTO = 5_000L

@Composable
private fun CartaoAvulso(player: Player, f: Faixa?, aoFechar: () -> Unit, aoAbrir: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var tocando by remember { mutableStateOf(true) }
    LaunchedEffect(player) {
        while (true) {
            pos = player.currentPosition
            dur = player.duration.coerceAtLeast(0L)
            tocando = player.playWhenReady && player.playbackState != Player.STATE_ENDED
            delay(100)
        }
    }
    val entrada = remember { MutableTransitionState(false).apply { targetState = true } }
    fun sair() { player.pause(); entrada.targetState = false }
    LaunchedEffect(entrada.isIdle, entrada.currentState) { if (entrada.isIdle && !entrada.currentState) aoFechar() }
    BackHandler { sair() }

    val t = rememberTransition(entrada, "cartao")
    val escuro by t.animateFloat({ tween(220) }, "escuro") { if (it) 0.6f else 0f }
    Box(
        Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = escuro) }
            .clickable(interactionSource = null, indication = null, onClickLabel = "Fechar", onClick = ::sair),
        contentAlignment = Alignment.BottomCenter,
    ) {
        t.AnimatedVisibility({ it }, enter = slideInVertically { it / 2 } + fadeIn(), exit = slideOutVertically { it / 2 } + fadeOut()) {
            Column(
                Modifier.navigationBarsPadding().padding(8.dp).widthIn(max = 480.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainer)
                    .clickable(interactionSource = null, indication = null) {}
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Capa(f, 56.dp, canto = 14.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(f?.titulo.orEmpty(), Modifier.basicMarquee(), fontSize = 18.sp, fontWeight = FontWeight.Medium, color = cs.onBackground, maxLines = 1)
                        Text(f?.artista.orEmpty(), fontSize = 14.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BotaoIcone(G.Close, ::sair, fundo = cs.onBackground.copy(alpha = 0.08f), tamanho = 40.dp)
                }
                Spacer(Modifier.height(12.dp))
                BarraTempo(pos, dur, cs.primary, { player.seekTo(it); pos = it })
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    BotaoIcone(G.Volta5, { player.seekTo((player.currentPosition - SALTO).coerceAtLeast(0L)) }, tamanho = 52.dp)
                    Spacer(Modifier.width(20.dp))
                    BotaoIcone(if (tocando) G.Pause else G.Play, {
                        if (tocando) player.pause()
                        else { if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L); player.play() }
                    }, tamanho = 60.dp)
                    Spacer(Modifier.width(20.dp))
                    BotaoIcone(G.Avanca5, { player.seekTo((player.currentPosition + SALTO).coerceAtMost(dur)) }, tamanho = 52.dp)
                }
                BotaoPilula("Abrir no Música", null, aoAbrir, Modifier.fillMaxWidth(), destaque = false)
            }
        }
    }
}
