// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import com.music.yrrc.player.AjusteEq
import com.music.yrrc.player.CurvaEq
import com.music.yrrc.player.FiltroEq
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltroEqTest {
    private val taxa = 44_100

    private fun so(banda: Int, db: Float) = FloatArray(10).also { it[banda] = db }

    /** Um segundo de tom em estéreo; o canal da direita fica mudo. */
    private fun tom(hz: Double, amp: Double, taxa: Int = this.taxa) = ShortArray(taxa * 2) { if (it % 2 == 0) (amp * sin(2 * PI * hz * (it / 2) / taxa)).toInt().toShort() else 0 }

    private fun passar(f: FiltroEq, x: ShortArray, a: AjusteEq): ShortArray {
        val de = ByteBuffer.allocateDirect(x.size * 2).order(ByteOrder.nativeOrder()); de.asShortBuffer().put(x)
        val para = ByteBuffer.allocateDirect(x.size * 2).order(ByteOrder.nativeOrder())
        f.processar(de, para, a)
        assertEquals("leu tudo", 0, de.remaining())
        para.flip()
        return ShortArray(x.size).also { para.asShortBuffer().get(it) }
    }

    /** Ganho em dB na segunda metade, com o filtro já assentado. */
    private fun db(de: ShortArray, para: ShortArray): Double {
        fun rms(s: ShortArray): Double { var t = 0.0; for (i in s.size / 2 until s.size step 2) t += s[i].toDouble() * s[i]; return sqrt(t) }
        return 20 * log10(rms(para) / rms(de))
    }

    @Test fun neutroNaoMexeEmNada() {
        val x = tom(440.0, 20_000.0)
        assertArrayEquals(x, passar(FiltroEq(taxa, 2, AjusteEq.NEUTRO), x, AjusteEq.NEUTRO))
    }

    @Test fun cadaBandaDaOGanhoPedido() {
        for ((b, hz) in FiltroEq.FREQUENCIAS.withIndex()) for (g in listOf(-12f, -4f, 6f, 12f)) {
            val a = AjusteEq(so(b, g), 0f)
            val x = tom(hz.toDouble(), 4000.0)
            assertEquals("$hz Hz com $g dB", g.toDouble(), db(x, passar(FiltroEq(taxa, 2, a), x, a)), 0.3)
        }
    }

    @Test fun oSomBateComACurvaCalculada() {
        val a = AjusteEq(CurvaEq.Rock.bandas, 0f)
        for (hz in listOf(45.0, 180.0, 700.0, 3000.0, 6000.0)) {
            val x = tom(hz, 4000.0)
            assertEquals("$hz Hz", FiltroEq.resposta(a.bandas, hz, taxa).toDouble(), db(x, passar(FiltroEq(taxa, 2, a), x, a)), 0.2)
        }
    }

    @Test fun longeDaBandaQuaseNaoMuda() {
        val a = AjusteEq(so(1, 12f), 0f)
        val x = tom(4000.0, 4000.0)
        assertEquals(0.0, db(x, passar(FiltroEq(taxa, 2, a), x, a)), 0.2)
    }

    @Test fun canaisNaoSeMisturam() {
        val a = AjusteEq(CurvaEq.Graves.bandas, 0f)
        val y = passar(FiltroEq(taxa, 2, a), tom(60.0, 9000.0), a)
        assertTrue((1 until y.size step 2).all { y[it].toInt() == 0 })
    }

    @Test fun protegidoNaoEstoura() {
        for (c in CurvaEq.entries) for (pre in listOf(-6f, 0f, 9f)) {
            val a = AjusteEq.de(c.bandas.toList(), pre, true)
            assertTrue("${c.rotulo} com $pre", (0..300).all { FiltroEq.resposta(a.bandas, 20.0 * Math.pow(1000.0, it / 300.0)) + a.pre < 0.1f })
        }
        assertEquals("cortar não precisa de proteção", 0f, AjusteEq.de(so(3, -6f).toList(), 0f, true).pre, 0.05f)
        val a = AjusteEq.de(List(10) { 12f }, 0f, true)
        val y = passar(FiltroEq(taxa, 2, a), tom(1000.0, 32_000.0), a)
        assertTrue(y.all { abs(it.toInt()) < 32_767 })
    }

    @Test fun mudarNoMeioNaoEstalaEChegaAoValor() {
        val alvo = AjusteEq(so(5, 12f), -12f)
        val x = tom(1000.0, 8000.0)
        val y = passar(FiltroEq(taxa, 2, AjusteEq.NEUTRO), x, alvo)
        // O maior salto entre amostras vizinhas não passa do que o próprio tom teria no volume mais alto
        val maior = (2 until y.size step 2).maxOf { abs(y[it] - y[it - 2]) }
        assertTrue("salto $maior", maior < 8000 * 2 * PI * 1000 / taxa * 1.15)
        assertEquals(0.0, db(x, y), 0.3)
        // E desligar volta ao original
        val f = FiltroEq(taxa, 2, alvo)
        passar(f, x, AjusteEq.NEUTRO)
        assertArrayEquals(x, passar(f, x, AjusteEq.NEUTRO))
    }

    @Test fun taxaBaixaFuncionaSemAsBandasAltas() {
        val a = AjusteEq(FloatArray(10) { 6f }, 0f)
        for (t in listOf(8000, 22_050, 96_000, 192_000)) {
            val x = tom(500.0, 3000.0, t)
            val g = db(x, passar(FiltroEq(t, 2, a), x, a))
            assertTrue("$t Hz: $g", g > 5 && g < 13)
        }
    }

    @Test fun curvasProntasCabemNaFaixa() {
        for (c in CurvaEq.entries) { assertEquals(c.rotulo, 10, c.bandas.size); assertTrue(c.bandas.all { abs(it) <= FiltroEq.LIMITE }) }
    }
}
