// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.Manifest
import android.media.AudioDeviceInfo
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.CurvaEq
import com.music.yrrc.player.Equalizacao
import com.music.yrrc.player.Motor
import com.music.yrrc.player.PartesDoPlayer
import java.nio.ByteBuffer
import kotlin.math.log10
import kotlin.math.sqrt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** O equalizador do app e a escolha de saída, com o player de verdade. */
@RunWith(AndroidJUnit4::class)
class EqualizadorTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private lateinit var tela: ActivityScenario<MainActivity>
    private lateinit var fs: List<Faixa>

    private fun <T> main(f: () -> T): T { var r: Any? = null; inst.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }

    @Before fun abre() {
        Amostras.instalar(ctx); tela = Amostras.abrirTela()
        fs = Biblioteca.carregar(ctx, 30_000, emptySet()).filter { it.pasta == Amostras.PASTA }
        main { Equalizacao.zerar(); Equalizacao.ligar(false) }
    }

    @After fun fecha() { main { Equalizacao.zerar(); Equalizacao.ligar(false); Motor.limparFila() }; tela.close() }

    /** Guarda a força do som que sai do equalizador nas primeiras amostras da faixa. */
    @OptIn(UnstableApi::class)
    private class Medidor(private val ate: Int) : BaseAudioProcessor() {
        private var soma = 0.0
        @Volatile var lidas = 0
        val pronto get() = lidas >= ate
        val db get() = 10 * log10(soma / lidas)
        override fun onConfigure(f: AudioProcessor.AudioFormat) = f
        override fun queueInput(x: ByteBuffer) {
            val y = replaceOutputBuffer(x.remaining())
            while (x.remaining() >= 2) { val v = x.short; if (lidas < ate) { soma += v.toDouble() * v; lidas++ }; y.putShort(v) }
            y.flip()
        }
    }

    @OptIn(UnstableApi::class)
    private fun forca(f: Faixa): Double {
        val m = Medidor(120_000)
        val p = main { ExoPlayer.Builder(ctx, PartesDoPlayer(ctx, m)).build().apply { setMediaItem(Motor.item(f)); prepare(); play() } }
        val fim = System.currentTimeMillis() + 60_000
        while (!m.pronto) { check(System.currentTimeMillis() < fim) { "Sem som de ${f.titulo}: ${main { p.playerError }}" }; Thread.sleep(50) }
        main { p.release() }
        return m.db
    }

    @Test fun oSomDoPlayerPassaPeloEqualizador() {
        // Um de cada formato, inclusive o FLAC de 24 bits
        for (f in fs.distinctBy { it.mime }) {
            val normal = forca(f)
            main { Equalizacao.mudarPre(-6f) }
            assertEquals("${f.mime} 6 dB abaixo", normal - 6, forca(f), 0.2)
            main { Equalizacao.mudarPre(0f); Equalizacao.ligar(false) }
            assertEquals("${f.mime} desligado", normal, forca(f), 0.01)
        }
    }

    @Test fun ajustesFicamGuardados() {
        main { Equalizacao.usar(CurvaEq.Rock); Equalizacao.nivel(2, 7.5f); Equalizacao.mudarPre(-2f); Equalizacao.mudarProteger(false) }
        val feita = main { Equalizacao.niveis.toList() }
        main { Equalizacao.usar(CurvaEq.Jazz); Equalizacao.abrir() }
        assertEquals(CurvaEq.Jazz, main { Equalizacao.curva })
        assertEquals(CurvaEq.Jazz.bandas.toList(), main { Equalizacao.niveis.toList() })
        assertEquals(-2f, main { Equalizacao.pre }); assertFalse(main { Equalizacao.proteger }); assertTrue(main { Equalizacao.ligado })
        main { Equalizacao.usarMinha() }
        assertNull(main { Equalizacao.curva }); assertEquals(feita, main { Equalizacao.niveis.toList() })
        main { Equalizacao.mudarProteger(true) }
    }

    @Test fun saidaDeSom() {
        val s = main { Motor.saidas() }
        assertTrue(s.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER })
        main { Motor.usarSaida(s.first()) }
        assertEquals(s.first().type, main { Motor.saidaAtual()?.type })
        main { Motor.usarSaida(null) }
        assertTrue(main { Motor.volumeVale })
    }
}
