// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.nio.charset.Charset

/** O que o app lê direto das etiquetas do arquivo, além do que o sistema já guarda na biblioteca. */
data class Etiquetas(
    val letra: String? = null,
    /** Ganho do ReplayGain da faixa, em dB. */
    val ganhoDb: Float? = null,
    val taxa: Int? = null,
    val bits: Int? = null,
)

/**
 * Leitor das etiquetas que guardam letra e ReplayGain: ID3v2 (MP3), comentários Vorbis do FLAC e do
 * Ogg (Vorbis e Opus). Lê só o começo do arquivo, onde ficam as etiquetas.
 */
object LeitorEtiquetas {
    private const val LIMITE = 24 * 1024 * 1024
    /** Nomes de letra no campo livre do ID3. O ffmpeg grava com o idioma no fim: "lyrics-por". */
    private val campoDeLetra = Regex("(UN)?(SYNCED)?LYRICS(-[A-Z]{2,3})?")

    fun ler(entrada: InputStream): Etiquetas {
        val e = entrada.buffered(64 * 1024)
        e.mark(16)
        val cab = e.bytes(4)
        if (cab.size < 4) return Etiquetas()
        e.reset()
        return when {
            cab[0] == 'I'.code.toByte() && cab[1] == 'D'.code.toByte() && cab[2] == '3'.code.toByte() -> id3(e)
            String(cab, Charsets.ISO_8859_1) == "fLaC" -> flac(e)
            String(cab, Charsets.ISO_8859_1) == "OggS" -> ogg(e)
            else -> Etiquetas()
        }
    }

    /** Até [n] bytes; menos, só no fim do arquivo. O readNBytes do Java só existe a partir do Android 13. */
    private fun InputStream.bytes(n: Int): ByteArray {
        val b = ByteArray(n)
        var lidos = 0
        while (lidos < n) { val k = read(b, lidos, n - lidos); if (k < 0) break; lidos += k }
        return if (lidos == n) b else b.copyOf(lidos)
    }

    /** Passa por cima de [n] bytes. O skipNBytes do Java só existe a partir do Android 14. */
    private fun InputStream.pular(n: Int) {
        var falta = n.toLong()
        while (falta > 0) { val k = skip(falta); if (k > 0) falta -= k else if (read() >= 0) falta-- else throw EOFException() }
    }

    // ---------- Comentários Vorbis (FLAC e Ogg) ----------

    private fun le32(b: ByteArray, i: Int) =
        (b[i].toInt() and 0xff) or ((b[i + 1].toInt() and 0xff) shl 8) or ((b[i + 2].toInt() and 0xff) shl 16) or ((b[i + 3].toInt() and 0xff) shl 24)

    /** Pares chave/valor de um bloco de comentários Vorbis, a partir de [ini]. */
    internal fun comentarios(b: ByteArray, ini: Int): Map<String, String> {
        val r = HashMap<String, String>()
        var i = ini
        if (i + 4 > b.size) return r
        val fornecedor = le32(b, i); i += 4 + fornecedor
        if (fornecedor < 0 || i + 4 > b.size) return r
        val n = le32(b, i); i += 4
        repeat(n.coerceIn(0, 10_000)) {
            if (i + 4 > b.size) return r
            val t = le32(b, i); i += 4
            if (t < 0 || i + t > b.size) return r
            val s = String(b, i, t, Charsets.UTF_8); i += t
            val k = s.indexOf('=')
            if (k > 0) {
                val chave = s.substring(0, k).uppercase()
                if (chave !in r) r[chave] = s.substring(k + 1)
            }
        }
        return r
    }

    private fun deComentarios(c: Map<String, String>, taxa: Int? = null, bits: Int? = null) = Etiquetas(
        letra = (c["LYRICS"] ?: c["UNSYNCEDLYRICS"] ?: c["SYNCEDLYRICS"])?.takeIf { it.isNotBlank() },
        ganhoDb = c["REPLAYGAIN_TRACK_GAIN"]?.let(::ganho),
        taxa = taxa, bits = bits,
    )

    internal fun ganho(s: String): Float? =
        Regex("""[-+]?\d+(?:[.,]\d+)?""").find(s)?.value?.replace(',', '.')?.toFloatOrNull()

