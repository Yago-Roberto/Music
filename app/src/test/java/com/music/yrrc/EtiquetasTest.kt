// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import com.music.yrrc.data.LeitorEtiquetas
import com.music.yrrc.data.LeitorLrc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Arquivos de um segundo gerados por scripts/amostras.py com o ffmpeg. */
class EtiquetasTest {
    private fun ler(nome: String) = javaClass.getResourceAsStream("/etiquetas/$nome")!!.use { LeitorEtiquetas.ler(it) }

    private fun confereLetra(nome: String) {
        val e = ler(nome)
        val l = LeitorLrc.ler(e.letra ?: error("$nome sem letra"))!!
        assertTrue(nome, l.sincronizada)
        assertEquals(nome, listOf("Linha de teste", "Segunda linha"), l.linhas.map { it.texto })
        assertEquals(nome, listOf(500L, 1000L), l.linhas.map { it.inicio })
    }

    @Test fun mp3Id3v23() {
        confereLetra("uslt_v23.mp3")
        assertEquals(-6.5f, ler("uslt_v23.mp3").ganhoDb!!, 0.001f)
    }

    @Test fun mp3Id3v24() = confereLetra("uslt_v24.mp3")

    /** Letra no campo próprio do ID3 (USLT), como gravam os editores de etiqueta. */
    @Test fun mp3Uslt() {
        for ((versao, cod, cs) in listOf(Triple(3, 1, Charsets.UTF_16), Triple(4, 3, Charsets.UTF_8), Triple(3, 0, Charsets.ISO_8859_1))) {
            val corpo = byteArrayOf(cod.toByte()) + "por".toByteArray() + "".toByteArray(cs) + ByteArray(if (cod == 1) 2 else 1) +
                "[00:00.50]Não é só\n[00:01.00]Fim".toByteArray(cs)
            val quadro = "USLT".toByteArray() + byteArrayOf(0, 0, 0, corpo.size.toByte(), 0, 0) + corpo
            assertTrue(corpo.size < 128)
            val arq = "ID3".toByteArray() + byteArrayOf(versao.toByte(), 0, 0, 0, 0, (quadro.size shr 7).toByte(), (quadro.size and 0x7f).toByte()) + quadro
            val l = LeitorLrc.ler(LeitorEtiquetas.ler(arq.inputStream()).letra ?: error("sem letra na versão $versao, codificação $cod"))!!
            assertEquals(listOf("Não é só", "Fim"), l.linhas.map { it.texto })
        }
    }

    @Test fun flac() {
        confereLetra("comentarios.flac")
        val e = ler("comentarios.flac")
        assertEquals(1.5f, e.ganhoDb!!, 0.001f)
        assertNotNull(e.taxa)
        assertEquals(16, e.bits)
    }

    @Test fun oggVorbis() = confereLetra("comentarios.ogg")

    @Test fun opus() = confereLetra("comentarios.opus")

    @Test fun semLetra() {
        val e = ler("sem_letra.mp3")
        assertNull(e.letra)
        assertNull(e.ganhoDb)
    }

    @Test fun ganho() {
        assertEquals(-3.2f, LeitorEtiquetas.ganho("-3.20 dB")!!, 0.001f)
        assertEquals(2.0f, LeitorEtiquetas.ganho("+2,0 dB")!!, 0.001f)
        assertNull(LeitorEtiquetas.ganho("nada"))
    }
}
