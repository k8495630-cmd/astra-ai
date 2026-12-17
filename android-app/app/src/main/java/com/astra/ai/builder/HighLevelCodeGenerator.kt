package com.astra.ai.builder

import com.astra.ai.network.MultiAiRouter

class HighLevelCodeGenerator(private val aiRouter: MultiAiRouter) {

    suspend fun generateAllFiles(
        blueprint: AppBlueprint,
        userIdea: String,
        onProgress: (String) -> Unit
    ): List<GeneratedFile> {
        val result = mutableListOf<GeneratedFile>()
        val symbolContext = StringBuilder()

        result.addAll(buildDynamicGradleAndWorkflow(blueprint))

        blueprint.files.forEachIndexed { idx, planned ->
            onProgress("File ${idx + 1}/${blueprint.files.size}: ${planned.path.substringAfterLast('/')}")
            val sys = """
                You are a senior Kotlin + Jetpack Compose developer.
                Output ONLY clean, complete, compilable Kotlin source code for ONE file.
                No markdown fences, no commentary.
                Package root: ${blueprint.packageName}
                Enabled libraries: ${blueprint.dependencies.joinToString(", ")}
                Android SDK: compileSdk 35, minSdk 24, Kotlin 2.0.21, Material 3.
                Never use deprecated APIs or undefined classes.
            """.trimIndent()

            val prompt = """
                App: ${blueprint.appName}
                Idea: $userIdea
                Target file: ${planned.path}
                Responsibility: ${planned.purpose}
                Depends on: ${planned.dependsOn.joinToString(", ")}

                Existing project symbols (use exact names & packages):
                $symbolContext
            """.trimIndent()

            val code = aiRouter.ask(prompt, sys).text
                .removePrefix("```kotlin").removePrefix("```")
                .removeSuffix("```").trim()

            result.add(GeneratedFile(planned.path, code))
            symbolContext.appendLine("// ${planned.path}")
            extractPublicSignatures(code).forEach { symbolContext.appendLine("  $it") }
        }
        return result
    }

    private fun extractPublicSignatures(code: String): List<String> =
        code.lineSequence()
            .map { it.trim() }
            .filter {
                it.startsWith("package ") ||
                it.startsWith("data class ") ||
                it.startsWith("class ") ||
                it.startsWith("object ") ||
                it.startsWith("sealed ") ||
                it.startsWith("enum class ") ||
                it.startsWith("fun ") ||
                it.startsWith("interface ")
            }
            .take(25)
            .toList()

    private fun buildDynamicGradleAndWorkflow(bp: AppBlueprint): List<GeneratedFile> {
        val deps = bp.dependencies.map { it.lowercase() }.toSet()
        val extraDeps = buildString {
            if ("navigation" in deps) appendLine("""    implementation("androidx.navigation:navigation-compose:2.8.4")""")
            if ("datastore" in deps) appendLine("""    implementation("androidx.datastore:datastore-preferences:1.1.1")""")
            if ("retrofit" in deps) {
                appendLine("""    implementation("com.squareup.retrofit2:retrofit:2.11.0")""")
                appendLine("""    implementation("com.squareup.retrofit2:converter-gson:2.11.0")""")
                appendLine("""    implementation("com.squareup.okhttp3:okhttp:4.12.0")""")
            }
            if ("coil" in deps) appendLine("""    implementation("io.coil-kt:coil-compose:2.7.0")""")
            if ("media3" in deps) {
                appendLine("""    implementation("androidx.media3:media3-exoplayer:1.5.0")""")
                appendLine("""    implementation("androidx.media3:media3-transformer:1.5.0")""")
            }
            if ("room" in deps) {
                appendLine("""    implementation("androidx.room:room-runtime:2.6.1")""")
                appendLine("""    implementation("androidx.room:room-ktx:2.6.1")""")
                appendLine("""    ksp("androidx.room:room-compiler:2.6.1")""")
            }
        }
        val kspPlugin = if ("room" in deps) """    id("com.google.devtools.ksp")""" else ""
        val kspRootPlugin = if ("room" in deps) """    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false""" else ""
        val permXml = bp.permissions.distinct().joinToString("\n    ") {
            """<uses-permission android:name="$it" />"""
        }

        return listOf(
            GeneratedFile(
                path = "build.gradle.kts",
                content = """
                    plugins {
                        id("com.android.application") version "8.7.3" apply false
                        id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                        id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
                    $kspRootPlugin
                    }
                """.trimIndent()
            ),
            GeneratedFile(
                path = "app/build.gradle.kts",
                content = """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                        id("org.jetbrains.kotlin.plugin.compose")
                    $kspPlugin
                    }

                    android {
                        namespace = "${bp.packageName}"
                        compileSdk = 35
                        defaultConfig {
                            applicationId = "${bp.packageName}"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0"
                        }
                        compileOptions {
                            sourceCompatibility = JavaVersion.VERSION_17
                            targetCompatibility = JavaVersion.VERSION_17
                        }
                        kotlinOptions { jvmTarget = "17" }
                        buildFeatures { compose = true }
                    }

                    dependencies {
                        val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
                        implementation(composeBom)
                        implementation("androidx.core:core-ktx:1.15.0")
                        implementation("androidx.activity:activity-compose:1.9.3")
                        implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
                        implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
                        implementation("androidx.compose.ui:ui")
                        implementation("androidx.compose.material3:material3")
                        implementation("androidx.compose.material:material-icons-extended")
                    $extraDeps
                    }
                """.trimIndent()
            ),
            GeneratedFile(
                path = "app/src/main/AndroidManifest.xml",
                content = """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        $permXml
                        <application
                            android:label="${bp.appName}"
                            android:theme="@android:style/Theme.Material.Light.NoActionBar">
                            <activity
                                android:name=".MainActivity"
                                android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent()
            ),
            GeneratedFile(
                path = "settings.gradle.kts",
                content = """
                    pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
                    dependencyResolutionManagement {
                        repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                        repositories { google(); mavenCentral() }
                    }
                    rootProject.name = "${bp.appName.replace(" ", "")}"
                    include(":app")
                """.trimIndent()
            ),
            GeneratedFile(
                path = "gradle.properties",
                content = "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\nkotlin.code.style=official\n"
            ),
            GeneratedFile(
                path = ".github/workflows/build-apk.yml",
                content = """
                    name: Build Android APK
                    on:
                      push:
                        branches: [ "main" ]
                      workflow_dispatch:
                    jobs:
                      build:
                        runs-on: ubuntu-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-java@v4
                            with:
                              distribution: temurin
                              java-version: 17
                          - uses: gradle/actions/setup-gradle@v4
                            with:
                              gradle-version: 8.10.2
                          - name: Build Debug APK
                            run: gradle assembleDebug --stacktrace
                          - name: Upload APK
                            uses: actions/upload-artifact@v4
                            with:
                              name: app-debug-apk
                              path: app/build/outputs/apk/debug/app-debug.apk
                """.trimIndent()
            )
        )
    }
}
