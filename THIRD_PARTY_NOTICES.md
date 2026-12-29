# Avisos de terceiros

O código deste repositório é Copyright 2026 Yago Roberto Reis Costa, sob a Apache License 2.0
(Apache-2.0; ver `LICENSE` e `NOTICE`). O app usa os componentes abaixo, cada um sob a sua própria licença.

## Bibliotecas do app (Apache License 2.0)

- AndroidX Media3: ExoPlayer, sessão de mídia e notificação — The Android Open Source Project.
  https://github.com/androidx/media
- Kotlin standard library, kotlinx.coroutines e kotlinx.serialization — JetBrains s.r.o. e colaboradores
- AndroidX: Core, Activity, Lifecycle, Window — The Android Open Source Project
- Jetpack Compose (UI, Foundation, Material 3) — The Android Open Source Project, com partes da JetBrains
- Haze (vidro fosco das barras) — Chris Banes e colaboradores, https://github.com/chrisbanes/haze
- Reorderable (arrastar para reordenar a fila) — Calvin Liang, https://github.com/Calvin-LL/Reorderable
- Guava, usada pelo Media3 — Google e colaboradores, https://github.com/google/guava
- JSpecify — The JSpecify Authors, https://github.com/jspecify/jspecify

Texto da Apache License 2.0: `app/src/main/assets/licencas/apache-2.0.txt` e https://www.apache.org/licenses/LICENSE-2.0

## Desfoque do widget na One UI (licença MIT)

- Os atributos em `app/src/main/res/values/attrs.xml` e a forma de pedir o desfoque à tela inicial da Samsung vêm do
  Blur Widget Demo — Copyright (c) 2026 Josh Skinner (thatjoshguy), https://github.com/thatjoshguy67/blur-widget-demo
  Texto da licença: `app/src/main/assets/licencas/mit-blur-widget-demo.txt`

## Código reaproveitado do app Documentos

- Tema, fonte do sistema, barra expansível, barras de vidro e diálogos vêm do app Documentos, do mesmo autor,
  que os licencia aqui sob a Apache License 2.0.

## Ícones

- Os ícones da interface, do widget e da notificação e o ícone do app são desenho próprio, sob a licença deste
  projeto. Os da interface e do widget são gerados por `scripts/icones.py`.

## Músicas de exemplo dos testes

- Os arquivos em `app/src/androidTest/assets/amostras` e `app/src/test/resources/etiquetas` são gerados por
  `scripts/amostras.py`: o som é sintetizado (notas simples), as capas são desenho próprio, e os títulos, os nomes dos
  compositores e a letra de "Ó Abre Alas" (Chiquinha Gonzaga, 1899) são de obras em domínio público. Não vão dentro do app.

## Ferramentas de build (não vão dentro do app)

- Gradle Wrapper (`gradle/wrapper/gradle-wrapper.jar`) — Gradle Inc. Apache License 2.0.
- Android Gradle Plugin e plugins do Kotlin — Google e JetBrains. Apache License 2.0.
