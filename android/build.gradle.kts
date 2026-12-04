import io.gitlab.arturbosch.detekt.Detekt
import java.net.URI

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.spotless)
}

val androidEnvKeys = setOf("APP_ENV", "API_BASE_URL")
val androidEnv = providers.fileContents(layout.projectDirectory.file("../.env")).asText.orElse("").get()
    .lineSequence()
    .mapNotNull { line ->
        val assignment = line.trimStart().removePrefix("export ")
        val key = assignment.substringBefore('=').trimEnd()
        if (key !in androidEnvKeys || '=' !in assignment) return@mapNotNull null

        val value = assignment.substringAfter('=').trim()
        key to when (value.firstOrNull()) {
            '\'' -> value.drop(1).substringBefore('\'')
            '"' -> value.drop(1).substringBefore('"')
            else -> value.substringBefore(" #").trimEnd()
        }
    }
    .toMap()
val appEnvironment = providers.environmentVariable("APP_ENV").orNull ?: androidEnv["APP_ENV"] ?: "dev"
require(appEnvironment in setOf("dev", "prod")) { "APP_ENV must be dev or prod." }

val isProduction = appEnvironment == "prod"
val releaseApiUrl = if (isProduction) {
    val url = androidEnv["API_BASE_URL"]?.takeIf { it.isNotBlank() }
        ?: throw GradleException("Set API_BASE_URL in .env to the public HTTPS address of the production API.")
    val uri = URI(url)
    require(
        uri.scheme.equals("https", ignoreCase = true) && uri.host != null && uri.userInfo == null &&
            uri.query == null && uri.fragment == null,
    ) { "API_BASE_URL must be an HTTPS URL without user info, a query, or a fragment." }
    "${url.trimEnd('/')}/"
} else {
    providers.gradleProperty("dcampfire.releaseApiUrl").getOrElse("https://dcampfire.invalid/")
}
extra.set("isProduction", isProduction)
extra.set("releaseApiUrl", releaseApiUrl)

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
