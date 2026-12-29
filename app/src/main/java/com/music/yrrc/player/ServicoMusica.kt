// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.music.yrrc.MainActivity
import com.music.yrrc.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Serviço que mantém a música tocando com o app fechado. A sessão de mídia leva os controles para a
 * notificação, a tela de bloqueio, o relógio, o carro e os fones,
 * tudo pelo próprio sistema. No Android Auto, também a biblioteca para navegar.
 */
class ServicoMusica : MediaLibraryService() {
    private var sessao: MediaLibrarySession? = null
    private val escopo = MainScope()

    override fun onCreate() {
        super.onCreate()
        Motor.iniciar(this)
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).setAction(MainActivity.ABRIR_PLAYER),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        sessao = MediaLibrarySession.Builder(this, Motor.player, ParaCarro(this, escopo)).setSessionActivity(abrir).build()
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_notificacao) })
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = sessao

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TOCAR) tocarDoWidget()
        return super.onStartCommand(intent, flags, startId)
    }

    /**
     * Tocar pelo widget com o app fechado. O serviço entra em primeiro plano antes de pedir o som, porque o
     * Android nega o foco de áudio a quem não está; a notificação da sessão ocupa o lugar desta em seguida.
     */
    private fun tocarDoWidget() {
        val canal = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(canal, getString(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_NAME_RESOURCE_ID), NotificationManager.IMPORTANCE_LOW))
        val aviso = Notification.Builder(this, canal).setSmallIcon(R.drawable.ic_notificacao).setContentTitle("Abrindo a música").build()
        startForeground(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        escopo.launch {
            if (Motor.prontificar()) {
                sessao?.let(::addSession)
                if (!Motor.tocando) Motor.alternarPlay()
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        // O player fica com o Motor, que a tela também usa; só a sessão termina aqui
        sessao?.release()
        sessao = null
        escopo.cancel()
        super.onDestroy()
    }

    companion object {
        const val TOCAR = "com.music.yrrc.TOCAR"
    }
}
