import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Firebase se activa solo cuando existe app/google-services.json.
// Sin ese archivo la app compila igual y funciona en "modo local" (solo recetas).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Claves de APIs externas: se leen de secrets.properties (está en el repositorio con la clave de GIPHY de BarCraft).
val secrets = Properties().apply {
    val f = rootProject.file("secrets.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.barcraft.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.barcraft.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GIPHY_API_KEY", "\"${secrets.getProperty("GIPHY_API_KEY", "")}\"")
        // Avisos desde el servidor (#115). Ponlo a true en gradle.properties solo después de desplegar
        // las Cloud Functions de BarCraft/functions; mientras sea false avisa NotificationWatcher.
        buildConfigField("boolean", "SERVER_PUSH", (findProperty("barcraft.serverPush") ?: "false").toString())
    }

    buildTypes {
        release {
            // R8 (#76): reduce el APK y ofusca el código. Reglas propias en proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // Los esquemas exportados por Room (app/schemas) se usan en los tests de migración.
    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
    testOptions {
        // Robolectric necesita los recursos de Android en los tests unitarios.
        unitTests.isIncludeAndroidResources = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Persistencia local (offline)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // Tests unitarios (se ejecutan en el PC, sin móvil): ./gradlew testDebugUnitTest
    testImplementation(libs.junit)
    // Robolectric: Room y SharedPreferences en tests unitarios, sin emulador
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)

    // Imágenes y GIFs
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // Bloqueo con huella / PIN
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.process)

    // Iniciar sesión con Google (Credential Manager)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    // Corrutinas
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // Firebase: cuentas, chat y comunidad
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    // Avisos con la app cerrada (#115): token del móvil y mensajes de las Cloud Functions
    implementation(libs.firebase.messaging)

    // QR del perfil: zxing genera el código; el escáner de Google Play services lo lee sin pedir permiso de cámara
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)
}
