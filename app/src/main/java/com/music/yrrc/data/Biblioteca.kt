// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Permissão para ler as músicas: até o Android 12L não havia uma só para o áudio. */
val PERMISSAO_MUSICAS: String = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

/** Uma música do aparelho, como o sistema a guarda na biblioteca de mídia. */
data class Faixa(
    val id: Long,
    val uri: Uri,
    val titulo: String,
    val artista: String,
    val album: String,
    val albumId: Long,
    val artistaAlbum: String,
    val duracao: Long,
    val numero: Int,
    val disco: Int,
    val ano: Int,
    val genero: String,
    /** Pasta relativa ao armazenamento, como "Music/Choro/". */
    val pasta: String,
    val arquivo: String,
    val tamanho: Long,
    val mime: String,
    /** Quando entrou na biblioteca, em segundos. */
    val adicionada: Long,
    /** Caminho completo, quando o sistema informa. */
    val caminho: String?,
) {
    val formato: String get() = arquivo.substringAfterLast('.', "").uppercase().ifEmpty { mime.substringAfter('/').uppercase() }

    /** Onde o arquivo está, que é o que reconhece a faixa em outro aparelho. */
    val endereco: String get() = pasta + arquivo

    /**
     * Faixas com a mesma chave dividem a capa. Sem álbum na etiqueta, o Android usa o nome da pasta e junta num
     * álbum só músicas que não têm nada a ver; nesse caso cada faixa fica com a capa dela, como os arquivos de fora.
     */
    val chaveCapa: Long = if (id < 0) Long.MIN_VALUE - id else if (album == SEM_ALBUM || album == Biblioteca.nomePasta(pasta)) -1L - id else albumId
}

data class Album(val id: Long, val titulo: String, val artista: String, val ano: Int, val faixas: List<Faixa>)
data class Grupo(val nome: String, val faixas: List<Faixa>) {
    val albuns: Int get() = faixas.map { it.albumId }.distinct().size
}

const val DESCONHECIDO = "Desconhecido"
const val SEM_ALBUM = "Álbum desconhecido"

/** Monta a biblioteca pela biblioteca de mídia do sistema, sem varrer pastas por conta própria. */
object Biblioteca {
    val colecao: Uri = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    /** Um por thread: as listas são montadas fora da linha principal, e o Collator não promete servir a duas ao mesmo tempo. */
    private val ordemNatural = ThreadLocal.withInitial { Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply { strength = Collator.PRIMARY } }
    val comparaTexto = Comparator<String> { a, b -> ordemNatural.get()!!.compare(a, b) }

    private fun limpo(s: String?, padrao: String) = s?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" } ?: padrao

