plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Release credentials are supplied only through the local environment or CI secrets.
// Never commit a keystore, passwords, or signing properties to this repository.
val releaseStoreFile = providers.environmentVariable("HAMRAHYAR_KEYSTORE_PATH").orNull
val releaseStorePassword = providers.environmentVariable("HAMRAHYAR_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("HAMRAHYAR_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("HAMRAHYAR_KEY_PASSWORD").orNull

val validateReleaseSigning by tasks.registering {
    doLast {
        val missing = buildList {
            if (releaseStoreFile.isNullOrBlank()) add("HAMRAHYAR_KEYSTORE_PATH")
            if (releaseStorePassword.isNullOrBlank()) add("HAMRAHYAR_KEYSTORE_PASSWORD")
            if (releaseKeyAlias.isNullOrBlank()) add("HAMRAHYAR_KEY_ALIAS")
            if (releaseKeyPassword.isNullOrBlank()) add("HAMRAHYAR_KEY_PASSWORD")
        }
        check(missing.isEmpty()) {
            "Release signing is not configured. Provide these environment variables: ${missing.joinToString()}."
        }
        check(file(releaseStoreFile!!).isFile) {
            "Release keystore does not exist at HAMRAHYAR_KEYSTORE_PATH."
        }
    }
}

tasks.configureEach {
    if (name == "preReleaseBuild") dependsOn(validateReleaseSigning)
}

android {
    namespace = "ir.hamrahyar.app"
    compileSdk = 35

    signingConfigs {
        create("release") {
            if (!releaseStoreFile.isNullOrBlank()) storeFile = file(releaseStoreFile)
            if (!releaseStorePassword.isNullOrBlank()) storePassword = releaseStorePassword
            if (!releaseKeyAlias.isNullOrBlank()) keyAlias = releaseKeyAlias
            if (!releaseKeyPassword.isNullOrBlank()) keyPassword = releaseKeyPassword
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    defaultConfig {
        applicationId = "ir.hamrahyar.app"
        minSdk = 26
        targetSdk = 35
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
}
