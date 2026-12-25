import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
}
val hasAndroid = rootProject.file("sample/androidApp").isDirectory
val hasIos = rootProject.file("sample/iosApp").isDirectory
if (hasAndroid) pluginManager.apply("com.android.kotlin.multiplatform.library")

kotlin {
    targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
        namespace = "io.github.l2hyunwoo.ait.sample.ui"
        compileSdk {
            version =
                release(
                    libs.versions.android.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.android.compileSdkMinor
                            .get()
                            .toInt()
                }
        }
        minSdk = 24
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
        androidResources { enable = true }
    }
    if (hasIos) {
        iosArm64()
        iosSimulatorArm64()
    }
    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "SharedUi"
            isStatic = true
        }
    }
    js { browser() }
    wasmJs { browser() }
    sourceSets {
        commonMain.dependencies {
            api(project(":sample:shared-core"))
            implementation(libs.compose.resources)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.coroutines.core)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.l2hyunwoo.ait.sample.resources"
}

// 웹 테스트 소스가 없는데도 Compose 1.13의 UI 테스트 구성 검사가 build를 실패시킨다. 테스트를 추가하면 대신 웹 타깃에 binaries.executable()을 둔다.
tasks.matching { it.name.startsWith("checkComposeUiTestConfigurationFor") }.configureEach { enabled = false }
