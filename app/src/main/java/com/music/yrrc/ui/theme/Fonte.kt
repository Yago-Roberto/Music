// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.view.ContextThemeWrapper
import android.widget.TextView
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Fonte da interface do aparelho. O Compose usa Roboto por conta própria; aqui a fonte vem do tema do
 * fabricante, que é o que os apps do sistema seguem. Na One UI, "sec" é o nome da família One UI Sans.
 */
private fun fonteDoSistema(ctx: Context): Typeface {
    val doTema = runCatching {
        TextView(ContextThemeWrapper(ctx, android.R.style.Theme_DeviceDefault_DayNight)).typeface
    }.getOrNull()
    if (doTema != null && doTema != Typeface.DEFAULT) return doTema
    // Família que não existe no aparelho volta como a fonte padrão
    return Typeface.create("sec", Typeface.NORMAL) ?: Typeface.DEFAULT
}

private class CarregaFonte(private val base: Typeface) : AndroidFont.TypefaceLoader {
    override fun loadBlocking(context: Context, font: AndroidFont): Typeface =
        Typeface.create(base, font.weight.weight, font.style == FontStyle.Italic)

    override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface = loadBlocking(context, font)
}

private class FonteSistema(override val weight: FontWeight, override val style: FontStyle, carrega: CarregaFonte) :
    AndroidFont(FontLoadingStrategy.Blocking, carrega, FontVariation.Settings())

/** Família com todos os pesos, para o título fino e os rótulos em negrito saírem na mesma fonte. */
fun familiaDoSistema(ctx: Context): FontFamily {
    val carrega = CarregaFonte(fonteDoSistema(ctx))
    return FontFamily((100..900 step 100).flatMap { p ->
        listOf(FontStyle.Normal, FontStyle.Italic).map { FonteSistema(FontWeight(p), it, carrega) }
    })
}

/** Estilos do Material com a fonte do sistema e sem o espaço extra entre letras, que a One UI não usa. */
fun tipografia(f: FontFamily): Typography {
    fun TextStyle.s() = copy(fontFamily = f, letterSpacing = 0.sp)
    return Typography().run {
        copy(
            displayLarge = displayLarge.s(), displayMedium = displayMedium.s(), displaySmall = displaySmall.s(),
            headlineLarge = headlineLarge.s(), headlineMedium = headlineMedium.s(), headlineSmall = headlineSmall.s(),
            titleLarge = titleLarge.s(), titleMedium = titleMedium.s(), titleSmall = titleSmall.s(),
            bodyLarge = bodyLarge.s(), bodyMedium = bodyMedium.s(), bodySmall = bodySmall.s(),
            labelLarge = labelLarge.s(), labelMedium = labelMedium.s(), labelSmall = labelSmall.s(),
        )
    }
}

/**
 * Estilo de todo Text sem estilo próprio. A linha fixa de 24sp do bodyLarge sobrava nas letras pequenas e
 * desalinhava ícone e rótulo nas barras; em proporção, vale para qualquer tamanho. Fica fora da
 * [tipografia] porque os campos de texto do Material animam entre bodyLarge e bodySmall, e misturar em
 * com sp nessa conta derruba o app.
 */
fun textoPadrao(t: Typography): TextStyle = t.bodyLarge.copy(
    lineHeight = 1.3.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)
