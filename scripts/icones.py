#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
# Copyright (C) 2026 Yago Roberto Reis Costa
"""Gera os ícones da interface: desenho próprio, no estilo de linhas finas e cantos redondos da One UI.

Cada ícone é descrito por traços numa grade de 24x24, todos com a mesma espessura e pontas redondas.
Saídas:
  app/src/main/java/<pacote>/ui/common/Desenhos.kt   ícones do app (Compose)
  app/src/main/res/drawable/widget_*.xml             ícones do widget (vetores do Android)
  --previa PASTA                                     SVG de cada ícone e prévias claro/escuro

Uso: python3 scripts/icones.py [--previa PASTA]   (a prévia precisa do cairosvg)
"""
import argparse
import math
import pathlib

TRACO = 1.6  # espessura das linhas, na grade de 24
BORDA = 1.6  # contorno das formas cheias, que arredonda os cantos delas


# Tipos de parte: "t" linha, "c" forma cheia, "cb" forma cheia com os cantos arredondados pelo contorno
def circulo(cx, cy, r):
    return f"M{cx - r:g},{cy:g} A{r:g},{r:g} 0 1 0 {cx + r:g},{cy:g} A{r:g},{r:g} 0 1 0 {cx - r:g},{cy:g} Z"


def ret(x, y, w, h, r):
    return (f"M{x + r:g},{y:g} H{x + w - r:g} A{r:g},{r:g} 0 0 1 {x + w:g},{y + r:g} V{y + h - r:g} "
            f"A{r:g},{r:g} 0 0 1 {x + w - r:g},{y + h:g} H{x + r:g} A{r:g},{r:g} 0 0 1 {x:g},{y + h - r:g} "
            f"V{y + r:g} A{r:g},{r:g} 0 0 1 {x + r:g},{y:g} Z")


def _n(v):
    return f"{v:.3f}".rstrip("0").rstrip(".")


def engrenagem():
    # oito dentes largos e baixos; o contorno com cantos redondos amacia as quinas
    dentes, r_fora, r_dentro = 8, 8.4, 6.5
    passo = 2 * math.pi / dentes
    pontos = []
    for i in range(dentes):
        a = i * passo - math.pi / 2
        for da, r in ((-0.46, r_dentro), (-0.26, r_fora), (0.26, r_fora), (0.46, r_dentro)):
            pontos.append((12 + r * math.cos(a + da * passo), 12 + r * math.sin(a + da * passo)))
    d = "M" + " L".join(f"{_n(x)},{_n(y)}" for x, y in pontos) + " Z"
    return [(d, "t"), (circulo(12, 12, 2.9), "t")]


def faixas(x0, x1, ys):
    return [(f"M{x0:g},{y:g} H{x1:g}", "t") for y in ys]


def equalizador():
    partes = []
    for x, k in ((6.25, 14.25), (12, 8.5), (17.75, 12.25)):
        partes += [(f"M{x:g},4.75 V{k - 2:g}", "t"), (f"M{x:g},{k + 2:g} V19.25", "t"), (circulo(x, k, 2), "t")]
    return partes


TOCAR = "M8.4,6.1 L17.6,12 L8.4,17.9 Z"
ANTERIOR = "M16.6,6.6 L9.4,12 L16.6,17.4 Z"
PROXIMA = "M7.4,6.6 L14.6,12 L7.4,17.4 Z"
CORACAO = ("M12,19.25 C9.1,17.25 4.5,13.9 4.5,9.75 C4.5,7.25 6.35,5.35 8.65,5.35 C10.1,5.35 11.3,6.1 12,7.3 "
           "C12.7,6.1 13.9,5.35 15.35,5.35 C17.65,5.35 19.5,7.25 19.5,9.75 C19.5,13.9 14.9,17.25 12,19.25 Z")
REPETIR = [("M6,13 V10.75 A3.25,3.25 0 0 1 9.25,7.5 H18", "t"), ("M15.5,5 L18,7.5 L15.5,10", "t"),
           ("M18,11 V13.25 A3.25,3.25 0 0 1 14.75,16.5 H6", "t"), ("M8.5,14 L6,16.5 L8.5,19", "t")]

