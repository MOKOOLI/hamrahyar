plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Signing material is supplied only through local environment variables or CI secrets.
// K_app is the long-lived app identity shared by Google Play delivery and Cafe Bazaar.
// K_upload is used only to authenticate AAB uploads to Google Play.
// Never commit keystores, passwords, or signing properties.
fun env(name: String) = providers.environmentVariable(name).orNull

val appStoreFile = env("HAMRAHYAR_APP_KEYSTORE_PATH")
val appStorePassword = env("HAMRAHYAR_APP_KEYSTORE_PASSWORD")
val appKeyAlias = env("HAMRAHYAR_APP_KEY_ALIAS")
val appKeyPassword = env("HAMRAHYAR_APP_KEY_PASSWORD")

val playUploadStoreFile = env("HAMRAHYAR_PLAY_UPLOAD_KEYSTORE_PATH")
val playUploadStorePassword = env("HAMRAHYAR_PLAY_UPLOAD_KEYSTORE_PASSWORD")
val playUploadKeyAlias = env("HAMRAHYAR_PLAY_UPLOAD_KEY_ALIAS")
val playUploadKeyPassword = env("HAMRAHYAR_PLAY_UPLOAD_KEY_PASSWORD")

fun signingMissing(prefix: String, values: List<Pair<String, String?>>): List<String> =
    values.filter { it.second.isNullOrBlank() }.map { "$prefix${it.first}" }

val appSigningValues = listOf(
    "KEYSTORE_PATH" to appStoreFile,
    "KEYSTORE_PASSWORD" to appStorePassword,
    "KEY_ALIAS" to appKeyAlias,
    "KEY_PASSWORD" to appKeyPassword
)
val playUploadSigningValues = listOf(
    "KEYSTORE_PATH" to playUploadStoreFile,
    "KEYSTORE_PASSWORD" to playUploadStorePassword,
    "KEY_ALIAS" to playUploadKeyAlias,
    "KEY_PASSWORD" to playUploadKeyPassword
)

val validateAppSigning by tasks.registering {
    doLast {
        val missing = signingMissing("HAMRAHYAR_APP_", appSigningValues)
        check(missing.isEmpty()) {
            "App signing (K_app) is not configured. Missing: ${missing.joinToString()}."
        }
        check(file(appStoreFile!!).isFile) {
            "K_app keystore does not exist at HAMRAHYAR_APP_KEYSTORE_PATH."
        }
    }
}

val validatePlayUploadSigning by tasks.registering {
    doLast {
        val missing = signingMissing("HAMRAHYAR_PLAY_UPLOAD_", playUploadSigningValues)
        check(missing.isEmpty()) {
            "Google Play upload signing (K_upload) is not configured. Missing: ${missing.joinToString()}."
        }
        check(file(playUploadStoreFile!!).isFile) {
            "K_upload keystore does not exist at HAMRAHYAR_PLAY_UPLOAD_KEYSTORE_PATH."
        }
    }
}

tasks.configureEach {
    when (name) {
        "preReleaseBuild", "preBazaarBuild" -> dependsOn(validateAppSigning)
        "prePlayBuild" -> dependsOn(validatePlayUploadSigning)
    }
}

android {
    namespace = "ir.hamrahyar.app"
    compileSdk = 36

    signingConfigs {
        create("appSigning") {
            if (!appStoreFile.isNullOrBlank()) storeFile = file(appStoreFile)
            if (!appStorePassword.isNullOrBlank()) storePassword = appStorePassword
            if (!appKeyAlias.isNullOrBlank()) keyAlias = appKeyAlias
            if (!appKeyPassword.isNullOrBlank()) keyPassword = appKeyPassword
        }
        create("playUpload") {
            if (!playUploadStoreFile.isNullOrBlank()) storeFile = file(playUploadStoreFile)
            if (!playUploadStorePassword.isNullOrBlank()) storePassword = playUploadStorePassword
            if (!playUploadKeyAlias.isNullOrBlank()) keyAlias = playUploadKeyAlias
            if (!playUploadKeyPassword.isNullOrBlank()) keyPassword = playUploadKeyPassword
        }
    }

    buildTypes {
        // A directly installable release APK, signed with the shared app identity.
        getByName("release") {
            signingConfig = signingConfigs.getByName("appSigning")
        }
        // Google Play AAB: upload authentication only. Play must distribute using K_app.
        create("play") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("playUpload")
            matchingFallbacks += listOf("release")
        }
        // Cafe Bazaar AAB: leave the bundle unsigned; the official bundle-signer
        // creates the Bazaar BIN using K_app after bundleBazaar completes.
        create("bazaar") {
            initWith(getByName("release"))
            signingConfig = null
            matchingFallbacks += listOf("release")
        }
    }

    defaultConfig {
        applicationId = "ir.hamrahyar.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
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
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("androidx.sqlite:sqlite-framework:2.4.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
