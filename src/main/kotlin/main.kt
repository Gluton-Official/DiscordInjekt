import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.core.terminal
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.convert
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.defaultLazy
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.path
import com.github.ajalt.mordant.terminal.YesNoPrompt
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.absolute
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.readLines
import kotlin.io.path.writeLines

fun main(args: Array<String>) = DiscordInjekt().subcommands(Patch(), Unpatch()).main(args)

class DiscordInjekt : CliktCommand() {
    override fun run() = Unit

    companion object {
        const val INJECTION_TARGET = "function init() {"
        val MARKER_START = "/* === ${DiscordInjekt::class.simpleName} START === */"
        val MARKER_END = "/* === ${DiscordInjekt::class.simpleName} END === */"
    }
}

class Patch : CliktCommand() {
    val discordDir: Result<Path> by option("-d", "--discord-dir", metavar = "<path>", help = "The Discord installation directory")
        .path(mustExist = true, canBeFile = false, canBeDir = true, mustBeReadable = true, mustBeWritable = true, canBeSymlink = false)
        .convert { discordDir -> Result.success(discordDir.absolute().ifNotExists { fail("'$discordDir' does not exist") }) }
        .defaultLazy { getDefaultDiscordDir() }

    // TODO: add version search blob param

    val extensionsDir: Path by argument("extensions-dir", "The directory containing the extensions to patch into Discord")
        .path(mustExist = true, canBeFile = false, canBeDir = true, mustBeReadable = true, canBeSymlink = false)
        .convert { extensionsDir -> extensionsDir.absolute().ifNotExists { fail("'$extensionsDir' does not exist") }}

    val assumeYes: Boolean by option("-y", "--assume-yes", help = "Automatically answer yes to all prompts").flag(default = false)

    override fun run(): Unit = try {
        val discordDir = discordDir.getOrThrow()

        val installedDiscordVersions = findInstalledDiscordVersions(discordDir)
        val targetVersion = installedDiscordVersions.max()
        var discordAppDir = resolveDiscordAppDir(discordDir, targetVersion)
        val corePath = try {
            resolveCorePath(discordAppDir).takeIf { assumeYes || confirmTargetVersion(targetVersion) } ?: return
        } catch (e: DiscordCoreNotFoundException) {
            // If theres no core.asar or core.asar.bspatch, throw
            if (!corePatchExists(discordAppDir)) throw e
            // If the core.asar doesn't exist because it's a .bspatch,
            // try to find the latest installed version that has a normal core.
            installedDiscordVersions.sortedDescending().drop(1).firstNotNullOfOrNull { installedVersion ->
                runCatching {
                    discordAppDir = resolveDiscordAppDir(discordDir, installedVersion)
                    resolveCorePath(discordAppDir).takeIf { assumeYes || suggestVersion(installedVersion) } ?: return
                }.getOrNull()
            } ?: throw DiscordCoreBSPatchFoundException()
        }

        echo("Patching '$discordAppDir'...")

        val extractedCorePath = extractCore(corePath)

        val mainscreenPath = resolveMainscreenPath(extractedCorePath)
        patchMainscreen(mainscreenPath, mapOf(
            "extensionsDir" to "'${extensionsDir.invariantSeparatorsPathString}'",
            "adguard" to "`${readResource(Path("js/adguard.min.js"))}`"
        ))
        // TODO: ask to unpatch and repatch if already patched
        echo("Patched mainscreen.js")

        echo("Repackaging core...")
        repackageCore(extractedCorePath, corePath)
        echo("Core repackaged to '$corePath'")

        echo("Patched '$discordAppDir'!")
    } catch (e: DiscordInjektException) {
        echoError(e)
    }

