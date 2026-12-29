// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Abas da biblioteca, na ordem em que aparecem. */
enum class Aba(val rotulo: String) { Faixas("Faixas"), Albuns("Álbuns"), Artistas("Artistas"), Generos("Gêneros") }

/** Ajustes do app, guardados no aparelho. Cada um é um estado do Compose, então a tela acompanha. */
object Ajustes {
    private lateinit var p: SharedPreferences

    fun abrir(ctx: Context) {
        if (::p.isInitialized) return
        p = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        fade = p.getInt("fade", 0)
        ignorarSilencio = p.getBoolean("ignorarSilencio", false)
        normalizar = p.getBoolean("normalizar", true)
        velocidade = p.getFloat("velocidade", 1f)
        tom = p.getFloat("tom", 1f)
        ignorarCurtos = p.getBoolean("ignorarCurtos", true)
        pastasExcluidas = p.getStringSet("pastasExcluidas", emptySet())!!.toSet()
        abas = p.getString("abas", null)?.split(',')?.mapNotNull { n -> Aba.entries.firstOrNull { it.name == n } }
            ?.takeIf { it.isNotEmpty() } ?: Aba.entries.toList()
        semDuplicadas = p.getBoolean("semDuplicadas", true)
        tocarListaInteira = p.getBoolean("tocarListaInteira", true)
        externosIniciam = p.getBoolean("externosIniciam", false)
        repeticao = p.getInt("repeticao", 0)
        ordem = Ordem.entries.firstOrNull { it.name == p.getString("ordem", null) } ?: Ordem.Titulo
        crescente = p.getBoolean("crescente", true)
        tamanhoLetra = p.getInt("tamanhoLetra", 28)
        pastaLetras = p.getString("pastaLetras", null)
        equalizador = p.getString("equalizador10", null)
        acoesAbertas = p.getBoolean("acoesAbertas", true)
    }

    private fun gravar(f: SharedPreferences.Editor.() -> Unit) { if (::p.isInitialized) p.edit().apply(f).apply() }

    /** Segundos de fade entre as faixas; zero desliga. */
    var fade by mutableStateOf(0); private set
    var ignorarSilencio by mutableStateOf(false); private set
    var normalizar by mutableStateOf(true); private set
    var velocidade by mutableStateOf(1f); private set
    var tom by mutableStateOf(1f); private set
    var ignorarCurtos by mutableStateOf(true); private set
    var pastasExcluidas by mutableStateOf(emptySet<String>()); private set
    var abas by mutableStateOf(Aba.entries.toList()); private set
    var semDuplicadas by mutableStateOf(true); private set
    var tocarListaInteira by mutableStateOf(true); private set
    var externosIniciam by mutableStateOf(false); private set
    /** Como a fila repete, no valor do player: não repete, só a faixa ou a fila toda. */
    var repeticao by mutableStateOf(0); private set
    var ordem by mutableStateOf(Ordem.Titulo); private set
    var crescente by mutableStateOf(true); private set
    var tamanhoLetra by mutableStateOf(28); private set
    /** Pasta escolhida pela pessoa para procurar arquivos .lrc, como endereço de árvore do sistema. */
    var pastaLetras by mutableStateOf<String?>(null); private set
    /** Como está o equalizador, no formato que o Equalizacao lê. */
    var equalizador by mutableStateOf<String?>(null); private set

    /** A pílula de ações do player, que abre e fecha na setinha. */
    var acoesAbertas by mutableStateOf(true); private set

    fun mudarFade(v: Int) { fade = v; gravar { putInt("fade", v) } }
    fun mudarIgnorarSilencio(v: Boolean) { ignorarSilencio = v; gravar { putBoolean("ignorarSilencio", v) } }
    fun mudarNormalizar(v: Boolean) { normalizar = v; gravar { putBoolean("normalizar", v) } }
    fun mudarVelocidade(v: Float, t: Float) { velocidade = v; tom = t; gravar { putFloat("velocidade", v); putFloat("tom", t) } }
    fun mudarIgnorarCurtos(v: Boolean) { ignorarCurtos = v; gravar { putBoolean("ignorarCurtos", v) } }
    fun mudarPastasExcluidas(v: Set<String>) { pastasExcluidas = v; gravar { putStringSet("pastasExcluidas", v) } }
    fun mudarAbas(v: List<Aba>) { abas = v.ifEmpty { listOf(Aba.Faixas) }; gravar { putString("abas", abas.joinToString(",") { it.name }) } }
    fun mudarSemDuplicadas(v: Boolean) { semDuplicadas = v; gravar { putBoolean("semDuplicadas", v) } }
    fun mudarTocarListaInteira(v: Boolean) { tocarListaInteira = v; gravar { putBoolean("tocarListaInteira", v) } }
    fun mudarExternosIniciam(v: Boolean) { externosIniciam = v; gravar { putBoolean("externosIniciam", v) } }
    fun mudarRepeticao(v: Int) { repeticao = v; gravar { putInt("repeticao", v) } }
    fun mudarOrdem(o: Ordem, c: Boolean) { ordem = o; crescente = c; gravar { putString("ordem", o.name); putBoolean("crescente", c) } }
    fun mudarTamanhoLetra(v: Int) { tamanhoLetra = v; gravar { putInt("tamanhoLetra", v) } }
    fun mudarPastaLetras(v: String?) { pastaLetras = v; gravar { putString("pastaLetras", v) } }
    fun mudarAcoesAbertas(v: Boolean) { acoesAbertas = v; gravar { putBoolean("acoesAbertas", v) } }
    fun mudarEqualizador(v: String?) { equalizador = v; gravar { putString("equalizador10", v) } }

    const val CURTO_MS = 30_000L
}
