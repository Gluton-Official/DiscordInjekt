package asar

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.nio.file.LinkOption
import java.nio.file.Path
import java.text.RuleBasedCollator
import kotlin.collections.mutableListOf
import kotlin.io.path.PathWalkOption
import kotlin.io.path.createParentDirectories
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.name
import kotlin.io.path.outputStream
import kotlin.io.path.readBytes
import kotlin.io.path.walk

private const val FILE_PAD_CHAR = '\u0000'
private const val DIR_PAD_CHAR = '\u0080'

private val JsonCollator = RuleBasedCollator(
    "< '_' < '$FILE_PAD_CHAR' = '$DIR_PAD_CHAR' < '-' < '.' < '@'" +
    " < 0 < 1 < 2 < 3 < 4 < 5 < 6 < 7 < 8 < 9" +
    " < a,A < b,B < c,C < d,D < e,E < f,F < g,G < h,H < i,I < j,J < k,K < l,L < m,M < n,N < o,O < p,P < q,Q < r,R < s,S < t,T < u,U < v,V < w,W < x,X < y,Y < z,Z"
)
private val ByteCollator = RuleBasedCollator(
    "< '_' < '-' < '$FILE_PAD_CHAR' < '.' < '$DIR_PAD_CHAR' < '@'" +
    " < 0 < 1 < 2 < 3 < 4 < 5 < 6 < 7 < 8 < 9" +
    " < a,A < b,B < c,C < d,D < e,E < f,F < g,G < h,H < i,I < j,J < k,K < l,L < m,M < n,N < o,O < p,P < q,Q < r,R < s,S < t,T < u,U < v,V < w,W < x,X < y,Y < z,Z"
)

fun createPackage(path: Path, destFile: Path) {
    val files = collectFiles(path)
    val fileTypeMap = files.associateWith { filePath -> FileType.of(filePath) }
    val childrenByParent: Map<Path, List<Path>> = files.groupBy { it.parent }
    val packedFiles: MutableList<ByteArray> = mutableListOf()
    var fileOffset = 0

    fun packFile(filePath: Path): JsonElement {
        val fileBytes = filePath.readBytes()
        packedFiles += fileBytes
        val fileMetadata = buildJsonObject {
            put("size", fileBytes.size)
            put("offset", fileOffset.toString())
        }
        fileOffset += fileBytes.size
        return fileMetadata
    }

    fun packDirectory(directory: Path): JsonElement = buildJsonObject {
        data class ChildData(val name: String, val type: FileType, val metadata: JsonElement)
        val packedChildren = mutableListOf<ChildData>()

        fun getPadChar(fileType: FileType?) = when (fileType) {
            FileType.File -> FILE_PAD_CHAR
            FileType.Directory -> DIR_PAD_CHAR
            else -> ' '
        }
        childrenByParent[directory].orEmpty().sortedWith { path1, path2 ->
            val path1PadChar = getPadChar(fileTypeMap[path1])
            val path2PadChar = getPadChar(fileTypeMap[path2])
            ByteCollator.compare(
                path1.name.padEnd(path2.name.length, path1PadChar),
                path2.name.padEnd(path1.name.length, path2PadChar)
            )
        }.forEach { childPath ->
            when (fileTypeMap[childPath]) {
                FileType.File -> packedChildren.add(ChildData(childPath.name, FileType.File, packFile(childPath)))
                FileType.Directory -> packedChildren.add(ChildData(childPath.name, FileType.Directory, packDirectory(childPath)))
                FileType.Symlink -> TODO("Packaging symlinks")
                null -> {}
            }
        }
        packedChildren.sortedWith { childData1, childData2 ->
            val child1PadChar = getPadChar(childData1.type)
            val child2PadChar = getPadChar(childData2.type)
            JsonCollator.compare(
                childData1.name.padEnd(childData2.name.length, child1PadChar),
                childData2.name.padEnd(childData1.name.length, child2PadChar)
            )
        }.forEach { childData ->
            when (childData.type) {
                FileType.File -> put(childData.name, childData.metadata)
                FileType.Directory -> putJsonObject(childData.name) {
                    put("files", childData.metadata)
                }
                else -> {}
            }
        }
    }

    val headerMetadata = buildJsonObject {
        // Root must be a directory
        put("files", packDirectory(path))
    }

    destFile.createParentDirectories()

    val headerPickle = buildPickle {
        writeString(Json.encodeToString(headerMetadata))
    }
    val headerBytes = headerPickle.toByteArray()
    val sizePickle = buildPickle { writeInt(headerBytes.size) }
    val sizeBytes = sizePickle.toByteArray()

    destFile.outputStream().buffered().use { outputStream ->
        outputStream.apply {
            write(sizeBytes)
            write(headerBytes)
            packedFiles.forEach(::write)
        }
    }
}

/**
 * When collecting files, @sentry-internal has to come before @sentry
 */
private fun collectFiles(path: Path): Sequence<Path> =
    path.walk(PathWalkOption.INCLUDE_DIRECTORIES, PathWalkOption.BREADTH_FIRST)

private enum class FileType {
    File,
    Directory,
    Symlink;

    companion object {
        fun of(path: Path): FileType? = when {
            path.isSymbolicLink() -> Symlink
            path.isDirectory(LinkOption.NOFOLLOW_LINKS) -> Directory
            path.isRegularFile(LinkOption.NOFOLLOW_LINKS) -> File
            else -> null
        }
    }
}
