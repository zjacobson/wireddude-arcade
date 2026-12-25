// Kotlin Multiplatform shared core for WiredDude Arcade.
// EVERYTHING that is pure logic lives here: catalog model, pick rules,
// update merging. No UIKit / StoreKit / GameKit / Android framework code —
// platform APIs stay in the thin shells (Swift on iOS, Compose app here).
plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    id("com.android.library")
}
kotlin {
    androidTarget()
    jvm()                                   // unit tests run anywhere, incl. Linux CI — no Mac, no emulator
    iosArm64()
    iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
android {
    namespace = "com.wireddude.arcade.shared"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
