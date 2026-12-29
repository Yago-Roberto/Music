// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.player

import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Dados
import com.music.yrrc.data.Faixa
import com.music.yrrc.data.PERMISSAO_MUSICAS
import com.music.yrrc.data.contagem
import com.music.yrrc.data.ordenar
import com.music.yrrc.data.procurar
import com.music.yrrc.data.simples
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A biblioteca para o Android Auto navegar. Cada lista tem um endereço, como "album/12", e cada faixa leva o da
 * lista em que aparece ("album/12|345"): tocar uma põe a lista inteira na fila, como na tela do celular.
 */
class ParaCarro(private val ctx: Context, private val escopo: CoroutineScope) : MediaLibrarySession.Callback {
    private var faixas: List<Faixa>? = null

    private suspend fun faixas(): List<Faixa> = faixas ?: withContext(Dispatchers.IO) {
        if (ctx.checkSelfPermission(PERMISSAO_MUSICAS) != PackageManager.PERMISSION_GRANTED) return@withContext emptyList()
        runCatching { Biblioteca.carregar(ctx, if (Ajustes.ignorarCurtos) Ajustes.CURTO_MS else 0L, Ajustes.pastasExcluidas) }.getOrDefault(emptyList())
    }.also { Dados.conferir(ctx, it); faixas = it }

    /** Só o próprio app, o sistema e o carro leem a biblioteca: outro app não descobre por aqui o que a pessoa ouve. */
    private fun pode(c: MediaSession.ControllerInfo) = c.isTrusted || c.uid == Process.myUid() || c.packageName in carros

    private fun <T : Any> futuro(f: suspend () -> T): ListenableFuture<T> {
        val r = SettableFuture.create<T>()
        escopo.launch { runCatching { f() }.onSuccess(r::set).onFailure(r::setException) }
        return r
    }

