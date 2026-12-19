plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

group = "com.prxjs.lucid.shared.presentation"
version = "0.1.0"

kotlin {
    android {
        namespace = "com.prxjs.lucid.shared.playback.presentation"
        compileSdk = 37
        minSdk = 26
    }

    iosArm64()
    iosSimulatorArm64()
    jvm("desktop")

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api(project(":playback-core"))
            api(project(":lyrics-core"))
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.hig.backdrop)
            implementation(project(":design-system"))
            implementation(project(":hig"))
            implementation(libs.compose.multiplatform.animation)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.jetpackSfSymbols)
            implementation(libs.koin.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        val skiaMain by creating { dependsOn(commonMain.get()) }
        getByName("desktopMain").dependsOn(skiaMain)
        getByName("iosMain").dependsOn(skiaMain)
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
