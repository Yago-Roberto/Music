// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.Manifest
import android.content.ComponentName
import androidx.media3.common.MediaItem
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.google.common.util.concurrent.ListenableFuture
import com.music.yrrc.data.Ajustes
import com.music.yrrc.player.Motor
import com.music.yrrc.player.ServicoMusica
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/** Navega pela biblioteca e toca como o Android Auto faz, pela sessão de mídia. */
@RunWith(AndroidJUnit4::class)
class CarroTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private lateinit var carro: MediaBrowser
    private lateinit var tela: ActivityScenario<MainActivity>

    private fun <T> main(f: () -> T): T { var r: Any? = null; inst.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun <T> ListenableFuture<T>.pronto(): T = get(60, TimeUnit.SECONDS)
    private fun <T : Any> pedir(f: () -> ListenableFuture<LibraryResult<T>>): T = main(f).pronto().let { it.value ?: error("Resposta ${it.resultCode}") }
    private fun filhos(id: String) = pedir { carro.getChildren(id, 0, 200, null) }
    private fun List<MediaItem>.chamado(t: String) = first { it.mediaMetadata.title.toString() == t }

    @Before fun liga() {
        Amostras.instalar(ctx)
        tela = Amostras.abrirTela()
        main { Ajustes.mudarTocarListaInteira(true); Motor.limparFila(); if (Motor.aleatorio) Motor.alternarAleatorio() }
        carro = MediaBrowser.Builder(ctx, SessionToken(ctx, ComponentName(ctx, ServicoMusica::class.java))).buildAsync().pronto()
    }

    @After fun desliga() { main { carro.release(); Motor.player.pause(); Motor.limparFila() }; tela.close() }

    private fun espera(msg: String, cond: () -> Boolean) {
        val fim = System.currentTimeMillis() + 60_000
        while (System.currentTimeMillis() < fim) { if (main(cond)) return; Thread.sleep(100) }
        error("Esperei demais: $msg")
    }

    @Test fun navegaETocaOAlbumInteiro() {
        val raiz = pedir { carro.getLibraryRoot(null) }
        val abas = filhos(raiz.mediaId)
        assertEquals(listOf("Faixas", "Álbuns", "Artistas", "Playlists"), abas.map { it.mediaMetadata.title.toString() })
        assertTrue(filhos(abas[0].mediaId).map { it.mediaMetadata.title.toString() }.containsAll(Amostras.titulos))
        assertTrue(filhos(abas[2].mediaId).any { it.mediaMetadata.title.toString() == "Chiquinha Gonzaga" })
        val album = filhos(filhos(abas[1].mediaId).chamado("Valsas e polcas").mediaId)
        assertEquals(listOf("Ó Abre Alas", "Atraente", "Corta-Jaca"), album.map { it.mediaMetadata.title.toString() })
        main { carro.setMediaItem(album[1]); carro.prepare(); carro.play() }
        espera("tocar o álbum") { Motor.tocando && Motor.fila.size == 3 && Motor.atual?.titulo == "Atraente" }
        assertEquals("Valsas e polcas", main { Motor.origem })
    }

    @Test fun pesquisaPorVoz() {
        pedir { carro.getLibraryRoot(null) }
        assertEquals(listOf("Odeon"), pedir { carro.getSearchResult("odeon", 0, 50, null) }.map { it.mediaMetadata.title.toString() })
        val fala = MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("tico-tico").build()).build()
        main { carro.setMediaItem(fala); carro.prepare(); carro.play() }
        espera("tocar o pedido") { Motor.tocando && Motor.atual?.titulo == "Tico-Tico no Fubá" }
    }
}
