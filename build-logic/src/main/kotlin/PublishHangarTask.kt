import com.google.gson.JsonArray
import com.google.gson.JsonObject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.TaskAction

/** Links a GitHub release on Hangar, skipping it if the same version is already published. */
abstract class PublishHangarTask : DefaultTask() {
    @get:Input
    abstract val tag: Property<String>

    @get:Input
    abstract val releaseUrl: Property<String>

    /** JSON array of supported Minecraft versions. */
    @get:Input
    abstract val versions: Property<String>

    @get:Input
    abstract val apiUrl: Property<String>

    @get:InputFile
    abstract val notes: RegularFileProperty

    @TaskAction
    fun publish() {
        val apiKey = System.getenv("HANGAR_TOKEN")
        if (apiKey.isNullOrEmpty()) throw GradleException("HANGAR_TOKEN is missing")
        val tag = tag.get()
        PublishHttp.requireStableTag(tag)
        val releaseUrl = releaseUrl.get()
        val versions = PublishHttp.parseVersions(versions.get())
        val http = PublishHttp(apiUrl.get())

        val existing = http.get("/projects/Essentials/versions/$tag")
        when (existing.status) {
            200 -> {
                val json = existing.json.asJsonObject
                val paperUrl = json.getAsJsonObject("downloads")?.getAsJsonObject("PAPER")?.get("externalUrl")?.asString
                val paperVersions = json.getAsJsonObject("platformDependencies")?.getAsJsonArray("PAPER")
                    ?.map { it.asString }?.sorted()
                if (paperUrl != releaseUrl || paperVersions != versions.sorted()) {
                    throw GradleException("Existing Hangar version has different metadata")
                }
                logger.lifecycle("$tag already exists on Hangar")
                return
            }
            404 -> {}
            else -> throw GradleException("Hangar version lookup failed: HTTP ${existing.status}\n${existing.body}")
        }

        val available = PublishHttp.requireOk(http.get("/platforms/PAPER/versions"), "Hangar platform version lookup")
            .json.asJsonArray.flatMap { entry ->
                val platform = entry.asJsonObject
                listOf(platform["version"].asString) + platform.getAsJsonArray("subVersions").map { it.asString }
            }.toSet()
        val unknown = versions.filterNot { it in available }
        if (unknown.isNotEmpty()) throw GradleException("Unknown Hangar versions: $unknown")

        val token = PublishHttp.requireOk(
            http.post("/authenticate?apiKey=" + PublishHttp.encode(apiKey)),
            "Hangar authentication"
        ).json.asJsonObject["token"].asString
        println("::add-mask::$token")

        val metadata = JsonObject().apply {
            addProperty("version", tag)
            addProperty("channel", "Release")
            addProperty("description", notes.get().asFile.readText())
            add("files", JsonArray().also { files ->
                files.add(JsonObject().apply {
                    add("platforms", JsonArray().also { it.add("PAPER") })
                    addProperty("externalUrl", releaseUrl)
                })
            })
            add("platformDependencies", JsonObject().apply {
                add("PAPER", JsonArray().also { array -> versions.forEach(array::add) })
            })
        }
        val response = PublishHttp.requireOk(
            http.postMultipart(
                "/projects/Essentials/upload", mapOf("Authorization" to token),
                listOf(PublishHttp.Part("versionUpload", "application/json", metadata.toString().toByteArray()))
            ),
            "Hangar upload"
        )
        response.json.asJsonObject["url"].asString
        logger.lifecycle("Published $tag on Hangar")
    }
}