ICONES = {
    "Search": [(circulo(10.75, 10.75, 6), "t"), ("M15.25,15.25 L19.5,19.5", "t")],
    "More": [(circulo(12, 6, 1.35), "c"), (circulo(12, 12, 1.35), "c"), (circulo(12, 18, 1.35), "c")],
    "Plus": [("M12,5.25 V18.75", "t"), ("M5.25,12 H18.75", "t")],
    "Back": [("M19,12 H5.5", "t"), ("M11,6.25 L5.25,12 L11,17.75", "t")],
    "Close": [("M6.5,6.5 L17.5,17.5", "t"), ("M17.5,6.5 L6.5,17.5", "t")],
    "Check": [("M5.25,12.5 L9.75,17 L18.75,7.5", "t")],
    "Share": [("M5,13.25 V17 A2.5,2.5 0 0 0 7.5,19.5 H16.5 A2.5,2.5 0 0 0 19,17 V13.25", "t"),
              ("M12,15 V4.5", "t"), ("M8,8.5 L12,4.5 L16,8.5", "t")],
    "Trash": [("M4.5,7 H19.5", "t"),
              ("M9.5,7 V5.5 A1.25,1.25 0 0 1 10.75,4.25 H13.25 A1.25,1.25 0 0 1 14.5,5.5 V7", "t"),
              ("M6.5,7 L7.3,17.6 A2.25,2.25 0 0 0 9.55,19.75 H14.45 A2.25,2.25 0 0 0 16.7,17.6 L17.5,7", "t"),
              ("M10.25,10.75 V16", "t"), ("M13.75,10.75 V16", "t")],
    "Info": [(circulo(12, 12, 8.5), "t"), ("M12,11 V16.5", "t"), (circulo(12, 7.85, 1.05), "c")],
    "Handle": faixas(5.5, 18.5, (9, 15)),
    "ChevronRight": [("M9.5,6.5 L15,12 L9.5,17.5", "t")],
    "ChevronDown": [("M6.5,9.5 L12,15 L17.5,9.5", "t")],
    "ChevronUp": [("M6.5,14.5 L12,9 L17.5,14.5", "t")],
    "Pen": [("M15.2,4.9 L19.1,8.8 L9.1,18.8 L4.75,19.25 L5.2,14.9 Z", "t"), ("M13,7.1 L16.9,11", "t")],
    "Mic": [(ret(9, 3.75, 6, 10.5, 3), "t"), ("M5.75,11.75 A6.25,6.25 0 0 0 18.25,11.75", "t"), ("M12,18 V20.25", "t")],
    "Clock": [(circulo(12, 12, 8.25), "t"), ("M12,7.75 V12 L14.9,13.75", "t")],
    "Fonte": [("M3.75,18.5 L8.5,6 L13.25,18.5", "t"), ("M5.5,14 H11.5", "t"),
              ("M14.25,18.5 L17.25,11 L20.25,18.5", "t"), ("M15.4,15.75 H19.1", "t")],
    "Letra": faixas(4.75, 19.25, (6.5,)) + faixas(4.75, 14.5, (10.5,)) + faixas(4.75, 19.25, (14.5,))
             + faixas(4.75, 11.5, (18.5,)),
    "Play": [(TOCAR, "cb")],
    "Pause": [(ret(6.5, 5, 3.6, 14, 1.8), "c"), (ret(13.9, 5, 3.6, 14, 1.8), "c")],
    "Aleatorio": [("M4.5,7.5 H6.75 C10.5,7.5 13.5,16.5 17.25,16.5 H19.5", "t"),
                  ("M4.5,16.5 H6.75 C8.5,16.5 9.75,14.5 10.85,12.6", "t"),
                  ("M13.15,11.4 C14.25,9.5 15.5,7.5 17.25,7.5 H19.5", "t"),
                  ("M17,5 L19.5,7.5 L17,10", "t"), ("M17,14 L19.5,16.5 L17,19", "t")],
    "Repetir": REPETIR,
    "RepetirUma": REPETIR + [("M11.1,10.9 L12.4,10 V14", "t")],
    "Coracao": [(CORACAO, "t")],
    "CoracaoCheio": [(CORACAO, "cb")],
    "Equalizador": equalizador(),
    "Saida": [(ret(6.75, 3.75, 10.5, 16.5, 2.75), "t"), (circulo(12, 14.5, 2.9), "t"), (circulo(12, 8.1, 1.05), "c")],
    "Timer": [(circulo(12, 13.25, 7), "t"), ("M10,3.75 H14", "t"), ("M12,3.75 V6.25", "t"), ("M12,13.25 V9.75", "t"),
              ("M17.4,7.85 L18.75,6.5", "t")],
    "Velocidade": [("M5.1,17.5 A8.25,8.25 0 1 1 18.9,17.5", "t"), ("M12,14 L15.25,9.25", "t"), (circulo(12, 14, 1.5), "c")],
    "Pasta": [("M3.75,7.5 A2.25,2.25 0 0 1 6,5.25 H9.1 L11.35,7.5 H18 A2.25,2.25 0 0 1 20.25,9.75 V16.5 A2.25,2.25 0 0 1 18,18.75 "
               "H6 A2.25,2.25 0 0 1 3.75,16.5 Z", "t")],
    "Nota": [(circulo(8.75, 16.5, 2.75), "t"), ("M11.5,16.5 V4.75", "t"), ("M11.5,4.75 C14.5,5.1 17.25,6.6 17.25,9.5", "t")],
    "Playlist": faixas(4.5, 15.5, (6.5, 11)) + faixas(4.5, 10.5, (15.5,))
                + [(circulo(15.5, 17.25, 2), "t"), ("M17.5,17.25 V9.75 L20,10.6", "t")],
    "Ordenar": faixas(4.75, 19.25, (7,)) + faixas(4.75, 14.75, (12,)) + faixas(4.75, 10.25, (17,)),
    "Ajustes": engrenagem(),
    "Alarme": [(circulo(12, 13, 7), "t"), ("M12,9.75 V13 L14.4,14.6", "t"), ("M4.25,6.75 L6.9,4.4", "t"),
               ("M19.75,6.75 L17.1,4.4", "t"), ("M7.4,18.6 L6,20", "t"), ("M16.6,18.6 L18,20", "t")],
    "Grade": [(ret(4.5, 4.5, 6.25, 6.25, 1.75), "t"), (ret(13.25, 4.5, 6.25, 6.25, 1.75), "t"),
              (ret(4.5, 13.25, 6.25, 6.25, 1.75), "t"), (ret(13.25, 13.25, 6.25, 6.25, 1.75), "t")],
    "Pessoa": [(circulo(12, 8.25, 3.6), "t"), ("M5.25,19.5 C5.75,16.1 8.5,14 12,14 C15.5,14 18.25,16.1 18.75,19.5", "t")],
    "Volume": [("M4.75,9.6 H7.6 L11.5,6.1 V17.9 L7.6,14.4 H4.75 Z", "t"),
               ("M14.75,9.25 A3.75,3.75 0 0 1 14.75,14.75", "t"), ("M17.1,6.75 A7.25,7.25 0 0 1 17.1,17.25", "t")],
    "Fila": faixas(4.5, 17, (6.5, 11)) + faixas(4.5, 11, (15.5,)) + [("M17,13.25 V19.75", "t"), ("M13.75,16.5 H20.25", "t")],
    "Etiqueta": [("M4.25,5.75 A1.5,1.5 0 0 1 5.75,4.25 H11.4 A1.5,1.5 0 0 1 12.46,4.69 L19.31,11.54 "
                  "A1.5,1.5 0 0 1 19.31,13.66 L13.66,19.31 A1.5,1.5 0 0 1 11.54,19.31 L4.69,12.46 "
                  "A1.5,1.5 0 0 1 4.25,11.4 Z", "t"), (circulo(8.4, 8.4, 1.3), "t")],
    "Fone": [("M4.75,16.25 V12 A7.25,7.25 0 0 1 19.25,12 V16.25", "t"), (ret(4.75, 13.25, 3.5, 6.5, 1.75), "t"),
             (ret(15.75, 13.25, 3.5, 6.5, 1.75), "t")],
    "Anterior": [(ANTERIOR, "cb"), ("M6,6 V18", "t")],
    "Proxima": [(PROXIMA, "cb"), ("M18,6 V18", "t")],
}

