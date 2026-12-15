plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing comes from CI (the same key as Tide Tracker); without it the APK is debug-signed.
fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }
val keystorePath = env("CASEBOOK_KEYSTORE_PATH")

val dataUrl: String = env("CASEBOOK_DATA_URL")
    ?: "https://raw.githubusercontent.com/ethanxiang6/tide-tracker-data/main/casebook/casebook.json"

val shots = (findProperty("casebook.shots") as String?)?.toBoolean() ?: false

android {
    namespace = "com.casebook"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.casebook"
        minSdk = 26
        targetSdk = 35
        versionCode = env("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = env("VERSION_NAME") ?: "1.0.0-dev"
        buildConfigField("String", "DATA_URL", "\"$dataUrl\"")
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = env("CASEBOOK_KEYSTORE_PASSWORD")
                keyAlias = env("CASEBOOK_KEY_ALIAS")
                keyPassword = env("CASEBOOK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystorePath != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = shots
    }
    if (shots) {
        sourceSets.getByName("test") {
            java.srcDir("src/shots/java")
            kotlin.srcDir("src/shots/java")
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
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.animation)
    implementation(libs.navigation.compose)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.work.runtime.ktx)
    implementation(libs.datastore.preferences)

    testImplementation("junit:junit:4.13.2")
    if (shots) {
        testImplementation("org.robolectric:robolectric:4.14.1")
        testImplementation("androidx.test:core-ktx:1.6.1")
        testImplementation("androidx.work:work-testing:2.10.1")
    }
}

if (shots) {
    tasks.withType<Test>().configureEach {
        systemProperty("robolectric.graphicsMode", "NATIVE")
        systemProperty("casebook.shots.dir", rootProject.file("shots").absolutePath)
        maxHeapSize = "3g"
    }
}
