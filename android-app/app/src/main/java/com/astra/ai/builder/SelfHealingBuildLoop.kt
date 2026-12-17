package com.astra.ai.builder

import com.astra.ai.network.MultiAiRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class ParsedBuildError(
    val fileSuffix: String,
    val errorLines: String
)

class SelfHealingBuildLoop(
    private val githubToken: String,
    private val owner: String,
    private val aiRouter: MultiAiRouter
) {
    private val client = OkHttpClient()

    suspend fun fetchFailureErrors(repo: String, runId: Long): List<ParsedBuildError> =
        withContext(Dispatchers.IO) {
            val jobsUrl = "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/jobs"
            val req = Request.Builder()
                .url(jobsUrl)
                .addHeader("Authorization", "Bearer $githubToken")
                .addHeader("Accept", "application/vnd.github+json")
                .build()

            val jobId = client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext emptyList()
                val jobs = JSONObject(res.body?.string().orEmpty()).optJSONArray("jobs") ?: return@withContext emptyList()
                (0 until jobs.length())
                    .map { jobs.getJSONObject(it) }
                    .firstOrNull { it.optString("conclusion") == "failure" }
                    ?.getLong("id") ?: return@withContext emptyList()
            }

            val logUrl = "https://api.github.com/repos/$owner/$repo/actions/jobs/$jobId/logs"
            val logReq = Request.Builder()
                .url(logUrl)
                .addHeader("Authorization", "Bearer $githubToken")
                .build()
            val logText = client.newCall(logReq).execute().use { it.body?.string().orEmpty() }

            val errorRegex = Regex("""e:\s+(?:file://)?.*?/(app/src/main/java/[^\s:]+\.kt)(?::\d+:\d+)?\s*(.*)""")
            val grouped = LinkedHashMap<String, MutableList<String>>()
            logText.lineSequence().forEach { line ->
                errorRegex.find(line)?.let { m ->
                    grouped.getOrPut(m.groupValues[1]) { mutableListOf() }.add(m.value)
                }
            }
            grouped.map { (path, lines) -> ParsedBuildError(path, lines.take(12).joinToString("\n")) }
        }

    suspend fun repairFiles(
        currentFiles: List<GeneratedFile>,
        errors: List<ParsedBuildError>
    ): List<GeneratedFile> {
        val byPath = currentFiles.associateBy { it.path }.toMutableMap()
        errors.forEach { err ->
            val target = byPath[err.fileSuffix] ?: return@forEach
            val fixedCode = aiRouter.ask(
                prompt = """
                    Fix ONLY the compiler errors in this Android Kotlin file.
                    Errors:
                    ${err.errorLines}

                    File: ${target.path}
                    Code:
                    ${target.content}

                    Return ONLY fixed Kotlin code (no markdown fences).
                """.trimIndent()
            ).text.removePrefix("```kotlin").removePrefix("```").removeSuffix("```").trim()
            if (fixedCode.isNotBlank()) {
                byPath[err.fileSuffix] = target.copy(content = fixedCode)
            }
        }
        return byPath.values.toList()
    }
}
