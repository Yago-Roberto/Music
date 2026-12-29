// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.player

import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** O que o equalizador deve fazer: ganho de cada banda e volume de entrada, em dB. Tudo em zero não mexe no som. */
class AjusteEq(val bandas: FloatArray, val pre: Float) {
    companion object {
        val NEUTRO = AjusteEq(FloatArray(FiltroEq.FREQUENCIAS.size), 0f)

        /** Com [proteger], o volume desce só o que o reforço das bandas passaria do máximo, para o som não estourar. */
        fun de(bandas: List<Float>, pre: Float, proteger: Boolean): AjusteEq {
            val b = bandas.toFloatArray()
            return AjusteEq(b, if (proteger) pre - max(0f, FiltroEq.pico(b) + pre) else pre)
        }
    }
}

/**
 * Equalizador de dez bandas em PCM de 16 bits: um filtro de pico por banda, em série, com as fórmulas do Audio EQ
 * Cookbook de Robert Bristow-Johnson. Os ganhos andam aos poucos até o ajuste novo, para não estalar.
 */
class FiltroEq(private val taxa: Int, private val canais: Int, inicial: AjusteEq) {
    private val n = FREQUENCIAS.size
    private val ganho = inicial.bandas.copyOf()
    private var pre = inicial.pre
    private val c = Array(n) { coeficientes(it, ganho[it], taxa) }
    private val s1 = DoubleArray(n * canais)
    private val s2 = DoubleArray(n * canais)

    /** Lê todo o [de] e escreve o mesmo tanto em [para]. */
    fun processar(de: ByteBuffer, para: ByteBuffer, alvo: AjusteEq) {
        while (de.remaining() >= 2 * canais) {
            val antes = 10.0.pow(pre / 20.0)
            andar(alvo)
            val depois = 10.0.pow(pre / 20.0)
            val quadros = minOf(BLOCO, de.remaining() / (2 * canais))
            val nada = antes == 1.0 && depois == 1.0 && ganho.all { it == 0f }
            if (nada) {
                val fim = de.limit()
                de.limit(de.position() + quadros * 2 * canais)
                para.put(de)
                de.limit(fim)
                continue
            }
            repeat(quadros) { j ->
                val volume = antes + (depois - antes) * (j + 1) / quadros
                for (k in 0 until canais) {
                    var x = de.short * volume
                    for (b in 0 until n) {
                        if (ganho[b] == 0f) continue
                        val q = c[b]
                        val i = b * canais + k
                        val y = q[0] * x + s1[i]
                        s1[i] = q[1] * x - q[3] * y + s2[i]
                        s2[i] = q[2] * x - q[4] * y
                        x = y
                    }
                    para.putShort(x.roundToInt().coerceIn(-32768, 32767).toShort())
                }
            }
        }
    }

    private fun andar(alvo: AjusteEq) {
        pre = passo(pre, alvo.pre)
        for (b in 0 until n) {
            val g = passo(ganho[b], alvo.bandas[b])
            if (g == ganho[b]) continue
            ganho[b] = g
            c[b] = coeficientes(b, g, taxa)
            if (g == 0f) for (k in 0 until canais) { s1[b * canais + k] = 0.0; s2[b * canais + k] = 0.0 }
        }
    }

    private fun passo(de: Float, ate: Float) = if (abs(ate - de) < 0.02f) ate else de + (ate - de) * 0.06f

    companion object {
        val FREQUENCIAS = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        /** Maior reforço ou corte de uma banda, em dB. */
        const val LIMITE = 12f
        private const val BLOCO = 128
        /** Uma oitava de largura, a distância entre as bandas. */
        private const val Q = 1.414

        private fun coeficientes(banda: Int, db: Float, taxa: Int): DoubleArray {
            val f = FREQUENCIAS[banda].toDouble()
            // Em arquivo de taxa baixa, as bandas acima do que ele alcança não fazem nada
            if (f >= taxa * 0.47) return doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0)
            val a = 10.0.pow(db / 40.0)
            val w = 2 * PI * f / taxa
            val alfa = sin(w) / (2 * Q)
            val a0 = 1 + alfa / a
            return doubleArrayOf((1 + alfa * a) / a0, -2 * cos(w) / a0, (1 - alfa * a) / a0, -2 * cos(w) / a0, (1 - alfa / a) / a0)
        }

        /** Quantos dB as [bandas], somadas, dão na frequência [hz]. */
        fun resposta(bandas: FloatArray, hz: Double, taxa: Int = 48_000): Float {
            val w = 2 * PI * hz / taxa
            var db = 0.0
            for (b in bandas.indices) {
                if (bandas[b] == 0f) continue
                val q = coeficientes(b, bandas[b], taxa)
                fun modulo(z0: Double, z1: Double, z2: Double): Double {
                    val re = z0 + z1 * cos(w) + z2 * cos(2 * w)
                    val im = z1 * sin(w) + z2 * sin(2 * w)
                    return sqrt(re * re + im * im)
                }
                db += 20 * log10(modulo(q[0], q[1], q[2]) / modulo(1.0, q[3], q[4]))
            }
            return db.toFloat()
        }

        /** O maior reforço da curva inteira: bandas vizinhas se somam e passam do valor de cada uma. */
        fun pico(bandas: FloatArray): Float = (0..120).maxOf { resposta(bandas, 20.0 * 1000.0.pow(it / 120.0)) }
    }
}
