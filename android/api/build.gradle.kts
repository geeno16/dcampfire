import groovy.json.JsonSlurper
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Duration
import javax.inject.Inject
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
    idea
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

abstract class StartBackend : DefaultTask() {
    @get:Inject
    abstract val processes: ExecOperations

    @get:Internal
    abstract val composeDirectory: DirectoryProperty

    @get:Input
    @get:Optional
    abstract val externalSchemaUrl: Property<String>

    @TaskAction
    fun start() {
        if (externalSchemaUrl.isPresent) return
        val docker = dockerExecutable()
        val environment = ByteArrayOutputStream()
        processes.exec {
            workingDir = composeDirectory.get().asFile
            commandLine(docker, "compose", "config", "--environment")
            standardOutput = environment
        }
        check(environment.toString(Charsets.UTF_8).lineSequence().any { it == "APP_ENV=dev" }) {
            "Local Android builds require APP_ENV=dev in .env. For an existing server, set -Pdcampfire.openapiUrl."
        }
        processes.exec {
            workingDir = composeDirectory.get().asFile
            commandLine(
                docker, "compose", "up", "-d", "--build", "--wait", "--wait-timeout", "90", "app-prod",
            )
        }
    }

    private fun dockerExecutable(): String {
        val home = System.getProperty("user.home")
        val directories = System.getenv("PATH").orEmpty().split(File.pathSeparator).filter(String::isNotBlank) +
            listOf("/usr/local/bin", "/opt/homebrew/bin", "$home/.orbstack/bin")
        val name = if (System.getProperty("os.name").startsWith("Windows")) "docker.exe" else "docker"
        return directories.map { File(it, name) }.firstOrNull { it.canExecute() }?.absolutePath
            ?: throw GradleException("Docker executable was not found in PATH")
    }
}

abstract class FetchOpenApi : DefaultTask() {
    @get:Input
    abstract val url: Property<String>

    @get:OutputFile
    abstract val schema: RegularFileProperty

    @TaskAction
    fun fetch() {
        val target = schema.get().asFile
        val address = url.get()
        val body = try {
            val clientBuilder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .version(HttpClient.Version.HTTP_1_1)
            clientBuilder.build().use { client ->
                val request = HttpRequest.newBuilder(URI(address))
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .build()
                val response = client.send(request, HttpResponse.BodyHandlers.ofString())
                check(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
                val document = JsonSlurper().parseText(response.body()) as? Map<*, *>
                check(document?.get("openapi") is String && document["paths"] is Map<*, *>) {
                    "Invalid OpenAPI document"
                }
                response.body()
            }
        } catch (e: Exception) {
            if (e is InterruptedException) Thread.currentThread().interrupt()
            throw GradleException("Cannot fetch OpenAPI from $address: ${e.message ?: e.javaClass.simpleName}", e)
        }
        if (!target.exists() || target.readText() != body) {
            target.parentFile.mkdirs()
            val temporary = Files.createTempFile(target.parentFile.toPath(), "openapi-", ".json")
            try {
                Files.writeString(temporary, body)
                Files.move(
                    temporary,
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }
}

val isProduction = rootProject.extra["isProduction"] as Boolean
val releaseApiUrl = rootProject.extra["releaseApiUrl"] as String
val schemaUrlOverride = providers.gradleProperty("dcampfire.openapiUrl")

val startBackend = if (isProduction) {
    null
} else {
    tasks.register<StartBackend>("startBackend") {
        group = "development"
        composeDirectory.set(rootProject.layout.projectDirectory.dir(".."))
        externalSchemaUrl.set(schemaUrlOverride)
    }
}

val fetchOpenApi = tasks.register<FetchOpenApi>("fetchOpenApi") {
    group = "openapi"
    if (startBackend != null) dependsOn(startBackend)
    if (isProduction) {
        url.set("${releaseApiUrl}openapi.json")
    } else {
        url.set(schemaUrlOverride.orElse("http://localhost:8001/openapi.json"))
    }
    schema.set(layout.buildDirectory.file("openapi/openapi.json"))
    outputs.upToDateWhen { false }
}

val openApiOutput = layout.buildDirectory.dir("generated/openapi")

val openApiGenerate = tasks.register<GenerateTask>("openApiGenerate") {
    group = "openapi"
    description = "Generate the Kotlin client from the backend OpenAPI schema."
    generatorName.set("kotlin")
    library.set("jvm-retrofit2")
    inputSpec.set(fetchOpenApi.flatMap { it.schema })
    templateDir.set(layout.projectDirectory.dir("openapi-templates"))
    outputDir.set(openApiOutput)
    packageName.set("ru.dcampfire.api")
    cleanupOutput.set(true)
    generateApiTests.set(false)
    generateModelTests.set(false)
    generateApiDocumentation.set(false)
    generateModelDocumentation.set(false)
    schemaMappings.set(mapOf("BonfireUpdateRequest" to "kotlinx.serialization.json.JsonObject"))
    openapiNormalizer.set(mapOf("SIMPLIFY_ONEOF_ANYOF" to "true"))
    configOptions.set(
        mapOf(
            "serializationLibrary" to "kotlinx_serialization",
            "useCoroutines" to "true",
            "dateLibrary" to "java8",
            "enumPropertyNaming" to "UPPERCASE",
            "omitGradleWrapper" to "true",
            "omitGradlePluginVersions" to "true",
        ),
    )
}

sourceSets {
    main {
        kotlin.srcDir(openApiGenerate.flatMap { it.outputDir.dir("src/main/kotlin") })
    }
}

idea.module {
    generatedSourceDirs.add(openApiOutput.get().dir("src/main/kotlin").asFile)
}

dependencies {
    api(libs.retrofit)
    api(libs.okhttp)
    api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.retrofit.scalars)
    implementation(libs.okhttp.logging)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
}
