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
            implementation(project(":shared-ui"))
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.coroutines.core)
            implementation("io.github.l2hyunwoo:apps-in-toss-sdk:1.0.1")
        }
    }
}

val sdkWebResources = configurations.create("sdkWebResources")
dependencies {
    add(sdkWebResources.name, "io.github.l2hyunwoo:apps-in-toss-sdk:1.0.1:web-resources@jar")
}
tasks.register<Sync>("prepareAppsInTossBridge") {
    dependsOn(sdkWebResources)
    from({ sdkWebResources.map { zipTree(it) } })
    into(layout.buildDirectory.dir("ait-cmp-sdk"))
}

// 앱인토스 심사는 쓰지 않는 eval도 반려한다. Skiko 0.156.1 로더의 eval은 EM_ASM·EM_JS가 든 추가 Wasm을 불러올 때만 실행되므로,
// 그런 Wasm이 없는지 확인한 뒤 Emscripten의 DYNAMIC_EXECUTION=0 빌드처럼 abort로 바꾼다. eval이 없는 Skiko에서는 바꾸지 않는다.
tasks.matching { it.name == "unpackSkikoRuntimeForJs" || it.name == "unpackSkikoRuntimeForWasmJs" }.configureEach {
    doLast {
        val files = outputs.files.asFileTree.files
        val evalCall = Regex("""\beval\s*\(""")
        files.filter { it.extension == "mjs" }.forEach { loader ->
            val source = loader.readText()
            if (!evalCall.containsMatchIn(source)) return@forEach
            files.filter { it.extension == "wasm" }.forEach { wasm ->
                val content = wasm.readText(Charsets.ISO_8859_1)
                check("__start_em_asm" !in content && "__em_js__" !in content) {
                    "${wasm.name} contains EM_ASM or EM_JS code, so eval in ${loader.name} cannot be removed."
                }
            }
            val patched =
                listOf("ASM_CONSTS[start]=eval(func)", "moduleExports[name]=eval(func)").fold(source) { text, call ->
                    check(text.split(call).size == 2) { "Unexpected Skiko loader: expected one `$call` in ${loader.name}." }
                    text.replace(call, """abort("EM_ASM and EM_JS are not supported")""")
                }
            check(!evalCall.containsMatchIn(patched)) { "Unexpected Skiko loader: unknown eval call in ${loader.name}." }
            loader.writeText(patched)
        }
    }
}
