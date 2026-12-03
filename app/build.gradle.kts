plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Debug: API local (10.0.2.2 es la IP con la que el emulador ve el localhost de tu PC).
val apiBaseUrl = providers.gradleProperty("apiBaseUrl")
    .orElse("http://10.0.2.2:8000/api/v1/").get()
// Release: API publicado en Azure; solo HTTPS porque el release no permite tráfico en claro.
val releaseApiBaseUrl = providers.gradleProperty("releaseApiBaseUrl")
    .orElse("https://resguardo-api.blackbay-ee3031c7.canadacentral.azurecontainerapps.io/api/v1/").get()
require(apiBaseUrl.endsWith("/") && (apiBaseUrl.startsWith("http://") || apiBaseUrl.startsWith("https://"))) {
    "apiBaseUrl debe ser una URL HTTP(S) con barra final."
}
require(releaseApiBaseUrl.endsWith("/") && releaseApiBaseUrl.startsWith("https://")) {
    "releaseApiBaseUrl debe ser una URL HTTPS con barra final."
}

fun String.asBuildConfig() = "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""

android {
    namespace = "pe.sst.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "pe.sst.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            buildConfigField("String", "API_BASE_URL", apiBaseUrl.asBuildConfig())
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "API_BASE_URL", releaseApiBaseUrl.asBuildConfig())
            // APK de distribución directa (landing). Se firma con la clave de depuración; para
            // publicar en Google Play se reemplaza por una clave de release propia.
            signingConfig = signingConfigs.getByName("debug")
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

    sourceSets {
        getByName("test").java.srcDir(rootProject.file("test/unit"))
        getByName("androidTest").java.srcDir(rootProject.file("test/functional"))
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.work.runtime.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.play.services.location)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.ui.test.manifest)
}
