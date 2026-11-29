import io.gitlab.arturbosch.detekt.Detekt

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.spotless)
}

val detektCli = libs.detekt.cli
subprojects {
    val detektDependencies = configurations.dependencyScope("detekt")
    val detektTool = configurations.resolvable("detektTool") {
        extendsFrom(detektDependencies.get())
    }
    dependencies.add(detektDependencies.name, detektCli)

    val detekt = tasks.register<Detekt>("detekt") {
        description = "Analyze handwritten Kotlin sources with detekt."
        detektClasspath.from(detektTool)
        setSource(fileTree("src") { include("**/*.kt") })
        config.from(rootProject.layout.projectDirectory.file("config/detekt/detekt.yml"))
        buildUponDefaultConfig = true
    }
    tasks.matching { it.name == "check" }.configureEach { dependsOn(detekt) }
}

spotless {
    val kotlinStyle = mapOf(
        "max_line_length" to "120",
        "ktlint_code_style" to "android_studio",
        "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
        "ktlint_standard_no-unused-imports" to "enabled",
    )
    kotlin {
        target("*/src/**/*.kt")
        ktlint(libs.versions.ktlint.get())
            .editorConfigOverride(kotlinStyle)
            .customRuleSets(listOf(libs.compose.rules.ktlint.get().toString()))
    }
    kotlinGradle {
        target("*.gradle.kts", "*/*.gradle.kts")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(kotlinStyle)
    }
}
