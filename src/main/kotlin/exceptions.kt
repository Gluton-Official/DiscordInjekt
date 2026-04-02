import asar.AsarException
import java.nio.file.Path

open class DiscordInjektException : Exception {
    constructor(message: String?) : super(message)
    constructor(message: String, cause: Throwable) : super(message, cause)
}

class NotPatchedException(message: String? = null) : DiscordInjektException(message)
class AlreadyPatchedException : DiscordInjektException("Already patched. Unpatch before patching again")

class PatchLoadException : DiscordInjektException("Unable to load patch")
class UnpatchException : DiscordInjektException("Unable to find end of patch")

class MissingPatchTemplateException(tagName: String) : DiscordInjektException("Missing value for tag '$tagName'")

class InvalidVersionException(versionString: String) : DiscordInjektException("Invalid version string: $versionString")

class DefaultDiscordDirectoryNotFoundException(reason: String) : DiscordInjektException("Default Discord directory not found: $reason") {
    constructor(path: Path): this("'$path' does not exist")
}
class DiscordAppDirectoryNotFoundException(message: String) : DiscordInjektException(message) {
    constructor(discordDir: Path) : this("Discord app directory not found in '$discordDir'")
    constructor(discordDir: Path, version: DiscordVersion) : this("Discord app directory with version '$version' not found in '$discordDir'")
}

open class DiscordCoreNotFoundException(message: String = "Discord core not found") : DiscordInjektException(message)
class DiscordCoreBSPatchFoundException : DiscordCoreNotFoundException("A patchable core was not found. A .bspatch of the core was found instead, but is not supported. Try updating Discord")

class MainscreenNotFoundException : DiscordInjektException("Patch target file (mainscreen.js) not found in extracted desktop core")

class UnableToCreateTempDirectoryException : DiscordInjektException("Unable to create temporary directory")

class UnableToFindInjectionTargetException : DiscordInjektException("Unable to find injection target")

class FailedExtractException(asarException: AsarException) : DiscordInjektException("Failed extract", asarException)
class FailedRepackageException(asarException: AsarException) : DiscordInjektException("Failed repackage", asarException)