# Vetores do widget, em branco: o widget pinta pela tinta
WIDGET = {"widget_tocar": "Play", "widget_pausar": "Pause", "widget_anterior": "Anterior",
          "widget_proxima": "Proxima", "widget_nota": "Nota"}

ROTULOS = {
    "Search": "Pesquisar", "More": "Mais", "Plus": "Adicionar", "Back": "Voltar", "Close": "Fechar", "Check": "Concluir",
    "Share": "Compartilhar", "Trash": "Excluir", "Info": "Informações", "Handle": "Arrastar", "ChevronRight": "Abrir",
    "ChevronDown": "Recolher", "ChevronUp": "Expandir", "Pen": "Editar", "Mic": "Falar", "Clock": "Recentes",
    "Fonte": "Tamanho", "Letra": "Letra", "Play": "Tocar", "Pause": "Pausar", "Aleatorio": "Aleatório",
    "Repetir": "Repetir", "RepetirUma": "Repetir uma", "Coracao": "Favoritar", "CoracaoCheio": "Favorita",
    "Equalizador": "Som", "Saida": "Saída", "Timer": "Temporizador", "Velocidade": "Velocidade", "Pasta": "Pasta",
    "Nota": "Música", "Playlist": "Playlist", "Ordenar": "Ordenar", "Ajustes": "Ajustes", "Alarme": "Alarme",
    "Grade": "Álbum", "Pessoa": "Artista", "Volume": "Volume", "Fila": "Pôr na fila", "Etiqueta": "Etiquetas",
    "Fone": "Fone", "Anterior": "Anterior", "Proxima": "Próxima",
}

