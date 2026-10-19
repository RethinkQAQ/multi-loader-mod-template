// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
@file:Suppress("NOTHING_TO_INLINE")

package com.rethinkqaq.gradle.aw2at

import java.nio.file.Path
import kotlin.io.path.absolutePathString

internal inline fun reportThrowing(lexer: AwLexer, message: String, exception: Throwable? = null): Nothing {
    report(lexer, message, exception)
    throw AwProcessingException()
}

internal inline fun reportThrowing(file: Path, message: String, line: Int = -1, column: Int = -1, exception: Throwable? = null): Nothing {
    report(file, message, line, column, exception)
    throw AwProcessingException()
}

internal fun report(lexer: AwLexer, message: String, exception: Throwable? = null): Unit =
    report(lexer.file, message, lexer.tokenLine, lexer.tokenColumn, exception)

internal fun report(file: Path, message: String, line: Int = -1, column: Int = -1, exception: Throwable? = null) {
    System.err.println(format(file, message, line, column, exception))
}

private fun format(file: Path, message: String, line: Int, column: Int, exception: Throwable?) = buildString {
    append("e: file://${file.absolutePathString()}")
    if (line >= 1) {
        append(":$line")
        if (column >= 1)
            append(":$column")
    }
    append(" $message")
    if (exception != null) {
        appendLine()
        appendLine("    Caused by ${exception::class.qualifiedName}: ${exception.message.orEmpty()}")
        append(exception.stackTraceToString().prependIndent("        "))
    }
}

class AwProcessingException : RuntimeException("Failed to process access widener. See the log for more details.")

