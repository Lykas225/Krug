plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val supabaseUrlEnv = System.getenv("SUPABASE_URL") ?: ""
val supabaseAnonKeyEnv = System.getenv("SUPABASE_ANON_KEY") ?: ""
val giphyApiKeyEnv = System.getenv("GIPHY_API_KEY") ?: ""
val githubRepoEnv = System.getenv("GITHUB_REPOSITORY") ?: ""
val fbProjectIdEnv = System.getenv("FIREBASE_PROJECT_ID") ?: ""
val fbAppIdEnv = System.getenv("FIREBASE_APP_ID") ?: ""
val fbApiKeyEnv = System.getenv("FIREBASE_API_KEY") ?: ""
val fbSenderIdEnv = System.getenv("FIREBASE_SENDER_ID") ?: ""

// Release APK must always contain the public Supabase endpoint and anon/publishable key.
if (gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }) {
    require(supabaseUrlEnv.startsWith("https://") && supabaseUrlEnv.endsWith(".supabase.co")) {
        "SUPABASE_URL is missing or invalid. Configure the GitHub Actions secret."
    }
    require(supabaseAnonKeyEnv.length >= 20) {
        "SUPABASE_ANON_KEY is missing. Configure the public anon/publishable key in GitHub Actions secrets."
    }
}

android {
    namespace = "com.nexo.family"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nexo.family"
        minSdk = 26
        targetSdk = 35
        versionCode = 1003047
        versionName = "1.3.47"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "SUPABASE_URL", "\\"$supabaseUrlEnv\\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\\"$supabaseAnonKeyEnv\\"")
        buildConfigField("String", "GIPHY_API_KEY", "\\"$giphyApiKeyEnv\\"")
        buildConfigField("String", "GITHUB_REPO", "\\"$githubRepoEnv\\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\\"$fbProjectIdEnv\\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\\"$fbAppIdEnv\\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\\"$fbApiKeyEnv\\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\\"$fbSenderIdEnv\\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("KEYSTORE_PATH") ?: "nexo-upload.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("KEY_ALIAS") ?: "nexo"
            keyPassword = System.getenv("KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        getByName("debug") {
            // CI debug APKs must use the same persistent signing identity as Release
            // so they can be installed as updates over an existing production build.
            if (!System.getenv("KEYSTORE_PATH").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }

    packaging {
        jniLibs {
            pickFirsts += setOf("**/libc++_shared.so", "**/libfbjni.so")
        }
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*", "META-INF/DEPENDENCIES")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    implementation("androidx.media3:media3-common:1.5.1")
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-video:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.guava:guava:33.3.1-android")
    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.firebase:firebase-messaging:24.1.0")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("org.jitsi.react:jitsi-meet-sdk:12.0.0") { isTransitive = true }
    debugImplementation("androidx.compose.ui:ui-tooling")
}
