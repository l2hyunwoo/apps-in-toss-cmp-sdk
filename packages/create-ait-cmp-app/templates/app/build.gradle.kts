plugins {
    base
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.spotless)
}

repositories { mavenCentral() }

val generated = listOf(
    "**/build/**",
    "**/node_modules/**",
    "**/.gradle/**",
    "**/.kotlin/**",
    "**/.yarn/**",
    "**/vendor/**",
    "packages/create-ait-cmp-app/templates/**",
)

// Spotless는 .editorconfig의 ktlint_code_style을 자체 기본값(intellij_idea)으로 덮어쓰므로 여기서 다시 지정한다.
// ktlint_official에서 팀 스타일과 다른 규칙을 끈다. .editorconfig와 같아야 한다.
val ktlintStyle = mapOf(
    "ktlint_code_style" to "ktlint_official",
    // `@Inject constructor`를 클래스 이름 다음 줄로 내린다. `@Composable` 위치는 아래 replaceRegex 단계가 맞춘다.
    "ktlint_standard_annotation" to "disabled",
    // 여러 줄 식을 `=` 다음 줄로 내린다. `val x = remember {`처럼 같은 줄에서 시작한다.
    "ktlint_standard_multiline-expression-wrapping" to "disabled",
    "ktlint_standard_string-template-indent" to "disabled",
    "ktlint_function_signature_body_expression_wrapping" to "default",
)

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude(generated)
        // ktlint가 정하지 않는 팀 규칙이다. ktlint보다 먼저 적용해 합친 줄의 들여쓰기를 ktlint가 맞추게 한다.
        // `@Composable`은 함수 위 줄에 둔다.
        replaceRegex(
            "Composable on its own line",
            "(?m)^([ \\t]*)@Composable[ \\t]+(?=(?:[a-z]+[ \\t]+)*fun\\b)",
            "$1@Composable\n$1",
        )
        // `@Inject`는 클래스 이름·constructor와 같은 줄에 둔다.
        replaceRegex(
            "Inject on the class line",
            "(?m)^([ \\t]*(?:[a-z]+[ \\t]+)*class[ \\t]+\\w+(?:<[^>\\n]*>)?)\\s*@Inject\\s+constructor",
            "$1 @Inject constructor",
        )
        ktlint(libs.versions.ktlint.get())
            .editorConfigOverride(ktlintStyle)
            .customRuleSets(
                listOf(
                    libs.compose.rules.ktlint
                        .get()
                        .toString(),
                ),
            )
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude(generated)
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(ktlintStyle)
    }
}
