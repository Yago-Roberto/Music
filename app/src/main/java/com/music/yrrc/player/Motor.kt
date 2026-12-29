// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.player

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaRouter2
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.FilaSalva
import com.music.yrrc.data.PERMISSAO_MUSICAS
import com.music.yrrc.widget.Widgets
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * O tocador do app: um só ExoPlayer para a tela e para o serviço da notificação. A fila do player é a
 * fila que a pessoa vê; a ordem aleatória mexe nela de verdade, para "A seguir" mostrar o que vem.
 */
object Motor {
    lateinit var player: ExoPlayer
        private set
    private lateinit var app: Context

    val fila = mutableStateListOf<Faixa>()
    var indice by mutableIntStateOf(-1); private set
    var atual by mutableStateOf<Faixa?>(null); private set
    /** Tocando, ou prestes a tocar: a troca de faixa não conta como pausa, para o botão não piscar. */
    var tocando by mutableStateOf(false); private set
    var repeticao by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var aleatorio by mutableStateOf(false); private set
    /** De onde a fila veio, para o "Tocando de" do player. */
    var origem by mutableStateOf("Faixas"); private set
    /** Quando o temporizador pausa, no relógio do aparelho; nulo quando desligado. */
    var timerFim by mutableStateOf<Long?>(null); private set
    var timerFimDaFaixa by mutableStateOf(false); private set
    var sessaoAudio by mutableIntStateOf(C.AUDIO_SESSION_ID_UNSET); private set
    /** Muda a cada segundo enquanto toca, para as telas que mostram o tempo. */
    var tique by mutableLongStateOf(0L); private set

    private val registro = HashMap<Long, Faixa>()
    private var ordemOriginal: List<Faixa>? = null
    internal var ganhoFaixa = 1f; private set
    private var leituraGanho: Job? = null
    /** Quanto da faixa atual já tocou de verdade, e se ela já entrou na conta das mais tocadas. */
    private var ouvido = 0L
    private var contada = false
    /** Faixas seguidas que não abriram. */
    private var falhas = 0
    private val escopo = MainScope()
    private var guardar: Job? = null
    private var relogio: Job? = null
    private var espera: Job? = null

