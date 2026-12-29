// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
package com.music.yrrc.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.PowerManager
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.core.graphics.scale
import com.music.yrrc.MainActivity
import com.music.yrrc.R
import com.music.yrrc.data.Arquivos
import com.music.yrrc.data.Faixa
import com.music.yrrc.player.Motor
import com.music.yrrc.player.ServicoMusica
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Widget do player. Os toques de pausar e trocar de faixa chegam aqui; o de tocar vai direto ao serviço. */
class WidgetPlayer : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) = esperar { Widgets.desenhar(ctx) }

    override fun onDeleted(ctx: Context, ids: IntArray) = ids.forEach { Aparencia.esquecer(ctx, it) }

    override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) {
            PAUSAR -> { Motor.player.pause(); esperar { Widgets.desenhar(ctx) } }
            ANTERIOR -> esperar { if (Motor.prontificar()) Motor.anterior(); Widgets.desenhar(ctx) }
            PROXIMA -> esperar { if (Motor.prontificar()) Motor.proxima(); Widgets.desenhar(ctx) }
            else -> super.onReceive(ctx, i)
        }
    }

    /** Segura o aviso do sistema até [f] terminar, para o processo não ser encerrado no meio. */
    private fun esperar(f: suspend () -> Unit) {
        val fim = goAsync()
        MainScope().launch { try { f() } finally { fim?.finish() } }
    }

    companion object {
        const val PAUSAR = "com.music.yrrc.widget.PAUSAR"
        const val ANTERIOR = "com.music.yrrc.widget.ANTERIOR"
        const val PROXIMA = "com.music.yrrc.widget.PROXIMA"
    }
}

/** Cores do widget: as do telefone, que mudam com o modo escuro, ou presas em um dos modos. */
enum class CorWidget(val rotulo: String, val fundos: List<Int>, val texto: Int, val apoio: Int, val botao: Int, val barra: Int) {
    Telefone("Igual ao telefone", listOf(R.color.widget_fundo0, R.color.widget_fundo1, R.color.widget_fundo2), R.color.widget_texto, R.color.widget_apoio, R.color.widget_botao, R.color.widget_barra),
    Claro("Claro", listOf(R.color.widget_fundo0_claro, R.color.widget_fundo1_claro, R.color.widget_fundo2_claro), R.color.widget_texto_claro, R.color.widget_apoio_claro, R.color.widget_botao_claro, R.color.widget_barra_claro),
    Escuro("Escuro", listOf(R.color.widget_fundo0_escuro, R.color.widget_fundo1_escuro, R.color.widget_fundo2_escuro), R.color.widget_texto_escuro, R.color.widget_apoio_escuro, R.color.widget_botao_escuro, R.color.widget_barra_escuro),
}

/** Aparência de um widget, escolhida ao segurar nele e tocar em configurar. */
data class Aparencia(val cor: CorWidget = CorWidget.Telefone, val nivel: Int = 1) {
    /** Cor do fundo já com a opacidade do nível, que não é a mesma no claro e no escuro. */
    val fundo get() = cor.fundos[nivel.coerceIn(cor.fundos.indices)]

    companion object {
        val NIVEIS = listOf("Baixa", "Média", "Total")
        private fun p(ctx: Context) = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE)

        fun de(ctx: Context, id: Int) = Aparencia(
            CorWidget.entries.firstOrNull { it.name == p(ctx).getString("cor$id", null) } ?: CorWidget.Telefone, p(ctx).getInt("nivel$id", 1))

        fun guardar(ctx: Context, id: Int, a: Aparencia) = p(ctx).edit().putString("cor$id", a.cor.name).putInt("nivel$id", a.nivel).apply()
        fun esquecer(ctx: Context, id: Int) = p(ctx).edit().remove("cor$id").remove("nivel$id").apply()
    }
}

/** O que o widget mostra. */
class EstadoWidget(val faixa: Faixa?, val tocando: Boolean, val progresso: Int, val capa: Bitmap?)

