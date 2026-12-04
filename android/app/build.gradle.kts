import java.io.ByteArrayOutputStream
import java.util.Properties
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val backendPort = "8001"
val debugApiUrl = providers.gradleProperty("dcampfire.debugApiUrl")
val isProduction = rootProject.extra["isProduction"] as Boolean
val releaseApiUrl = rootProject.extra["releaseApiUrl"] as String
val signingFile = rootProject.file(
    providers.environmentVariable("DCAMPFIRE_SIGNING_PROPERTIES")
        .getOrElse("${providers.systemProperty("user.home").get()}/.config/dcampfire/signing.properties"),
)
val releaseSigning = if (isProduction) {
    val signingContents = providers.fileContents(layout.file(providers.provider { signingFile })).asText.orNull
        ?: throw GradleException("Set up Android release signing in $signingFile.")
    Properties().apply { load(signingContents.reader()) }
} else {
    null
}

fun Properties.signingValue(key: String): String = getProperty(key)?.takeIf { it.isNotBlank() }
    ?: throw GradleException("Set $key in $signingFile to sign the Android release.")

android {
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    namespace = "ru.dcampfire"
    compileSdk = 37

    defaultConfig {
        applicationId = "ru.dcampfire"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.1.1"
    }

    androidResources {
        localeFilters += "ru"
    }

    // AndroidX ships this ELF already stripped for each ABI.
    packaging.jniLibs.keepDebugSymbols += "**/libandroidx.graphics.path.so"

    signingConfigs {
        if (releaseSigning != null) {
            create("production") {
                storeFile = signingFile.resolveSibling(releaseSigning.signingValue("storeFile"))
                storePassword = releaseSigning.signingValue("storePassword")
                keyAlias = releaseSigning.signingValue("keyAlias")
                keyPassword = releaseSigning.signingValue("keyPassword")
                storeType = releaseSigning.getProperty("storeType")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField(
                "String",
                "BASE_URL",
                "\"${debugApiUrl.getOrElse("http://localhost:$backendPort/")}\"",
            )
            buildConfigField(
                "String",
                "EMULATOR_BASE_URL",
                "\"${debugApiUrl.getOrElse("http://10.0.2.2:$backendPort/")}\"",
            )
        }
        release {
            buildConfigField("String", "BASE_URL", "\"$releaseApiUrl\"")
            buildConfigField("String", "EMULATOR_BASE_URL", "\"$releaseApiUrl\"")
            signingConfig = signingConfigs.findByName("production")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = false
        disable += setOf(
            "GradleDependency",
            "NewerVersionAvailable",
            "AndroidGradlePluginVersion",
            "OldTargetApi",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":api"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.compose.ui.tooling)
}
abstract class AdbReverse : DefaultTask() {
    @get:Inject
    abstract val exec: ExecOperations

    @get:Internal
    abstract val adb: RegularFileProperty

    @get:Input
    abstract val port: Property<String>

    @TaskAction
    fun reverse() {
        val adbPath = adb.get().asFile.absolutePath
        val output = ByteArrayOutputStream()
        exec.exec {
            commandLine(adbPath, "devices")
            standardOutput = output
        }
        val serials = output.toString().lines().drop(1)
            .map { it.split("\t") }
            .filter { it.size == 2 && it[1] == "device" }
            .map { it[0] }
            .filterNot { it.startsWith("emulator-") }
        if (serials.isEmpty()) {
            logger.lifecycle("No physical devices connected, adb reverse skipped")
            return
        }
        serials.forEach { serial ->
            exec.exec {
                commandLine(
                    adbPath,
                    "-s",
                    serial,
                    "reverse",
                    "tcp:${port.get()}",
                    "tcp:${port.get()}",
                )
            }
            logger.lifecycle("adb reverse tcp:${port.get()} on $serial")
        }
    }
}

tasks.register<AdbReverse>("adbReverse") {
    group = "development"
    adb.set(androidComponents.sdkComponents.adb)
    port.set(backendPort)
    outputs.upToDateWhen { false }
}
