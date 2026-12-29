// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.data

/** O que mudou nos números das faixas: [troca] leva do número antigo ao novo, e [enderecos] vale para os novos. */
class Conferencia(val troca: Map<Long, Long>, val enderecos: Map<Long, String>)

/** Daqui para baixo, o número é de uma faixa que ainda não apareceu neste aparelho. Longe dos arquivos abertos por fora. */
const val PRIMEIRO_PENDENTE = -(1L shl 40)

/**
 * O Android dá um número a cada música, e as playlists, as favoritas e as letras do app guardam esse número. Num
 * aparelho novo, com os dados vindos do backup, os números são outros. Por isso o app guarda também o endereço
 * ("Music/Choro/odeon.mp3") e, quando o banco de músicas é outro ([outroBanco]), reencontra cada faixa por ele.
 *
 * A que não aparece fica pendente, com um número que não é de música nenhuma, e volta sozinha quando o arquivo chegar.
 */
fun conferirNumeros(usados: Set<Long>, enderecos: Map<Long, String>, biblioteca: Map<Long, String>, outroBanco: Boolean): Conferencia {
    val porEndereco by lazy(LazyThreadSafetyMode.NONE) { HashMap<String, Long>().apply { biblioteca.forEach { (id, e) -> putIfAbsent(e, id) } } }
    val porNome by lazy(LazyThreadSafetyMode.NONE) { biblioteca.entries.groupBy({ it.value.substringAfterLast('/') }, { it.key }) }
    val troca = HashMap<Long, Long>()
    val novos = HashMap<Long, String>()
    var pendente = minOf(PRIMEIRO_PENDENTE, usados.minOrNull() ?: 0L)
    for (id in usados) {
        if (id >= 0 && !outroBanco) { (biblioteca[id] ?: enderecos[id])?.let { novos[id] = it }; continue }
        val e = enderecos[id]
        // Mudou de pasta: vale o nome do arquivo, se só houver um assim
        val achada = e?.let { porEndereco[it] ?: porNome[it.substringAfterLast('/')]?.singleOrNull() }
        when {
            achada != null -> { if (achada != id) troca[id] = achada; novos[achada] = biblioteca.getValue(achada) }
            id >= 0 -> { pendente--; troca[id] = pendente; if (e != null) novos[pendente] = e }
            e != null -> novos[id] = e
        }
    }
    return Conferencia(troca, novos)
}