object Widgets {
    /** Um desenho e a largura dos botões de trocar de faixa nele, para os três caberem no espaço. */
    class Modelo(val layout: Int, val lados: Int = LADOS)
    private const val LADOS = 44

    /**
     * Desenho para cada tamanho mínimo: o launcher usa, dos que cabem, o mais próximo do espaço do widget. Na grade 4x5
     * da One UI, 1, 2, 3 e 4 colunas dão 55, 138, 221 e 304 dp; as linhas, 63, 156, 249 e 341. O sistema aceita até 16.
     */
    val TAMANHOS = listOf(
        SizeF(40f, 40f) to Modelo(R.layout.widget_botao),
        SizeF(102f, 40f) to Modelo(R.layout.widget_controles, 28),
        SizeF(130f, 40f) to Modelo(R.layout.widget_controles, 40),
        SizeF(142f, 40f) to Modelo(R.layout.widget_controles),
        SizeF(240f, 40f) to Modelo(R.layout.widget_linha),
        SizeF(102f, 100f) to Modelo(R.layout.widget_medio, 28),
        SizeF(130f, 100f) to Modelo(R.layout.widget_medio, 40),
        SizeF(142f, 100f) to Modelo(R.layout.widget_medio),
        SizeF(240f, 100f) to Modelo(R.layout.widget_medio),
        SizeF(134f, 215f) to Modelo(R.layout.widget_alto, 28),
        SizeF(160f, 215f) to Modelo(R.layout.widget_alto, 40),
        SizeF(166f, 215f) to Modelo(R.layout.widget_alto),
        SizeF(250f, 100f) to Modelo(R.layout.widget_largo, 28),
        SizeF(296f, 100f) to Modelo(R.layout.widget_largo, 40),
        SizeF(312f, 100f) to Modelo(R.layout.widget_largo),
        SizeF(240f, 215f) to Modelo(R.layout.widget_grande),
    )
    private val escopo = MainScope()
    private var pedido: Job? = null

    private fun ids(ctx: Context): IntArray =
        AppWidgetManager.getInstance(ctx)?.getAppWidgetIds(ComponentName(ctx, WidgetPlayer::class.java)) ?: IntArray(0)

    /** O player mudou. Mudanças seguidas viram um desenho só. */
    fun mudou(ctx: Context) {
        pedido?.cancel()
        pedido = escopo.launch { delay(150); desenhar(ctx) }
    }

    /** Anda a barra de progresso, só com a tela acesa. */
    fun andou(ctx: Context) {
        if (pedido?.isActive != true && ctx.getSystemService(PowerManager::class.java).isInteractive) mudou(ctx)
    }

    suspend fun desenhar(ctx: Context) {
        val ids = ids(ctx)
        if (ids.isEmpty()) return
        val e = estado(ctx)
        val m = AppWidgetManager.getInstance(ctx)
        for (id in ids) {
            val a = Aparencia.de(ctx, id)
            try {
                m.updateAppWidget(id, RemoteViews(TAMANHOS.associate { (t, m) -> t to vista(ctx, m.layout, a, e, m.lados) }))
            } catch (x: CancellationException) { throw x } catch (_: RuntimeException) {
                // O widget pode ter saído da tela entre a lista e o desenho
            }
        }
    }

    suspend fun estado(ctx: Context): EstadoWidget {
        // Com o app fechado o player está vazio: mostra a faixa em que a pessoa parou
        val f = Motor.atual ?: Motor.ultimaFaixa()
        val capa = f?.let { withContext(Dispatchers.IO) { if (it.id < 0) null else Arquivos.capa(ctx, it, 720)?.let(::reduzir) } }
        val dur = Motor.player.duration.takeIf { it > 0 } ?: f?.duracao ?: 0
        val pos = if (Motor.atual != null) Motor.player.currentPosition else Motor.posicaoGuardada()
        return EstadoWidget(f, Motor.tocando, if (dur > 0) (pos * 1000 / dur).toInt().coerceIn(0, 1000) else 0, capa)
    }

