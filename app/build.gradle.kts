import java.util.Properties

plugins {
    // AGP 9 compiles Kotlin itself ("built-in Kotlin"), so no separate kotlin-android plugin.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.uladzislau.breatheforest"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.uladzislau.breatheforest"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    // Secrets never live in git. Each value comes from keystore.properties / local.properties (both
    // git-ignored) or from an environment variable (CI). Without them: unsigned release, dev backup key.
    fun props(name: String) = Properties().apply {
        rootProject.file(name).takeIf { it.exists() }?.inputStream()?.use(::load)
    }
    val keystore = props("keystore.properties")
    fun signing(key: String, env: String): String? = keystore.getProperty(key) ?: System.getenv(env)
    val storePath = signing("storeFile", "BF_KEYSTORE_FILE")
    signingConfigs {
        if (storePath != null) {
            create("release") {
                storeFile = rootProject.file(storePath)
                storePassword = signing("storePassword", "BF_KEYSTORE_PASSWORD")
                keyAlias = signing("keyAlias", "BF_KEY_ALIAS")
                keyPassword = signing("keyPassword", "BF_KEY_PASSWORD")
            }
        }
    }
    // Backup checksum key: not a real secret (it ships inside the APK), just kept out of the public sources.
    val backupKey = props("local.properties").getProperty("backup.hmacKey")
        ?: System.getenv("BF_BACKUP_HMAC_KEY")
        ?: "dev-key-not-secret"
    defaultConfig.buildConfigField("String", "BACKUP_HMAC_KEY", "\"${backupKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    androidResources {
        // Per-app language picker (Android 13+) reads res/xml/locales_config.xml, generated from values-* folders.
        generateLocaleConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":domain"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)
    implementation(libs.glance.appwidget)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
