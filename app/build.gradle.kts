plugins {
    id("com.android.application")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
}

android {
    namespace = "app.utuvo.duoplayer"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.utuvo.duoplayer"
        minSdk = 29
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            // Directly sideloadable on TCL 75" Google TV and emulators.
            isMinifyEnabled = false
        }
        release {
            // Unsigned release build for store/distribution signing later.
            signingConfig = null
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += listOf("/META-INF/{AL2.0,LGPL2.1}")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2026.08.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.window:window:1.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("org.videolan.android:libvlc-all:3.7.8")
    implementation("com.google.zxing:core:3.5.3")
}

// Verify built APKs never contain developer home directory paths.
tasks.matching { it.name in setOf("assembleDebug", "assembleRelease") }.configureEach {
    val outputsDir = layout.buildDirectory.dir("outputs").get().asFile
    val checker = File(System.getProperty("user.home"), "Projects/utuvo/tools/no-home-paths.py")
    val variant = name.removePrefix("assemble").lowercase()
    doLast {
        if (!checker.exists()) return@doLast
        val apks = outputsDir.walk()
            .filter { it.extension == "apk" && it.parentFile.name == variant }
            .map { it.path }
            .toList()
        if (apks.isEmpty()) return@doLast
        val rc = ProcessBuilder(listOf("python3", checker.path) + apks).inheritIO().start().waitFor()
        if (rc != 0) throw GradleException("no-home-paths failed ($rc) on $apks")
    }
}