    private fun reduzir(b: Bitmap): Bitmap {
        val lado = maxOf(b.width, b.height)
        return if (lado <= 640) b else b.scale(b.width * 640 / lado, b.height * 640 / lado)
    }

    fun vista(ctx: Context, @LayoutRes layout: Int, a: Aparencia, e: EstadoWidget, lados: Int = LADOS): RemoteViews = RemoteViews(ctx.packageName, layout).apply {
        val temTexto = layout != R.layout.widget_botao && layout != R.layout.widget_controles
        val temTrocas = layout != R.layout.widget_botao
        val temCapa = layout == R.layout.widget_largo || layout == R.layout.widget_alto || layout == R.layout.widget_grande
        // O launcher resolve a cor, então "Igual ao telefone" acompanha o modo escuro sem o app rodar
        setColorStateList(android.R.id.background, "setBackgroundTintList", a.fundo)
        setColor(R.id.circulo, "setColorFilter", a.cor.botao)
        setColor(R.id.tocar, "setColorFilter", a.cor.texto)
        setImageViewResource(R.id.tocar, if (e.tocando) R.drawable.widget_pausar else R.drawable.widget_tocar)
        setContentDescription(R.id.tocar, if (e.tocando) "Pausar" else "Tocar")
        setProgressBar(R.id.progresso, 1000, e.progresso, false)
        setColorStateList(R.id.progresso, "setProgressTintList", a.cor.barra)
        setViewVisibility(R.id.progresso, if (e.faixa == null) View.INVISIBLE else View.VISIBLE)
        if (temTexto) {
            setTextViewText(R.id.titulo, e.faixa?.titulo ?: "Nada tocando")
            setTextViewText(R.id.artista, e.faixa?.artista ?: "Toque para escolher")
            setColor(R.id.titulo, "setTextColor", a.cor.texto)
            setColor(R.id.artista, "setTextColor", a.cor.apoio)
        }
        if (temCapa) {
            setImageViewBitmap(R.id.capa, e.capa)
            setColor(R.id.nota, "setColorFilter", a.cor.texto)
            setViewVisibility(R.id.nota, if (e.capa == null) View.VISIBLE else View.GONE)
        }
        val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).setAction(MainActivity.ABRIR_PLAYER),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        setOnClickPendingIntent(android.R.id.background, abrir)
        // Sem nada na fila, qualquer botão leva ao app
        setOnClickPendingIntent(R.id.tocar, if (e.faixa == null) abrir else if (e.tocando) aviso(ctx, WidgetPlayer.PAUSAR) else tocar(ctx))
        if (temTrocas) {
            if (lados != LADOS) for (b in listOf(R.id.anterior, R.id.proxima)) {
                setViewLayoutWidth(b, lados.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                // O desenho continua do mesmo tamanho; quem encolhe é a folga dos lados
                val d = ctx.resources.displayMetrics.density
                val folga = ((lados - 26) / 2 * d).toInt()
                setViewPadding(b, folga, (9 * d).toInt(), folga, (9 * d).toInt())
            }
            setColor(R.id.anterior, "setColorFilter", a.cor.texto)
            setColor(R.id.proxima, "setColorFilter", a.cor.texto)
            setOnClickPendingIntent(R.id.anterior, if (e.faixa == null) abrir else aviso(ctx, WidgetPlayer.ANTERIOR))
            setOnClickPendingIntent(R.id.proxima, if (e.faixa == null) abrir else aviso(ctx, WidgetPlayer.PROXIMA))
        }
    }

    private fun aviso(ctx: Context, acao: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, WidgetPlayer::class.java).setAction(acao), PendingIntent.FLAG_IMMUTABLE)

    /** O Android só deixa começar a tocar com o app fechado a partir de um serviço em primeiro plano. */
    private fun tocar(ctx: Context): PendingIntent = PendingIntent.getForegroundService(
        ctx, 0, Intent(ctx, ServicoMusica::class.java).setAction(ServicoMusica.TOCAR), PendingIntent.FLAG_IMMUTABLE)
}
