import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/** GitHub auto-links #123 and @user, but Modrinth and Hangar don't, so expand them to Markdown links. */
object GitHubReferences {
    private val ISSUE_REF = Regex("(?<![\\w/&#\\[\\u0000])(?<!\\]\\()#(\\d+)\\b")
    private val MENTION = Regex("(?<![\\w/@.\\u0000\\[])@([A-Za-z0-9][A-Za-z0-9-]*)\\b(?!/)")

    fun link(text: String, repository: String): String = text
        .replace(ISSUE_REF) { "[#${it.groupValues[1]}](https://github.com/$repository/issues/${it.groupValues[1]})" }
        .replace(MENTION) { "[@${it.groupValues[1]}](https://github.com/${it.groupValues[1]})" }
}

abstract class LinkedReleaseNotesTask : DefaultTask() {
    @get:InputFile
    abstract val notes: RegularFileProperty

    @get:OutputFile
    abstract val destination: RegularFileProperty

    @get:Input
    abstract val repository: Property<String>

    @TaskAction
    fun convert() {
        val codeSpan = Regex("`[^`]*`")
        var inFence = false
        val result = notes.get().asFile.readText().split("\n").joinToString("\n") { line ->
            if (line.trimStart().startsWith("```")) {
                inFence = !inFence
                return@joinToString line
            }
            if (inFence) return@joinToString line
            val spans = mutableListOf<String>()
            val masked = codeSpan.replace(line) {
                spans.add(it.value)
                "\u0000${spans.size - 1}\u0000"
            }
            Regex("\u0000(\\d+)\u0000").replace(GitHubReferences.link(masked, repository.get())) { spans[it.groupValues[1].toInt()] }
        }
        destination.get().asFile.apply {
            parentFile.mkdirs()
            writeText(result)
        }
    }
}