    @Throws(DiscordInjektException::class)
    private fun patchMainscreen(mainscreenPath: Path, templateMap: Map<String, String>) {
        val mainscreenLines = mainscreenPath.readLines().toMutableList()
        val injectionTargetLine = mainscreenLines.indexOf(DiscordInjekt.INJECTION_TARGET).takeUnless { it == -1 }
            ?: throw UnableToFindInjectionTargetException()

        if (mainscreenLines[injectionTargetLine + 1] == DiscordInjekt.MARKER_START) throw AlreadyPatchedException()

        val patchJsLines = readResourceLines(Path("patch.js.template"))?.map { line ->
            PATCH_INDENT + line.replace(templateTagRegex) { matchResult ->
                val (tagName) = matchResult.destructured
                templateMap[tagName] ?: throw MissingPatchTemplateException(tagName)
            }
        } ?: throw PatchLoadException()

        val patchLines = buildList {
            add(DiscordInjekt.MARKER_START)
            addAll(patchJsLines)
            add(DiscordInjekt.MARKER_END)
        }
        mainscreenLines.addAll(injectionTargetLine + 1, patchLines)

        mainscreenPath.writeLines(mainscreenLines)
    }

    private fun confirmTargetVersion(version: DiscordVersion): Boolean =
        YesNoPrompt("Patch Discord version $version?", terminal, default = true, uppercaseDefault = false).ask() == true

    private fun suggestVersion(version: DiscordVersion): Boolean =
        YesNoPrompt("$version was found to have an intact core. Patch this version instead?", terminal, default = true, uppercaseDefault = false).ask() == true

    companion object {
        private const val PATCH_INDENT = "  "
        private val templateTagRegex = Regex("""\{\{\s*(\w+)\s*}}""")
    }
}

class Unpatch : CliktCommand() {
    val discordDir: Result<Path> by option("-d", "--discord-dir", metavar = "<path>", help = "The Discord installation directory")
        .path(mustExist = true, canBeFile = false, canBeDir = true, mustBeReadable = true, mustBeWritable = true, canBeSymlink = false)
        .convert { discordDir -> discordDir.absolute().let { discordDir ->
            require(discordDir.exists()) { "'$discordDir' does not exist" }
            Result.success(discordDir)
        }}
        .defaultLazy { getDefaultDiscordDir() }

    val assumeYes: Boolean by option("-y", "--assume-yes", help = "Automatically answer yes to all prompts").flag(default = false)

    override fun run(): Unit = try {
        val discordDir = discordDir.getOrThrow()

        val installedDiscordVersions = findInstalledDiscordVersions(discordDir)
        val targetVersion = installedDiscordVersions.max()
        val discordAppDir = resolveDiscordAppDir(discordDir, targetVersion)
        val corePath = resolveCorePath(discordAppDir).takeIf { assumeYes || confirmTargetVersion(targetVersion) } ?: return

        echo("Unpatching '$discordAppDir'...")

        val extractedCorePath = extractCore(corePath)
        echo("Core extracted to '$extractedCorePath'")

        val mainscreenPath = resolveMainscreenPath(extractedCorePath)
        unpatchMainscreen(mainscreenPath)
        echo("Unpatched mainscreen.js")

        echo("Repackaging core...")
        repackageCore(extractedCorePath, corePath)
        echo("Core repackaged to '$corePath'")

        echo("Unpatched '$discordAppDir'!")
    } catch (e: DiscordInjektException) {
        echoError(e)
    }

    @Throws(DiscordInjektException::class)
    private fun unpatchMainscreen(mainscreenPath: Path) {
        val mainscreenLines = mainscreenPath.readLines().toMutableList()
        val patchStartMarkerLine = mainscreenLines.indexOf(DiscordInjekt.MARKER_START).takeUnless { it == -1 }
            ?: throw NotPatchedException("No patch found. Discord may have updated since patching.")
        val patchEndMarkerLine = mainscreenLines.indexOf(DiscordInjekt.MARKER_END).takeUnless { it == -1 }
            ?: throw UnpatchException()

        mainscreenLines.subList(patchStartMarkerLine, patchEndMarkerLine + 1).clear()

        mainscreenPath.writeLines(mainscreenLines)
    }

    private fun confirmTargetVersion(version: DiscordVersion): Boolean =
        YesNoPrompt("Unpatch Discord version $version?", terminal, default = true, uppercaseDefault = false).ask() == true
}
