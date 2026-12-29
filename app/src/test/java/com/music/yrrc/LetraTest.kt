// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import com.music.yrrc.data.LeitorLrc
import com.music.yrrc.data.textoLrc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LetraTest {
    @Test fun lrcSimples() {
        val l = LeitorLrc.ler("[ar:Alguém]\n[00:01.50]Primeira\n[00:03.20]Segunda\n\n[01:02.345]Terceira")!!
        assertTrue(l.sincronizada)
        assertFalse(l.porPalavra)
        assertEquals(listOf(1500L, 3200L, 62345L), l.linhas.map { it.inicio })
        assertEquals("Segunda", l.linhas[1].texto)
        assertEquals(-1, l.linhaEm(1000))
        assertEquals(0, l.linhaEm(1500))
        assertEquals(1, l.linhaEm(60_000))
        assertEquals(2, l.linhaEm(99_000))
        assertEquals("LRC embutida", l.selo)
    }

    @Test fun variosTemposNaMesmaLinha() {
        val l = LeitorLrc.ler("[00:10.00][00:30.00]Refrão\n[00:20.00]Verso")!!
        assertEquals(listOf("Refrão", "Verso", "Refrão"), l.linhas.map { it.texto })
        assertEquals(listOf(10_000L, 20_000L, 30_000L), l.linhas.map { it.inicio })
    }

    @Test fun porPalavra() {
        val l = LeitorLrc.ler("[00:02.00]<00:02.00>Ó <00:03.07>abre <00:04.13>alas\n[00:06.00]<00:06.00>Que <00:06.80>eu")!!
        assertTrue(l.porPalavra)
        assertEquals("Ó abre alas", l.linhas[0].texto)
        assertEquals(listOf(2000L, 3070L, 4130L), l.linhas[0].palavras.map { it.inicio })
        assertEquals(listOf("Ó", "abre", "alas"), l.linhas[0].palavras.map { it.texto })
        assertEquals("LRC embutida · palavra", l.selo)
    }

    @Test fun ajuste() {
        val l = LeitorLrc.ler("[offset:+500]\n[00:01.00]A\n[00:00.20]B")!!
        assertEquals(listOf(0L, 500L), l.linhas.map { it.inicio })
        assertEquals(listOf("B", "A"), l.linhas.map { it.texto })
    }

    /** Arquivos .lrc antigos vêm na codificação do Windows; outros, com a marca de ordem de bytes no começo. */
    @Test fun codificacoes() {
        val t = "[00:01.00]Ó abre alas, coração\n[00:03.00]Que eu quero passar"
        for ((nome, b) in listOf(
            "utf-8" to t.toByteArray(), "windows" to t.toByteArray(charset("windows-1252")),
            "utf-8 com marca" to "\uFEFF$t".toByteArray(), "utf-16" to "\uFEFF$t".toByteArray(Charsets.UTF_16LE), "utf-16 be" to "\uFEFF$t".toByteArray(Charsets.UTF_16BE),
        )) {
            val l = LeitorLrc.ler(textoLrc(b))!!
            assertEquals(nome, listOf("Ó abre alas, coração", "Que eu quero passar"), l.linhas.map { it.texto })
            assertEquals(nome, listOf(1000L, 3000L), l.linhas.map { it.inicio })
        }
    }

    @Test fun semTempo() {
        val l = LeitorLrc.ler("\nLinha um\nLinha dois\n\n")!!
        assertFalse(l.sincronizada)
        assertEquals(listOf("Linha um", "Linha dois"), l.linhas.map { it.texto })
        assertEquals(-1, l.linhaEm(5000))
    }

    @Test fun semTempoIgnoraOCabecalho() {
        val l = LeitorLrc.ler("[ar:Alguém]\n[ti: Uma]\n\n[Refrão]\nLinha um")!!
        assertEquals(listOf("[Refrão]", "Linha um"), l.linhas.map { it.texto })
    }

    @Test fun vazio() {
        assertNull(LeitorLrc.ler("  \n "))
        assertNull(LeitorLrc.ler("[ar:x]\n[ti:y]\n"))
    }
}
