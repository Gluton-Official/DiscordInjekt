package asar

import java.io.DataInputStream
import java.io.Reader
import java.nio.file.Files.lines
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

@OptIn(ExperimentalUnsignedTypes::class)
class PickleTest {
    private fun readResourceAsString(name: String): String = javaClass.getResourceAsStream(name)?.bufferedReader()
        ?.use(Reader::readText) ?: error("Unable to read resource")

    private fun Pickle.Companion.fromResource(name: String): Pickle =
        this@PickleTest.javaClass.getResourceAsStream(name)?.buffered()?.use {
            DataInputStream(it).use(Pickle::fromDataStream)
        } ?: error("Unable to read resource")

    private fun Pickle.Companion.fromByteArray(byteArray: ByteArray): Pickle =
        byteArray.inputStream().use { DataInputStream(it).use(Pickle::fromDataStream) }

    @Test
    fun `short pickle`() {
        val expectedShortPickle = Pickle.fromByteArray(ubyteArrayOf(0x04u, 0x00u, 0x00u, 0x00u, 0x50u, 0xE0u, 0x01u, 0x00u).toByteArray())

        val actualShortPickle = buildPickle { writeInt(122960) }

        assertEquals(expectedShortPickle.readInt(), actualShortPickle.readInt())
        assertContentEquals(expectedShortPickle.toByteArray(), actualShortPickle.toByteArray())
        assertContentEquals(expectedShortPickle.toString().lines(), actualShortPickle.toString().lines())
    }

    @Test
    fun `long pickle`() {
        val expectedLongPickle = Pickle.fromResource("/expected_long_pickle.bin")

        val actualLongPickle = buildPickle {
            writeString(readResourceAsString("/header_input.min.json"))
        }

        assertEquals(expectedLongPickle.readString(), actualLongPickle.readString())
        assertContentEquals(expectedLongPickle.toByteArray(), actualLongPickle.toByteArray())
        assertContentEquals(expectedLongPickle.toString().lines(), actualLongPickle.toString().lines())
    }
}
