# Música

![Licença Apache 2.0](https://img.shields.io/badge/licen%C3%A7a-Apache%202.0-blue)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84)
![Kotlin e Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF)

Player de música para Android, com visual inspirado na One UI e as cores dinâmicas do sistema (Material You).
Feito em Kotlin com Jetpack Compose e AndroidX Media3, sem anúncios, sem conta e sem acesso à internet: as
músicas, as letras e as playlists ficam no celular. Projeto independente: veja o [aviso legal](#aviso-legal).

<p align="center">
  <img src="docs/prints/escuro.jpg" alt="Player no tema escuro" width="300">
  &nbsp;
  <img src="docs/prints/claro.jpg" alt="Biblioteca no tema claro" width="300">
</p>
<p align="center">
  <img src="docs/prints/telas-grandes.webp" alt="O app num tablet deitado, num dobrável aberto e num dobrável meio aberto" width="860">
</p>

## Recursos

- **Biblioteca:** faixas, álbuns, artistas e gêneros, pela biblioteca de mídia do próprio Android; pastas e
  playlists na barra de baixo; pesquisa sem acento; ordenação; seleção de várias faixas.
- **Player:** capa grande com o fundo tingido pela cor dela, arrastar a capa para os lados troca de faixa,
  ordem aleatória, repetir, favoritas, velocidade e tom, temporizador e fade entre faixas.
- **Tablets e dobráveis:** no tablet, menu com as playlists, a fila ou a letra ao lado e o player embaixo; no
  dobrável aberto, a biblioteca numa página e o player na outra; meio aberto, a capa e a letra ficam de pé e os
  botões embaixo da dobra. Dobrar ou girar não perde a tela nem a rolagem.
- **Celular deitado:** a capa de um lado e os botões, a letra ou a fila do outro.
- **Áudio avulso:** abrir um arquivo por outro app mostra um cartão com os controles, sem mexer na fila; dali dá
  para passar ao player completo.
- **Letras:** LRC embutida no arquivo (MP3, FLAC, Ogg e Opus), inclusive com tempo por palavra, ou um `.lrc`
  com o mesmo nome da música. Dá para escrever e sincronizar uma letra no app ("Marcar tempo").
- **Som:** equalizador próprio de dez bandas, com predefinições, que o app processa e por isso funciona em
  qualquer aparelho; atalho para o equalizador e os efeitos do sistema, onde houver. A saída de som e o volume
  ficam numa folha do app.
- **Do sistema:** controles na notificação, na tela de bloqueio, no relógio e no carro pela sessão de mídia,
  navegar pela biblioteca no Android Auto, compartilhar, excluir com a confirmação do Android e definir como
  toque ou alarme.
- **Widget:** de 1x1 a 4x4 na tela inicial, com as cores do telefone, claro ou escuro e três níveis de
  opacidade; toca mesmo com o app fechado. Na One UI 7 ou mais nova, pede à tela inicial o desfoque do papel
  de parede.
- **ReplayGain:** lê o ganho das etiquetas e só abaixa o volume.

## Instalar

1. Baixe o APK da versão mais recente na aba [Releases](../../releases).
2. Abra o arquivo no celular e permita a instalação pelo navegador ou pelo app de arquivos, se o Android pedir.

Requer Android 12 ou mais novo. As versões são assinadas sempre com a mesma chave, então cada versão nova
instala por cima da anterior, sem perder as playlists e os ajustes.

## Compilar

Com o JDK 17 ou mais novo e o Android SDK:

```
./gradlew :app:testDebugUnitTest  # testes das letras, etiquetas, playlists, equalizador e telas
./gradlew :app:assembleDebug      # APK de teste
```

O APK de release assinado sai do GitHub Actions: ao publicar uma versão na aba Releases (por exemplo
`v1.0`), ele é gerado e anexado a ela. A chave fica fora do repositório, nos secrets do GitHub Actions:
`ASSINATURA_BASE64` (o arquivo `.jks` em base64), `ASSINATURA_SENHA`, `ASSINATURA_ALIAS` e, se for
diferente da senha do arquivo, `ASSINATURA_SENHA_CHAVE`.

A CI também confere que o APK não pede acesso à internet e roda os testes em emuladores com o Android 12 e o
15, com prints nos temas claro e escuro no branch `prints-ci`.

## Estrutura

- `app/src/main/java/com/music/yrrc/data/`: biblioteca, etiquetas, letras, playlists e ajustes.
- `app/src/main/java/com/music/yrrc/player/`: motor com o ExoPlayer, sessão de mídia, Android Auto e equalizador.
- `app/src/main/java/com/music/yrrc/ui/`: telas em Compose; `Arranjo.kt` escolhe a
  arrumação pelo tamanho e pela dobra da tela; `ui/common/` tem os componentes no estilo One UI.
- `app/src/main/java/com/music/yrrc/widget/`: widget da tela inicial e a tela de ajustes dele.
- `scripts/icones.py`: gera os ícones da interface e do widget; `scripts/icone_frente.svg` é o desenho do
  ícone do app; `scripts/amostras.py` gera as músicas de exemplo dos testes (som sintetizado, títulos em
  domínio público).

## Aviso legal

Este é um projeto independente e não possui afiliação, patrocínio ou endosso da Samsung ou da Google.
**One UI** e **Galaxy** são marcas da Samsung Electronics. **Android**, **Android Auto** e **Material You**
são marcas da Google LLC. Esses nomes aparecem só para descrever o funcionamento e o estilo; o ícone do app e
os ícones da interface e do widget são desenho próprio.

## Licença

Copyright 2026 Yago Roberto Reis Costa.

Licenciado sob a [Apache License 2.0](LICENSE) (SPDX: `Apache-2.0`). Você pode usar, copiar, modificar e
distribuir o código, inclusive em projetos comerciais, desde que mantenha o aviso de copyright, a licença e
o arquivo [NOTICE](NOTICE). Os componentes de terceiros e as licenças deles estão em
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). O software é fornecido "como está", sem garantias.
