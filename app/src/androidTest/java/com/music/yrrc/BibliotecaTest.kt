// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.Manifest
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Faixa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BibliotecaTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun amostras() = Amostras.instalar(ctx)

    private fun faixas(): List<Faixa> = Biblioteca.carregar(ctx, 30_000, emptySet()).filter { it.pasta == Amostras.PASTA }

    @Test fun leAsEtiquetas() {
        val fs = faixas()
        assertTrue(fs.map { it.titulo }.containsAll(Amostras.titulos))
        val abre = fs.first { it.titulo == "Ó Abre Alas" }
        assertEquals("Chiquinha Gonzaga", abre.artista)
        assertEquals("Valsas e polcas", abre.album)
        assertEquals("Choro", abre.genero)
        // O Android só informa o ano das etiquetas de MP3; em FLAC e Ogg ele vem vazio
        assertEquals(1909, fs.first { it.titulo == "Odeon" }.ano)
        assertTrue("duração ${abre.duracao}", abre.duracao in 35_000..37_000)
        assertEquals(6, Biblioteca.albuns(fs).size)
        assertEquals(3, Biblioteca.albuns(fs).first { it.titulo == "Valsas e polcas" }.faixas.size)
        assertEquals(listOf("Ó Abre Alas", "Atraente", "Corta-Jaca"), Biblioteca.albuns(fs).first { it.titulo == "Valsas e polcas" }.faixas.map { it.titulo })
    }

    @Test fun ignoraCurtosEPastas() {
        assertTrue(Biblioteca.carregar(ctx, 40_000, emptySet()).none { it.pasta == Amostras.PASTA && it.duracao < 40_000 })
        assertTrue(Biblioteca.carregar(ctx, 0, setOf(Amostras.PASTA)).none { it.pasta == Amostras.PASTA })
    }

    @Test fun letraEtiquetasEFormato() {
        val fs = faixas()
        val abre = fs.first { it.titulo == "Ó Abre Alas" }
        val l = Arquivos.letra(ctx, abre)!!
        assertTrue(l.sincronizada)
        assertTrue(l.porPalavra)
        assertEquals(8, l.linhas.size)
        assertEquals("Que eu quero passar", l.linhas[1].texto)
        assertEquals(-3.2f, Arquivos.etiquetas(ctx, abre).ganhoDb!!, 0.01f)
        assertEquals("FLAC · 24 bits · 96 kHz", Arquivos.formato(ctx, abre))
        assertTrue(Arquivos.formato(ctx, fs.first { it.titulo == "Odeon" }).startsWith("MP3"))
        assertEquals(null, Arquivos.letra(ctx, fs.first { it.titulo == "Odeon" }))
    }

    @Test fun capas() {
        val fs = faixas()
        assertTrue(Arquivos.capa(ctx, fs.first { it.titulo == "Odeon" }, 256) != null)
        assertTrue(Arquivos.capa(ctx, fs.first { it.titulo == "Ó Abre Alas" }, 720) != null)
    }

    /** O app não pode pedir acesso à internet: tudo fica no aparelho. */
    @Test fun semInternet() {
        val info: PackageInfo = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        val pedidas = info.requestedPermissions.orEmpty().toList()
        assertFalse(pedidas.toString(), "android.permission.INTERNET" in pedidas)
        assertFalse(pedidas.toString(), "android.permission.ACCESS_NETWORK_STATE" in pedidas)
        assertTrue(Manifest.permission.READ_MEDIA_AUDIO in pedidas)
    }
}
