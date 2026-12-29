// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.music.yrrc.data.Ajustes
import java.nio.ByteBuffer

/** Curvas prontas, em dB, de 31 Hz a 16 kHz. */
enum class CurvaEq(val rotulo: String, vararg val bandas: Float) {
    Plano("Plano", 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    Graves("Graves", 6f, 5.5f, 4.5f, 2.5f, 0.5f, 0f, 0f, 0f, 0f, 0f),
    Agudos("Agudos", 0f, 0f, 0f, 0f, 0f, 0.5f, 2f, 4f, 5f, 5.5f),
    Voz("Voz", -3f, -2.5f, -1.5f, 0.5f, 2.5f, 3.5f, 3.5f, 2.5f, 0.5f, -1f),
    Rock("Rock", 4.5f, 3.5f, 2f, 0f, -1.5f, -0.5f, 1.5f, 3f, 4f, 4f),
    Pop("Pop", -1f, 0f, 1.5f, 2.5f, 3f, 2.5f, 1f, 0f, -0.5f, -1f),
    Eletronica("Eletrônica", 5f, 4.5f, 2f, 0f, -1.5f, 0f, 1f, 2f, 3.5f, 4.5f),
    Jazz("Jazz", 3f, 2.5f, 1f, 1.5f, -1f, -1f, 0f, 1.5f, 2.5f, 3f),
    Classica("Clássica", 3f, 2.5f, 1.5f, 0.5f, -0.5f, -0.5f, 0f, 1.5f, 2.5f, 3f),
    Acustico("Acústico", 3f, 2.5f, 2f, 0.5f, 1f, 1f, 2f, 2.5f, 2f, 1.5f),
}

/** Equalizador do próprio app: ele mesmo processa o som, então funciona igual em qualquer aparelho. */
object Equalizacao {
    val FAIXA = -FiltroEq.LIMITE..FiltroEq.LIMITE

    var ligado by mutableStateOf(false); private set
    /** Curva pronta em uso; nula quando a pessoa fez a dela. */
    var curva by mutableStateOf<CurvaEq?>(CurvaEq.Plano); private set
    val niveis = mutableStateListOf<Float>().apply { addAll(CurvaEq.Plano.bandas.toList()) }
    var pre by mutableFloatStateOf(0f); private set
    var proteger by mutableStateOf(true); private set
    /** A última curva que a pessoa fez, para voltar a ela depois de experimentar as prontas. */
    var minha by mutableStateOf<List<Float>?>(null); private set

    /** Lido a cada pedaço de som, na thread do áudio. */
    @Volatile var ajuste: AjusteEq = AjusteEq.NEUTRO; private set

    /** Formato guardado: "ligado|curva|pré|proteger|níveis da pessoa". */
    fun abrir() {
        val p = Ajustes.equalizador?.split('|') ?: return
        ligado = p.getOrNull(0) == "1"
        minha = p.getOrNull(4)?.split(',')?.mapNotNull { it.toFloatOrNull()?.coerceIn(FAIXA) }?.takeIf { it.size == niveis.size }
        curva = CurvaEq.entries.firstOrNull { it.name == p.getOrNull(1) } ?: if (minha == null) CurvaEq.Plano else null
        pre = p.getOrNull(2)?.toFloatOrNull()?.coerceIn(FAIXA) ?: 0f
        proteger = p.getOrNull(3) != "0"
        por(curva?.bandas?.toList() ?: minha!!)
        valer()
    }

    private fun por(v: List<Float>) = v.forEachIndexed { i, x -> niveis[i] = x }
    private fun valer() { ajuste = if (ligado) AjusteEq.de(niveis, pre, proteger) else AjusteEq.NEUTRO }

    private fun mudou() {
        valer()
        Ajustes.mudarEqualizador("${if (ligado) 1 else 0}|${curva?.name.orEmpty()}|$pre|${if (proteger) 1 else 0}|${minha?.joinToString(",").orEmpty()}")
    }

    fun ligar(v: Boolean) { ligado = v; mudou() }
    fun usar(c: CurvaEq) { curva = c; por(c.bandas.toList()); ligado = true; mudou() }
    fun usarMinha() { val m = minha ?: return; curva = null; por(m); ligado = true; mudou() }
    fun nivel(banda: Int, db: Float) { niveis[banda] = db.coerceIn(FAIXA); curva = null; minha = niveis.toList(); ligado = true; mudou() }
    fun mudarPre(db: Float) { pre = db.coerceIn(FAIXA); ligado = true; mudou() }
    fun mudarProteger(v: Boolean) { proteger = v; mudou() }
    fun zerar() { curva = CurvaEq.Plano; por(CurvaEq.Plano.bandas.toList()); pre = 0f; mudou() }
}

/** Liga o [FiltroEq] no caminho do som do player. */
@OptIn(UnstableApi::class)
class ProcessadorEq : BaseAudioProcessor() {
    private var filtro: FiltroEq? = null

    // O player já entrega 16 bits aqui
    override fun onConfigure(formato: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (formato.encoding == C.ENCODING_PCM_16BIT) formato else AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(entrada: ByteBuffer) {
        val f = filtro ?: FiltroEq(inputAudioFormat.sampleRate, inputAudioFormat.channelCount, Equalizacao.ajuste).also { filtro = it }
        val saida = replaceOutputBuffer(entrada.remaining())
        f.processar(entrada, saida, Equalizacao.ajuste)
        saida.flip()
    }

    override fun onFlush(dados: AudioProcessor.StreamMetadata) { filtro = null }
    override fun onReset() { filtro = null }
}

/** Partes do player, com o equalizador do app no caminho do som e, nos testes, um medidor [depois] dele. */
@OptIn(UnstableApi::class)
class PartesDoPlayer(ctx: Context, private vararg val depois: AudioProcessor) : DefaultRenderersFactory(ctx) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
        DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
            .setAudioProcessors(arrayOf(ProcessadorEq(), *depois))
            .build()
}
