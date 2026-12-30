// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc

import androidx.compose.ui.unit.dp
import com.music.yrrc.ui.Arranjo
import com.music.yrrc.ui.ArranjoPlayer
import com.music.yrrc.ui.Dobra
import com.music.yrrc.ui.arranjo
import com.music.yrrc.ui.arranjoPlayer
import com.music.yrrc.ui.paginas
import org.junit.Assert.assertEquals
import org.junit.Test

class ArranjoTest {
    private fun horizontal(meio: Boolean, y: Int) = Dobra(false, meio, y.dp, y.dp)
    private fun vertical(meio: Boolean, x: Int, largura: Int = 0) = Dobra(true, meio, x.dp, (x + largura).dp)

    @Test fun celularFicaComoEra() {
        for ((l, a) in listOf(360 to 740, 411 to 890, 480 to 1040)) {
            assertEquals("$l x $a", Arranjo.CELULAR, arranjo(l.dp, a.dp))
            assertEquals("$l x $a", ArranjoPlayer.INTEIRO, arranjoPlayer(l.dp, a.dp, null))
        }
    }

    @Test fun celularDeitado() {
        for ((l, a) in listOf(640 to 360, 780 to 360, 890 to 411, 1040 to 480)) {
            assertEquals("$l x $a", Arranjo.CELULAR, arranjo(l.dp, a.dp))
            assertEquals("$l x $a", ArranjoPlayer.DEITADO, arranjoPlayer(l.dp, a.dp, null))
        }
        // metade da tela deitada: estreita demais para dois lados
        assertEquals(ArranjoPlayer.INTEIRO, arranjoPlayer(445.dp, 411.dp, null))
    }

    @Test fun tablets() {
        assertEquals(Arranjo.TABLET, arranjo(1280.dp, 800.dp))
        assertEquals(ArranjoPlayer.PAGINAS, arranjoPlayer(1280.dp, 800.dp, null))
        assertEquals(Arranjo.TABLET_EM_PE, arranjo(800.dp, 1280.dp))
        assertEquals(ArranjoPlayer.INTEIRO, arranjoPlayer(800.dp, 1280.dp, null))
        // meia tela do tablet deitado, e a janela baixa que sobra quando ela é partida em cima e embaixo
        assertEquals(Arranjo.LIVRO, arranjo(640.dp, 800.dp))
        assertEquals(Arranjo.CELULAR, arranjo(1280.dp, 400.dp))
        // um terço da tela
        assertEquals(Arranjo.CELULAR, arranjo(420.dp, 800.dp))
    }

    @Test fun dobravelAberto() {
        for ((l, a) in listOf(673 to 841, 750 to 832, 832 to 750, 841 to 673)) {
            assertEquals("$l x $a", Arranjo.LIVRO, arranjo(l.dp, a.dp))
            assertEquals("$l x $a", ArranjoPlayer.PAGINAS, arranjoPlayer(l.dp, a.dp, vertical(false, l / 2)))
        }
        // em livro, meio aberto, a dobra já fica entre as duas páginas
        assertEquals(ArranjoPlayer.PAGINAS, arranjoPlayer(750.dp, 832.dp, vertical(true, 375)))
    }

    @Test fun meioAberto() {
        assertEquals(ArranjoPlayer.MESA, arranjoPlayer(832.dp, 750.dp, horizontal(true, 375)))
        assertEquals(ArranjoPlayer.FLIP, arranjoPlayer(412.dp, 960.dp, horizontal(true, 480)))
        // esticado, a dobra não separa nada
        assertEquals(ArranjoPlayer.PAGINAS, arranjoPlayer(832.dp, 750.dp, horizontal(false, 375)))
        assertEquals(ArranjoPlayer.INTEIRO, arranjoPlayer(412.dp, 960.dp, horizontal(false, 480)))
        // sem altura para os botões embaixo da dobra
        assertEquals(ArranjoPlayer.INTEIRO, arranjoPlayer(412.dp, 700.dp, horizontal(true, 400)))
    }

    @Test fun paginasSeguemADobra() {
        assertEquals(375.dp to 0.dp, paginas(750.dp, vertical(false, 375)))
        assertEquals(360.dp to 30.dp, paginas(750.dp, vertical(true, 360, 30)))
        // sem dobra, ou com ela fora do meio da janela, metade para cada uma
        assertEquals(400.dp to 0.dp, paginas(800.dp, null))
        assertEquals(400.dp to 0.dp, paginas(800.dp, vertical(false, 100)))
        assertEquals(400.dp to 0.dp, paginas(800.dp, horizontal(true, 400)))
    }
}
