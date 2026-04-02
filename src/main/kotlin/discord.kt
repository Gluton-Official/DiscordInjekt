import asar.AsarException
import asar.createPackage
import asar.extractAsar
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.absolute
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries

private val localAppDataDir: String? = System.getenv("LOCALAPPDATA")

fun getDefaultDiscordDir(): Result<Path> = runCatching {
    val localAppDataDir = localAppDataDir
        ?: throw DefaultDiscordDirectoryNotFoundException("Unable to fetch LOCALAPPDATA environment variable")
    (Path(localAppDataDir).absolute() / "Discord").ifNotExists { defaultDiscordDir ->
        throw DefaultDiscordDirectoryNotFoundException(defaultDiscordDir)
    }
}

data class DiscordVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<DiscordVersion> {
    override fun compareTo(other: DiscordVersion): Int = compareValuesBy(this, other, DiscordVersion::major, DiscordVersion::minor, DiscordVersion::patch)
    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val versionRegex = Regex("""(?<major>\d+)\.(?<minor>\d+)\.(?<patch>\d+)""")

        @Throws(InvalidVersionException::class)
        operator fun invoke(versionString: String): DiscordVersion = versionRegex.find(versionString)?.let {
            val (major, minor, patch) = it.destructured.toList().map(String::toInt)
            DiscordVersion(major, minor, patch)
        } ?: throw InvalidVersionException("Invalid version string: $versionString")
    }
}

@Throws(DiscordAppDirectoryNotFoundException::class)
fun resolveDiscordAppDir(discordDir: Path, version: DiscordVersion): Path = (discordDir / "app-$version").ifNotExists {
    throw DiscordAppDirectoryNotFoundException(discordDir, version)
}

@Throws(DiscordAppDirectoryNotFoundException::class)
fun findInstalledDiscordVersions(discordDir: Path): List<DiscordVersion> {
    val installedDiscordVersions = discordDir.listDirectoryEntries("app-*").mapNotNull {
        val versionString = it.fileName.toString().substringAfter("app-")
        runCatching { DiscordVersion(versionString) }.getOrNull()
    }
    return installedDiscordVersions.takeIf { it.isNotEmpty() } ?: throw DiscordAppDirectoryNotFoundException(discordDir)
}

@Throws(DiscordCoreNotFoundException::class)
fun resolveCorePath(discordAppDir: Path): Path =
    (discordAppDir / "modules" / "discord_desktop_core-1" / "discord_desktop_core" / "core.asar").ifNotExists {
        throw DiscordCoreNotFoundException()
    }
fun corePatchExists(discordAppDir: Path): Boolean =
    (discordAppDir / "modules" / "discord_desktop_core-1" / "discord_desktop_core" / "core.asar.bspatch").exists()

@Throws(DiscordInjektException::class)
fun extractCore(corePath: Path): Path {
    val tempDir = runCatching { Files.createTempDirectory(DiscordInjekt::class.simpleName) }.getOrNull()
        ?: throw UnableToCreateTempDirectoryException()

    val coreDest = tempDir / "core"
    try {
        extractAsar(corePath, coreDest)
    } catch (e: AsarException) {
        throw FailedExtractException(e)
    }
    return coreDest
}

@Throws(MainscreenNotFoundException::class)
fun resolveMainscreenPath(extractedCorePath: Path): Path = (extractedCorePath / "app" / "mainscreen.js").ifNotExists {
    throw MainscreenNotFoundException()
}

@Throws(FailedRepackageException::class)
fun repackageCore(extractedCorePath: Path, corePath: Path): Unit = try {
    createPackage(extractedCorePath, corePath)
} catch (e: AsarException) {
    throw FailedRepackageException(e)
}
