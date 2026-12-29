// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Campo de texto da One UI: só uma linha embaixo, sem caixa.
 * Com [focar], abre o teclado e deixa o texto inicial selecionado, para digitar por cima.
 */
@Composable
fun CampoLinha(
    valor: String,
    aoMudar: (String) -> Unit,
    modifier: Modifier = Modifier,
    dica: String = "",
    /** Nome do campo para o leitor de tela, quando a dica não basta. */
    nome: String = dica,
    erro: String? = null,
    focar: Boolean = false,
    umaLinha: Boolean = true,
    transformacao: VisualTransformation = VisualTransformation.None,
    teclado: KeyboardOptions = KeyboardOptions.Default,
    acoes: KeyboardActions = KeyboardActions.Default,
) {
    val cs = MaterialTheme.colorScheme
    val foco = remember { FocusRequester() }
    val interacao = remember { MutableInteractionSource() }
    val focado by interacao.collectIsFocusedAsState()
    var campo by remember { mutableStateOf(TextFieldValue(valor, if (focar) TextRange(0, valor.length) else TextRange(valor.length))) }
    // Quem chama pode recusar ou limpar o que foi digitado
    val atual = if (campo.text == valor) campo else TextFieldValue(valor, TextRange(valor.length))
    val linha by animateColorAsState(
        when { erro != null -> cs.error; focado -> cs.onBackground; else -> cs.onBackground.copy(alpha = 0.3f) }, label = "linha")
    if (focar) LaunchedEffect(Unit) { foco.requestFocus() }
    Column(modifier.fillMaxWidth()) {
        BasicTextField(
            atual, { campo = it; if (it.text != valor) aoMudar(it.text) },
            Modifier.fillMaxWidth().focusRequester(foco).semantics {
                if (nome.isNotEmpty()) contentDescription = nome
                if (erro != null) error(erro)
            },
            textStyle = TextStyle(fontSize = 18.sp, color = cs.onBackground, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
            singleLine = umaLinha, maxLines = if (umaLinha) 1 else 6,
            cursorBrush = SolidColor(cs.primary), interactionSource = interacao,
            visualTransformation = transformacao, keyboardOptions = teclado, keyboardActions = acoes,
            decorationBox = { texto ->
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    if (valor.isEmpty() && dica.isNotEmpty()) Text(dica, fontSize = 18.sp, color = cs.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1)
                    texto()
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(2.dp).background(linha))
        if (erro != null) Text(erro, Modifier.padding(top = 6.dp), fontSize = 13.sp, color = cs.error)
    }
}
