import java.nio.file.Path
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.io.path.exists
import kotlin.jvm.javaClass

@OptIn(ExperimentalContracts::class)
inline fun Path.ifNotExists(block: (Path) -> Path): Path {
    contract {
        callsInPlace(block, InvocationKind.AT_MOST_ONCE)
    }
    return if (exists()) this else block(this)
}

fun readResource(path: Path): String? =
    object {}.javaClass.getResourceAsStream(path.toString())?.bufferedReader()?.use { it.readText() }

fun readResourceLines(path: Path): List<String>? =
    object {}.javaClass.getResourceAsStream(path.toString())?.bufferedReader()?.readLines()
