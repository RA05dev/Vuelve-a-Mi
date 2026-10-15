import java.util.Properties

plugins {
    id("com.google.gms.google-services")
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}
val localConfig = Properties().apply {
    rootProject.file("local.properties").inputStream().use { load(it) }
}

android {
    buildFeatures { buildConfig = true }
    namespace = "com.example.aplicacionesmoviles"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.aplicacionesmoviles"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.2.0"
        buildConfigField("String", "SUPABASE_URL", "\"${localConfig.getProperty("SUPABASE_URL", "")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${localConfig.getProperty("SUPABASE_PUBLISHABLE_KEY", "")}\"")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation(libs.androidx.activity)
    testImplementation("junit:junit:4.13.2")
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
}
