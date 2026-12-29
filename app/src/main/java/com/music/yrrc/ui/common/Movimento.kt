// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

/** O que as telas precisam para levar um elemento de uma para a outra, como a capa do player para a letra. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalCompartilhado = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalCena = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Marca o mesmo elemento em duas telas: na troca, ele viaja de um lugar para o outro. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.viaja(chave: String): Modifier {
    val escopo = LocalCompartilhado.current ?: return this
    val cena = LocalCena.current ?: return this
    return with(escopo) { this@viaja.sharedElement(rememberSharedContentState(chave), cena) }
}

/** Cantos da capa conforme o tamanho: 12dp na letra e na fila e 30dp no player, para crescer sem pular. */
val FormaCapa = RoundedCornerShape(object : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float = with(density) { 9.dp.toPx() } + shapeSize.minDimension * 0.0675f
})

/** O botão cede um pouco enquanto o dedo está nele. */
@Composable
fun Modifier.cede(toque: InteractionSource, ate: Float = 0.88f): Modifier {
    val apertado by toque.collectIsPressedAsState()
    val s by animateFloatAsState(if (apertado) ate else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "cede")
    return graphicsLayer { scaleX = s; scaleY = s }
}

/** Dá um pulinho quando [ligado] passa a valer, como no coração das favoritas. */
@Composable
fun Modifier.pulsa(ligado: Boolean, chave: Any?): Modifier {
    val s = remember { Animatable(1f) }
    var antes by remember(chave) { mutableStateOf(ligado) }
    LaunchedEffect(ligado, chave) {
        if (ligado && !antes) {
            s.animateTo(1.35f, tween(110))
            s.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        } else s.snapTo(1f)
        antes = ligado
    }
    return graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** Ícone que troca crescendo e sumindo, em vez de mudar de uma vez. */
@Composable
fun GlyphVivo(g: G, tint: Color, size: Dp = 24.dp) {
    AnimatedContent(g, transitionSpec = {
        (scaleIn(tween(200), initialScale = 0.55f) + fadeIn(tween(160))) togetherWith (scaleOut(tween(140), targetScale = 0.55f) + fadeOut(tween(110)))
    }, contentAlignment = Alignment.Center, label = "icone") { Glyph(it, tint, size = size) }
}

/**
 * Conta de 0 a 1 a cada [periodo] milissegundos, sem parar, com um quadro só a cada [pausa]: enfeites não precisam da
 * taxa inteira da tela, e assim gastam pouca bateria. Para com o app fora da tela ou sem animações no sistema.
 */
@Composable
fun rememberVolta(periodo: Int, pausa: Long): FloatState {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(periodo, pausa) {
        while ((coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f) {
            withFrameMillis { t.floatValue = (it % periodo) / periodo.toFloat() }
            delay(pausa)
        }
    }
    return t
}

/** Barrinhas da faixa que está tocando. Pausadas, ficam baixas e paradas, sem gastar quadros. */
@Composable
fun Barrinhas(tocando: Boolean, cor: Color, tamanho: Dp) {
    if (tocando) {
        val t = rememberVolta(1600, 90)
        DesenhoBarrinhas(cor, tamanho) { i -> 0.55f + 0.4f * sin(2 * PI.toFloat() * (t.floatValue * (i + 1) + i * 0.31f)) }
    } else DesenhoBarrinhas(cor, tamanho) { 0.22f }
}

@Composable
private fun DesenhoBarrinhas(cor: Color, tamanho: Dp, altura: (Int) -> Float) {
    Canvas(Modifier.size(tamanho)) {
        val e = size.width / 5.5f
        for (i in 0..2) {
            val x = size.width / 2 + (i - 1) * e * 1.8f
            val h = (size.height - e) * altura(i).coerceIn(0.1f, 1f)
            drawLine(cor, Offset(x, size.height - e / 2), Offset(x, size.height - e / 2 - h), e, StrokeCap.Round)
        }
    }
}
