package com.astro.models

data class ModrinthProject(
    val id: String,
    val slug: String,
    val title: String,
    val description: String,
    val iconUrl: String?,
    val downloads: Long,
)

data class ModrinthModVersion(
    val id: String,
    val projectId: String,
    val name: String,
    val versionNumber: String,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val license: String,
    val fileName: String,
    val fileUrl: String,
    val fileSize: Long,
    val sha512: String,
    val dependencies: List<ModrinthDependency>,
)

data class ModrinthDependency(
    val projectId: String?,
    val versionId: String?,
    val type: String,
)
