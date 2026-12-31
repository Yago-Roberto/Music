// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Aba
import com.music.yrrc.player.Motor
import com.music.yrrc.ui.Tela
import com.music.yrrc.ui.TipoLista
import com.music.yrrc.ui.common.AtrasDoVidro
import com.music.yrrc.ui.common.Dialogo
import com.music.yrrc.ui.common.Menu
import com.music.yrrc.ui.theme.MusicaTheme
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Os menus e as janelas de vidro fosco: o fundo tem de sair no lugar certo, embaçado e com o véu. */
@RunWith(AndroidJUnit4::class)
class VidroTest {
    @get:org.junit.Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(*Amostras.PERMISSOES)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    private fun shell(cmd: String) { inst.uiAutomation.executeShellCommand(cmd).close(); Thread.sleep(1200) }

    /** Tamanho em dp, com a densidade fixa em 240: o Android 12 só aceita até o dobro da largura do aparelho. */
    private fun tamanho(largura: Int, altura: Int) { shell("wm density 240"); shell("wm size ${largura * 3 / 2}x${altura * 3 / 2}"); Thread.sleep(2500) }

    @After fun volta() {
        shell("wm size reset"); shell("wm density reset"); shell("cmd uimode night no"); shell("settings put global animator_duration_scale 1")
    }

