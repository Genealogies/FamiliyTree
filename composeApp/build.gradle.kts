import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest
import java.util.Properties

plugins {
    kotlin("multiplatform") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    id("com.android.application") version "9.3.3"
    id("org.jetbrains.compose") version "1.7.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("app.cash.paparazzi") version "2.0.0-alpha05"
}

val releaseVersion = providers.gradleProperty("releaseVersion").getOrElse("1.0.0")
require(Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)").matches(releaseVersion)) {
    "releaseVersion must be MAJOR.MINOR.PATCH, for example 1.2.3"
}
val versionParts = releaseVersion.split(".").map { it.toInt() }
require(versionParts[0] in 0..2099 && versionParts[1] in 0..999 && versionParts[2] in 0..999) {
    "Version components must be in ranges 0..2099, 0..999, 0..999"
}
val releaseVersionCode = versionParts[0] * 1_000_000 + versionParts[1] * 1_000 + versionParts[2]
require(releaseVersionCode > 0) { "releaseVersion must be greater than 0.0.0" }
val signingProperties = providers.gradleProperty("androidSigningProperties").orNull?.let { path ->
    val file = rootProject.file(path)
    require(file.isFile) { "Android signing properties file does not exist: $path" }
    Properties().apply { file.inputStream().use { load(it) } }
}
val releaseStorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
    ?: signingProperties?.getProperty("storePassword")
val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
    ?: signingProperties?.getProperty("keyAlias")
val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
    ?: signingProperties?.getProperty("keyPassword")
val signingValues = listOf(releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
val releaseSigningConfigured = signingValues.all { !it.isNullOrBlank() }
require(releaseSigningConfigured || (signingProperties == null && signingValues.all { it == null })) {
    "Set all Android signing values using environment variables or androidSigningProperties"
}

val bundledGedcom by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory.file("data/wagham-35.ged")) {
        into("files")
    }
    into(layout.buildDirectory.dir("generated/gedcomResources"))
}

compose.resources {
    packageOfResClass = "com.hannes.familytree.resources"
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = layout.dir(bundledGedcom.map { it.destinationDir })
    )
}

kotlin {
    jvmToolchain(17)

    androidTarget()

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
                implementation(compose.components.resources)
                implementation(compose.components.uiToolingPreview)
            }
        }

        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }

        val androidMain by getting {
            dependencies {
                implementation("androidx.activity:activity-compose:1.9.2")
                implementation("com.github.hannesa2:githubAppUpdate:2.5")
                implementation("androidx.appcompat:appcompat:1.8.0")
            }
        }

        val androidUnitTest by getting {
            dependencies {
                implementation("junit:junit:4.13.2")
            }
        }

        val iosMain by creating {
            dependsOn(commonMain)
        }
        val iosX64Main by getting {
            dependsOn(iosMain)
        }
        val iosArm64Main by getting {
            dependsOn(iosMain)
        }
        val iosSimulatorArm64Main by getting {
            dependsOn(iosMain)
        }
    }
}

tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    providers.gradleProperty("iosSimulatorDevice").orNull?.let {
        device = it
    }
}

tasks.withType<Test>().configureEach {
    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

android {
    namespace = "com.hannes.familytree"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.hannes.familytree"
        minSdk = 24
        targetSdk = 35
        versionCode = releaseVersionCode
        versionName = releaseVersion
        buildConfigField("String", "UPDATE_REPOSITORY", "\"Genealogies/FamiliyTree\"")
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = rootProject.file("signing/release.keystore")
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        getByName("release") {
            if (releaseSigningConfigured) signingConfig = signingConfigs.getByName("release")
        }
    }

    sourceSets["main"].manifest.srcFile("src/androidMain/AndroidManifest.xml")
    sourceSets["test"].resources.srcDir(rootProject.layout.projectDirectory.dir("data"))

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.15"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
