plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.chesscoach.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.chesscoach.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2.0"

        val includeArmv7 = project.findProperty("includeArmv7") == "true"
        ndk {
            abiFilters += if (includeArmv7) listOf("arm64-v8a", "armeabi-v7a") else listOf("arm64-v8a")
        }
    }

    val releaseKeystorePath = System.getenv("CHESSCOACH_KEYSTORE_PATH")
    val releaseKeystorePass = System.getenv("CHESSCOACH_KEYSTORE_PASS")
    val releaseKeyAlias = System.getenv("CHESSCOACH_KEY_ALIAS")
    val releaseKeyPass = System.getenv("CHESSCOACH_KEY_PASS")
    val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() &&
        !releaseKeystorePass.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPass.isNullOrBlank() &&
        file(releaseKeystorePath).exists()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePass
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    androidResources {
        noCompress += listOf("gz")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

val ensureStockfishBinary = tasks.register<Exec>("ensureStockfishBinary") {
    val script = rootProject.file("scripts/fetch_stockfish.sh")
    val arm64So = project.file("src/main/jniLibs/arm64-v8a/libstockfish.so")
    val includeArmv7 = project.findProperty("includeArmv7") == "true"
    val argsList = mutableListOf("bash", script.absolutePath, "--android-arm64")
    if (includeArmv7) argsList += "--android-armv7"
    commandLine(argsList)
    onlyIf {
        !arm64So.exists() || arm64So.length() == 0L ||
            (includeArmv7 && !project.file("src/main/jniLibs/armeabi-v7a/libstockfish.so").exists())
    }
}

tasks.named("preBuild").configure {
    dependsOn(ensureStockfishBinary)
}

dependencies {
    implementation(project(":core-chess"))
    implementation(project(":core-engine"))
    implementation(project(":core-data"))
    implementation(project(":core-ble"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
