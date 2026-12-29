// SPDX-License-Identifier: Apache-2.0
// Copyright (C) 2026 Yago Roberto Reis Costa
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.music.yrrc"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.music.yrrc"
        minSdk = 31
        targetSdk = 37
        versionCode = 110
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Chave fixa do release: o CI monta o arquivo a partir dos secrets ASSINATURA_* do GitHub (ver o README).
    // Sem eles, o APK de release sai sem assinatura.
    val chave = System.getenv("ASSINATURA_ARQUIVO")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (chave != null) {
            create("release") {
                storeFile = chave
                storePassword = System.getenv("ASSINATURA_SENHA")
                keyAlias = System.getenv("ASSINATURA_ALIAS")
                // o CI passa a variável vazia quando o secret não existe; aí vale a senha do arquivo
                keyPassword = System.getenv("ASSINATURA_SENHA_CHAVE")?.takeIf { it.isNotEmpty() } ?: System.getenv("ASSINATURA_SENHA")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // É este o APK instalado no celular: em modo de depuração o Android roda o código bem mais devagar.
            // Para depurar no Android Studio, troque para true.
            isDebuggable = false
            // O R8 tira o código que o app não usa. Os testes do aparelho mexem por dentro do app, então rodam sem ele: -PsemR8
            isMinifyEnabled = !providers.gradleProperty("semR8").isPresent
            isShrinkResources = isMinifyEnabled
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            if (chave != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.androidx.window)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.reorderable)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