    private fun flac(e: InputStream): Etiquetas {
        val d = DataInputStream(e)
        d.pular(4)
        var taxa: Int? = null; var bits: Int? = null
        var com: Map<String, String> = emptyMap()
        while (true) {
            val h = d.readInt()
            val ultimo = h ushr 31 == 1
            val tipo = (h ushr 24) and 0x7f
            val tam = h and 0xffffff
            when (tipo) {
                0 -> {
                    val b = d.bytes(tam)
                    if (b.size >= 18) {
                        val v = ((b[10].toLong() and 0xff) shl 56) or ((b[11].toLong() and 0xff) shl 48) or
                            ((b[12].toLong() and 0xff) shl 40) or ((b[13].toLong() and 0xff) shl 32)
                        taxa = (v ushr 44).toInt()
                        bits = ((v ushr 36) and 0x1f).toInt() + 1
                    }
                }
                4 -> com = comentarios(d.bytes(tam), 0)
                else -> d.pular(tam)
            }
            if (ultimo || tipo == 4) break
        }
        return deComentarios(com, taxa, bits)
    }

    /** Junta os pacotes do primeiro fluxo do Ogg até achar o de comentários. */
    private fun ogg(e: InputStream): Etiquetas {
        val d = DataInputStream(e)
        val pacote = ByteArrayOutputStream()
        var pacotes = 0
        var lido = 0
        var serie: Int? = null
        while (lido < LIMITE) {
            val cab = d.bytes(27)
            if (cab.size < 27 || String(cab, 0, 4, Charsets.ISO_8859_1) != "OggS") break
            val s = le32(cab, 14)
            val nSeg = cab[26].toInt() and 0xff
            val segs = d.bytes(nSeg)
            val corpo = d.bytes(segs.sumOf { it.toInt() and 0xff })
            lido += 27 + nSeg + corpo.size
            if (serie == null) serie = s
            if (s != serie) continue
            var i = 0
            for (seg in segs) {
                val t = seg.toInt() and 0xff
                pacote.write(corpo, i, t); i += t
                if (t < 255) {
                    val p = pacote.toByteArray(); pacote.reset(); pacotes++
                    if (p.size > 7 && p[0].toInt() == 3 && String(p, 1, 6, Charsets.ISO_8859_1) == "vorbis")
                        return deComentarios(comentarios(p, 7))
                    if (p.size > 8 && String(p, 0, 8, Charsets.ISO_8859_1) == "OpusTags")
                        return deComentarios(comentarios(p, 8))
                    if (pacotes > 3) return Etiquetas()
                }
            }
        }
        return Etiquetas()
    }

    // ---------- ID3v2 (MP3) ----------

    private fun sincSeguro(b: ByteArray, i: Int) =
        ((b[i].toInt() and 0x7f) shl 21) or ((b[i + 1].toInt() and 0x7f) shl 14) or ((b[i + 2].toInt() and 0x7f) shl 7) or (b[i + 3].toInt() and 0x7f)

    private fun be32(b: ByteArray, i: Int) =
        ((b[i].toInt() and 0xff) shl 24) or ((b[i + 1].toInt() and 0xff) shl 16) or ((b[i + 2].toInt() and 0xff) shl 8) or (b[i + 3].toInt() and 0xff)

    /** Desfaz a dessincronização: todo FF 00 vira FF. */
    private fun dessincroniza(b: ByteArray): ByteArray {
        val o = ByteArrayOutputStream(b.size)
        var i = 0
        while (i < b.size) {
            o.write(b[i].toInt())
            if ((b[i].toInt() and 0xff) == 0xff && i + 1 < b.size && b[i + 1].toInt() == 0) i++
            i++
        }
        return o.toByteArray()
    }

    private fun charset(cod: Int): Charset = when (cod) {
        1 -> Charsets.UTF_16; 2 -> Charsets.UTF_16BE; 3 -> Charsets.UTF_8; else -> Charsets.ISO_8859_1
    }

