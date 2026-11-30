// Keyhaven GIF add-on: the only Keyhaven app with internet access.
// It talks to KLIPY for GIF search and hands results to the Keyhaven keyboard on the same phone.
plugins {
    id("com.android.application")
}

android {
    compileSdk = 37
    namespace = "io.github.praisegodforalleternity.keyhaven.gifs"

    defaultConfig {
        applicationId = "io.github.praisegodforalleternity.keyhaven.gifs"
        minSdk = 21
        targetSdk = 37
        // keep versionName equal to the keyboard's: both ship in the same GitHub release, and
        // Obtainium compares the release tag (vX.Y.Z) with the installed version
        versionCode = 16
        versionName = "0.12.0"
        // Optional KLIPY key baked into release builds from the KEYHAVEN_KLIPY_KEY environment variable
        // (a GitHub secret in CI). Never put a key in source code. Only letters, digits, '-' and '_' are kept.
        val builtInKey = (System.getenv("KEYHAVEN_KLIPY_KEY") ?: "").filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        buildConfigField("String", "BUILT_IN_KLIPY_KEY", "\"$builtInKey\"")
    }

    buildFeatures {
        buildConfig = true
    }

    // Same release key as the keyboard (from CI secrets). The add-on only answers apps signed with
    // the same key, so both must be signed alike.
    val releaseKeystore = System.getenv("KEYHAVEN_KEYSTORE_FILE")
    val hasReleaseKey = !releaseKeystore.isNullOrBlank()
    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = file(releaseKeystore!!)
                storeType = "pkcs12"
                storePassword = System.getenv("KEYHAVEN_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEYHAVEN_KEY_ALIAS")
                keyPassword = System.getenv("KEYHAVEN_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    androidComponents.onVariants { variant ->
        variant.outputs.forEach { output ->
            if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                output.outputFileName = "KeyhavenGifs_${defaultConfig.versionName}-${variant.buildType}.apk"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}
