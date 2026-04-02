package asar

import java.nio.file.Path

open class AsarException(message: String?) : Exception(message)

class InvalidAsarPathException(path: Path) : AsarException("'$path' must be an asar file")
