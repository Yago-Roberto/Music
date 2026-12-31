// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.yrrc.player.Motor
import com.music.yrrc.player.ServicoMusica
import com.music.yrrc.ui.App
import com.music.yrrc.ui.AppViewModel
import com.music.yrrc.ui.Tela
import com.music.yrrc.ui.common.AtrasDoVidro
import com.music.yrrc.ui.theme.MusicaTheme
import java.util.concurrent.Future

class MainActivity : ComponentActivity() {
    internal val vm: AppViewModel by viewModels()
    private var controle: Future<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) tratar(intent)
        setContent { MusicaTheme { AtrasDoVidro { App(vm) } } }
    }

    /** A tela não é recriada quando o tema muda; sem isto os ícones da barra de status ficam na cor antiga. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }

    override fun onStart() {
        super.onStart()
        if (!vm.permitido && vm.temPermissao()) vm.aoMudarPermissao()
        // Liga a tela ao serviço: é ele que leva a música para a notificação e a mantém tocando em segundo plano
        controle = MediaController.Builder(this, SessionToken(this, ComponentName(this, ServicoMusica::class.java))).buildAsync()
    }

    override fun onStop() {
        controle?.let { MediaController.releaseFuture(it) }
        controle = null
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        tratar(intent)
    }

    private fun tratar(i: Intent?) {
        when {
            i?.action == Intent.ACTION_VIEW && i.data != null -> { Motor.tocarArquivo(this, i.data!!, i.getLongExtra(POSICAO, 0L)); vm.ir(Tela.Tocando) }
            i?.action == ABRIR_PLAYER && Motor.atual != null -> vm.ir(Tela.Tocando)
        }
    }

    companion object {
        const val ABRIR_PLAYER = "com.music.yrrc.ABRIR_PLAYER"
        /** Por onde começar o arquivo que veio do cartão de áudio avulso, em milissegundos. */
        const val POSICAO = "com.music.yrrc.POSICAO"
    }
}
