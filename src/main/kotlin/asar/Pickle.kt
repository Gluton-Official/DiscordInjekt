package asar

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.text.toHexString

class Pickle private constructor(val payload: ByteArray) {
    private var dataStream: DataInputStream = DataInputStream(payload.inputStream())

    @Suppress("CheckedExceptionsKotlin")
    fun readInt(): Int = dataStream.readIntLE()
    fun readString(): String = readInt().let { stringLength ->
        @Suppress("CheckedExceptionsKotlin")
        dataStream.readNBytes(stringLength).decodeToString()
    }

    fun toByteArray(): ByteArray {
        val payloadPadding = (4 - (payload.size % 4)) % 4
        val paddedPayload = payload + ByteArray(payloadPadding) { 0 }
        return ByteBuffer
            .allocate(Int.SIZE_BYTES + paddedPayload.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(paddedPayload.size)
            .put(paddedPayload)
            .array()
    }

    override fun toString(): String {
        return toByteArray().toHexString(BYTE_FORMAT)
    }

    companion object {
        internal val BYTE_FORMAT = HexFormat {
            upperCase = true
            bytes {
                byteSeparator = " "
                bytesPerLine = 16
                bytesPerGroup = 4
                groupSeparator = " "
            }
        }

        @Suppress("CheckedExceptionsKotlin")
        fun fromDataStream(dataInputStream: DataInputStream): Pickle {
            val payloadSize = dataInputStream.readIntLE()
            check(payloadSize % 4 == 0) { "Payload size must be a multiple of 4" }
            val payload = dataInputStream.readNBytes(payloadSize)
            val lastNonNullIndex = payload.size - payload.reversed().indexOfFirst { it != 0.toByte() }
            return buildPickle {
                writeBytes(payload.sliceArray(0..lastNonNullIndex))
            }
        }
    }

    class Builder {
        private val byteStream: ByteArrayOutputStream = ByteArrayOutputStream()

        fun writeBytes(bytes: ByteArray) {
            byteStream.writeBytes(bytes)
        }
        fun writeInt(int: Int) {
            writeBytes(ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN).putInt(int).array())
        }
        fun writeString(string: String) {
            writeInt(string.length)
            @Suppress("CheckedExceptionsKotlin")
            writeBytes(string.encodeToByteArray())
        }

        fun build(): Pickle = Pickle(byteStream.toByteArray())
    }
}

fun buildPickle(init: Pickle.Builder.() -> Unit): Pickle = Pickle.Builder().apply(init).build()