    /** Posição logo depois do fim do texto que começa em [ini], na codificação [cod]. */
    private fun fimTexto(b: ByteArray, ini: Int, cod: Int): Pair<Int, Int> {
        if (cod == 1 || cod == 2) {
            var i = ini
            while (i + 1 < b.size) { if (b[i].toInt() == 0 && b[i + 1].toInt() == 0) return i to i + 2; i += 2 }
            return b.size to b.size
        }
        var i = ini
        while (i < b.size) { if (b[i].toInt() == 0) return i to i + 1; i++ }
        return b.size to b.size
    }

    private fun texto(b: ByteArray, ini: Int, fim: Int, cod: Int): String {
        if (fim <= ini) return ""
        return String(b, ini, fim - ini, charset(cod)).trimEnd('\u0000').removePrefix("\uFEFF")
    }

    private fun id3(e: InputStream): Etiquetas {
        val cab = e.bytes(10)
        val versao = cab[3].toInt()
        val flags = cab[5].toInt()
        val tam = sincSeguro(cab, 6)
        if (versao !in 2..4 || tam <= 0 || tam > LIMITE) return Etiquetas()
        var b = e.bytes(tam)
        if (versao < 4 && flags and 0x80 != 0) b = dessincroniza(b)
        var i = 0
        if (flags and 0x40 != 0 && versao >= 3) i = if (versao == 4) sincSeguro(b, 0) else be32(b, 0) + 4
        var letra: String? = null; var sinc: String? = null; var ganho: Float? = null; var txxxLetra: String? = null
        val idTam = if (versao == 2) 3 else 4
        val cabTam = if (versao == 2) 6 else 10
        while (i + cabTam <= b.size) {
            val id = String(b, i, idTam, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break
            val t = when (versao) {
                2 -> ((b[i + 3].toInt() and 0xff) shl 16) or ((b[i + 4].toInt() and 0xff) shl 8) or (b[i + 5].toInt() and 0xff)
                3 -> be32(b, i + 4)
                else -> sincSeguro(b, i + 4)
            }
            val ini = i + cabTam
            if (t <= 0 || ini + t > b.size) break
            var q = b.copyOfRange(ini, ini + t)
            if (versao == 4 && b[i + 9].toInt() and 0x02 != 0) q = dessincroniza(q)
            when (id) {
                "USLT", "ULT" -> if (letra == null && q.size > 4) {
                    val cod = q[0].toInt()
                    val (_, depois) = fimTexto(q, 4, cod)
                    letra = texto(q, depois, q.size, cod).takeIf { it.isNotBlank() }
                }
                "SYLT", "SLT" -> if (sinc == null && q.size > 6) sinc = sylt(q)
                "TXXX", "TXX" -> if (q.size > 1) {
                    val cod = q[0].toInt()
                    val (fimDesc, depois) = fimTexto(q, 1, cod)
                    val desc = texto(q, 1, fimDesc, cod).uppercase()
                    val valor = texto(q, depois, q.size, cod)
                    when {
                        desc == "REPLAYGAIN_TRACK_GAIN" -> ganho = ganho(valor)
                        campoDeLetra.matches(desc) -> if (valor.isNotBlank() && txxxLetra == null) txxxLetra = valor
                    }
                }
            }
            i = ini + t
        }
        // Letra com tempo ganha da sem tempo; o SYLT só entra quando não há LRC no texto
        val comTempo = listOfNotNull(letra, txxxLetra).firstOrNull { it.contains(Regex("""\[\d{1,3}:\d{1,2}""")) }
        return Etiquetas(letra = comTempo ?: sinc ?: letra ?: txxxLetra, ganhoDb = ganho)
    }

    /** Converte o SYLT (letra com tempo do ID3) para LRC. Só aceita tempo em milissegundos. */
    private fun sylt(q: ByteArray): String? {
        val cod = q[0].toInt()
        if (q[4].toInt() != 2) return null
        var (_, i) = fimTexto(q, 6, cod)
        val sb = StringBuilder()
        while (i < q.size) {
            val (fim, depois) = fimTexto(q, i, cod)
            if (depois + 4 > q.size) break
            val txt = texto(q, i, fim, cod).trim('\n')
            val ms = be32(q, depois).toLong()
            sb.append('[').append("%02d:%02d.%02d".format(ms / 60000, (ms / 1000) % 60, (ms % 1000) / 10)).append(']').append(txt).append('\n')
            i = depois + 4
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }
}
