import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    android {
        namespace = "com.fahrii.musicapp.shared"
        compileSdk {
            version = release(37)
        }
        minSdk = 26
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        androidResources {
            enable = true
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            implementation(compose.material3)
            implementation(compose.components.resources)
            implementation(libs.phosphor.icon)
            implementation(libs.coil.compose)
        }

        // Kode khusus JVM (NewPipe, OkHttp) yang dipakai sama persis oleh Android dan desktop.
        // Intermediate source set: dikompilasi sekali per target tanpa mendaftarkan folder ke dua source set.
        val jvmSharedMain by creating {
            dependsOn(commonMain.get())
            kotlin.srcDir("src/jvmShared/kotlin")
            dependencies {
                implementation(libs.newpipe.extractor)
                implementation(libs.okhttp)
                implementation(libs.coil.network.okhttp)
            }
        }
        jvmMain.get().dependsOn(jvmSharedMain)
        getByName("androidMain").dependsOn(jvmSharedMain)
    }
}

compose.resources {
    packageOfResClass = "com.fahrii.musicapp.shared.resources"
    publicResClass = true   // supaya modul app dan desktopApp bisa memakai Res
}