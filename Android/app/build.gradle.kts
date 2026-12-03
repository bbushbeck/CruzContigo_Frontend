import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// La URL del backend se toma de `-PCRUZ_API_URL=…` o de `CRUZ_API_URL` en local.properties.
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val urlApi: String? = providers.gradleProperty("CRUZ_API_URL").orNull
    ?: propiedadesLocales.getProperty("CRUZ_API_URL")

android {
    namespace = "com.bushbeck.cruzcontigo"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.bushbeck.cruzcontigo"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            // 10.0.2.2 es el localhost de la computadora visto desde el emulador.
            buildConfigField("String", "CRUZ_API_URL", "\"${urlApi ?: "http://10.0.2.2:3000"}\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "CRUZ_API_URL", "\"${urlApi.orEmpty()}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // La interfaz está en español; no se empacan traducciones de las bibliotecas a otros idiomas.
    androidResources {
        localeFilters += listOf("es", "es-rMX", "en")
    }
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.biometric)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.iconos)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.zxing)
    implementation(libs.mlkit.texto)
    implementation(libs.mlkit.escaner)
    implementation(libs.mlkit.genai)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
