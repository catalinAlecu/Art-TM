import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

val generateSupabaseConfig by tasks.registering {
    val propertiesFile = rootProject.layout.projectDirectory.file("local.properties")
    val supabaseUrlFromEnvironment = providers.environmentVariable("SUPABASE_URL").orElse("")
    val supabaseAnonKeyFromEnvironment = providers.environmentVariable("SUPABASE_ANON_KEY").orElse("")
    val outputDir = layout.buildDirectory.dir("generated/supabaseConfig")

    inputs.file(propertiesFile).optional()
    inputs.property("supabaseUrlFromEnvironment", supabaseUrlFromEnvironment)
    inputs.property("supabaseAnonKeyFromEnvironment", supabaseAnonKeyFromEnvironment)
    outputs.dir(outputDir)

    doLast {
        val properties = Properties()
        propertiesFile.asFile.takeIf { it.isFile }?.inputStream()?.use(properties::load)
        val url = properties.getProperty("SUPABASE_URL")
            ?.takeIf { it.isNotBlank() }
            ?.trim()
            ?: supabaseUrlFromEnvironment.get().trim()
        val key = properties.getProperty("SUPABASE_ANON_KEY")
            ?.takeIf { it.isNotBlank() }
            ?.trim()
            ?: supabaseAnonKeyFromEnvironment.get().trim()
        val file = outputDir.get().file("art_tm/project/app/shared/config/SupabaseConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package art_tm.project.app.shared.config

            object SupabaseConfig {
                const val URL = "$url"
                const val ANON_KEY = "$key"
            }
            """.trimIndent()
        )
    }
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
        namespace = "art_tm.project.app.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonMain.configure {
            kotlin.srcDir(generateSupabaseConfig)
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation("io.ktor:ktor-client-okhttp:3.1.1")
        }
        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:3.1.1")
        }
        commonMain.dependencies {
            implementation("io.coil-kt.coil3:coil-compose:3.1.0")
            implementation("io.coil-kt.coil3:coil-network-ktor3:3.1.0")
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(project.dependencies.platform("io.github.jan-tennert.supabase:bom:3.9.0"))
            implementation("io.github.jan-tennert.supabase:postgrest-kt")
            implementation("io.github.jan-tennert.supabase:storage-kt")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}