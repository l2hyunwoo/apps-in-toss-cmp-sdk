plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
}
kotlin {
    js {
        browser()
        binaries.executable()
    }
    wasmJs {
        browser()
        binaries.executable()
    }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":sample:shared-ui"))
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.coroutines.core)
        }
    }
}
