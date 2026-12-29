// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import android.app.Application
import com.music.yrrc.data.Ajustes
import com.music.yrrc.data.Dados
import com.music.yrrc.player.Motor

class AppMusica : Application() {
    override fun onCreate() {
        super.onCreate()
        Ajustes.abrir(this)
        Dados.abrir(this)
        Motor.iniciar(this)
    }
}
