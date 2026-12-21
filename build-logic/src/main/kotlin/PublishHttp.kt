import com.google.gson.JsonElement
import com.google.gson.JsonParser
import org.gradle.api.GradleException
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.util.UUID

class PublishHttp(private val apiUrl: String) {
    class Response(val status: Int, val body: String) {
        val json: JsonElement get() = JsonParser.parseString(body)
    }

    private val client = HttpClient.newHttpClient()

    fun get(path: String, headers: Map<String, String> = emptyMap()): Response =
        send(request(path, headers).GET().build())

    fun post(path: String, headers: Map<String, String> = emptyMap()): Response =
        send(request(path, headers).POST(HttpRequest.BodyPublishers.noBody()).build())

    fun postMultipart(path: String, headers: Map<String, String>, parts: List<Part>): Response {
        val boundary = "essentialsx-" + UUID.randomUUID()
        val body = ByteArrayOutputStream()
        for (part in parts) {
            val disposition = "form-data; name=\"${part.name}\"" + (part.filename?.let { "; filename=\"$it\"" } ?: "")
            body.write("--$boundary\r\nContent-Disposition: $disposition\r\nContent-Type: ${part.contentType}\r\n\r\n".toByteArray())
            body.write(part.content)
            body.write("\r\n".toByteArray())
        }
        body.write("--$boundary--\r\n".toByteArray())
        val request = request(path, headers)
            .header("Content-Type", "multipart/form-data; boundary=$boundary")
            .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
            .build()
        return send(request)
    }

    class Part(val name: String, val contentType: String, val content: ByteArray, val filename: String? = null)

    private fun request(path: String, headers: Map<String, String>): HttpRequest.Builder {
        val builder = HttpRequest.newBuilder(URI.create(apiUrl.trimEnd('/') + path))
            .header("User-Agent", USER_AGENT)
        headers.forEach { (name, value) -> builder.header(name, value) }
        return builder
    }

    private fun send(request: HttpRequest): Response {
        val response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        return Response(response.statusCode(), response.body())
    }

    companion object {
        const val USER_AGENT = "EssentialsX/Essentials release automation (https://github.com/EssentialsX/Essentials)"

        fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

        fun requireStableTag(tag: String) {
            if (!Regex("^[0-9]+\\.[0-9]+\\.[0-9]+$").matches(tag)) throw GradleException("Invalid release tag: $tag")
        }

        fun parseVersions(json: String): List<String> =
            JsonParser.parseString(json).asJsonArray.map { it.asString }

        fun requireOk(response: Response, action: String): Response {
            if (response.status !in 200..299) {
                throw GradleException("$action failed: HTTP ${response.status}\n${response.body}")
            }
            return response
        }
    }
}
