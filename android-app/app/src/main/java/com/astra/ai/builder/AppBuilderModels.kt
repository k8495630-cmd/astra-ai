package com.astra.ai.builder

enum class BuildPhase {
    IDLE,
    PLANNING_ARCHITECTURE,
    GENERATING_CODE,
    CREATING_REPO,
    UPLOADING_FILES,
    WAITING_FOR_BUILD,
    AUTO_FIXING,
    SUCCESS,
    FAILED
}

data class GeneratedFile(
    val path: String,
    val content: String
)

data class PlannedFile(
    val path: String,
    val purpose: String,
    val dependsOn: List<String> = emptyList()
)

data class AppBlueprint(
    val appName: String,
    val packageName: String,
    val features: List<String>,
    val permissions: List<String>,
    val dependencies: List<String>,
    val files: List<PlannedFile>
)

data class AppBuildState(
    val phase: BuildPhase = BuildPhase.IDLE,
    val progressLog: List<String> = emptyList(),
    val repoUrl: String? = null,
    val actionsUrl: String? = null,
    val artifactDownloadUrl: String? = null,
    val generatedFiles: List<GeneratedFile> = emptyList(),
    val error: String? = null
)