    fun carregar(ctx: Context, ignorarCurtosMs: Long, pastasExcluidas: Set<String>): List<Faixa> {
        val proj = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.ALBUM_ARTIST,
            MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.GENRE, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA,
        )
        val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val r = ArrayList<Faixa>()
        ctx.contentResolver.query(colecao, proj, sel, arrayOf(ignorarCurtosMs.toString()), null)?.use { k ->
            val i = proj.associateWith { k.getColumnIndexOrThrow(it) }
            fun s(n: String) = k.getString(i.getValue(n))
            fun l(n: String) = k.getLong(i.getValue(n))
            while (k.moveToNext()) {
                val id = l(MediaStore.Audio.Media._ID)
                val pasta = s(MediaStore.Audio.Media.RELATIVE_PATH) ?: ""
                if (pasta in pastasExcluidas) continue
                val nome = s(MediaStore.Audio.Media.DISPLAY_NAME) ?: ""
                val artista = limpo(s(MediaStore.Audio.Media.ARTIST), "Artista desconhecido")
                val trilha = k.getInt(i.getValue(MediaStore.Audio.Media.TRACK))
                r += Faixa(
                    id = id,
                    uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                    titulo = limpo(s(MediaStore.Audio.Media.TITLE), nome.substringBeforeLast('.')),
                    artista = artista,
                    album = limpo(s(MediaStore.Audio.Media.ALBUM), SEM_ALBUM),
                    albumId = l(MediaStore.Audio.Media.ALBUM_ID),
                    artistaAlbum = limpo(s(MediaStore.Audio.Media.ALBUM_ARTIST), artista),
                    duracao = l(MediaStore.Audio.Media.DURATION),
                    numero = trilha % 1000,
                    disco = trilha / 1000,
                    ano = k.getInt(i.getValue(MediaStore.Audio.Media.YEAR)),
                    genero = limpo(s(MediaStore.Audio.Media.GENRE), DESCONHECIDO),
                    pasta = pasta,
                    arquivo = nome,
                    tamanho = l(MediaStore.Audio.Media.SIZE),
                    mime = s(MediaStore.Audio.Media.MIME_TYPE) ?: "audio/*",
                    adicionada = l(MediaStore.Audio.Media.DATE_ADDED),
                    caminho = s(MediaStore.Audio.Media.DATA),
                )
            }
        }
        return r
    }

    fun albuns(fs: List<Faixa>): List<Album> = fs.groupBy { it.albumId }.map { (id, l) ->
        val ordenadas = l.sortedWith(compareBy<Faixa>({ it.disco }, { it.numero }).thenBy(comparaTexto) { it.titulo })
        val artistas = l.map { it.artistaAlbum }.distinct()
        Album(id, l.first().album, if (artistas.size == 1) artistas[0] else "Vários artistas", l.maxOf { it.ano }, ordenadas)
    }.sortedWith(compareBy(comparaTexto) { it.titulo })

    fun artistas(fs: List<Faixa>): List<Grupo> = fs.groupBy { it.artista }
        .map { (n, l) -> Grupo(n, l.sortedWith(compareBy(comparaTexto) { it.titulo })) }
        .sortedWith(compareBy(comparaTexto) { it.nome })

    fun generos(fs: List<Faixa>): List<Grupo> = fs.groupBy { it.genero }
        .map { (n, l) -> Grupo(n, l.sortedWith(compareBy(comparaTexto) { it.titulo })) }
        .sortedWith(compareBy(comparaTexto) { it.nome })

    fun pastas(fs: List<Faixa>): List<Grupo> = fs.groupBy { it.pasta }
        .map { (n, l) -> Grupo(n, l.sortedWith(compareBy(comparaTexto) { it.arquivo })) }
        .sortedWith(compareBy(comparaTexto) { it.nome })

    /** Nome curto de uma pasta relativa: "Music/Choro/" vira "Choro". */
    fun nomePasta(p: String) = p.trimEnd('/').substringAfterLast('/').ifEmpty { "Armazenamento interno" }
}

/** Texto sem acento e em minúsculas, para "musica" achar "Música". */
fun simples(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(acentos, "").lowercase()
private val acentos = Regex("\\p{M}+")

/** Faixas com [q], já em [simples], no título, no artista ou no álbum. */
fun List<Faixa>.procurar(q: String) = filter { simples(it.titulo).contains(q) || simples(it.artista).contains(q) || simples(it.album).contains(q) }

/** Ordens da lista de faixas. */
enum class Ordem(val rotulo: String) { Titulo("Título"), Artista("Artista"), Album("Álbum"), Adicionada("Adicionadas recentemente"), Duracao("Duração") }

fun List<Faixa>.ordenar(o: Ordem, crescente: Boolean): List<Faixa> {
    val t = Biblioteca.comparaTexto
    val c: Comparator<Faixa> = when (o) {
        Ordem.Titulo -> compareBy(t) { it.titulo }
        Ordem.Artista -> compareBy<Faixa, String>(t) { it.artista }.thenBy(t) { it.album }.thenBy { it.numero }
        Ordem.Album -> compareBy<Faixa, String>(t) { it.album }.thenBy { it.disco }.thenBy { it.numero }
        Ordem.Adicionada -> compareByDescending { it.adicionada }
        Ordem.Duracao -> compareBy { it.duracao }
    }
    return sortedWith(if (crescente) c else c.reversed())
}

fun tempo(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun duracaoTotal(ms: Long): String {
    val min = ms / 60000
    return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}

fun contagem(n: Int, um: String, varios: String) = "${"%,d".format(Locale.forLanguageTag("pt-BR"), n)} ${if (n == 1) um else varios}"
