plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
}

// Saída fora do projeto, para não estourar o limite de 260 caracteres do Windows.
layout.buildDirectory = file(System.getProperty("user.home") + "/.streak-build")

// Guarda o formato do banco, necessário para migrar os dados em versões futuras.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

android {
    namespace = "app.streak"
    compileSdk = 37
    defaultConfig {
        applicationId = "app.streak.treino"
        minSdk = 28
        targetSdk = 37
        versionCode = 7
        versionName = "0.7"
    }
    buildFeatures { compose = true }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Uso pessoal. Publicar exige uma chave de assinatura própria.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    testImplementation("junit:junit:4.13.2")
    // Nos testes o Android traz o org.json sem conteúdo.
    testImplementation("org.json:json:20250517")
}
