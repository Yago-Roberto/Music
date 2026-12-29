// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.music.yrrc.data.PERMISSAO_MUSICAS

/**
 * Põe as músicas de exemplo (scripts/amostras.py) na biblioteca do emulador, em Music/Amostras, e espera
 * o sistema ler as etiquetas. Os arquivos ficam como do app, então ele os vê mesmo antes da permissão.
 */
object Amostras {
    /** As que o app pede em cada Android. */
    val PERMISSOES: Array<String> = if (Build.VERSION.SDK_INT >= 33) arrayOf(PERMISSAO_MUSICAS, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(PERMISSAO_MUSICAS)
    const val PASTA = "Music/Amostras/"
    val titulos = listOf("Ó Abre Alas", "Odeon", "Gymnopédie n.º 1", "Tico-Tico no Fubá", "Clair de Lune", "Brejeiro", "Atraente", "Corta-Jaca", "Arabesque n.º 1")

    /**
     * Abre o app e espera a biblioteca. Desde o Android 15 só pede o áudio quem está na tela ou já toca em
     * segundo plano, então sem isto o sistema recusa a música do teste.
     */
    fun abrirTela(): ActivityScenario<MainActivity> {
        val cena = ActivityScenario.launch(MainActivity::class.java)
        val fim = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < fim) {
            var pronto = false
            cena.onActivity { pronto = !it.vm.carregando }
            if (pronto) return cena
            Thread.sleep(200)
        }
        error("A biblioteca não carregou a tempo")
    }

    fun instalar(ctx: Context) {
        val teste = InstrumentationRegistry.getInstrumentation().context
        val colecao = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val nomes = teste.assets.list("amostras")!!.sorted()
        val existentes = HashSet<String>()
        ctx.contentResolver.query(colecao, arrayOf(MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.TITLE),
            "${MediaStore.Audio.Media.RELATIVE_PATH} = ?", arrayOf(PASTA), null)?.use { k ->
            while (k.moveToNext()) existentes += k.getString(0)
        }
        for (n in nomes) {
            if (n in existentes) continue
            val mime = when (n.substringAfterLast('.')) { "flac" -> "audio/flac"; "ogg" -> "audio/ogg"; else -> "audio/mpeg" }
            val v = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, n)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, PASTA)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(colecao, v) ?: error("Não consegui criar $n")
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> teste.assets.open("amostras/$n").use { it.copyTo(o) } }
            ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
        }
        // Espera o sistema ler os títulos das etiquetas
        val fim = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < fim) {
            val lidos = HashSet<String>()
            ctx.contentResolver.query(colecao, arrayOf(MediaStore.Audio.Media.TITLE), "${MediaStore.Audio.Media.RELATIVE_PATH} = ?", arrayOf(PASTA), null)?.use { k ->
                while (k.moveToNext()) lidos += k.getString(0)
            }
            if (lidos.containsAll(titulos)) return
            Thread.sleep(500)
        }
        error("O sistema não leu as etiquetas das amostras a tempo")
    }
}
