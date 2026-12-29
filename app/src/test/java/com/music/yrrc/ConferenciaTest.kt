// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import com.music.yrrc.data.conferirNumeros
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** As playlists, favoritas e letras em outro aparelho, onde o Android dá outros números às mesmas músicas. */
class ConferenciaTest {
    private val guardados = mapOf(1L to "Music/a.mp3", 2L to "Music/b.mp3", 3L to "Music/c.mp3")

    @Test fun mesmoAparelhoNaoTroca() {
        // A 3 saiu da biblioteca (pasta desmarcada, por exemplo): o número e o endereço continuam guardados
        val r = conferirNumeros(setOf(1, 2, 3), emptyMap<Long, String>() + (3L to "Music/c.mp3"), mapOf(1L to "Music/a.mp3", 2L to "Music/b.mp3"), outroBanco = false)
        assertTrue(r.troca.isEmpty())
        assertEquals(guardados, r.enderecos)
    }

    @Test fun outroAparelhoReencontraPeloEndereco() {
        // Os números 1 e 2 existem no aparelho novo, mas são de outras músicas
        val nova = mapOf(1L to "Music/b.mp3", 2L to "Music/outra.mp3", 7L to "Music/a.mp3", 8L to "Download/c.mp3")
        val r = conferirNumeros(setOf(1, 2, 3), guardados, nova, outroBanco = true)
        assertEquals(mapOf(1L to 7L, 2L to 1L, 3L to 8L), r.troca)
        assertEquals(mapOf(7L to "Music/a.mp3", 1L to "Music/b.mp3", 8L to "Download/c.mp3"), r.enderecos)
    }

    @Test fun quemNaoChegouEsperaEVolta() {
        val r = conferirNumeros(setOf(1, 2), guardados, mapOf(1L to "Music/outra.mp3", 9L to "Music/b.mp3"), outroBanco = true)
        val pendente = r.troca.getValue(1)
        assertTrue("$pendente", pendente < 0)
        assertEquals("Music/a.mp3", r.enderecos[pendente])
        // Depois de copiar o arquivo, já no mesmo aparelho
        val depois = conferirNumeros(setOf(pendente, 9), r.enderecos, mapOf(1L to "Music/outra.mp3", 9L to "Music/b.mp3", 12L to "Music/a.mp3"), outroBanco = false)
        assertEquals(mapOf(pendente to 12L), depois.troca)
    }

    @Test fun nomeRepetidoEmDuasPastasNaoEAdivinhado() {
        val r = conferirNumeros(setOf(1), guardados, mapOf(4L to "A/a.mp3", 5L to "B/a.mp3"), outroBanco = true)
        assertTrue(r.troca.getValue(1) < 0)
    }

    @Test fun pendentesNaoRepetemNumero() {
        val a = conferirNumeros(setOf(1, 2), guardados, mapOf(9L to "Music/x.mp3"), outroBanco = true)
        val b = conferirNumeros(a.troca.values.toSet() + 9L, a.enderecos + (9L to "Music/x.mp3"), mapOf(30L to "Music/z.mp3"), outroBanco = true)
        assertEquals(3, (a.troca.values + b.troca.values).toSet().size)
    }
}