    fun iniciar(ctx: Context) {
        if (::player.isInitialized) return
        app = ctx.applicationContext
        Equalizacao.abrir()
        player = ExoPlayer.Builder(app, PartesDoPlayer(app))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        repeticao = Ajustes.repeticao
        player.repeatMode = repeticao
        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                sincronizar(events.contains(Player.EVENT_TIMELINE_CHANGED))
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) ligarRelogio()
                if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED)) guardarFila()
                if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_PLAY_WHEN_READY_CHANGED,
                        Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY)) Widgets.mudou(app)
            }

            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                ouvido = 0; contada = false
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && timerFimDaFaixa) cancelarTimer()
                // Neste aviso [atual] ainda é a faixa anterior: a nova é a do item
                lerGanho(item?.mediaId?.toLongOrNull()?.let(registro::get))
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) falhas = 0 }

            override fun onPlayerError(error: PlaybackException) = pularQuebrada()

            override fun onAudioSessionIdChanged(audioSessionId: Int) = abrirEfeitos(audioSessionId)
        })
        aplicarAjustes()
        abrirEfeitos(player.audioSessionId)
        vigiarAparelhos()
    }

    private fun sincronizar(timeline: Boolean) {
        if (timeline || fila.size != player.mediaItemCount) {
            val nova = (0 until player.mediaItemCount).mapNotNull { i ->
                val it = player.getMediaItemAt(i)
                registro[it.mediaId.toLongOrNull() ?: Long.MIN_VALUE]
            }
            if (nova != fila.toList()) { fila.clear(); fila.addAll(nova) }
        }
        indice = player.currentMediaItemIndex
        val a = fila.getOrNull(indice)
        if (a != atual) atual = a
        tocando = player.playWhenReady && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
            (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
        if (repeticao != player.repeatMode) { repeticao = player.repeatMode; Ajustes.mudarRepeticao(repeticao) }
    }

    /** A faixa não abriu: avisa e segue para a próxima. Se nenhuma da fila abre, para. */
    private fun pularQuebrada() {
        // Com a música parada ninguém pediu para tocar; o aviso fica para quando pedirem
        if (!player.playWhenReady) return
        // Um aviso só, mesmo que falhem várias seguidas (o cartão de memória saiu, por exemplo)
        if (++falhas == 1) Toast.makeText(app, "Não deu para tocar \"${player.currentMediaItem?.mediaMetadata?.title ?: "a faixa"}\"", Toast.LENGTH_SHORT).show()
        if (falhas < min(player.mediaItemCount, 30) && player.hasNextMediaItem()) { player.seekToNextMediaItem(); player.prepare() } else { falhas = 0; player.pause() }
    }

    fun item(f: Faixa): MediaItem = MediaItem.Builder().setMediaId(f.id.toString()).setUri(f.uri)
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(f.titulo).setArtist(f.artista).setAlbumTitle(f.album)
                .setAlbumArtist(f.artistaAlbum).setTrackNumber(f.numero.takeIf { it > 0 }).setGenre(f.genero)
                .setIsPlayable(true).setIsBrowsable(false).build()
        ).build()

    /** Itens de [fs] prontos para entrar na fila por fora do app. */
    fun itens(fs: List<Faixa>): List<MediaItem> { registrar(fs); return fs.map(::item) }

    private fun registrar(fs: List<Faixa>) = fs.forEach { registro[it.id] = it }

    /** Toca [lista] a partir de [inicio]. */
    fun tocar(lista: List<Faixa>, inicio: Int, deOnde: String, embaralhar: Boolean = false) {
        if (lista.isEmpty()) return
        val (itens, i) = preparar(lista, inicio, deOnde, embaralhar)
        player.setMediaItems(itens, i, 0)
        player.prepare()
        player.play()
    }

    /**
     * Monta a fila para [lista] e diz por qual item começar. Com a ordem aleatória ligada, a faixa escolhida vem
     * primeiro e o resto embaralha. O carro usa direto, porque lá é a sessão de mídia que põe a fila no player.
     */
    fun preparar(lista: List<Faixa>, inicio: Int, deOnde: String, embaralhar: Boolean = false): Pair<List<MediaItem>, Int> {
        val escolhida = lista.getOrNull(inicio)
        var l = if (escolhida != null && !Ajustes.tocarListaInteira && !embaralhar) listOf(escolhida) else lista
        var i = if (l.size == 1) 0 else inicio.coerceIn(0, l.lastIndex)
        registrar(l)
        if (embaralhar) aleatorio = true
        if (aleatorio && l.size > 1) {
            ordemOriginal = l
            l = if (escolhida != null && !embaralhar) listOf(escolhida) + l.filterIndexed { k, _ -> k != i }.shuffled() else l.shuffled()
            i = 0
        } else ordemOriginal = null
        origem = deOnde
        return l.map(::item) to i
    }

    /** "Abrir com" de outro app: toca o arquivo sozinho, com os dados que o próprio arquivo traz. */
    fun tocarArquivo(ctx: Context, uri: Uri) {
        val nome = runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment ?: "Arquivo"
        var titulo = nome.substringBeforeLast('.'); var artista = "Artista desconhecido"; var album = ""; var dur = 0L
        runCatching {
            MediaMetadataRetriever().use { m ->
                m.setDataSource(ctx, uri)
                m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { titulo = it }
                m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { artista = it }
                m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let { album = it }
                dur = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }
        }
        val f = Faixa(-1L - (System.nanoTime() and 0xffffffffL), uri, titulo, artista, album, -1, artista, dur, 0, 0, 0, "",
            "", nome, 0, ctx.contentResolver.getType(uri) ?: "audio/*", 0, null)
        val antes = aleatorio
        aleatorio = false
        tocar(listOf(f), 0, "Arquivo")
        aleatorio = antes
    }

    private fun idsNaFila() = fila.map { it.id }.toSet()

    /** Coloca logo depois da faixa atual. Sem duplicadas, uma faixa que já está na fila muda de lugar. */
    fun aSeguir(fs: List<Faixa>) {
        if (fs.isEmpty()) return
        if (player.mediaItemCount == 0) { tocar(fs, 0, "Fila"); return }
        registrar(fs)
        if (Ajustes.semDuplicadas) {
            val ids = fs.map { it.id }.toSet()
            for (k in player.mediaItemCount - 1 downTo 0) if (k != player.currentMediaItemIndex && fila.getOrNull(k)?.id in ids) player.removeMediaItem(k)
        }
        val novas = if (Ajustes.semDuplicadas) fs.filter { it.id != atual?.id } else fs
        player.addMediaItems(player.currentMediaItemIndex + 1, novas.map(::item))
    }

    /** Coloca no fim da fila. Devolve quantas entraram. */
    fun adicionarAFila(fs: List<Faixa>): Int {
        if (fs.isEmpty()) return 0
        if (player.mediaItemCount == 0) { tocar(fs, 0, "Fila"); return fs.size }
        registrar(fs)
        val novas = if (Ajustes.semDuplicadas) idsNaFila().let { ids -> fs.filter { it.id !in ids } } else fs
        player.addMediaItems(novas.map(::item))
        return novas.size
    }

    fun mover(de: Int, para: Int) { if (de != para && de in fila.indices && para in fila.indices) player.moveMediaItem(de, para) }
    fun remover(i: Int) { if (i in fila.indices) player.removeMediaItem(i) }
    fun irPara(i: Int) { if (i in fila.indices) { player.seekToDefaultPosition(i); player.prepare(); player.play() } }
    fun limparFila() { player.clearMediaItems(); ordemOriginal = null }
    /** Tira da fila tudo o que vem depois da faixa atual. */
    fun limparDepois() { if (player.currentMediaItemIndex + 1 < player.mediaItemCount) player.removeMediaItems(player.currentMediaItemIndex + 1, player.mediaItemCount) }

    fun alternarPlay() {
        if (tocando) player.pause()
        else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition(0)
            player.play()
        }
    }

    fun proxima() = player.seekToNext()
    fun anterior() = player.seekToPrevious()
    fun ir(ms: Long) = player.seekTo(ms)

    fun alternarRepeticao() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Embaralha o que vem depois da faixa atual, ou volta para a ordem de antes. */
    fun alternarAleatorio() {
        val n = player.mediaItemCount
        val cur = player.currentMediaItemIndex
        if (n < 2 || cur < 0) { aleatorio = !aleatorio; ordemOriginal = if (aleatorio) fila.toList() else null; return }
        val agora = fila.toList()
        if (!aleatorio) {
            ordemOriginal = agora
            val resto = agora.filterIndexed { k, _ -> k != cur }.shuffled()
            player.removeMediaItems(cur + 1, n); player.removeMediaItems(0, cur)
            player.addMediaItems(1, resto.map(::item))
            aleatorio = true
        } else {
            aleatorio = false
            val orig = ordemOriginal ?: return
            ordemOriginal = null
            val pos = orig.indexOfFirst { it.id == agora.getOrNull(cur)?.id }.takeIf { it >= 0 } ?: return
            val presentes = agora.map { it.id }.toSet()
            val antes = orig.subList(0, pos).filter { it.id in presentes }
            val depois = orig.subList(pos + 1, orig.size).filter { it.id in presentes } + agora.filter { f -> orig.none { it.id == f.id } }
            player.removeMediaItems(cur + 1, n); player.removeMediaItems(0, cur)
            player.addMediaItems(0, antes.map(::item))
            player.addMediaItems(player.mediaItemCount, depois.map(::item))
        }
    }

    // ---------- Temporizador ----------

    fun desligarEm(minutos: Int) {
        timerFimDaFaixa = false; player.pauseAtEndOfMediaItems = false
        timerFim = SystemClock.elapsedRealtime() + minutos * 60_000L
        espera?.cancel()
        espera = escopo.launch { delay(minutos * 60_000L); player.pause(); cancelarTimer() }
    }

    fun desligarNoFimDaFaixa() {
        espera?.cancel(); timerFim = null; timerFimDaFaixa = true; player.pauseAtEndOfMediaItems = true
    }

    fun cancelarTimer() {
        // Quem chama pode ser a própria espera, então ela só é esquecida depois de o estado estar limpo
        timerFim = null; timerFimDaFaixa = false; player.pauseAtEndOfMediaItems = false
        espera?.cancel(); espera = null
    }

    // ---------- Ajustes de reprodução ----------

    fun aplicarAjustes() {
        if (!::player.isInitialized) return
        player.skipSilenceEnabled = Ajustes.ignorarSilencio
        player.playbackParameters = PlaybackParameters(Ajustes.velocidade, Ajustes.tom)
        lerGanho(atual)
    }

    /** ReplayGain da faixa, só para baixar o volume: o player não passa de 100%. */
    private fun lerGanho(f: Faixa?) {
        leituraGanho?.cancel()
        if (f == null || !Ajustes.normalizar || f.id < 0) { ganhoFaixa = 1f; return }
        leituraGanho = escopo.launch {
            val db = withContext(Dispatchers.IO) { Arquivos.etiquetas(app, f).ganhoDb }
            ganhoFaixa = if (db == null) 1f else min(1f, 10f.pow(db / 20f))
        }
    }

    /** O relógio só anda com a música tocando: pausado, o app não gasta bateria. */
    private fun ligarRelogio() {
        if (!player.isPlaying) { relogio?.cancel(); relogio = null; tique = player.currentPosition; return }
        // Com o aparelho dormindo a espera do temporizador atrasa; se ele venceu na pausa, não vale mais
        if (relogio == null) timerFim?.let { if (SystemClock.elapsedRealtime() >= it) cancelarTimer() }
        if (relogio?.isActive != true) relogio = escopo.launch { laco() }
    }

    /** A faixa conta como tocada depois de meio minuto, ou da metade se for curta. Pular não conta. */
    internal fun tempoParaContar(duracao: Long): Long = if (duracao > 0) min(30_000L, duracao / 2) else 30_000L

    private fun contar(passou: Long) {
        val f = atual ?: return
        if (contada || f.id < 0) return
        ouvido += passou
        if (ouvido >= tempoParaContar(player.duration.takeIf { it > 0 } ?: f.duracao)) { contada = true; Dados.contarTocada(f.id) }
    }

    /** Volume, fade entre faixas, a conta das mais tocadas e o tique das telas. */
    private suspend fun laco() {
        var ultimoTique = 0L
        var ultimoWidget = SystemClock.elapsedRealtime()
        var antes = ultimoWidget
        while (true) {
            var v = ganhoFaixa
            val fade = Ajustes.fade * 1000L
            if (fade > 0 && player.isPlaying) {
                val pos = player.currentPosition
                val dur = player.duration
                val entrada = (pos.toFloat() / fade).coerceIn(0f, 1f)
                val saida = if (dur > 0 && dur != C.TIME_UNSET) ((dur - pos).toFloat() / fade).coerceIn(0f, 1f) else 1f
                v *= min(entrada, saida).coerceAtLeast(0.02f)
            }
            if (player.volume != v) player.volume = v
            val agora = SystemClock.elapsedRealtime()
            if (player.isPlaying) contar(agora - antes)
            antes = agora
            if (player.isPlaying && agora - ultimoTique >= 250) { ultimoTique = agora; tique = player.currentPosition }
            if (agora - ultimoWidget >= 10_000) { ultimoWidget = agora; Widgets.andou(app) }
            delay(100)
        }
    }

    // ---------- Efeitos e saída do sistema ----------

    private fun abrirEfeitos(id: Int) {
        if (id == C.AUDIO_SESSION_ID_UNSET) return
        if (sessaoAudio != C.AUDIO_SESSION_ID_UNSET && sessaoAudio != id) app.sendBroadcast(efeitos(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION, sessaoAudio))
        sessaoAudio = id
        // Avisa o sistema da sessão de áudio: é assim que o SoundAlive do Galaxy (e outros) aplica os efeitos
        app.sendBroadcast(efeitos(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION, id))
    }

    private fun efeitos(acao: String, id: Int) = Intent(acao)
        .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, id)
        .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, app.packageName)
        .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)

    /** Pedido para abrir o painel de equalizador e efeitos do aparelho. */
    fun painelEfeitos(): Intent = efeitos(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL, sessaoAudio)

    fun temPainelEfeitos(ctx: Context) = painelEfeitos().resolveActivity(ctx.packageManager) != null

    /** O seletor de saída do sistema só abre por outro app a partir do Android 14. */
    val temPainelDeSaida: Boolean get() = Build.VERSION.SDK_INT >= 34

    /** Abre o seletor de saída de som do próprio sistema (alto-falante, fone, Bluetooth). */
    fun painelDeSaida(ctx: Context): Boolean = Build.VERSION.SDK_INT >= 34 && runCatching {
        // Dali em diante vale o que a pessoa escolher no sistema
        usarSaida(null)
        MediaRouter2.getInstance(ctx).showSystemOutputSwitcher()
    }.getOrDefault(false)

    /** Aparelho escolhido no app; nulo deixa o som onde o sistema mandar. */
    private var saidaPreferida: AudioDeviceInfo? = null

    /** Onde o som pode sair agora. */
    fun saidas(): List<AudioDeviceInfo> = app.getSystemService(AudioManager::class.java)
        .getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || it.type in EXTERNOS }
        .distinctBy { if (it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) "aqui" else it.productName.toString() + it.address }

    private fun saidaDoSistema(): AudioDeviceInfo? =
        if (Build.VERSION.SDK_INT >= 33) app.getSystemService(AudioManager::class.java)
            .getAudioDevicesForAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).build()).firstOrNull()
        // Antes do Android 13 o sistema não diz qual é, mas a música vai para o que estiver ligado ao telefone
        else saidas().let { l -> l.firstOrNull { it.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } ?: l.firstOrNull() }

    fun saidaAtual(): AudioDeviceInfo? = saidaPreferida ?: saidaDoSistema()

    /** O volume do sistema é o do aparelho dele: com outro escolhido no app, a barra mexeria no errado. */
    val volumeVale: Boolean get() = saidaPreferida == null

    fun usarSaida(d: AudioDeviceInfo?) {
        saidaPreferida = d?.takeIf { it.id != saidaDoSistema()?.id }
        player.setPreferredAudioDevice(saidaPreferida)
    }

    private val EXTERNOS = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_LINE_ANALOG,
    )

    private fun vigiarAparelhos() {
        app.getSystemService(AudioManager::class.java).registerAudioDeviceCallback(object : AudioDeviceCallback() {
            private var primeira = true
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                // A primeira chamada lista o que já estava ligado
                if (primeira) { primeira = false; return }
                val chegou = addedDevices.any { it.isSink && it.type in EXTERNOS }
                // Quem liga um fone espera ouvir nele, mesmo tendo escolhido o telefone antes
                if (chegou && saidaPreferida != null) usarSaida(null)
                if (Ajustes.externosIniciam && chegou && player.mediaItemCount > 0 && !player.isPlaying) {
                    player.prepare(); player.play()
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                if (removedDevices.any { it.id == saidaPreferida?.id }) usarSaida(null)
            }
        }, Handler(Looper.getMainLooper()))
    }

    // ---------- Fila guardada ----------

    private fun guardarFila() {
        guardar?.cancel()
        guardar = escopo.launch {
            delay(1500)
            val ids = fila.map { it.id }.filter { it >= 0 }
            // Um arquivo aberto por outro app não tem lugar na fila guardada: sozinho, deixa a de antes como estava
            if (ids.isEmpty() && fila.isNotEmpty()) return@launch
            val posicao = if ((fila.getOrNull(player.currentMediaItemIndex)?.id ?: -1) >= 0) player.currentPosition else 0
            val original = if (aleatorio) (ordemOriginal ?: fila).map { it.id }.filter { it >= 0 } else null
            Dados.guardarFila(if (ids.isEmpty()) null else FilaSalva(ids, fila.take(player.currentMediaItemIndex).count { it.id >= 0 }.coerceIn(0, ids.lastIndex), posicao, original))
            // Só agora a fila vazia vale para o widget, que na falta dela mostra a guardada
            if (ids.isEmpty()) Widgets.mudou(app)
        }
    }

    /** Ao abrir o app, volta a fila de antes, pausada, no mesmo ponto. */
    fun restaurar(porId: Map<Long, Faixa>) {
        if (player.mediaItemCount > 0) return
        val q = Dados.fila.value ?: return
        val fs = q.ids.mapNotNull { porId[it] }
        if (fs.isEmpty()) return
        registrar(fs)
        aleatorio = q.original != null
        ordemOriginal = q.original?.mapNotNull { porId[it] }
        val i = q.indice.coerceIn(0, fs.lastIndex)
        player.setMediaItems(fs.map(::item), i, if (fs.getOrNull(i)?.id == q.ids.getOrNull(q.indice)) q.posicao else 0)
        player.prepare()
    }

    private suspend fun doAparelho(): List<Faixa> = withContext(Dispatchers.IO) {
        if (app.checkSelfPermission(PERMISSAO_MUSICAS) != PackageManager.PERMISSION_GRANTED) return@withContext emptyList()
        runCatching { Biblioteca.carregar(app, if (Ajustes.ignorarCurtos) Ajustes.CURTO_MS else 0L, Ajustes.pastasExcluidas) }.getOrDefault(emptyList())
    }

    /** Deixa a fila pronta com o app fechado, para o widget. Diz se há o que tocar. */
    suspend fun prontificar(): Boolean {
        if (player.mediaItemCount == 0 && Dados.fila.value != null) { val fs = doAparelho(); Dados.conferir(app, fs); restaurar(fs.associateBy { it.id }) }
        return player.mediaItemCount > 0
    }

    /** A faixa em que a pessoa parou, sem mexer no player. */
    suspend fun ultimaFaixa(): Faixa? {
        fun id() = Dados.fila.value?.let { it.ids.getOrNull(it.indice) }
        registro[id() ?: return null]?.let { return it }
        // Num aparelho novo, conferir pode trocar o número da faixa guardada
        val fs = doAparelho().also { Dados.conferir(app, it) }
        return id()?.let { i -> fs.firstOrNull { it.id == i } }
    }

    fun posicaoGuardada(): Long = Dados.fila.value?.posicao ?: 0L

    /** Atualiza a fila depois de a biblioteca mudar: faixas excluídas saem. */
    fun biblioteca(porId: Map<Long, Faixa>) {
        porId.values.forEach { if (it.id in registro) registro[it.id] = it }
        for (k in fila.lastIndex downTo 0) if (fila[k].id >= 0 && fila[k].id !in porId) player.removeMediaItem(k)
    }
}
