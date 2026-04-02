/** Based on https://github.com/Lem/asar_extract amd https://github.com/electron/asar */

package asar

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.DataInputStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.div
import kotlin.io.path.extension
import kotlin.io.path.inputStream
import kotlin.io.path.writeBytes

@Throws(AsarException::class)
fun extractAsar(asarPath: Path, dest: Path) {
    if (asarPath.extension != "asar") throw InvalidAsarPathException(asarPath)

    asarPath.inputStream().buffered().use { inputStream ->
        DataInputStream(inputStream).use { dataInputStream ->
            Pickle.fromDataStream(dataInputStream) // Don't need size pickle

            val headerPickle = Pickle.fromDataStream(dataInputStream)
            val header = headerPickle.readString()
            val headerJson = Json.parseToJsonElement(header).jsonObject

            unpack(headerJson, dest, dataInputStream)
        }
    }
}

private fun unpack(objectMetadata: JsonObject, outputPath: Path, dataStream: DataInputStream) {
    require(objectMetadata.containsKey("files")) { ".asar root must be a directory" }

    dataStream.mark(Int.MAX_VALUE) // Create a reset point for file offsets

    unpackDir(objectMetadata, outputPath, dataStream)
}

private fun unpackDir(dirMetadata: JsonObject, destPath: Path, dataStream: DataInputStream) {
    val filesMetadata = dirMetadata["files"]?.jsonObject ?: error("Unable to find files in directory metadata")

    destPath.createDirectories()

    filesMetadata.entries.forEach { (itemName, itemMetadata) ->
        val itemPath = destPath / itemName
        val itemMetadata = itemMetadata.jsonObject
        when {
            itemMetadata.containsKey("files") -> unpackDir(itemMetadata, itemPath, dataStream)
            itemMetadata.containsKey("link") -> TODO("Unpack symlinks")
            else -> unpackFile(itemMetadata, itemPath, dataStream)
        }
    }
}

private fun unpackFile(fileMetadata: JsonObject, filePath: Path, dataStream: DataInputStream) {
    val fileSize = fileMetadata["size"]?.jsonPrimitive?.intOrNull ?: error("Unable to find size in file metadata")
    val fileOffset = fileMetadata["offset"]?.jsonPrimitive?.intOrNull ?: error("Unable to find offset in file metadata")

    dataStream.reset()
    dataStream.skipBytes(fileOffset)
    val fileData = dataStream.readNBytes(fileSize)

    filePath.writeBytes(fileData)
}
