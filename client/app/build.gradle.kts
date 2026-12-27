import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Stable release signing — identical contract to the former Flutter build:
// environment variables (CI) or an untracked key.properties (local). Without
// them, release builds fall back to the debug key so local builds keep working.
val keyProperties = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: keyProperties.getProperty(prop)?.takeIf { it.isNotBlank() }

val releaseStorePath = signingValue("ANDROID_KEYSTORE_PATH", "storeFile")
val releaseStorePassword = signingValue("ANDROID_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("ANDROID_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("ANDROID_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning = listOf(releaseStorePath, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { !it.isNullOrBlank() }

// CI injects these (same scheme as before: 1.2.<run>, 3000 + run).
val vpnVersionName = System.getenv("VPN13_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.2.0"
val vpnVersionCode = System.getenv("VPN13_VERSION_CODE")?.toIntOrNull() ?: 3000

android {
    namespace = "com.vpn13.vpn13_client"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.vpn13.vpn13_client"
        minSdk = 29
        targetSdk = 35
        versionCode = vpnVersionCode
        versionName = vpnVersionName
        // Only Persian/English resources: drops dozens of unused AndroidX translations.
        resourceConfigurations += listOf("fa", "en")
        buildConfigField("String", "SERVERS_URL", "\"https://script.google.com/macros/s/AKfycbyweBnmlmUIpqNN5D1-GdUxH7hqxj7FpEbwVhHkkat4ecczIml45SpqYSH3Icp49mNNBA/exec\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // geoip/geosite come inside the Xray AAR but the app never copies them to filesDir
    // (initCoreEnv reads from there), so they were ~7 MB of dead weight in the APK.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~:!geoip.dat:!geosite.dat:!geoip-only-cn-private.dat"
    }

    // One small APK per CPU plus a universal one (ARM64 is what almost every phone needs).
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    sourceSets {
        getByName("main") { jniLibs.srcDirs("src/main/jniLibs") }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true // Aether/Psiphon executables must be extracted to nativeLibraryDir

        }
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        resources.excludes += listOf("/META-INF/*.version", "/META-INF/**/*.kotlin_builtins", "/kotlin/**", "DebugProbesKt.bin")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("stableRelease") {
                storeFile = file(releaseStorePath!!)
                if (releaseStorePath.endsWith(".p12") || releaseStorePath.endsWith(".pfx")) storeType = "pkcs12"
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // R8: shrinks the Kotlin/Compose code (was ~12 MB of dex) and unused resources.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("stableRelease") else signingConfigs.getByName("debug")
        }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.annotation:annotation:1.7.1")
    implementation("androidx.collection:collection:1.4.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.yaml:snakeyaml:2.3")
    testImplementation("junit:junit:4.13.2")
}
