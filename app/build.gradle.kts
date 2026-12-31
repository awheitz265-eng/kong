import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.awheitz265eng.uhrwerk"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.awheitz265eng.uhrwerk"
        minSdk = 33
        targetSdk = 36
        versionCode = (project.findProperty("vc") as String?)?.toIntOrNull() ?: 1
        versionName = "1.0." + ((project.findProperty("vc") as String?) ?: "0")
    }

    // Release signing: CI creates a throw-away key and passes it in through environment variables.
    // Without one (for example in Android Studio) the release build falls back to the debug key.
    val keystore = rootProject.file("signing/uhrwerk.keystore")
    val keystorePass = System.getenv("UHRWERK_KS_PASS")
    signingConfigs {
        if (keystore.exists() && keystorePass != null) {
            create("ci") {
                storeFile = keystore
                storePassword = keystorePass
                keyAlias = "uhrwerk"
                keyPassword = keystorePass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("ci") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        encoding = "UTF-8"
    }

    // The game itself is plain Java without Android dependencies and lives in /core.
    sourceSets {
        getByName("main") {
            java.srcDir("../core/src")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core:1.13.1")
    implementation("androidx.window:window:1.3.0")
    implementation("androidx.window:window-java:1.3.0")
}
