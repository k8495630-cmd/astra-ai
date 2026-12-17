package com.astra.ai.builder

import com.astra.ai.network.MultiAiRouter
import org.json.JSONArray
import org.json.JSONObject

class AppArchitecturePlanner(private val aiRouter: MultiAiRouter) {

    suspend fun plan(appName: String, packageName: String, idea: String): AppBlueprint {
        val sys = """
            You are a Principal Android Architect (Kotlin + Jetpack Compose + Material 3 + MVVM).
            Return ONLY valid JSON (no markdown fences):
            {
              "features": ["..."],
              "permissions": ["android.permission.INTERNET"],
              "dependencies": ["navigation", "datastore", "room", "retrofit", "coil", "media3"],
              "files": [
                {"path": "app/src/main/java/<pkg>/model/Models.kt", "purpose": "...", "dependsOn": []},
                {"path": "app/src/main/java/<pkg>/data/AppRepository.kt", "purpose": "...", "dependsOn": ["Models.kt"]},
                {"path": "app/src/main/java/<pkg>/viewmodel/MainViewModel.kt", "purpose": "...", "dependsOn": ["Models.kt", "AppRepository.kt"]},
                {"path": "app/src/main/java/<pkg>/ui/theme/Theme.kt", "purpose": "...", "dependsOn": []},
                {"path": "app/src/main/java/<pkg>/ui/HomeScreen.kt", "purpose": "...", "dependsOn": ["MainViewModel.kt"]},
                {"path": "app/src/main/java/<pkg>/MainActivity.kt", "purpose": "...", "dependsOn": ["Theme.kt", "HomeScreen.kt", "MainViewModel.kt"]}
              ]
            }
            Only include dependencies from: navigation, datastore, room, retrofit, coil, media3.
            Keep file count between 4 and 12 cleanly modular files.
        """.trimIndent()

        val raw = aiRouter.ask(
            prompt = "Plan a high-level Android app named '$appName', package '$packageName'. Requirements: $idea",
            systemPrompt = sys
        ).text

        return parseBlueprint(raw, appName, packageName)
    }

    private fun parseBlueprint(raw: String, appName: String, pkg: String): AppBlueprint {
        val pkgPath = pkg.replace('.', '/')
        val cleaned = raw.substringAfter('{', "").substringBeforeLast('}', "")
        if (cleaned.isNotBlank()) {
            try {
                val obj = JSONObject("{$cleaned}")
                val filesArr = obj.optJSONArray("files") ?: JSONArray()
                val files = List(filesArr.length()) { i ->
                    val f = filesArr.getJSONObject(i)
                    val deps = f.optJSONArray("dependsOn")?.let { d ->
                        List(d.length()) { j -> d.getString(j) }
                    } ?: emptyList()
                    PlannedFile(
                        path = f.getString("path").replace("<pkg>", pkgPath),
                        purpose = f.optString("purpose", ""),
                        dependsOn = deps
                    )
                }
                if (files.isNotEmpty()) {
                    return AppBlueprint(
                        appName = appName,
                        packageName = pkg,
                        features = obj.optJSONArray("features").toStringList(),
                        permissions = obj.optJSONArray("permissions").toStringList()
                            .ifEmpty { listOf("android.permission.INTERNET") },
                        dependencies = obj.optJSONArray("dependencies").toStringList(),
                        files = files
                    )
                }
            } catch (_: Exception) { }
        }
        return AppBlueprint(
            appName = appName,
            packageName = pkg,
            features = listOf("Home UI", "State Management"),
            permissions = listOf("android.permission.INTERNET"),
            dependencies = listOf("navigation", "datastore"),
            files = listOf(
                PlannedFile("app/src/main/java/$pkgPath/model/Models.kt", "Data classes & UI state"),
                PlannedFile("app/src/main/java/$pkgPath/viewmodel/MainViewModel.kt", "StateFlow ViewModel", listOf("Models.kt")),
                PlannedFile("app/src/main/java/$pkgPath/ui/HomeScreen.kt", "Material 3 Compose UI", listOf("MainViewModel.kt")),
                PlannedFile("app/src/main/java/$pkgPath/MainActivity.kt", "Entry point", listOf("HomeScreen.kt"))
            )
        )
    }

    private fun JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else List(length()) { optString(it) }.filter { it.isNotBlank() }
}
