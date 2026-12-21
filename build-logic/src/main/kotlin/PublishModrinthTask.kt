import com.google.gson.JsonArray
import com.google.gson.JsonObject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.TaskAction
import java.security.MessageDigest

/** Uploads one release JAR to its Modrinth project, skipping it if the same file is already published. */
abstract class PublishModrinthTask : DefaultTask() {
    @get:Input
    abstract val module: Property<String>

    @get:Input
    abstract val modrinthProject: Property<String>

    /** JSON array of optional dependency project IDs. */
    @get:Input
    abstract val optional: Property<String>

    /** JSON array of project IDs whose matching release version is a required dependency. */
    @get:Input
    abstract val requires: Property<String>

    @get:Input
    abstract val tag: Property<String>

    /** JSON array of supported Minecraft versions. */
    @get:Input
    abstract val versions: Property<String>

    @get:Input
    abstract val apiUrl: Property<String>

    @get:InputFile
    abstract val notes: RegularFileProperty

    @get:InputDirectory
    abstract val jarDirectory: DirectoryProperty

    @TaskAction
    fun publish() {
        val token = System.getenv("MODRINTH_TOKEN")
        if (token.isNullOrEmpty()) throw GradleException("MODRINTH_TOKEN is missing")
        val tag = tag.get()
        PublishHttp.requireStableTag(tag)
        val moduleName = module.get()
        val project = modrinthProject.get()
        val jar = jarDirectory.get().file("$moduleName-$tag.jar").asFile
        if (!jar.isFile || jar.length() == 0L) throw GradleException("Missing release asset: ${jar.path}")
        val versions = PublishHttp.parseVersions(versions.get())

        val http = PublishHttp(apiUrl.get())
        val auth = mapOf("Authorization" to token)

        val existing = http.get("/project/${project}/version/$tag", auth)
        when (existing.status) {
            200 -> {
                val hash = MessageDigest.getInstance("SHA-512").digest(jar.readBytes()).joinToString("") { "%02x".format(it) }
                val matches = existing.json.asJsonObject.getAsJsonArray("files").any {
                    val file = it.asJsonObject
                    file["filename"].asString == jar.name && file.getAsJsonObject("hashes")["sha512"].asString == hash
                }
                if (!matches) throw GradleException("Existing Modrinth version has a different file")
                logger.lifecycle("$moduleName $tag already exists on Modrinth")
                return
            }
            404 -> {}
            else -> throw GradleException("Modrinth version lookup failed: HTTP ${existing.status}\n${existing.body}")
        }

        val available = PublishHttp.requireOk(http.get("/tag/game_version"), "Modrinth game version lookup")
            .json.asJsonArray.map { it.asJsonObject["version"].asString }.toSet()
        val unknown = versions.filterNot { it in available }
        if (unknown.isNotEmpty()) throw GradleException("Unknown Modrinth versions: $unknown")

        val dependencies = JsonArray()
        PublishHttp.parseVersions(optional.get()).forEach { dependencies.add(dependency(it, null, "optional")) }
        PublishHttp.parseVersions(requires.get()).forEach { dependencies.add(dependency(it, versionId(http, auth, it, tag), "required")) }

        val metadata = JsonObject().apply {
            addProperty("project_id", project)
            addProperty("name", "$moduleName $tag")
            addProperty("version_number", tag)
            addProperty("changelog", notes.get().asFile.readText())
            addProperty("version_type", "release")
            addProperty("featured", false)
            add("game_versions", JsonArray().also { array -> versions.forEach(array::add) })
            add("loaders", JsonArray().also { array -> listOf("bukkit", "paper", "spigot").forEach(array::add) })
            add("dependencies", dependencies)
            add("file_parts", JsonArray().also { it.add("file") })
            addProperty("primary_file", "file")
        }
        val response = PublishHttp.requireOk(
            http.postMultipart(
                "/version", auth, listOf(
                    PublishHttp.Part("data", "application/json", metadata.toString().toByteArray()),
                    PublishHttp.Part("file", "application/java-archive", jar.readBytes(), jar.name)
                )
            ),
            "Modrinth upload"
        )
        response.json.asJsonObject["id"].asString
        logger.lifecycle("Published $moduleName $tag on Modrinth")
    }

    private fun versionId(http: PublishHttp, auth: Map<String, String>, project: String, tag: String): String =
        PublishHttp.requireOk(http.get("/project/$project/version/$tag", auth), "Modrinth dependency lookup")
            .json.asJsonObject["id"].asString

    private fun dependency(project: String, versionId: String?, type: String) = JsonObject().apply {
        addProperty("project_id", project)
        if (versionId != null) addProperty("version_id", versionId)
        addProperty("dependency_type", type)
    }
}