    private fun foto(): Bitmap { Thread.sleep(1500); inst.waitForIdleSync(); return inst.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false) }

    private fun print(nome: String) {
        val pasta = File(ctx.getExternalFilesDir(null), "prints").apply { mkdirs() }
        File(pasta, "$nome.png").outputStream().use { foto().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun acha(no: AccessibilityNodeInfo?, texto: String): AccessibilityNodeInfo? {
        if (no == null) return null
        if (no.isVisibleToUser && (no.text?.toString() == texto || no.contentDescription?.toString() == texto)) return no
        for (i in 0 until no.childCount) acha(no.getChild(i), texto)?.let { return it }
        return null
    }

    private fun espera(texto: String): AccessibilityNodeInfo {
        val fim = System.currentTimeMillis() + 15_000
        var no: AccessibilityNodeInfo? = null
        while (no == null && System.currentTimeMillis() < fim) { no = acha(inst.uiAutomation.rootInActiveWindow, texto); if (no == null) Thread.sleep(300) }
        if (no == null) print("falha_vidro_" + texto.filter { it.isLetterOrDigit() })
        assertNotNull("não achei \"$texto\"", no)
        return no!!
    }

    /** Pelo leitor de tela, e não por um toque no lugar: deitado, o botão pode estar sob a barra de navegação. */
    private fun toca(texto: String) {
        var no: AccessibilityNodeInfo? = espera(texto)
        while (no != null && !no.isClickable) no = no.parent
        assertTrue("\"$texto\" não atende o toque", no?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
    }

    private fun voltar() { inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK); Thread.sleep(800) }

    /**
     * Uma tela metade vermelha, metade azul. No vidro, a passagem de uma cor para a outra tem de cair na mesma coluna
     * que na tela, e cada lado tem de ter a cor do fundo com 78% do véu por cima.
     */
    @Test fun fundoNoLugarCerto() {
        shell("settings put global animator_duration_scale 0")
        for (escuro in listOf(false, true)) {
            shell("cmd uimode night " + if (escuro) "yes" else "no")
            for (menu in listOf(true, false)) {
                val cena = ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java))
                cena.onActivity { a ->
                    a.setContent {
                        MusicaTheme {
                            AtrasDoVidro {
                                Row(Modifier.fillMaxSize()) {
                                    Box(Modifier.weight(1f).fillMaxHeight().background(Color.Red))
                                    Box(Modifier.weight(1f).fillMaxHeight().background(Color.Blue))
                                }
                                // O menu abre por cima da divisa
                                if (menu) Box(Modifier.offset(60.dp, 240.dp).size(10.dp)) {
                                    Menu(true, {}) { Column { Box(Modifier.size(240.dp, 200.dp)); Text("fim") } }
                                } else Dialogo({}, {}, text = { Box(Modifier.height(200.dp)) }, title = { Text("fim") })
                            }
                        }
                    }
                }
                val r = Rect().also { espera("fim").getBoundsInScreen(it) }
                val b = foto()
                val dp = ctx.resources.displayMetrics.density
                val y = if (menu) (r.top - 100 * dp).toInt() else (r.bottom + 110 * dp).toInt()
                val meio = b.width / 2
                val oque = "${if (menu) "menu" else "diálogo"}, ${if (escuro) "escuro" else "claro"}"
                fun ver(x: Int) = b.getPixel(x, y).let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
                val passagem = (meio - 60 * dp.toInt() until meio + 60 * dp.toInt()).first { ver(it).let { (v, _, a) -> a >= v } }
                assertEquals("$oque: divisa fora do lugar", meio.toFloat(), passagem.toFloat(), 3 * dp)
                // longe da divisa o embaçado não mistura mais as duas cores
                val (v, g, a) = ver(meio - (90 * dp).toInt())
                val veu = if (escuro) 0x2E else 0xFF
                fun misto(fundo: Int) = (veu * 0xC7 + fundo * (255 - 0xC7)) / 255f
                assertEquals("$oque: vermelho", misto(255), v.toFloat(), 8f)
                assertEquals("$oque: verde", misto(0), g.toFloat(), 8f)
                assertEquals("$oque: azul", misto(0), a.toFloat(), 14f)
                // e perto dela as duas se misturam
                val (pv, _, pa) = ver(meio)
                assertTrue("$oque: sem embaçado ($pv, $pa)", kotlin.math.abs(pv - pa) < 14)
                cena.close()
            }
        }
    }

    @Test fun telas() {
        Amostras.instalar(ctx)
        shell("settings put global animator_duration_scale 0")
        for (tema in listOf("claro", "escuro")) {
            shell("cmd uimode night " + if (tema == "escuro") "yes" else "no")
            val cena = ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java))
            lateinit var tela: MainActivity
            cena.onActivity { tela = it }
            val fim = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < fim && (tela.vm.carregando || tela.vm.faixas.size < Amostras.titulos.size)) Thread.sleep(300)
            cena.onActivity { a ->
                a.vm.pilha.retainAll(listOf(Tela.Inicio)); a.vm.aba = 0; a.vm.abaBiblioteca = Aba.Faixas
                Motor.tocar(a.vm.albuns.first { it.titulo == "Valsas e polcas" }.faixas, 0, "Valsas e polcas")
                Motor.player.pause()
            }
            Thread.sleep(1500)
            shell("input swipe 540 1500 540 900 400")
            toca("Mais opções"); espera("Configurações"); print("vidro_menu_$tema"); voltar()
            cena.onActivity { it.vm.selecao.add(it.vm.faixas.first().id) }
            toca("Mais"); espera("Tocar a seguir"); print("vidro_menu_selecao_$tema")
            toca("Excluir"); espera("Cancelar"); print("vidro_dialogo_$tema"); voltar()
            cena.onActivity { it.vm.selecao.clear(); it.vm.ir(Tela.Tocando) }
            toca("Mais opções"); espera("Tocar a seguir"); print("vidro_folha_$tema"); voltar()
            cena.onActivity { it.vm.fecharPlayer() }
            for ((nome, l, a) in listOf(Triple("deitado", 890, 411), Triple("dobravel", 750, 832), Triple("tablet", 1280, 800))) {
                tamanho(l, a)
                val f = tela.vm.faixas.first { it.titulo == "Ó Abre Alas" }
                cena.onActivity { it.vm.pilha.retainAll(listOf(Tela.Inicio)); it.vm.ir(Tela.Lista(TipoLista.Album, f.albumId.toString())) }
                Thread.sleep(1500)
                toca("Opções de ${f.titulo}"); espera("Tocar a seguir"); print("vidro_${nome}_$tema"); voltar()
            }
            shell("wm size reset"); shell("wm density reset"); Thread.sleep(2000)
            cena.onActivity { it.vm.pilha.retainAll(listOf(Tela.Inicio)) }
            cena.close()
        }
    }
}
