#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Gera as músicas de exemplo dos testes no emulador (app/src/androidTest/assets/amostras).

Uso: python3 scripts/amostras.py   (precisa de ffmpeg e Pillow)
O som é sintetizado aqui (notas simples, nada gravado). Títulos, artistas e a letra de "Ó Abre Alas" (1899)
são de obras em domínio público. As capas são desenho próprio, sob a licença do projeto.
"""
import math, pathlib, subprocess, tempfile
from PIL import Image, ImageDraw, ImageFilter

RAIZ = pathlib.Path(__file__).resolve().parent.parent
SAIDA = RAIZ / "app/src/androidTest/assets/amostras"

CAPAS = {
    "Valsas e polcas": ("#f2a65a", "#c2416b", "circ"), "Tangos brasileiros": ("#5ab0f2", "#3b3fb0", "ondas"),
    "Gymnopédies": ("#8fd694", "#2f6b5e", "barras"), "Choros de 1917": ("#f7d070", "#e0703a", "sol"),
    "Suíte bergamasque": ("#c9a7ff", "#5a3b9e", "circ"), "Arabesques": ("#7fd3d8", "#22637a", "ondas"),
}

def cor(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))

def capa(album, arquivo, s=600):
    a, b, k = CAPAS[album]
    a, b = cor(a), cor(b)
    img = Image.new("RGB", (s, s))
    px = img.load()
    for y in range(s):
        for x in range(s):
            t = (x + y) / (2 * s)
            px[x, y] = tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
    camada = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(camada)
    w, branco = max(3, s // 40), (255, 255, 255, 140)
    if k == "circ":
        for j in range(4):
            r = s * (0.12 + j * 0.14); cx, cy = s * 0.7, s * 0.32
            d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=branco, width=w)
    elif k == "ondas":
        for j in range(5):
            y0 = s * (0.3 + j * 0.12)
            pts = [(x, y0 - s * 0.06 * math.sin(x / s * 2 * math.pi)) for x in range(0, s + 1, 4)]
            d.line(pts, fill=branco, width=w)
    elif k == "barras":
        for j in range(7):
            h = s * (0.15 + 0.5 * abs(math.sin(j * 1.3 + 0.4)))
            x = s * 0.12 + j * s * 0.11
            d.rounded_rectangle([x, s * 0.85 - h, x + s * 0.055, s * 0.85], radius=s * 0.02, fill=(255, 255, 255, 128))
    else:
        r, cx, cy = s * 0.26, s * 0.5, s * 0.62
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 255, 255, 90))
        for j in range(3):
            y = s * (0.62 + j * 0.1); d.line([(0, y), (s, y)], fill=branco, width=w)
    img = Image.alpha_composite(img.convert("RGBA"), camada).convert("RGB")
    img.save(arquivo, quality=90)

# Notas em semitons acima do lá 220 Hz; uma por meio segundo
def melodia(notas, seg):
    passos = "+".join(f"{n}*between(mod(floor(t*2),{len(notas)}),{i},{i}+0.5)" for i, n in enumerate(notas))
    f = f"220*pow(2,({passos})/12)"
    env = "(0.35+0.65*exp(-4*mod(t,0.5)))"
    return f"0.18*{env}*(sin(2*PI*t*{f})+0.3*sin(4*PI*t*{f}))"

LETRA_ABRE_ALAS = [  # Chiquinha Gonzaga, 1899 (domínio público)
    "Ó abre alas", "Que eu quero passar", "Ó abre alas", "Que eu quero passar",
    "Eu sou da Lira", "Não posso negar", "Rosa de Ouro", "É que vai ganhar",
]

def lrc_palavra(linhas, inicio=2.0, passo=4.0):
    def tempo(s): return f"{int(s // 60):02d}:{s % 60:05.2f}"
    out = ["[ar:Chiquinha Gonzaga]", "[ti:Ó Abre Alas]"]
    for i, l in enumerate(linhas):
        t0 = inicio + i * passo
        palavras = l.split()
        dt = (passo * 0.8) / len(palavras)
        partes = "".join(f"<{tempo(t0 + j * dt)}>{p} " for j, p in enumerate(palavras))
        out.append(f"[{tempo(t0)}]{partes.strip()}")
    return "\n".join(out)

FAIXAS = [
    # arquivo, título, artista, álbum, nº, ano, gênero, segundos, notas, formato
    ("abre_alas.flac", "Ó Abre Alas", "Chiquinha Gonzaga", "Valsas e polcas", 1, 1899, "Choro", 36, [0, 4, 7, 12, 7, 4, 5, 9], "flac24"),
    ("odeon.mp3", "Odeon", "Ernesto Nazareth", "Tangos brasileiros", 1, 1909, "Tango", 44, [3, 7, 10, 15, 14, 10, 7, 5], "mp3"),
    ("gymnopedie.ogg", "Gymnopédie n.º 1", "Erik Satie", "Gymnopédies", 1, 1888, "Clássica", 52, [7, 2, 7, 2, 9, 5, 4, 0], "ogg"),
    ("tico_tico.mp3", "Tico-Tico no Fubá", "Zequinha de Abreu", "Choros de 1917", 1, 1917, "Choro", 38, [12, 11, 12, 14, 12, 9, 7, 9], "mp3"),
    ("clair_de_lune.mp3", "Clair de Lune", "Claude Debussy", "Suíte bergamasque", 3, 1905, "Clássica", 58, [8, 5, 1, 5, 8, 13, 12, 8], "mp3"),
    ("brejeiro.mp3", "Brejeiro", "Ernesto Nazareth", "Tangos brasileiros", 2, 1893, "Tango", 41, [5, 9, 12, 9, 7, 4, 0, 4], "mp3"),
    ("atraente.flac", "Atraente", "Chiquinha Gonzaga", "Valsas e polcas", 2, 1877, "Choro", 39, [7, 9, 11, 12, 14, 12, 11, 9], "flac16"),
    ("corta_jaca.mp3", "Corta-Jaca", "Chiquinha Gonzaga", "Valsas e polcas", 3, 1895, "Choro", 35, [0, 2, 4, 5, 7, 5, 4, 2], "mp3"),
    ("arabesque.mp3", "Arabesque n.º 1", "Claude Debussy", "Arabesques", 1, 1888, "Clássica", 47, [4, 9, 13, 16, 13, 9, 11, 8], "mp3"),
]

def gerar():
    SAIDA.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        tmp = pathlib.Path(tmp)
        for arq, tit, art, alb, num, ano, gen, seg, notas, fmt in FAIXAS:
            jpg = tmp / f"{alb}.jpg"
            if not jpg.exists(): capa(alb, jpg)
            som = ["-f", "lavfi", "-i", f"aevalsrc='{melodia(notas, seg)}':s=48000:d={seg}"]
            meta = ["-metadata", f"title={tit}", "-metadata", f"artist={art}", "-metadata", f"album={alb}",
                    "-metadata", f"album_artist={art}", "-metadata", f"track={num}", "-metadata", f"date={ano}",
                    "-metadata", f"genre={gen}"]
            if arq == "abre_alas.flac":
                meta += ["-metadata", f"LYRICS={lrc_palavra(LETRA_ABRE_ALAS)}", "-metadata", "REPLAYGAIN_TRACK_GAIN=-3.20 dB"]
            imagem = ["-i", str(jpg), "-map", "0:a", "-map", "1:v", "-c:v", "mjpeg", "-disposition:v", "attached_pic"]
            if fmt == "flac24":
                cod = ["-af", "aresample=96000", "-c:a", "flac", "-sample_fmt", "s32", "-bits_per_raw_sample", "24", "-ac", "2"]
            elif fmt == "flac16":
                cod = ["-af", "aresample=44100", "-c:a", "flac", "-sample_fmt", "s16", "-ac", "2"]
            elif fmt == "ogg":
                cod, imagem = ["-c:a", "libvorbis", "-q:a", "0", "-ac", "1"], []
            else:
                cod = ["-c:a", "libmp3lame", "-b:a", "48k", "-ac", "1", "-id3v2_version", "3"]
            if not imagem:
                cmd = ["ffmpeg", "-loglevel", "error", "-y", *som, *cod, *meta, str(SAIDA / arq)]
            else:
                cmd = ["ffmpeg", "-loglevel", "error", "-y", *som, *imagem, *cod, *meta, str(SAIDA / arq)]
            subprocess.run(cmd, check=True)
            print(arq, (SAIDA / arq).stat().st_size // 1024, "KB")

TESTES = RAIZ / "app/src/test/resources/etiquetas"

def gerar_testes():
    """Arquivos de um segundo para os testes do leitor de etiquetas, que rodam no computador."""
    TESTES.mkdir(parents=True, exist_ok=True)
    letra = "[00:00.50]Linha de teste\n[00:01.00]Segunda linha"
    base = ["ffmpeg", "-loglevel", "error", "-y", "-f", "lavfi", "-i", "sine=f=440:d=1", "-metadata", "title=Teste"]
    casos = {
        "uslt_v23.mp3": ["-c:a", "libmp3lame", "-b:a", "32k", "-id3v2_version", "3", "-metadata", f"lyrics-por={letra}",
                         "-metadata", "REPLAYGAIN_TRACK_GAIN=-6.50 dB"],
        "uslt_v24.mp3": ["-c:a", "libmp3lame", "-b:a", "32k", "-id3v2_version", "4", "-metadata", f"lyrics-eng={letra}"],
        "comentarios.flac": ["-c:a", "flac", "-metadata", f"LYRICS={letra}", "-metadata", "REPLAYGAIN_TRACK_GAIN=+1.5 dB"],
        "comentarios.ogg": ["-c:a", "libvorbis", "-metadata", f"LYRICS={letra}"],
        "comentarios.opus": ["-c:a", "libopus", "-b:a", "16k", "-metadata", f"LYRICS={letra}"],
        "sem_letra.mp3": ["-c:a", "libmp3lame", "-b:a", "32k"],
    }
    for nome, extra in casos.items():
        subprocess.run([*base, *extra, str(TESTES / nome)], check=True)

if __name__ == "__main__":
    gerar()
    gerar_testes()