CABECALHO_KT = """// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
// Desenho próprio. Gerado por scripts/icones.py: não edite à mão.
package {pacote}.ui.common

/** Ícones do app. */
enum class G {{ {nomes} }}

/** Um traço do ícone, na grade de 24. Espessura zero quer dizer forma preenchida. */
internal class Traco(val d: String, val espessura: Float)

internal object Desenhos {{
    /** Lado da grade dos desenhos. */
    const val LADO = 24f

    fun tracos(g: G): List<Traco> = when (g) {{
{corpo}
    }}
}}
"""


def tracos(partes):
    for d, tipo in partes:
        if tipo in ("c", "cb"):
            yield d, 0.0
        if tipo in ("t", "cb"):
            yield d, TRACO if tipo == "t" else BORDA


def kotlin(pacote):
    corpo = []
    for nome, partes in ICONES.items():
        corpo.append(f"        G.{nome} -> listOf(")
        corpo += [f'            Traco("{d}", {e:g}f),' for d, e in tracos(partes)]
        corpo.append("        )")
    return CABECALHO_KT.format(pacote=pacote, nomes=", ".join(ICONES), corpo="\n".join(corpo))


def vetor_android(partes):
    linhas = ['<?xml version="1.0" encoding="utf-8"?>\n',
              "<!-- SPDX-License-Identifier: Apache-2.0 -->\n",
              "<!-- Desenho próprio. Gerado por scripts/icones.py: não edite à mão. -->\n",
              '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
              '    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n']
    for d, e in tracos(partes):
        if e == 0:
            linhas.append(f'    <path android:pathData="{d}" android:fillColor="#FFFFFF" />\n')
        else:
            linhas.append(f'    <path android:pathData="{d}" android:strokeColor="#FFFFFF" android:strokeWidth="{e:g}" '
                          'android:strokeLineCap="round" android:strokeLineJoin="round" />\n')
    linhas.append("</vector>\n")
    return "".join(linhas)


def grupo_svg(partes, cor, x, y, tamanho):
    out = [f'<g transform="translate({x:g},{y:g}) scale({tamanho / 24:g})">']
    for d, e in tracos(partes):
        if e == 0:
            out.append(f'<path d="{d}" fill="{cor}"/>')
        else:
            out.append(f'<path d="{d}" fill="none" stroke="{cor}" stroke-width="{e:g}" '
                       'stroke-linecap="round" stroke-linejoin="round"/>')
    out.append("</g>")
    return "".join(out)


def _texto(x, y, t, cor, tam=15, peso=400, ancora="start"):
    return (f'<text x="{x:g}" y="{y:g}" fill="{cor}" font-family="Roboto, Noto Sans, DejaVu Sans, sans-serif" '
            f'font-size="{tam}" font-weight="{peso}" text-anchor="{ancora}">{t}</text>')


