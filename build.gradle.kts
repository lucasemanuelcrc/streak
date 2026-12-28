plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
    id("com.google.gms.google-services") version "4.6.0" apply false
}

// O arquivo vem do console do Firebase. Sem ele o app compila e funciona, só sem a conta.
val comConta = file("google-services.json").exists()
if (comConta) apply(plugin = "com.google.gms.google-services")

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
        versionCode = 17
        versionName = "0.17"
        if (!comConta) resValue("string", "default_web_client_id", "")
    }
    buildFeatures { compose = true; resValues = true }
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
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
    testImplementation("junit:junit:4.13.2")
    // Nos testes o Android traz o org.json sem conteúdo.
    testImplementation("org.json:json:20250517")
}
