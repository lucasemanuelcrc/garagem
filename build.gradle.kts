plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
    id("com.google.gms.google-services") version "4.6.0" apply false
}

// O arquivo vem do console do Firebase. Sem ele o app compila e funciona, só sem a conta.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

// Saída fora do projeto, para não estourar o limite de 260 caracteres do Windows.
layout.buildDirectory = file(System.getProperty("user.home") + "/.prumo-garagem-build")

// Guarda o formato do banco, necessário para migrar os dados em versões futuras.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

android {
    namespace = "app.prumo.garagem"
    compileSdk = 37
    defaultConfig {
        applicationId = "app.prumo.garagem"
        minSdk = 28
        targetSdk = 37
        versionCode = 2
        versionName = "0.2"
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
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
    testImplementation("junit:junit:4.13.2")
    // No aparelho o JSON é o do Android; o teste, que roda no computador, precisa de um.
    testImplementation("org.json:json:20250517")
}
