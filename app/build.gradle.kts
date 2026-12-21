import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Signatur: Pfad zur Properties-Datei kommt aus der Umgebung (setzt werkzeug/bauen.sh).
// Keystore und Passwörter liegen außerhalb des Projekts (z. B. ~/Android/keystores), nie im Repository.
val signaturDatei: String? = providers.environmentVariable("MEDI_KEYSTORE_PROPS").orNull
val signatur: Properties? = signaturDatei?.let { pfad ->
    val f = File(pfad)
    if (!f.isFile) throw GradleException("Signatur-Datei fehlt: $pfad – erst werkzeug/einrichten.sh ausführen.")
    Properties().apply { f.inputStream().use { load(it) } }
}

// Anzeigename der App – die einzige Stelle, an der er steht (Launcher, Oberfläche, Benachrichtigung, PDF, Dateinamen).
// Ein Namenswechsel ist nur diese Zeile; applicationId und namespace bleiben unverändert.
val anzeigename = "Piekskalender"

android {
    namespace = "de.marceldiy.meditagebuch"
    // Compose 1.13 verlangt mindestens Plattform 37.1
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // Feste ID – nie ändern, sonst sind keine Updates möglich
        applicationId = "de.marceldiy.meditagebuch"
        minSdk = 29
        targetSdk = 37
        // Versionsort: bei jeder Auslieferung versionCode erhöhen
        versionCode = 4
        versionName = "0.2.0"
        resValue("string", "app_name", anzeigename)
        buildConfigField("String", "ANZEIGENAME", "\"$anzeigename\"")
    }

    signingConfigs {
        if (signatur != null) {
            create("eigen") {
                storeFile = File(signatur.getProperty("storeFile"))
                storePassword = signatur.getProperty("storePassword")
                keyAlias = signatur.getProperty("keyAlias")
                keyPassword = signatur.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (signatur != null) signingConfig = signingConfigs.getByName("eigen")
            // Kein Commit-Hash in der APK (META-INF/version-control-info.textproto)
            vcsInfo { include = false }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    // Unit-Tests gegen den Release-Build: teilt die Kompilierung mit assembleRelease (alte CPU)
    testBuildType = "release"
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
}
