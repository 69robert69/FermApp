import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(21)

    androidTarget()

    // The Windows (and any JVM desktop) app: the same Compose UI in a desktop window.
    jvm("desktop")

    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.navigation.compose)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.okio)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.security.crypto)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.maps.compose)
            implementation(libs.play.services.location)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.jna.platform)
            }
        }
    }
}

android {
    namespace = "ro.fermapp.mobile"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "ro.fermapp.mobile"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
        // The API address and the Google Maps and Gemini keys come from gradle.properties or the environment.
        val apiUrl = (project.findProperty("fermapp.apiUrl") as String?) ?: System.getenv("FERMAPP_API_URL") ?: "http://10.0.2.2:4000"
        val mapsKey = (project.findProperty("fermapp.mapsKey") as String?) ?: System.getenv("GOOGLE_MAPS_API_KEY") ?: ""
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
        // Optional: without a key the copilot answers from the phone's own computation only.
        val geminiKey = (project.findProperty("fermapp.geminiKey") as String?) ?: System.getenv("GEMINI_API_KEY") ?: ""
        val geminiModel = (project.findProperty("fermapp.geminiModel") as String?) ?: System.getenv("GEMINI_MODEL") ?: "gemini-3.5-flash-lite"
        buildConfigField("String", "GEMINI_KEY", "\"$geminiKey\"")
        buildConfigField("String", "GEMINI_MODEL", "\"$geminiModel\"")
        manifestPlaceholders["mapsApiKey"] = mapsKey
    }
    buildFeatures {
        buildConfig = true
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// The desktop app. `./gradlew :composeApp:run` starts it; `packageMsi` builds a Windows installer.
compose.desktop {
    application {
        mainClass = "ro.fermapp.desktop.MainKt"
        // The API address and model are passed to the JVM as system properties, packaged installers included.
        val apiUrl = (project.findProperty("fermapp.apiUrl") as String?) ?: System.getenv("FERMAPP_API_URL") ?: "http://localhost:4000"
        val geminiModel = (project.findProperty("fermapp.geminiModel") as String?) ?: System.getenv("GEMINI_MODEL") ?: "gemini-3.5-flash-lite"
        // A separate Google key for the desktop map (Map Tiles API); the Android key is usually locked to the app.
        val desktopMapsKey = (project.findProperty("fermapp.desktopMapsKey") as String?) ?: System.getenv("GOOGLE_MAPS_DESKTOP_KEY") ?: ""
        jvmArgs += listOf("-Dfermapp.apiUrl=$apiUrl", "-Dfermapp.geminiModel=$geminiModel", "-Dfermapp.mapsKey=$desktopMapsKey")
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "FermApp"
            packageVersion = "1.0.0"
            description = "Farm management: parcels, field work, irrigation, costs and an agronomy copilot"
            vendor = "FermApp"
            modules("java.net.http", "java.prefs", "jdk.unsupported")
            windows {
                iconFile.set(project.file("src/desktopMain/resources/fermapp.ico"))
                menuGroup = "FermApp"
                shortcut = true
                dirChooser = true
                upgradeUuid = "6f1d8a52-3c1e-4b7a-9d0e-5a2f7c41b9e3"
            }
        }
    }
}

// Every build of the Android app and of the Windows installer is also copied to the `Aplicatie`
// folder at the root of the project, under a plain name, so it is found without searching `build`.
val delivery = rootProject.layout.projectDirectory.dir("Aplicatie")
val copyApk by tasks.registering(Copy::class) {
    from(layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") }
    into(delivery)
    rename { "FermApp.apk" }
}
val copyMsi by tasks.registering(Copy::class) {
    from(layout.buildDirectory.dir("compose/binaries/main/msi")) { include("*.msi") }
    into(delivery)
    rename { "FermApp-Windows.msi" }
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(copyApk) }
tasks.matching { it.name == "packageMsi" }.configureEach { finalizedBy(copyMsi) }

// The Gemini key reaches only `run` on this machine, through the environment, so no installer ever carries it.
// A packaged app reads GEMINI_API_KEY from the user's own environment instead.
tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    val geminiKey = (project.findProperty("fermapp.geminiKey") as String?) ?: System.getenv("GEMINI_API_KEY") ?: ""
    environment("GEMINI_API_KEY", geminiKey)
}
