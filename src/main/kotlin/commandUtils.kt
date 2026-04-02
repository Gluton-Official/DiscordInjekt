import com.github.ajalt.clikt.core.BaseCliktCommand

fun <T : BaseCliktCommand<T>> BaseCliktCommand<T>.echoError(message: Any?) = echo(message, err = true)
fun <T : BaseCliktCommand<T>> BaseCliktCommand<T>.echoError(exception: Throwable) = echoError("${exception::class.simpleName}: ${exception.message}")
