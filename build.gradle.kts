plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

// Optional: Build-Ausgaben in einen anderen Ordner umlenken (z. B. raus aus einem synchronisierten Ordner).
// werkzeug/bauen.sh setzt BUILD_WURZEL; ohne die Variable gilt das normale build/.
val buildWurzel: String? = providers.environmentVariable("BUILD_WURZEL").orNull
if (buildWurzel != null) {
    allprojects {
        layout.buildDirectory.set(File(buildWurzel, if (this == rootProject) "root" else name))
    }
}
