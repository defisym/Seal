@file:Suppress("UnstableApiUsage")

import com.android.build.api.variant.FilterConfiguration
import java.io.FileInputStream
import java.net.URI
import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.room)
    alias(libs.plugins.ktfmt.gradle)
}

abstract class BundleYtDlp : DefaultTask() {
    @get:Input abstract val version: Property<String>
    @get:Input abstract val sha256: Property<String>
    @get:OutputDirectory abstract val resources: DirectoryProperty

    @TaskAction
    fun download() {
        val release = version.get()
        val url = URI("https://github.com/yt-dlp/yt-dlp/releases/download/$release/yt-dlp").toURL()
        val payload = url.openConnection().apply {
            connectTimeout = 15_000
            readTimeout = 30_000
        }.getInputStream().use { it.readBytes() }
        val digest = MessageDigest.getInstance("SHA-256").digest(payload)
        check(digest.joinToString("") { "%02x".format(it) } == sha256.get()) {
            "Unexpected SHA-256 for yt-dlp $release"
        }
        resources.file("raw/seal_ytdlp").get().asFile.apply {
            parentFile.mkdirs()
            writeBytes(payload)
        }
    }
}

val bundledYtDlpVersion = "2026.12.06"
val bundleYtDlp = tasks.register<BundleYtDlp>("bundleYtDlp") {
    version.set(bundledYtDlpVersion)
    sha256.set("72dc239eb5d7706361f166198753981d5353ef2d44672d0a5034a57ce595b26d")
    resources.set(layout.buildDirectory.dir("generated/sealYtDlp/res"))
}

androidComponents.onVariants { variant ->
    variant.sources.res?.addGeneratedSourceDirectory(bundleYtDlp, BundleYtDlp::resources)
}

val keystorePropertiesFile: File = rootProject.file("keystore.properties")

val splitApks = !project.hasProperty("noSplits")

val abiFilterList = (properties["ABI_FILTERS"] as String).split(';')

val denoRuntimeDir = providers.gradleProperty("denoRuntimeDir").orNull
if (denoRuntimeDir != null) {
    require(!splitApks && abiFilterList == listOf("arm64-v8a")) {
        "The Deno test build requires -PnoSplits -PABI_FILTERS=arm64-v8a"
    }
    require(rootProject.file(denoRuntimeDir).resolve("arm64-v8a/libdeno.so").isFile) {
        "denoRuntimeDir must contain arm64-v8a/libdeno.so"
    }
    androidComponents.beforeVariants { variant ->
        variant.enable = variant.productFlavors.any { it.second == "generic" }
    }
}

val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86" to 3, "x86_64" to 4)

val baseVersionName = currentVersion.name
val currentVersionCode = currentVersion.code.toInt()

android {
    compileSdk = 35

    if (denoRuntimeDir != null) {
        sourceSets.getByName("main").jniLibs.srcDir(rootProject.file(denoRuntimeDir))
    }

    if (keystorePropertiesFile.exists()) {
        val keystoreProperties = Properties()
        keystoreProperties.load(FileInputStream(keystorePropertiesFile))
        signingConfigs {
            create("githubPublish") {
                keyAlias = keystoreProperties["keyAlias"].toString()
                keyPassword = keystoreProperties["keyPassword"].toString()
                storeFile = file(keystoreProperties["storeFile"]!!)
                storePassword = keystoreProperties["storePassword"].toString()
            }
        }
    }

    buildFeatures { buildConfig = true }

    defaultConfig {
        applicationId = "com.junkfood.seal"
        buildConfigField("boolean", "BUNDLED_DENO", (denoRuntimeDir != null).toString())
        buildConfigField("String", "BUNDLED_YT_DLP_VERSION", "\"$bundledYtDlpVersion\"")
        minSdk = 24
        targetSdk = 35
        versionCode = 200_000_150
        check(versionCode == currentVersionCode)

        versionName = baseVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        if (splitApks) {
            splits {
                abi {
                    isEnable = true
                    reset()
                    include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
                    isUniversalApk = true
                }
            }
        } else {
            ndk { abiFilters.addAll(abiFilterList) }
        }
    }

    room { schemaDirectory("$projectDir/schemas") }
    ksp { arg("room.incremental", "true") }

    androidComponents {
        onVariants { variant ->
            variant.outputs.forEach { output ->
                val name =
                    if (splitApks) {
                        output.filters
                            .find { it.filterType == FilterConfiguration.FilterType.ABI }
                            ?.identifier
                    } else {
                        abiFilterList.firstOrNull()
                    }

                val baseAbiCode = abiCodes[name]

                if (baseAbiCode != null) {
                    output.versionCode.set(baseAbiCode + (output.versionCode.get() ?: 0))
                }
            }
        }
    }

    buildTypes {
        release {
            if (denoRuntimeDir != null) {
                applicationIdSuffix = ".deno.release"
                versionNameSuffix = "-deno"
                resValue("string", "app_name", "Seal Deno")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("githubPublish")
            }
        }
        debug {
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("githubPublish")
            }
            applicationIdSuffix = if (denoRuntimeDir != null) ".deno" else ".debug"
            versionNameSuffix = if (denoRuntimeDir != null) "-deno" else "-debug"
            resValue("string", "app_name", if (denoRuntimeDir != null) "Seal Deno" else "Seal Debug")
        }
    }

    flavorDimensions += "publishChannel"

    productFlavors {
        create("generic") {
            dimension = "publishChannel"
            isDefault = true
        }

        create("githubPreview") {
            dimension = "publishChannel"
            applicationIdSuffix = ".preview"
            resValue("string", "app_name", "Seal Preview")
        }

        create("fdroid") {
            dimension = "publishChannel"
            versionName = "$baseVersionName-(F-Droid)"
        }
    }

    lint { disable.addAll(listOf("MissingTranslation", "ExtraTranslation", "MissingQuantity")) }

    applicationVariants.all {
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                if (denoRuntimeDir != null && buildType.name == "release")
                    "Seal-${defaultConfig.versionName}-Deno-arm64-unsigned.apk"
                else if (denoRuntimeDir != null) "Seal-${defaultConfig.versionName}-Deno-arm64.apk"
                else "Seal-${defaultConfig.versionName}-${name}.apk"
        }
    }

    kotlinOptions { freeCompilerArgs = freeCompilerArgs + "-opt-in=kotlin.RequiresOptIn" }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
        jniLibs.useLegacyPackaging = true
    }
    androidResources { generateLocaleConfig = true }

    namespace = "com.junkfood.seal"
}

ktfmt { kotlinLangStyle() }

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":color"))

    implementation(libs.bundles.core)

    implementation(libs.androidx.lifecycle.runtimeCompose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.androidxCompose)
    implementation(libs.bundles.accompanist)

    implementation(libs.coil.kt.compose)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.koin.android)
    implementation(libs.koin.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.okhttp)

    implementation(libs.bundles.youtubedlAndroid)

    implementation(libs.mmkv)

    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext)
    androidTestImplementation(libs.androidx.test.espresso.core)
    implementation(libs.androidx.compose.ui.tooling)
}
