// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** Uma palavra da letra com o instante em que começa, em milissegundos. */
data class Palavra(val inicio: Long, val texto: String)

/** Uma linha da letra. Sem sincronização, [inicio] fica em -1. */
data class LinhaLetra(val inicio: Long, val texto: String, val palavras: List<Palavra> = emptyList())

/** De onde a letra veio, para o selo da tela de letra e para os detalhes da faixa. */
enum class OrigemLetra(val rotulo: String) {
    Embutida("Embutida"), Arquivo("Arquivo .lrc"), Editada("Editada no app")
}

data class Letra(val linhas: List<LinhaLetra>, val sincronizada: Boolean, val origem: OrigemLetra = OrigemLetra.Embutida) {
    /** Tem tempo para cada palavra (LRC estendido, o formato do karaokê). */
    val porPalavra: Boolean get() = sincronizada && linhas.any { it.palavras.size > 1 }

    /** Linha que está tocando no instante [ms], ou -1 antes da primeira. */
    fun linhaEm(ms: Long): Int {
        if (!sincronizada) return -1
        var r = -1
        for (i in linhas.indices) if (linhas[i].inicio <= ms) r = i else break
        return r
    }

    /** Selo curto: "LRC embutida · palavra", "Arquivo .lrc", "Sem sincronização". */
    val selo: String get() = buildString {
        append(when (origem) {
            OrigemLetra.Embutida -> if (sincronizada) "LRC embutida" else "Letra embutida"
            OrigemLetra.Arquivo -> "Arquivo .lrc"
            OrigemLetra.Editada -> "Editada no app"
        })
        if (porPalavra) append(" · palavra") else if (!sincronizada) append(" · sem tempo")
    }

    /** Descrição longa, para os detalhes da faixa. */
    val descricao: String get() = origem.rotulo + ", " + when {
        porPalavra -> "sincronizada por palavra (LRC)"
        sincronizada -> "sincronizada (LRC)"
        else -> "sem sincronização"
    }
}

/** Texto de um arquivo .lrc. Os mais antigos vêm na codificação do Windows, que não é UTF-8. */
fun textoLrc(b: ByteArray): String {
    fun comeca(vararg s: Int) = b.size >= s.size && s.indices.all { b[it] == s[it].toByte() }
    return when {
        comeca(0xFF, 0xFE) -> String(b, 2, b.size - 2, Charsets.UTF_16LE)
        comeca(0xFE, 0xFF) -> String(b, 2, b.size - 2, Charsets.UTF_16BE)
        else -> try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(b)).toString()
        } catch (_: CharacterCodingException) { String(b, charset("windows-1252")) }
    }
}

/**
 * Leitor de LRC, com as extensões mais usadas: vários tempos numa linha, `[offset:]` e o tempo de
 * cada palavra entre `<>`. Texto sem nenhum tempo vira letra sem sincronização.
 */
object LeitorLrc {
    private val tempo = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val tempoPalavra = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")
    private val etiqueta = Regex("""^\[([a-zA-Z#]+):(.*)]\s*$""")

    /** Dados sobre a música que o LRC traz no começo; não fazem parte da letra. */
    private val cabecalho = Regex("""^\s*\[(ar|al|ti|au|by|re|ve|la|id|length|offset|tool|#)\s*:.*]\s*$""", RegexOption.IGNORE_CASE)

    private fun ms(m: MatchResult): Long {
        val (min, seg, fr) = m.destructured
        val fracao = when (fr.length) { 0 -> 0L; 1 -> fr.toLong() * 100; 2 -> fr.toLong() * 10; else -> fr.toLong() }
        return min.toLong() * 60_000 + seg.toLong() * 1000 + fracao
    }

    fun ler(texto: String, origem: OrigemLetra = OrigemLetra.Embutida): Letra? {
        // A marca de ordem de bytes no começo do arquivo esconderia o tempo da primeira linha
        val linhas = texto.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').split('\n')
        if (linhas.all { it.isBlank() }) return null
        if (linhas.none { tempo.containsMatchIn(it) }) {
            val simples = linhas.filterNot(cabecalho::matches).map { it.trimEnd() }.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
            if (simples.isEmpty()) return null
            return Letra(simples.map { LinhaLetra(-1, it) }, sincronizada = false, origem = origem)
        }
        var ajuste = 0L
        val saida = ArrayList<LinhaLetra>()
        for (bruta in linhas) {
            val l = bruta.trim()
            etiqueta.matchEntire(l)?.let { e ->
                if (e.groupValues[1].equals("offset", true)) ajuste = e.groupValues[2].trim().toLongOrNull() ?: 0L
                if (!tempo.containsMatchIn(l)) return@let
            }
            var resto = l
            val tempos = ArrayList<Long>()
            while (true) {
                val m = tempo.find(resto) ?: break
                if (m.range.first != 0) break
                tempos += ms(m)
                resto = resto.substring(m.range.last + 1)
            }
            if (tempos.isEmpty()) continue
            // O offset positivo adianta a letra, como no formato original
            val palavras = lerPalavras(resto).map { it.copy(inicio = (it.inicio - ajuste).coerceAtLeast(0)) }
            val limpo = tempoPalavra.replace(resto, "").replace(Regex("\\s+"), " ").trim()
            for (t in tempos) {
                val inicio = (t - ajuste).coerceAtLeast(0)
                val ps = if (palavras.isNotEmpty() && tempos.size == 1) palavras else emptyList()
                saida += LinhaLetra(inicio, limpo, ps)
            }
        }
        saida.sortBy { it.inicio }
        // Linhas vazias no fim só servem para marcar o fim da última; no meio, viram pausa
        while (saida.isNotEmpty() && saida.last().texto.isEmpty()) saida.removeAt(saida.lastIndex)
        if (saida.isEmpty()) return null
        return Letra(saida, sincronizada = true, origem = origem)
    }

    private fun lerPalavras(resto: String): List<Palavra> {
        val ms = tempoPalavra.findAll(resto).toList()
        if (ms.isEmpty()) return emptyList()
        return ms.mapIndexedNotNull { i, m ->
            val fim = if (i + 1 < ms.size) ms[i + 1].range.first else resto.length
            val t = resto.substring(m.range.last + 1, fim).trim()
            if (t.isEmpty()) null else Palavra(ms(m), t)
        }
    }
}
