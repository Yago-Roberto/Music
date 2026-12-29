// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import java.io.File

/** Capas, etiquetas e letras lidas dos arquivos, com um cache pequeno na memória. */
object Arquivos {
    private val capas = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val semCapa = HashSet<String>()
    private val etiquetas = LruCache<Long, Etiquetas>(200)

    /** A capa que já está na memória, sem ler o arquivo: a do tamanho pedido ou, na falta dela, a pequena. */
    fun capaPronta(f: Faixa, px: Int): Bitmap? = (if (px > 400) capas.get("${f.chaveCapa}:1") else null) ?: capas.get("${f.chaveCapa}:0")

    /** Capa embutida no arquivo, pela miniatura do sistema. Faixas do mesmo álbum dividem a mesma. */
    fun capa(ctx: Context, f: Faixa, px: Int): Bitmap? {
        val chave = "${f.chaveCapa}:${if (px > 400) 1 else 0}"
        capas.get(chave)?.let { return it }
        synchronized(semCapa) { if (chave in semCapa) return null }
        val b = runCatching { ctx.contentResolver.loadThumbnail(f.uri, Size(px, px), null) }.getOrNull()
            ?: runCatching { embutida(ctx, f.uri, px) }.getOrNull()
        if (b == null) synchronized(semCapa) { semCapa += chave } else capas.put(chave, b)
        return b
    }

    private fun embutida(ctx: Context, uri: Uri, px: Int): Bitmap? = MediaMetadataRetriever().use { m ->
        m.setDataSource(ctx, uri)
        val dados = m.embeddedPicture ?: return null
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(dados, 0, dados.size, o)
        var amostra = 1
        while (o.outWidth / (amostra * 2) >= px) amostra *= 2
        android.graphics.BitmapFactory.decodeByteArray(dados, 0, dados.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = amostra })
    }

    /** Um arquivo que outro app mandou abrir, com os dados que ele mesmo traz. O número é negativo: não é da biblioteca. */
    fun deFora(ctx: Context, uri: Uri): Faixa {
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
        return Faixa(-1L - (System.nanoTime() and 0xffffffffL), uri, titulo, artista, album, -1, artista, dur, 0, 0, 0, "",
            "", nome, 0, ctx.contentResolver.getType(uri) ?: "audio/*", 0, null)
    }

    fun esquecerCapas() { capas.evictAll(); synchronized(semCapa) { semCapa.clear() } }

    fun etiquetas(ctx: Context, f: Faixa): Etiquetas {
        etiquetas.get(f.id)?.let { return it }
        val e = runCatching { ctx.contentResolver.openInputStream(f.uri)?.use { LeitorEtiquetas.ler(it) } }.getOrNull() ?: Etiquetas()
        etiquetas.put(f.id, e)
        return e
    }

    /**
     * Letra da faixa: a editada no app, depois a embutida no arquivo, depois um .lrc com o mesmo nome
     * ao lado da música ou na pasta de letras escolhida nas configurações.
     */
    fun letra(ctx: Context, f: Faixa): Letra? = textos(ctx, f).firstNotNullOfOrNull { (t, origem) -> LeitorLrc.ler(t, origem) }

    /** O texto da mesma letra como está na origem, com os tempos, para o editor começar dele. */
    fun textoDaLetra(ctx: Context, f: Faixa): String? = textos(ctx, f).firstOrNull { (t, origem) -> LeitorLrc.ler(t, origem) != null }?.first

    /** Os textos de letra da faixa, do que vale mais para o que vale menos. Cada origem só é lida se a anterior não servir. */
    private fun textos(ctx: Context, f: Faixa): Sequence<Pair<String, OrigemLetra>> = sequence {
        Dados.letras[f.id]?.let { yield(it to OrigemLetra.Editada) }
        etiquetas(ctx, f).letra?.let { yield(it to OrigemLetra.Embutida) }
        val aoLado = f.caminho?.let { c -> runCatching { File(c.substringBeforeLast('.') + ".lrc").takeIf { it.canRead() }?.readBytes() }.getOrNull() }
        if (aoLado != null) yield(textoLrc(aoLado) to OrigemLetra.Arquivo)
        val naPasta = Ajustes.pastaLetras?.let { lrcNaPasta(ctx, Uri.parse(it), f.arquivo.substringBeforeLast('.') + ".lrc") }
        if (naPasta != null) yield(textoLrc(naPasta) to OrigemLetra.Arquivo)
    }

    /** Procura o arquivo na pasta escolhida pela pessoa (só no primeiro nível, sem subpastas). */
    private fun lrcNaPasta(ctx: Context, arvore: Uri, nome: String): ByteArray? = runCatching {
        val raiz = DocumentsContract.buildChildDocumentsUriUsingTree(arvore, DocumentsContract.getTreeDocumentId(arvore))
        ctx.contentResolver.query(raiz, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { k ->
            while (k.moveToNext()) {
                if (k.getString(1).equals(nome, ignoreCase = true)) {
                    val doc = DocumentsContract.buildDocumentUriUsingTree(arvore, k.getString(0))
                    return@runCatching ctx.contentResolver.openInputStream(doc)?.use { it.readBytes() }
                }
            }
        }
        null
    }.getOrNull()

    /** Formato do áudio para o selo do player e os detalhes: "FLAC · 24 bits · 96 kHz". */
    fun formato(ctx: Context, f: Faixa): String {
        val e = etiquetas(ctx, f)
        var taxa = e.taxa; var bits = e.bits; var kbps: Int? = null
        runCatching {
            MediaMetadataRetriever().use { m ->
                m.setDataSource(ctx, f.uri)
                if (taxa == null) taxa = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                if (bits == null) bits = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
                kbps = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.div(1000)
            }
        }
        val partes = mutableListOf(f.formato)
        val semPerda = f.formato in setOf("FLAC", "WAV", "ALAC", "AIFF", "APE", "WV")
        if (semPerda) bits?.takeIf { it > 0 }?.let { partes += "$it bits" } else kbps?.takeIf { it > 0 }?.let { partes += "$it kbps" }
        taxa?.takeIf { it > 0 }?.let { partes += khz(it) }
        return partes.joinToString(" · ")
    }

    private fun khz(t: Int): String {
        val k = t / 1000.0
        return if (k == Math.floor(k)) "${k.toInt()} kHz" else "%.1f kHz".format(k).replace('.', ',')
    }
}
