// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.util.SizeF
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.music.yrrc.data.Ajustes
import com.music.yrrc.player.Motor
import com.music.yrrc.widget.Aparencia
import com.music.yrrc.widget.CorWidget
import com.music.yrrc.widget.WidgetPlayer
import com.music.yrrc.widget.Widgets
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Põe o widget numa tela inicial de teste, em cada tamanho, e usa os botões dele. */
@RunWith(AndroidJUnit4::class)
class WidgetTest {
    @get:Rule val permissao: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private lateinit var host: AppWidgetHost
    private lateinit var vista: AppWidgetHostView
    private lateinit var tela: ActivityScenario<MainActivity>
    private var id = 0

    private fun <T> main(f: () -> T): T { var r: Any? = null; inst.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }

    private fun espera(msg: String, cond: () -> Boolean) {
        val fim = System.currentTimeMillis() + 60_000
        while (System.currentTimeMillis() < fim) { if (main(cond)) return; Thread.sleep(150) }
        error("Esperei demais: $msg")
    }

    private fun texto(v: Int) = vista.findViewById<TextView>(v)?.text?.toString()

    @Before fun poe() {
        Amostras.instalar(ctx)
        tela = Amostras.abrirTela()
        inst.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)
        main {
            Ajustes.mudarTocarListaInteira(true); Motor.limparFila()
            host = AppWidgetHost(ctx, 77)
            id = host.allocateAppWidgetId()
            val m = AppWidgetManager.getInstance(ctx)
            assertTrue(m.bindAppWidgetIdIfAllowed(id, ComponentName(ctx, WidgetPlayer::class.java)))
            host.startListening()
            vista = host.createView(ctx, id, m.getAppWidgetInfo(id))
        }
        // Com a identidade do sistema, o Android não deixa o app pegar o foco de áudio
        inst.uiAutomation.dropShellPermissionIdentity()
        tamanho(165f, 175f)
    }

    @After fun tira() {
        main { Motor.player.pause(); Motor.limparFila(); host.deleteAppWidgetId(id); host.stopListening() }
        tela.close()
    }

    private fun tamanho(w: Float, h: Float) = main {
        val d = ctx.resources.displayMetrics.density
        // A vista do host desconta as próprias margens; aqui o tamanho pedido é o do widget
        vista.setPadding(0, 0, 0, 0)
        vista.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
        vista.measure(View.MeasureSpec.makeMeasureSpec((w * d).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((h * d).toInt(), View.MeasureSpec.EXACTLY))
        vista.layout(0, 0, (w * d).toInt(), (h * d).toInt())
    }

    private fun print(nome: String, w: Float, h: Float) = main {
        val b = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, b.width.toFloat(), b.height.toFloat(), intArrayOf(0xFF2B2E7A.toInt(), 0xFFE0568F.toInt(), 0xFFF2B263.toInt()), null, Shader.TileMode.CLAMP) })
        vista.draw(c)
        val pasta = File(ctx.getExternalFilesDir(null), "prints").apply { mkdirs() }
        File(pasta, "widget_$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tocarAlbum() {
        espera("biblioteca") { var n = 0; tela.onActivity { n = it.vm.albuns.size }; n > 0 }
        tela.onActivity { a -> val al = a.vm.albuns.first { it.titulo == "Valsas e polcas" }; Motor.tocar(al.faixas, 0, "Valsas e polcas") }
    }

    @Test fun cadaTamanhoComOSeuDesenho() {
        tocarAlbum()
        espera("tocando") { Motor.tocando }
        // Pausada, para a faixa não mudar durante os prints
        main { Motor.ir(14_000); Motor.player.pause() }
        // Tamanhos da grade 4x5 da One UI, medidos em um Galaxy S24, e alguns de outros launchers
        val casos = listOf(
            Triple("1x1", 55f to 63f, false to false), Triple("2x1", 138f to 63f, false to false), Triple("4x1", 304f to 63f, true to false),
            Triple("2x2", 138f to 156f, true to false), Triple("3x2", 221f to 156f, true to false), Triple("2x3", 138f to 249f, true to true),
            Triple("4x2", 304f to 156f, true to true), Triple("4x3", 304f to 249f, true to true), Triple("4x4", 304f to 341f, true to true),
            Triple("2x2estreito", 104f to 130f, true to false), Triple("2x2largo", 165f to 175f, true to false), Triple("4x2largo", 360f to 175f, true to true),
        )
        for ((k, a) in listOf(Aparencia(CorWidget.Claro, 1), Aparencia(CorWidget.Escuro, 1)).withIndex()) {
            Aparencia.guardar(ctx, id, a); main { Widgets.mudou(ctx) }; Thread.sleep(3000)
            for ((nome, t, tem) in casos) {
                tamanho(t.first, t.second)
                espera("widget $nome") {
                    vista.findViewById<View>(R.id.tocar) != null && (vista.findViewById<View>(R.id.titulo) != null) == tem.first && (vista.findViewById<View>(R.id.capa) != null) == tem.second
                }
                main {
                    // Os três botões inteiros dentro do widget
                    val b = vista.findViewById<View>(R.id.proxima) ?: vista.findViewById(R.id.tocar)
                    val r = android.graphics.Rect()
                    b.getDrawingRect(r); vista.offsetDescendantRectToMyCoords(b, r)
                    assertTrue("botões cortados em $nome: $r de ${vista.width}x${vista.height}", r.left >= 0 && r.right <= vista.width && r.bottom <= vista.height)
                    val capa = vista.findViewById<View>(R.id.capa)
                    if (nome.startsWith("4x2")) { val c = android.graphics.Rect(); capa.getDrawingRect(c); vista.offsetDescendantRectToMyCoords(capa, c); val e = android.graphics.Rect(); val ant = vista.findViewById<View>(R.id.anterior); ant.getDrawingRect(e); vista.offsetDescendantRectToMyCoords(ant, e)
                        assertTrue("arte à esquerda em $nome", c.right < e.left) }
                    // É desta tinta, translúcida, que a tela inicial da Samsung tira o desfoque
                    val tinta = vista.findViewById<View>(android.R.id.background).backgroundTintList!!.defaultColor ushr 24
                    assertTrue("tinta $tinta", tinta in 1..254)
                }
                if (tem.first) espera("título em $nome") { texto(R.id.titulo) == "Ó Abre Alas" }
                if (tem.second) assertNotNull(main { vista.findViewById<ImageView>(R.id.capa).drawable })
                tamanho(t.first, t.second)
                print("${nome}_${if (k == 0) "claro" else "escuro"}", t.first, t.second)
            }
        }
    }

    /** Na tela de verdade, com aceleração gráfica: é nela que os cantos da capa são recortados. */
    @Test fun naTela() {
        tocarAlbum()
        espera("tocando") { texto(R.id.titulo) == "Ó Abre Alas" && vista.findViewById<View>(R.id.tocar).contentDescription == "Pausar" }
        val d = ctx.resources.displayMetrics.density
        tela.onActivity { a ->
            a.setContentView(FrameLayout(a).apply {
                setBackgroundColor(0xFF7D2BE6.toInt())
                addView(vista, FrameLayout.LayoutParams((360 * d).toInt(), (281 * d).toInt(), Gravity.CENTER))
            })
            vista.updateAppWidgetSize(Bundle(), listOf(SizeF(360f, 281f)))
        }
        espera("capa") { vista.findViewById<ImageView>(R.id.capa)?.drawable != null }
        Thread.sleep(2500)
        val b = inst.uiAutomation.takeScreenshot()
        val pasta = File(ctx.getExternalFilesDir(null), "prints").apply { mkdirs() }
        File(pasta, "widget_na_tela.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun botoesDoWidget() {
        espera("vazio") { texto(R.id.titulo) == "Nada tocando" }
        tocarAlbum()
        espera("título") { texto(R.id.titulo) == "Ó Abre Alas" && vista.findViewById<View>(R.id.tocar).contentDescription == "Pausar" }
        main { vista.findViewById<View>(R.id.tocar).performClick() }
        espera("pausar") { !Motor.tocando && vista.findViewById<View>(R.id.tocar).contentDescription == "Tocar" }
        main { vista.findViewById<View>(R.id.proxima).performClick() }
        espera("próxima") { Motor.atual?.titulo == "Atraente" && texto(R.id.titulo) == "Atraente" }
        main { vista.findViewById<View>(R.id.tocar).performClick() }
        espera("tocar") { Motor.tocando && vista.findViewById<View>(R.id.tocar).contentDescription == "Pausar" }
    }
}
