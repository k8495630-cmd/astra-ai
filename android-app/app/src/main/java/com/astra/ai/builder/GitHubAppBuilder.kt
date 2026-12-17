package com.astra.ai.builder

import android.util.Base64
import com.astra.ai.network.MultiAiRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GitHubAppBuilder(
    private val githubToken: String,
    private val ownerUsername: String,
    aiRouter: MultiAiRouter
) {
    private val planner = AppArchitecturePlanner(aiRouter)
    private val highLevelGen = HighLevelCodeGenerator(aiRouter)
    private val selfHealer = SelfHealingBuildLoop(githubToken, ownerUsername, aiRouter)

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun buildAppEndToEnd(
        appName: String,
        idea: String,
        maxAutoFixAttempts: Int = 3,
        onState: (AppBuildState) -> Unit
    ): AppBuildState = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        fun emit(phase: BuildPhase, msg: String, state: AppBuildState = AppBuildState()): AppBuildState {
            logs.add(msg)
            return state.copy(phase = phase, progressLog = logs.toList()).also(onState)
        }

        val slug = appName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "astra-app" }
        val repoName = "$slug-${System.currentTimeMillis() % 10000}"
        val pkg = "com.astra.generated.${slug.replace("-", "")}"

        try {
            var state = emit(BuildPhase.PLANNING_ARCHITECTURE, "Architecture blueprint ban raha hai...")
            val blueprint = planner.plan(appName, pkg, idea)
            state = emit(
                BuildPhase.GENERATING_CODE,
                "Blueprint ready (${blueprint.files.size} Kotlin files, deps: ${blueprint.dependencies.joinToString()})",
                state
            )

            var files = highLevelGen.generateAllFiles(blueprint, idea) { fileMsg ->
                emit(BuildPhase.GENERATING_CODE, fileMsg, state)
            }
            state = state.copy(generatedFiles = files)

            state = emit(BuildPhase.CREATING_REPO, "GitHub repo '$repoName' create ho rahi hai...", state)
            val repoUrl = createRepo(repoName, "Auto-built by AstraAI: $idea")
            state = state.copy(repoUrl = repoUrl, actionsUrl = "$repoUrl/actions")

            delay(1500)
            emit(BuildPhase.UPLOADING_FILES, "${files.size} files upload ho rahi hain...", state)
            files.forEach { putFile(repoName, it.path, it.content, "AstraAI: add ${it.path}") }

            var fixAttempt = 0
            while (fixAttempt <= maxAutoFixAttempts) {
                emit(BuildPhase.WAITING_FOR_BUILD, "GitHub Actions APK build check (attempt ${fixAttempt + 1})...", state)
                val outcome = pollUntilComplete(repoName)
                if (outcome == null) {
                    return@withContext emit(BuildPhase.WAITING_FOR_BUILD, "Build abhi chal raha hai — Actions link open karein.", state)
                }
                val (runId, conclusion) = outcome
                if (conclusion == "success") {
                    val artifactUrl = getArtifactUrl(repoName, runId) ?: "$repoUrl/actions"
                    return@withContext emit(
                        BuildPhase.SUCCESS,
                        "APK ready hai! Niche button se download karein.",
                        state.copy(artifactDownloadUrl = artifactUrl)
                    )
                }
                if (fixAttempt >= maxAutoFixAttempts) {
                    return@withContext emit(
                        BuildPhase.FAILED,
                        "Build fail hua ($conclusion). Actions logs check karein.",
                        state.copy(error = "Workflow conclusion: $conclusion")
                    )
                }
                fixAttempt++
                emit(BuildPhase.AUTO_FIXING, "Error detect hua — Auto-fix attempt $fixAttempt/$maxAutoFixAttempts...", state)
                val errors = selfHealer.fetchFailureErrors(repoName, runId)
                if (errors.isEmpty()) {
                    return@withContext emit(BuildPhase.FAILED, "Specific Kotlin error nahi mila; Actions logs dekhein.", state)
                }
                files = selfHealer.repairFiles(files, errors)
                val brokenPaths = errors.map { it.fileSuffix }.toSet()
                files.filter { it.path in brokenPaths }.forEach { patched ->
                    putFile(repoName, patched.path, patched.content, "AstraAI auto-fix #$fixAttempt: ${patched.path}")
                }
            }
            state
        } catch (e: Exception) {
            emit(BuildPhase.FAILED, "Error: ${e.message}", AppBuildState(error = e.message))
        }
    }

    private suspend fun pollUntilComplete(repo: String): Pair<Long, String>? {
        repeat(24) {
            delay(10_000)
            val run = getLatestRun(repo) ?: return@repeat
            if (run.second == "completed") return Pair(run.first, run.third)
        }
        return null
    }

    private fun baseRequest(url: String): Request.Builder = Request.Builder()
        .url(url)
        .addHeader("Authorization", "Bearer $githubToken")
        .addHeader("Accept", "application/vnd.github+json")
        .addHeader("X-GitHub-Api-Version", "2022-11-28")

    private fun createRepo(name: String, description: String): String {
        val body = JSONObject().apply {
            put("name", name)
            put("description", description)
            put("private", false)
            put("auto_init", true)
        }
        val req = baseRequest("https://api.github.com/user/repos")
            .post(body.toString().toRequestBody(jsonType)).build()
        client.newCall(req).execute().use { res ->
            val txt = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Repo create failed (${res.code}): $txt")
            return JSONObject(txt).getString("html_url")
        }
    }

    private fun putFile(repo: String, path: String, content: String, message: String) {
        val url = "https://api.github.com/repos/$ownerUsername/$repo/contents/$path"
        val existingSha = getFileSha(url)
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val body = JSONObject().apply {
            put("message", message)
            put("content", encoded)
            if (existingSha != null) put("sha", existingSha)
        }
        val req = baseRequest(url).put(body.toString().toRequestBody(jsonType)).build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Upload failed for $path (${res.code})")
        }
    }

    private fun getFileSha(url: String): String? {
        client.newCall(baseRequest(url).get().build()).execute().use { res ->
            if (!res.isSuccessful) return null
            return JSONObject(res.body?.string().orEmpty()).optString("sha").ifBlank { null }
        }
    }

    private fun getLatestRun(repo: String): Triple<Long, String, String>? {
        val url = "https://api.github.com/repos/$ownerUsername/$repo/actions/runs?per_page=1"
        client.newCall(baseRequest(url).get().build()).execute().use { res ->
            if (!res.isSuccessful) return null
            val runs = JSONObject(res.body?.string().orEmpty()).optJSONArray("workflow_runs") ?: return null
            if (runs.length() == 0) return null
            val r = runs.getJSONObject(0)
            return Triple(r.getLong("id"), r.getString("status"), r.optString("conclusion", ""))
        }
    }

    private fun getArtifactUrl(repo: String, runId: Long): String? {
        val url = "https://api.github.com/repos/$ownerUsername/$repo/actions/runs/$runId/artifacts"
        client.newCall(baseRequest(url).get().build()).execute().use { res ->
            if (!res.isSuccessful) return null
            val arr = JSONObject(res.body?.string().orEmpty()).optJSONArray("artifacts") ?: return null
            if (arr.length() == 0) return null
            return arr.getJSONObject(0).optString("archive_download_url").ifBlank { null }
        }
    }
}
