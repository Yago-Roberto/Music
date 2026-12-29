// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Aba
import com.music.yrrc.data.Dados
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.Tela
import com.music.yrrc.ui.TipoLista
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Abre o app com as músicas de exemplo e tira prints das telas, nos temas claro e escuro.
 * Os prints ficam na pasta do app e a CI os baixa do emulador.
 */
@RunWith(AndroidJUnit4::class)
class PrintsTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(*Amostras.PERMISSOES)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    private fun print(nome: String, espera: Long = 1600) {
        Thread.sleep(espera)
        inst.waitForIdleSync()
        val b: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
        val pasta = File(ctx.getExternalFilesDir(null), "prints").apply { mkdirs() }
        File(pasta, "$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shell(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).close()
        Thread.sleep(1200)
    }

    @Test fun telas() {
        Amostras.instalar(ctx)
        // Os enfeites que não param de se mexer deixariam o teste esperando a tela sossegar
        shell("settings put global animator_duration_scale 0")
        for (tema in listOf("claro", "escuro")) {
            shell("cmd uimode night " + if (tema == "escuro") "yes" else "no")
            val cena = ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java))
            val fim = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < fim) {
                var pronto = false
                cena.onActivity { pronto = !it.vm.carregando && it.vm.faixas.size >= Amostras.titulos.size }
                if (pronto) break
                Thread.sleep(300)
            }
            cena.onActivity { a ->
                a.vm.pilha.retainAll(listOf(Tela.Inicio)); a.vm.aba = 0; a.vm.abaBiblioteca = Aba.Faixas
                if (Dados.playlists.none { it.nome == "Choros para estudar" }) {
                    Dados.novaPlaylist("Choros para estudar", a.vm.faixas.filter { it.genero == "Choro" }.map { it.id })
                    Dados.novaPlaylist("Piano à noite", a.vm.faixas.filter { it.genero == "Clássica" }.map { it.id })
                }
                a.vm.faixas.filter { it.titulo in setOf("Ó Abre Alas", "Clair de Lune") }.forEach { if (!Dados.favorita(it.id)) Dados.alternarFavorita(it.id) }
                val album = a.vm.albuns.first { it.titulo == "Valsas e polcas" }
                Motor.tocar(album.faixas + a.vm.faixas.filter { it.albumId != album.id }, 0, "Valsas e polcas")
            }
            Thread.sleep(2500)
            cena.onActivity { Motor.ir(19_600) }
            Thread.sleep(1500)
            cena.onActivity { Motor.player.pause() }

            print("biblioteca_$tema")
            shell("input swipe 540 1500 540 900 400")
            print("biblioteca_rolada_$tema")
            cena.onActivity { it.vm.abaBiblioteca = Aba.Albuns }
            print("albuns_$tema")
            cena.onActivity { it.vm.abaBiblioteca = Aba.Artistas }
            print("artistas_$tema")
            cena.onActivity { it.vm.abaBiblioteca = Aba.Faixas }
            cena.onActivity { a -> a.vm.selecao.addAll(a.vm.faixas.filter { it.titulo in setOf("Odeon", "Gymnopédie n.º 1") }.map { it.id }) }
            print("selecao_$tema")
            cena.onActivity { it.vm.selecao.clear() }

            // A pílula fica como a pessoa deixou enquanto anda pelo player, e volta fechada quando ele abre de novo
            cena.onActivity { a ->
                a.vm.ir(Tela.Tocando); a.vm.acoesAbertas = true
                a.vm.ir(Tela.Fila); a.vm.voltar(); assertTrue(a.vm.acoesAbertas)
                a.vm.fecharPlayer(); a.vm.ir(Tela.Tocando); assertFalse(a.vm.acoesAbertas)
            }
            print("tocando_$tema", 2200)
            cena.onActivity { it.vm.acoesAbertas = true }
            print("tocando_acoes_$tema")
            cena.onActivity { it.vm.ir(Tela.Letra) }
            print("letra_$tema", 2200)
            cena.onActivity { it.vm.ir(Tela.Fila) }
            print("fila_$tema")
            cena.onActivity { it.vm.ir(Tela.Som) }
            print("som_$tema")
            cena.onActivity { it.vm.ir(Tela.Equalizador) }
            print("equalizador_$tema")
            cena.onActivity { it.vm.fecharPlayer() }

            cena.onActivity { a -> a.vm.ir(Tela.Detalhes(a.vm.faixas.first { it.titulo == "Ó Abre Alas" }.id)) }
            print("detalhes_$tema")
            cena.onActivity { it.vm.voltar() }
            cena.onActivity { a -> a.vm.ir(Tela.Lista(TipoLista.Album, a.vm.albuns.first { it.titulo == "Valsas e polcas" }.id.toString())) }
            print("album_$tema")
            cena.onActivity { it.vm.voltar(); it.vm.ir(Tela.Configuracoes) }
            print("configuracoes_$tema")
            shell("input swipe 540 1600 540 600 500")
            print("configuracoes_rolada_$tema")
            cena.onActivity { it.vm.voltar(); it.vm.aba = 1 }
            print("playlists_$tema")
            shell("input swipe 540 1500 540 700 400")
            print("playlists_rolada_$tema")
            cena.onActivity { it.vm.aba = 2 }
            print("pastas_$tema")
            shell("input swipe 540 1500 540 700 400")
            print("pastas_rolada_$tema")
            cena.onActivity { it.vm.aba = 0; it.vm.ir(Tela.Pesquisa) }
            Thread.sleep(800)
            shell("input text chiquinha")
            print("pesquisa_$tema")
            shell("input keyevent 4")
            cena.onActivity { it.vm.pilha.retainAll(listOf(Tela.Inicio)); it.vm.ir(Tela.Sobre) }
            print("sobre_$tema")
            cena.onActivity { it.vm.ir(Tela.Licencas) }
            print("licencas_$tema")
            cena.onActivity { a -> a.vm.pilha.retainAll(listOf(Tela.Inicio)); a.vm.ir(Tela.EditarLetra(a.vm.faixas.first { it.titulo == "Ó Abre Alas" }.id)) }
            print("editar_letra_$tema")
            cena.onActivity { it.vm.pilha.retainAll(listOf(Tela.Inicio)) }
            cena.close()
        }
        shell("cmd uimode night no")
        shell("settings put global animator_duration_scale 1")
    }
}