def previa(escuro):
    fundo = "#000000" if escuro else "#F6F6F6"
    texto = "#FAFAFA" if escuro else "#111111"
    sec = "#A0A0A0" if escuro else "#6B6B6B"
    cartao = "#1C1C1C" if escuro else "#FFFFFF"
    ativo = "#3A3A3A" if escuro else "#E6E6E6"
    laranja = "#FF8A3D" if escuro else "#E8651A"
    L, col, cel = 1600, 9, 165
    linhas = math.ceil(len(ICONES) / col)
    y0 = 100 + linhas * cel + 30
    A = y0 + 530
    g = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{L}" height="{A}" viewBox="0 0 {L} {A}">',
         f'<rect width="{L}" height="{A}" fill="{fundo}"/>',
         _texto(60, 70, "Música · ícones da interface" + (" · escuro" if escuro else " · claro"), texto, 30, 600)]
    for i, nome in enumerate(ICONES):
        x, y = 60 + (i % col) * cel, 100 + (i // col) * cel
        lado = cel - 18
        g.append(f'<rect x="{x}" y="{y}" width="{lado}" height="{lado}" rx="32" fill="{cartao}"/>')
        g.append(grupo_svg(ICONES[nome], texto, x + 28, y + 14, 90))
        g.append(grupo_svg(ICONES[nome], sec, x + lado - 30, y + 10, 24))
        g.append(_texto(x + lado / 2, y + lado - 14, ROTULOS[nome], sec, 16, 400, "middle"))
    g.append(_texto(60, y0, "Nas telas (dp × 2)", sec, 20))
    y0 += 24
    w, h = 470, 460

    # 1. lista da biblioteca e barra de baixo
    x0 = 60
    g.append(f'<rect x="{x0}" y="{y0}" width="{w}" height="{h}" rx="28" fill="{fundo}" stroke="{ativo}" stroke-width="2"/>')
    g.append(_texto(x0 + 28, y0 + 70, "Faixas", texto, 34, 500))
    for j, n in enumerate(("Search", "Ordenar", "More")):
        g.append(grupo_svg(ICONES[n], texto, x0 + w - 76 - (2 - j) * 62, y0 + 36, 48))
    for k, (tit, art) in enumerate((("Odeon", "Ernesto Nazareth"), ("Clair de lune", "Claude Debussy"),
                                    ("Gymnopédie n.º 1", "Erik Satie"))):
        yy = y0 + 104 + k * 82
        g.append(f'<rect x="{x0 + 24}" y="{yy}" width="72" height="72" rx="18" fill="{ativo}"/>')
        g.append(grupo_svg(ICONES["Nota"], sec, x0 + 42, yy + 18, 36))
        g.append(_texto(x0 + 116, yy + 32, tit, texto, 24))
        g.append(_texto(x0 + 116, yy + 62, art, sec, 19))
        g.append(grupo_svg(ICONES["More"], sec, x0 + w - 70, yy + 14, 44))
    bx, by, bw, bh = x0 + 24, y0 + h - 104, w - 48, 80
    g.append(f'<rect x="{bx}" y="{by}" width="{bw}" height="{bh}" rx="40" fill="{cartao}"/>')
    for j, (n, rot) in enumerate((("Nota", "Biblioteca"), ("Playlist", "Playlists"), ("Pasta", "Pastas"))):
        cx = bx + bw / 6 + j * bw / 3
        if j == 0:
            g.append(f'<rect x="{cx - 70:g}" y="{by + 8}" width="140" height="{bh - 16}" rx="32" fill="{ativo}"/>')
        g.append(grupo_svg(ICONES[n], texto, cx - 17, by + 10, 34))
        g.append(_texto(cx, by + 66, rot, texto, 16, 400, "middle"))

    # 2. player
    x0 = 565
    g.append(f'<rect x="{x0}" y="{y0}" width="{w}" height="{h}" rx="28" fill="{cartao}"/>')
    g.append(grupo_svg(ICONES["ChevronDown"], texto, x0 + 24, y0 + 24, 48))
    g.append(_texto(x0 + w / 2, y0 + 56, "Tocando de Biblioteca", sec, 18, 400, "middle"))
    g.append(grupo_svg(ICONES["More"], texto, x0 + w - 72, y0 + 24, 48))
    g.append(_texto(x0 + 32, y0 + 140, "Odeon", texto, 34, 500))
    g.append(_texto(x0 + 32, y0 + 176, "Ernesto Nazareth", sec, 22))
    g.append(grupo_svg(ICONES["CoracaoCheio"], laranja, x0 + w - 80, y0 + 116, 48))
    g.append(f'<rect x="{x0 + 32}" y="{y0 + 210}" width="{w - 64}" height="6" rx="3" fill="{ativo}"/>')
    g.append(f'<rect x="{x0 + 32}" y="{y0 + 210}" width="{(w - 64) * 0.38:g}" height="6" rx="3" fill="{texto}"/>')
    cy = y0 + 300
    g.append(grupo_svg(ICONES["Aleatorio"], sec, x0 + 32, cy - 22, 44))
    g.append(grupo_svg(ICONES["Anterior"], texto, x0 + 118, cy - 30, 60))
    g.append(f'<circle cx="{x0 + w / 2:g}" cy="{cy}" r="52" fill="{texto}"/>')
    g.append(grupo_svg(ICONES["Pause"], cartao, x0 + w / 2 - 30, cy - 30, 60))
    g.append(grupo_svg(ICONES["Proxima"], texto, x0 + w - 178, cy - 30, 60))
    g.append(grupo_svg(ICONES["RepetirUma"], sec, x0 + w - 76, cy - 22, 44))
    for j, n in enumerate(("Letra", "Equalizador", "Velocidade", "Saida", "Playlist")):
        cx = x0 + 60 + j * (w - 120) / 4
        g.append(grupo_svg(ICONES[n], texto, cx - 22, y0 + 390, 44))

    # 3. folha de opções e widget
    x0 = 1070
    g.append(f'<rect x="{x0}" y="{y0}" width="{w}" height="{h - 150}" rx="28" fill="{cartao}"/>')
    for k, (n, rot) in enumerate((("Fila", "Adicionar à fila"), ("Grade", "Ir para o álbum"),
                                  ("Pessoa", "Ir para o artista"), ("Share", "Compartilhar"),
                                  ("Alarme", "Definir como alarme"), ("Trash", "Excluir"))):
        yy = y0 + 26 + k * 46
        g.append(grupo_svg(ICONES[n], texto, x0 + 28, yy, 36))
        g.append(_texto(x0 + 84, yy + 26, rot, texto, 21))
    wy = y0 + h - 130
    g.append(f'<rect x="{x0}" y="{wy}" width="{w}" height="130" rx="40" fill="{ativo}"/>')
    g.append(f'<rect x="{x0 + 18}" y="{wy + 18}" width="94" height="94" rx="22" fill="{cartao}"/>')
    g.append(grupo_svg(ICONES["Nota"], sec, x0 + 41, wy + 41, 48))
    g.append(_texto(x0 + 130, wy + 52, "Clair de lune", texto, 22, 500))
    g.append(_texto(x0 + 130, wy + 82, "Claude Debussy", sec, 18))
    for j, n in enumerate(("Anterior", "Play", "Proxima")):
        cx = x0 + 336 + j * 52
        if n == "Play":
            g.append(f'<circle cx="{cx}" cy="{wy + 65}" r="25" fill="{texto}"/>')
            g.append(grupo_svg(ICONES[n], ativo, cx - 15, wy + 50, 30))
        else:
            g.append(grupo_svg(ICONES[n], texto, cx - 15, wy + 50, 30))
    g.append("</svg>")
    return "".join(g)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--previa", type=pathlib.Path)
    args = ap.parse_args()
    raiz = pathlib.Path(__file__).resolve().parents[1]
    gradle = (raiz / "app/build.gradle.kts").read_text(encoding="utf-8")
    pacote = gradle.split('namespace = "', 1)[1].split('"', 1)[0]
    kt = raiz / "app/src/main/java" / pacote.replace(".", "/") / "ui/common/Desenhos.kt"
    kt.write_text(kotlin(pacote), encoding="utf-8")
    for arquivo, nome in WIDGET.items():
        (raiz / f"app/src/main/res/drawable/{arquivo}.xml").write_text(vetor_android(ICONES[nome]), encoding="utf-8")
    if args.previa:
        import cairosvg
        pasta_svg = args.previa / "svg"
        pasta_svg.mkdir(parents=True, exist_ok=True)
        for nome, partes in ICONES.items():
            svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">'
                   + grupo_svg(partes, "#000", 0, 0, 24) + "</svg>")
            (pasta_svg / f"{nome}.svg").write_text(svg, encoding="utf-8")
        for escuro, nome in ((False, "previa-claro"), (True, "previa-escuro")):
            cairosvg.svg2png(bytestring=previa(escuro).encode(), write_to=str(args.previa / f"{nome}.png"))


if __name__ == "__main__":
    main()