    private fun pasta(id: String, titulo: String, apoio: String? = null, tipo: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED) = MediaItem.Builder().setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(titulo).setSubtitle(apoio).setIsBrowsable(true).setIsPlayable(false).setMediaType(tipo).build()).build()

    private val abas = listOf(
        pasta(FAIXAS, "Faixas"), pasta(ALBUNS, "Álbuns", tipo = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
        pasta(ARTISTAS, "Artistas", tipo = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS), pasta(PLAYLISTS, "Playlists", tipo = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
    )

    private fun n(l: List<Faixa>) = contagem(l.size, "faixa", "faixas")

    /** Título e faixas de uma lista, ou nada quando o endereço não é de uma. */
    private fun lista(id: String, fs: List<Faixa>): Pair<String, List<Faixa>>? {
        val chave = id.substringAfter('/', "")
        return when (id.substringBefore('/')) {
            FAIXAS -> "Faixas" to fs.ordenar(Ajustes.ordem, Ajustes.crescente)
            "album" -> Biblioteca.albuns(fs.filter { it.albumId.toString() == chave }).firstOrNull()?.let { it.titulo to it.faixas }
            "artista" -> Biblioteca.artistas(fs.filter { it.artista == chave }).firstOrNull()?.let { it.nome to it.faixas }
            "playlist" -> Dados.playlists.firstOrNull { it.id.toString() == chave }?.let { p ->
                val porId = fs.associateBy { it.id }
                p.nome to p.faixas.mapNotNull(porId::get)
            }
            "favoritas" -> "Favoritas" to fs.filter { Dados.favorita(it.id) }
            "recentes" -> "Adicionadas recentemente" to fs.sortedByDescending { it.adicionada }.take(100)
            "tocadas" -> "Mais tocadas" to Dados.maisTocadas(fs)
            "busca" -> "Pesquisa" to fs.procurar(simples(chave.trim()))
            else -> null
        }
    }

    private fun naLista(id: String, f: Faixa) = Motor.item(f).buildUpon().setMediaId("$id|${f.id}").build()

    private fun filhos(id: String, fs: List<Faixa>): List<MediaItem>? = when (id) {
        RAIZ -> abas
        ALBUNS -> Biblioteca.albuns(fs).map { pasta("album/${it.id}", it.titulo, it.artista, MediaMetadata.MEDIA_TYPE_ALBUM) }
        ARTISTAS -> Biblioteca.artistas(fs).map { pasta("artista/${it.nome}", it.nome, n(it.faixas), MediaMetadata.MEDIA_TYPE_ARTIST) }
        PLAYLISTS -> (listOf("favoritas", "recentes", "tocadas") + Dados.playlists.map { "playlist/${it.id}" })
            .mapNotNull { e -> lista(e, fs)?.takeIf { it.second.isNotEmpty() }?.let { (t, l) -> pasta(e, t, n(l), MediaMetadata.MEDIA_TYPE_PLAYLIST) } }
        else -> lista(id, fs)?.second?.map { naLista(id, it) }
    }

    private fun <T> pagina(l: List<T>, p: Int, tam: Int): List<T> = l.drop((p.toLong() * tam).coerceAtMost(l.size.toLong()).toInt()).take(tam)

    override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> = futuro {
        if (!pode(browser)) return@futuro LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
        // Cada visita relê a biblioteca, para pegar músicas novas
        faixas = null
        LibraryResult.ofItem(pasta(RAIZ, "Música"), null)
    }

    override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> = futuro {
        if (!pode(browser)) return@futuro LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
        val id = mediaId.substringBeforeLast('|')
        val item = if (id != mediaId) lista(id, faixas())?.second?.firstOrNull { "$id|${it.id}" == mediaId }?.let { naLista(id, it) }
        else if (id == RAIZ) pasta(RAIZ, "Música")
        else abas.firstOrNull { it.mediaId == id } ?: lista(id, faixas())?.let { (t, l) -> pasta(id, t, n(l)) }
        item?.let { LibraryResult.ofItem(it, null) } ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?):
        ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = futuro {
        if (!pode(browser)) return@futuro LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
        filhos(parentId, faixas())?.let { LibraryResult.ofItemList(pagina(it, page, pageSize), params) } ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onSearch(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?): ListenableFuture<LibraryResult<Void>> = futuro {
        if (!pode(browser)) return@futuro LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)
        session.notifySearchResultChanged(browser, query, lista("busca/$query", faixas())!!.second.size, params)
        LibraryResult.ofVoid()
    }

    override fun onGetSearchResult(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, page: Int, pageSize: Int, params: LibraryParams?) =
        onGetChildren(session, browser, "busca/$query", page, pageSize, params)

    /** Pedido para tocar vindo do carro ou da voz: uma faixa da lista, uma lista inteira ou um texto falado. */
    override fun onSetMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long):
        ListenableFuture<MediaItemsWithStartPosition> = futuro {
        val m = mediaItems.singleOrNull()
        val fala = m?.requestMetadata?.searchQuery
        val id = when {
            m == null -> null
            fala != null -> if (fala.isBlank()) FAIXAS else "busca/$fala"
            else -> m.mediaId.substringBeforeLast('|')
        }
        val (titulo, l) = id?.let { lista(it, faixas()) } ?: return@futuro MediaItemsWithStartPosition(resolver(mediaItems), startIndex, startPositionMs)
        if (l.isEmpty()) throw UnsupportedOperationException("Nada para tocar em $id")
        val i = l.indexOfFirst { "$id|${it.id}" == m?.mediaId }
        val (itens, comeco) = Motor.preparar(l, i.coerceAtLeast(0), titulo, embaralhar = fala != null && fala.isBlank())
        MediaItemsWithStartPosition(itens, comeco, C.TIME_UNSET)
    }

    override fun onAddMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> =
        futuro { resolver(mediaItems) }

    /** Troca itens que só trazem o número da faixa pelos completos, com o endereço do arquivo. */
    private suspend fun resolver(itens: List<MediaItem>): List<MediaItem> {
        val porId = faixas().associateBy { it.id.toString() }
        val fs = itens.mapNotNull { porId[it.mediaId.substringAfterLast('|')] }
        return Motor.itens(fs)
    }

    private companion object {
        const val RAIZ = "raiz"
        const val FAIXAS = "faixas"
        const val ALBUNS = "albuns"
        const val ARTISTAS = "artistas"
        const val PLAYLISTS = "playlists"
        val carros = setOf("com.google.android.projection.gearhead", "com.google.android.googlequicksearchbox")
    }
}
