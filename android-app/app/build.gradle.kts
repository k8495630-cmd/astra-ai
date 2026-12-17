plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// google-services.json Firebase Console se aata hai. Na ho to build fail na ho,
// app Firebase ke bina "setup pending" mode me chalega.
val hasGoogleServices = file("google-services.json").exists()
if (hasGoogleServices) {
    apply(plugin = "com.google.gms.google-services")
}
// Backend URL build time pe env var ASTRA_BACKEND_URL se aata hai (GitHub Actions secret).
// Free hosting me yeh Hugging Face Space ka URL hoga, jaise:
//   https://<user>-astra-ai-backend.hf.space/
// (<user> = aapka HF username, "astra-ai-backend" = Space ka naam; end me "/" zaroori hai,
// na ho to neeche apne aap jod diya jata hai.) Set na ho to placeholder URL use hota hai.
val backendUrl: String = (System.getenv("ASTRA_BACKEND_URL") ?: "").ifBlank { "https://astra-ai-backend-fx1m.onrender.com/" }.let { if (it.endsWith("/")) it else "$it/" }

android {
    namespace = "com.astra.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.astra.ai"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "BACKEND_BASE_URL", "\"$backendUrl\"")
        buildConfigField("boolean", "FIREBASE_CONFIGURED", hasGoogleServices.toString())
    }

    signingConfigs {
        // Fixed test key committed to the repo so every CI build installs/updates over the last one.
        // Replace with a private keystore (ASTRA_KEYSTORE_PATH) before publishing on Play Store.
        create("astraTest") {
            storeFile = file("astra-test.p12")
            storeType = "pkcs12"
            storePassword = "astratest"
            keyAlias = "astra"
            keyPassword = "astratest"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        create("release") {
            val ks = System.getenv("ASTRA_KEYSTORE_PATH")
            if (!ks.isNullOrBlank() && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("ASTRA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ASTRA_KEY_ALIAS")
                keyPassword = System.getenv("ASTRA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("astraTest")
        }
        release {
            val rel = signingConfigs.getByName("release")
            signingConfig = if (rel.storeFile != null) rel else signingConfigs.getByName("astraTest")
            isMinifyEnabled = false
            isShrinkResources = false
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Firebase Auth & Cloud Messaging (No API secrets stored in APK)
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-messaging-ktx")

    // Local encrypted storage for user's own AI keys (features bundle)
    implementation("androidx.security:security-crypto:1.0.0")

    // Networking
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Unit Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
