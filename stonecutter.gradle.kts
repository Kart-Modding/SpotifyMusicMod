plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.3.x-fabric"

stonecutter parameters {
    swaps["mod_version"] = "\"${property("mod.version")}\";"
    swaps["minecraft"] = "\"${node.metadata.version}\";"

    // Node names are "<group>-<loader>", so `//? if neoforge {` etc. work in sources
    constants.match(node.metadata.project.substringAfterLast('-'), "fabric", "neoforge", "forge")

    replacements {
        // Minecraft 1.21.11 renamed ResourceLocation -> Identifier
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
        }

        // Minecraft 26.3 replaced GLFW keysyms with SDL scancodes
        string(current.parsed >= "26.3") {
            replace("InputConstants.Type.KEYSYM", "InputConstants.Type.KEYBOARD")
        }

        // Minecraft 26.4 removed Screen.addRenderableOnly; Painter is an inert widget there
        string(current.parsed >= "26.4") {
            replace("addRenderableOnly(new Painter", "addRenderableWidget(new Painter")
        }
    }
}

/**
 * Minecraft versions CurseForge lists, fetched once per build with CURSEFORGE_TOKEN; null without
 * the token (dry run) or when the request fails. A new Minecraft release reaches Modrinth days before
 * CurseForge adds it, and mod-publish-plugin fails the whole upload on a version CurseForge does not list.
 * Matches the plugin's own lookup: version types whose slug starts with "minecraft", names ignoring case.
 */
val curseforgeVersions: Set<String>? by lazy {
    val token = providers.environmentVariable("CURSEFORGE_TOKEN").orNull ?: return@lazy null
    try {
        val client = java.net.http.HttpClient.newHttpClient()
        fun get(path: String): List<Map<String, Any?>> {
            val request = java.net.http.HttpRequest.newBuilder(java.net.URI("https://minecraft.curseforge.com/api/game/$path"))
                .header("X-Api-Token", token)
                .build()
            val response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString())
            check(response.statusCode() == 200) { "HTTP ${response.statusCode()} from /api/game/$path" }
            @Suppress("UNCHECKED_CAST")
            return groovy.json.JsonSlurper().parseText(response.body()) as List<Map<String, Any?>>
        }
        val minecraftTypes = get("version-types")
            .filter { it["slug"].toString().startsWith("minecraft") }
            .map { (it["id"] as Number).toInt() }
            .toSet()
        get("versions")
            .filter { (it["gameVersionTypeID"] as Number).toInt() in minecraftTypes }
            .map { it["name"].toString().lowercase() }
            .toSet()
    } catch (e: Exception) {
        logger.warn("Could not list CurseForge game versions, uploading every version as configured: $e")
        null
    }
}

/**
 * Called by each node's publishMods block: the node's Minecraft releases that CurseForge lists.
 * Leaves out the ones it does not list yet, with a warning (a GitHub annotation in CI), so the
 * other uploads still go through. Upload that jar to CurseForge later by hand or with the
 * workflow's manual "publish_tasks" run once CurseForge adds the version.
 */
extra["curseforgeReleases"] = { node: String, releases: List<String> ->
    val known = curseforgeVersions
    val kept = if (known == null) releases else releases.filter { it.lowercase() in known }
    val missing = releases - kept.toSet()
    if (missing.isNotEmpty()) {
        val prefix = if (System.getenv("GITHUB_ACTIONS") == "true") "::warning::" else ""
        val action = if (kept.isEmpty()) "skipping its CurseForge upload" else "uploading for ${kept.joinToString()} only"
        logger.warn("$prefix$node: CurseForge does not list Minecraft ${missing.joinToString()} yet, $action")
    }
    kept
}
