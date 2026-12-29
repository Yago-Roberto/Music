// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** Fundo da One UI: cinza claro de baixo contraste no modo claro e preto no escuro, como no guia. */
val FundoClaro = Color(0xFFF2F2F2)
val FundoEscuro = Color(0xFF000000)

/** Tema com as cores dinâmicas do sistema (paleta da One UI / Material You). */
@Composable
fun MusicaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val base = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    val scheme = if (dark) {
        base.copy(
            background = FundoEscuro,
            surface = FundoEscuro,
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Color(0xFF999999),   // texto secundário do guia
            surfaceContainerLowest = Color(0xFF0F0F0F),
            surfaceContainerLow = Color(0xFF1A1A1A),
            surfaceContainer = Color(0xFF252525),   // bloco de foco do guia
            surfaceContainerHigh = Color(0xFF303030),
            surfaceContainerHighest = Color(0xFF3B3B3B),
        )
    } else {
        base.copy(
            background = FundoClaro,
            surface = FundoClaro,
            onBackground = Color.Black,
            onSurface = Color.Black,
            // O guia pede #909090, mas ele não chega ao contraste mínimo de 4,5:1 que o mesmo guia
            // exige para texto pequeno; #6E6E6E é o tom mais próximo que chega.
            onSurfaceVariant = Color(0xFF6E6E6E),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFAFAFA),
            surfaceContainer = Color(0xFFFAFAFA),   // bloco de foco do guia
            surfaceContainerHigh = Color(0xFFE6E6E6),
            surfaceContainerHighest = Color(0xFFDADADA),
        )
    }
    // Trocar a fonte nas configurações recria a tela, então basta ler uma vez por configuração
    val config = LocalConfiguration.current
    val letras = remember(ctx, config) { tipografia(familiaDoSistema(ctx)) }
    MaterialTheme(colorScheme = scheme, typography = letras) { ProvideTextStyle(textoPadrao(letras), content) }
}
