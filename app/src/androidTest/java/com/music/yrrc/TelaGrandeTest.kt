// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.Intent
import android.graphics.Bitmap
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.Pagina
import com.music.yrrc.ui.Tela
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Muda o tamanho da tela com o app aberto, como acontece ao abrir e fechar um dobrável, e confere que a arrumação
 * acompanha e que nada se perde. Os prints ficam na mesma pasta dos outros.
 */
@RunWith(AndroidJUnit4::class)
class TelaGrandeTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(*Amostras.PERMISSOES)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    private fun shell(cmd: String) = inst.uiAutomation.executeShellCommand(cmd).close()

    /** Tamanho em dp, com a densidade fixa em 320. */
    private fun tela(largura: Int, altura: Int) { shell("wm density 320"); shell("wm size ${largura * 2}x${altura * 2}"); Thread.sleep(2500) }

    @After fun volta() { shell("wm size reset"); shell("wm density reset"); shell("settings put global animator_duration_scale 1"); Thread.sleep(2000) }

    private fun ate(oque: String, condicao: () -> Boolean) {
        val fim = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < fim) { if (condicao()) return; Thread.sleep(300) }
        print("falha_" + oque.filter { it.isLetterOrDigit() })
        assertTrue("$oque; na tela: ${textos(inst.uiAutomation.rootInActiveWindow).take(40)}", condicao())
    }

    /** O Compose não atende a busca por texto do sistema, por isso a árvore é percorrida nó a nó. */
    private fun textos(no: AccessibilityNodeInfo?): List<String> =
        if (no == null) emptyList() else listOfNotNull(no.text?.toString().takeIf { no.isVisibleToUser }) + (0 until no.childCount).flatMap { textos(no.getChild(it)) }

    private fun naTela(texto: String) = texto in textos(inst.uiAutomation.rootInActiveWindow)

    private fun print(nome: String) {
        inst.waitForIdleSync()
        val b: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
        val pasta = File(ctx.getExternalFilesDir(null), "prints").apply { mkdirs() }
        File(pasta, "$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun mudaDeTamanhoComOAppAberto() {
        Amostras.instalar(ctx)
        shell("settings put global animator_duration_scale 0")
        shell("cmd uimode night no")
        tela(411, 890)
        val cena = ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java))
        lateinit var primeira: MainActivity
        cena.onActivity { primeira = it }
        ate("carregou as músicas") { !primeira.vm.carregando && primeira.vm.faixas.size >= Amostras.titulos.size }
        cena.onActivity { a ->
            a.vm.pilha.retainAll(listOf(Tela.Inicio)); a.vm.aba = 0
            Motor.tocar(a.vm.albuns.first { it.titulo == "Valsas e polcas" }.faixas, 0, "Valsas e polcas")
            Motor.player.pause()
            a.vm.ir(Tela.Tocando); a.vm.ir(Tela.Letra)
        }
        ate("celular mostra só a letra") { naTela("Letra") && !naTela("Tocando de") }

        tela(890, 411)
        ate("celular deitado mostra os versos ao lado dos botões") { naTela("Letra · Sincronizada") && naTela("Ó abre alas") }
        cena.onActivity { assertSame("a tela não pode recomeçar", primeira, it) }
        print("deitado_letra")

        tela(750, 832)
        ate("dobrável aberto mostra o player ao lado da letra") { naTela("Tocando de") && naTela("Som") }
        cena.onActivity { assertSame("a tela não pode recomeçar", primeira, it); assertEquals(Pagina.LETRA, it.vm.paginaAtual) }
        print("grande_dobravel_player")
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        ate("um voltar fecha o player inteiro") { primeira.vm.tela == Tela.Inicio }
        ate("dobrável aberto mostra a lista e o player") { naTela("Tocando de") && naTela("Pastas") }
        print("grande_dobravel")

        tela(1280, 800)
        ate("tablet mostra o menu lateral") { naTela("Configurações") && naTela("Salvar como playlist") }
        print("grande_tablet")
        tela(800, 1280)
        ate("tablet em pé mostra a coluna de ícones") { !naTela("Salvar como playlist") && naTela("Pastas") }
        print("grande_tablet_em_pe")

        tela(411, 890)
        ate("fechado, volta a ser celular") { naTela("Pastas") && !naTela("Tocando de") }
        cena.onActivity { assertSame(primeira, it) }
        cena.close()
    }
}
