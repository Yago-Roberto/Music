// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Biblioteca
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** O cartão que abre quando outro app manda tocar um arquivo. */
@RunWith(AndroidJUnit4::class)
class AudioAvulsoTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(*Amostras.PERMISSOES)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private lateinit var faixas: List<Faixa>

    private fun <T> main(f: () -> T): T { var r: Any? = null; inst.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }

    private fun espera(msg: String, cond: () -> Boolean) {
        val fim = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < fim) { if (main(cond)) return; Thread.sleep(100) }
        error("Esperei demais: $msg")
    }

    /** O pedido como o app de arquivos faz: só o endereço e o tipo, e o sistema acha quem abre. */
    private fun pedido(uri: Uri) = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "audio/mpeg").setPackage(ctx.packageName).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    private fun abrir(f: Faixa): AudioAvulso {
        val a = inst.startActivitySync(pedido(f.uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertTrue("abriu ${a.javaClass.simpleName}", a is AudioAvulso)
        return a as AudioAvulso
    }

    @Before fun prepara() {
        Amostras.instalar(ctx)
        faixas = Biblioteca.carregar(ctx, 30_000, emptySet()).filter { it.pasta == Amostras.PASTA }
        main { Ajustes.mudarTocarListaInteira(true); Motor.limparFila() }
    }

    @After fun para() = main { Motor.player.pause(); Motor.limparFila() }

    @Test fun tocaSemMexerNaFila() {
        val tela = Amostras.abrirTela()
        main { Motor.tocar(faixas, 2, "Faixas") }
        espera("app tocando") { Motor.player.isPlaying }
        val fila = main { Motor.fila.map { it.id } }
        val alvo = faixas.first { it.titulo == "Odeon" }
        val a = abrir(alvo)
        espera("cartão tocando") { a.player?.isPlaying == true && a.player!!.currentPosition > 500 }
        espera("dados do arquivo") { a.faixa?.titulo == "Odeon" }
        // O som passa de um para o outro, e a fila do app não muda
        espera("app pausado") { !Motor.player.isPlaying }
        assertEquals(fila, main { Motor.fila.map { it.id } })
        assertEquals(2, main { Motor.player.currentMediaItemIndex })
        val p = main { a.player!! }
        main { a.finish() }
        espera("cartão fechado") { a.lifecycle.currentState == Lifecycle.State.DESTROYED }
        assertFalse(main { p.isPlaying })
        tela.close()
    }

    @Test fun pausaForaDaTela() {
        ActivityScenario.launch<AudioAvulso>(pedido(faixas.first().uri)).use { cena ->
            lateinit var a: AudioAvulso
            cena.onActivity { a = it }
            espera("tocando") { a.player?.isPlaying == true }
            cena.moveToState(Lifecycle.State.CREATED)
            espera("pausado") { a.player?.isPlaying == false }
            // Voltar não faz barulho sozinho
            cena.moveToState(Lifecycle.State.RESUMED)
            Thread.sleep(800)
            assertFalse(main { a.player!!.isPlaying })
        }
    }

    @Test fun passaParaOApp() {
        val alvo = faixas.first { it.titulo == "Clair de Lune" }
        val a = abrir(alvo)
        espera("tocando") { a.player?.isPlaying == true }
        main { a.player!!.seekTo(20_000) }
        espera("no ponto") { a.player!!.isPlaying && a.player!!.currentPosition >= 20_000 }
        main { a.abrirNoApp() }
        espera("app tocando o arquivo") { Motor.player.isPlaying && Motor.fila.singleOrNull()?.titulo == "Clair de Lune" && Motor.player.currentPosition >= 20_000 }
        assertEquals(alvo.uri, main { Motor.atual!!.uri })
        espera("cartão fechado") { a.lifecycle.currentState == Lifecycle.State.DESTROYED }
    }

    @Test fun prints() {
        fun shell(c: String) { inst.uiAutomation.executeShellCommand(c).close(); Thread.sleep(1200) }
        for (tema in listOf("claro", "escuro")) {
            shell("cmd uimode night " + if (tema == "escuro") "yes" else "no")
            shell("input keyevent 3")
            val a = abrir(faixas.first { it.titulo == "Ó Abre Alas" })
            espera("tocando") { a.player?.isPlaying == true && a.faixa != null }
            main { a.player!!.seekTo(12_000) }
            Thread.sleep(2500)
            val b = inst.uiAutomation.takeScreenshot()
            val pasta = File(ctx.getExternalFilesDir(null), "prints").apply { mkdirs() }
            File(pasta, "avulso_$tema.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            main { a.finish() }
            espera("fechado") { a.lifecycle.currentState == Lifecycle.State.DESTROYED }
        }
        shell("cmd uimode night no")
    }
}
