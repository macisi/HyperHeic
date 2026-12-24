import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val releaseVersion = providers.gradleProperty("releaseVersion").orElse("1.0.0").get().trim()
val versionInfo = parseReleaseVersion(releaseVersion)

fun parseReleaseVersion(version: String): Pair<Int, String> {
    val previewMatch = Regex("^preview-(0|[1-9][0-9]?)\\.(0|[1-9][0-9]?)$").matchEntire(version)
    if (previewMatch != null) {
        val minor = previewMatch.groupValues[1].toInt()
        val patch = previewMatch.groupValues[2].toInt()
        return (minor * 100 + patch) to version
    }
    val semverMatch = Regex("^(0|[1-9][0-9]{0,2})\\.(0|[1-9][0-9]?)\\.(0|[1-9][0-9]?)(?:-(?:alpha|beta|rc)\\.(?:0|[1-9][0-9]?))?$").matchEntire(version)
        ?: error("Invalid releaseVersion '$version'. Expected X.Y.Z, X.Y.Z-(alpha|beta|rc).N, or preview-Y.Z.")
    val major = semverMatch.groupValues[1].toInt()
    val minor = semverMatch.groupValues[2].toInt()
    val patch = semverMatch.groupValues[3].toInt()
    return (major * 10000 + minor * 100 + patch) to version
}

val localKeystoreProps = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { load(it) }
    }
}

val envStoreFile = System.getenv("SIGNING_STORE_FILE")?.takeIf { it.isNotBlank() }
val envStorePassword = System.getenv("SIGNING_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
val envKeyAlias = System.getenv("SIGNING_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val envKeyPassword = System.getenv("SIGNING_KEY_PASSWORD")?.takeIf { it.isNotBlank() }

val resolvedStoreFile = envStoreFile ?: localKeystoreProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }
val resolvedStorePassword = envStorePassword ?: localKeystoreProps.getProperty("storePassword")?.takeIf { it.isNotBlank() }
val resolvedKeyAlias = envKeyAlias ?: localKeystoreProps.getProperty("keyAlias")?.takeIf { it.isNotBlank() }
val resolvedKeyPassword = envKeyPassword ?: localKeystoreProps.getProperty("keyPassword")?.takeIf { it.isNotBlank() }

val hasReleaseSigning = resolvedStoreFile != null &&
    resolvedStorePassword != null &&
    resolvedKeyAlias != null &&
    resolvedKeyPassword != null &&
    file(resolvedStoreFile).exists()

android {
    namespace = "io.github.macisi.hyperheic"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.github.macisi.hyperheic"
        minSdk = 33
        targetSdk = 37
        versionCode = versionInfo.first
        versionName = versionInfo.second

        ndk {
            abiFilters += listOf("arm64-v8a")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(resolvedStoreFile!!)
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)

    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.squircle)
    implementation(libs.miuix.icons.symbol)

    implementation(libs.androidx.heifwriter)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.profileinstaller)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
