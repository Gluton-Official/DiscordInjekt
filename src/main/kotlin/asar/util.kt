package asar

import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException

@Throws(IOException::class, EOFException::class)
fun DataInputStream.readIntLE(): Int = Integer.reverseBytes(readInt())
