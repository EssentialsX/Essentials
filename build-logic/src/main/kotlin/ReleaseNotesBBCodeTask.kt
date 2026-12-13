import org.gradle.api.DefaultTask
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.api.file.RegularFileProperty

/**
 * Converts GitHub-flavoured release notes to BBCode that can be pasted into a SpigotMC (XenForo 1)
 * resource update. Spigot has no [HEADING] tag, so headings become sized bold text.
 */
abstract class ReleaseNotesBBCodeTask : DefaultTask() {
    @get:InputFile
    abstract val notes: RegularFileProperty

    @get:OutputFile
    abstract val destination: RegularFileProperty

    @get:Input
    abstract val repository: Property<String>

    @TaskAction
    fun convert() {
        val result = BBCodeConverter(repository.get()).convert(notes.get().asFile.readText())
        destination.get().asFile.apply {
            parentFile.mkdirs()
            writeText(result)
        }
    }
}

class BBCodeConverter(private val repository: String) {
    private val stash = mutableListOf<String>()
    private val out = mutableListOf<String>()
    private val lists = ArrayDeque<Int>()

    private fun stash(value: String): String {
        stash.add(value)
        return "\u0000${stash.size - 1}\u0000"
    }

    private fun closeLists(indent: Int) {
        while (lists.isNotEmpty() && lists.last() > indent) {
            lists.removeLast()
            out.add("[/LIST]")
        }
    }

    private fun inline(input: String): String {
        var s = input
        s = s.replace(COMMENT, "")
        s = s.replace(CODE_SPAN) { stash("[ICODE]${it.groupValues[1]}[/ICODE]") }
        s = s.replace(IMG_TAG) { stash("[IMG]${it.groupValues[1]}[/IMG]") }
        s = GitHubReferences.link(s, repository)
        s = s.replace(MD_IMAGE) { stash("[IMG]${it.groupValues[1]}[/IMG]") }
        s = s.replace(MD_LINK) { stash("[URL=${it.groupValues[2]}]") + it.groupValues[1] + "[/URL]" }
        s = s.replace(AUTO_LINK) { stash("[URL]${it.groupValues[1]}[/URL]") }
        s = s.replace(BOLD) { "[B]${it.groupValues[1]}[/B]" }
        s = s.replace(BOLD_UNDERSCORE) { "[B]${it.groupValues[1]}[/B]" }
        s = s.replace(ITALIC) { "[I]${it.groupValues[1]}[/I]" }
        s = s.replace(ITALIC_UNDERSCORE) { "[I]${it.groupValues[1]}[/I]" }
        s = s.replace(STRIKE) { "[S]${it.groupValues[1]}[/S]" }
        while (PLACEHOLDER.containsMatchIn(s)) {
            s = s.replace(PLACEHOLDER) { stash[it.groupValues[1].toInt()] }
        }
        return s
    }

    fun convert(markdown: String): String {
        var inCode = false
        for (line in markdown.lines()) {
            if (line.trimStart().startsWith("```")) {
                closeLists(-1)
                out.add(if (inCode) "[/CODE]" else "[CODE]")
                inCode = !inCode
                continue
            }
            if (inCode) {
                out.add(line)
                continue
            }
            val item = LIST_ITEM.matchEntire(line)
            if (item != null) {
                val indent = item.groupValues[1].length
                closeLists(indent)
                if (lists.isEmpty() || lists.last() < indent) {
                    lists.addLast(indent)
                    out.add("[LIST]")
                }
                out.add("[*]" + inline(item.groupValues[2]))
                continue
            }
            if (line.isBlank()) {
                if (lists.isEmpty()) out.add("")
                continue
            }
            if (lists.isNotEmpty() && line.first().isWhitespace()) {
                out[out.lastIndex] = out.last() + "\n" + inline(line.trim())
                continue
            }
            closeLists(-1)
            val heading = HEADING.matchEntire(line)
            when {
                heading != null -> {
                    val size = when (heading.groupValues[1].length) {
                        1 -> 6
                        2 -> 5
                        else -> 4
                    }
                    out.add("[SIZE=$size][B]${inline(heading.groupValues[2])}[/B][/SIZE]")
                }
                RULE.matches(line) -> out.add("")
                else -> out.add(inline(line.trim()))
            }
        }
        closeLists(-1)
        if (inCode) out.add("[/CODE]")
        return out.joinToString("\n").replace(BLANK_RUNS, "\n\n").trim('\n') + "\n"
    }

    private companion object {
        val COMMENT = Regex("<!--.*?-->")
        val CODE_SPAN = Regex("`([^`]+)`")
        val IMG_TAG = Regex("<img\\s[^>]*?src=\"([^\"]+)\"[^>]*>")
        val MD_IMAGE = Regex("!\\[[^\\]]*]\\(([^)\\s]+)[^)]*\\)")
        val MD_LINK = Regex("\\[([^\\]]+)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
        val AUTO_LINK = Regex("<(https?://[^>\\s]+)>")
        val BOLD = Regex("\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*")
        val BOLD_UNDERSCORE = Regex("__(?=\\S)(.+?)(?<=\\S)__")
        val ITALIC = Regex("(?<![\\w*])\\*(?=[^\\s*])(.+?)(?<=[^\\s*])\\*(?![\\w*])")
        val ITALIC_UNDERSCORE = Regex("(?<!\\w)_(?=[^\\s_])(.+?)(?<=[^\\s_])_(?!\\w)")
        val STRIKE = Regex("~~(?=\\S)(.+?)(?<=\\S)~~")
        val PLACEHOLDER = Regex("\u0000(\\d+)\u0000")
        val LIST_ITEM = Regex("^(\\s*)[-*+]\\s+(.*)$")
        val HEADING = Regex("^(#{1,6})\\s+(.*?)\\s*#*$")
        val RULE = Regex("^\\s*(?:---+|\\*\\*\\*+)\\s*$")
        val BLANK_RUNS = Regex("\n{3,}")
    }
}
