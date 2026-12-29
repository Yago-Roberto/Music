// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.ContentUris
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MotorTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(*Amostras.PERMISSOES)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private lateinit var fs: List<Faixa>
    private lateinit var tela: ActivityScenario<MainActivity>

    private fun <T> main(f: () -> T): T { var r: Any? = null; inst.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }

    private fun espera(msg: String, ms: Long = 60_000, cond: () -> Boolean) {
        val fim = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < fim) { if (main(cond)) return; Thread.sleep(100) }
        error("Esperei demais: $msg")
    }

    @Before fun prepara() {
        Amostras.instalar(ctx)
        tela = Amostras.abrirTela()
        fs = Biblioteca.carregar(ctx, 30_000, emptySet()).filter { it.pasta == Amostras.PASTA }.sortedBy { it.titulo }
        main { Ajustes.mudarSemDuplicadas(true); Ajustes.mudarTocarListaInteira(true); Motor.limparFila(); if (Motor.aleatorio) Motor.alternarAleatorio() }
    }

    @After fun para() { main { Motor.player.pause(); Motor.limparFila() }; tela.close() }

    @Test fun tocaEAvanca() {
        main { Motor.tocar(fs, 0, "Teste") }
        espera("tocar") { Motor.tocando && Motor.player.currentPosition > 400 }
        assertEquals(fs[0].id, main { Motor.atual?.id })
        main { Motor.proxima() }
        espera("próxima") { Motor.indice == 1 }
        main { Motor.ir(5_000) }
        espera("buscar") { Motor.player.currentPosition >= 5_000 }
        main { Motor.anterior() }
        espera("voltar ao começo") { Motor.indice == 1 && Motor.player.currentPosition < 3_000 }
        main { Motor.alternarPlay() }
        espera("pausar") { !Motor.tocando }
    }

    @Test fun filaSemDuplicadas() {
        main { Motor.tocar(fs.take(3), 0, "Teste") }
        espera("fila") { Motor.fila.size == 3 }
        assertEquals(1, main { Motor.adicionarAFila(fs.subList(2, 4)) })
        assertEquals(4, main { Motor.fila.size })
        main { Motor.aSeguir(listOf(fs[3])) }
        assertEquals(listOf(fs[0], fs[3], fs[1], fs[2]).map { it.id }, main { Motor.fila.map { it.id } })
        main { Motor.mover(3, 1) }
        assertEquals(listOf(fs[0], fs[2], fs[3], fs[1]).map { it.id }, main { Motor.fila.map { it.id } })
        main { Motor.remover(2) }
        assertEquals(3, main { Motor.fila.size })
    }

    @Test fun aleatorioMantemAAtualEVolta() {
        main { Motor.tocar(fs, 2, "Teste") }
        espera("fila") { Motor.fila.size == fs.size }
        main { Motor.alternarAleatorio() }
        assertTrue(main { Motor.aleatorio })
        assertEquals(fs[2].id, main { Motor.atual?.id })
        assertEquals(0, main { Motor.indice })
        assertEquals(fs.map { it.id }.toSet(), main { Motor.fila.map { it.id }.toSet() })
        main { Motor.alternarAleatorio() }
        assertFalse(main { Motor.aleatorio })
        assertEquals(fs.map { it.id }, main { Motor.fila.map { it.id } })
        assertEquals(fs[2].id, main { Motor.atual?.id })
    }

    @Test fun repeticaoETemporizador() {
        main { Motor.tocar(fs.take(2), 0, "Teste") }
        main { Motor.alternarRepeticao() }
        assertEquals(Player.REPEAT_MODE_ALL, main { Motor.player.repeatMode })
        main { Motor.alternarRepeticao() }
        assertEquals(Player.REPEAT_MODE_ONE, main { Motor.player.repeatMode })
        main { Motor.alternarRepeticao() }
        assertEquals(Player.REPEAT_MODE_OFF, main { Motor.player.repeatMode })
        main { Motor.desligarNoFimDaFaixa() }
        assertTrue(main { Motor.player.pauseAtEndOfMediaItems })
        main { Motor.desligarEm(15) }
        assertFalse(main { Motor.player.pauseAtEndOfMediaItems })
        assertTrue(main { Motor.timerFim != null })
        main { Motor.cancelarTimer() }
        assertEquals(null, main { Motor.timerFim })
    }

    @Test fun temporizadorPausa() {
        main { Motor.tocar(fs, 0, "Teste"); Motor.desligarEm(0) }
        espera("temporizador") { !Motor.player.playWhenReady && Motor.timerFim == null }
    }

    /** O volume é o da faixa que começou, e não o da que saiu. */
    @Test fun replayGainDaFaixaCerta() {
        val com = fs.first { it.titulo == "Ó Abre Alas" }  // -3,2 dB na etiqueta
        val sem = fs.first { it.titulo == "Odeon" }
        main { Ajustes.mudarNormalizar(true); Motor.tocar(listOf(com, sem, com), 0, "Teste") }
        espera("ganho da primeira") { abs(Motor.ganhoFaixa - 0.692f) < 0.01f }
        main { Motor.irPara(1) }
        espera("ganho da segunda") { Motor.atual?.id == sem.id && Motor.ganhoFaixa == 1f }
        main { Motor.irPara(2) }
        espera("ganho da terceira") { abs(Motor.ganhoFaixa - 0.692f) < 0.01f }
    }

    /** Um arquivo que não abre não prende a fila, e uma fila só deles para. */
    @Test fun pulaOArquivoQueNaoAbre() {
        fun ruim(id: Long) = fs[0].copy(id = id, uri = ContentUris.withAppendedId(Biblioteca.colecao, id))
        main { Motor.tocar(listOf(ruim(999_999_991), ruim(999_999_992), fs[1]), 0, "Teste") }
        espera("pular") { Motor.tocando && Motor.atual?.id == fs[1].id && Motor.player.currentPosition > 200 }
        main { Motor.tocar(listOf(ruim(999_999_991), ruim(999_999_992)), 0, "Teste") }
        espera("parar") { !Motor.player.playWhenReady && Motor.indice == 1 }
    }

    /** Pular várias faixas não enche as mais tocadas; ouvir metade de uma curta conta uma vez. */
    @Test fun contaSoOQueFoiOuvido() {
        val antes = main { fs.associate { it.id to (Dados.tocadas[it.id] ?: 0) } }
        main { Motor.tocar(fs, 0, "Teste") }
        for (i in 1..3) { espera("tocar $i") { Motor.tocando && Motor.player.isPlaying && Motor.indice == i - 1 }; main { Motor.proxima() } }
        espera("ouvir metade") { (Dados.tocadas[fs[3].id] ?: 0) == antes.getValue(fs[3].id) + 1 }
        for (f in fs.take(3)) assertEquals(f.titulo, antes[f.id], main { Dados.tocadas[f.id] ?: 0 })
    }

    @Test fun relogioSoAndaTocando() {
        main { Motor.tocar(fs, 0, "Teste") }
        espera("tique") { Motor.tique > 500 }
        main { Motor.alternarPlay() }
        espera("pausar") { !Motor.tocando }
        val parado = main { Motor.tique }
        Thread.sleep(1_000)
        assertEquals(parado, main { Motor.tique })
        main { Motor.alternarPlay() }
        espera("voltar a andar") { Motor.tique > parado }
    }

    @Test fun velocidade() {
        main { Ajustes.mudarVelocidade(1.25f, 1f); Motor.aplicarAjustes() }
        assertEquals(1.25f, main { Motor.player.playbackParameters.speed }, 0.001f)
        main { Ajustes.mudarVelocidade(1f, 1f); Motor.aplicarAjustes() }
    }
}
