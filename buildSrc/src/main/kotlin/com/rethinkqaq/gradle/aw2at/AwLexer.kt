// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
package com.rethinkqaq.gradle.aw2at

import java.io.Reader
import java.nio.file.Path

internal class AwLexer private constructor(val file: Path, private val flex: AwLexerImpl) {
    constructor(file: Path, reader: Reader) : this(file, AwLexerImpl(null).apply { val text = reader.readText(); reset(text, 0, text.length, 0) })
    private var tokenMarker: AwTokenType? = null
    private var tokenStart: Int = 0
    private var tokenEnd: Int = 0

    val tokenType: AwTokenType
        get() { locateToken(); return checkNotNull(tokenMarker) { "Failed to locate a token" } }

    val tokenRange: IntRange
        get() { locateToken(); return tokenStart..<tokenEnd }

    var tokenText: String = ""
        private set

    var tokenLine: Int = 1
        private set

    var tokenColumn: Int = 1
        private set

    var isDone: Boolean = false
        get() { locateToken(); return field }
        private set

    fun advance() {
        if (tokenMarker == AwTokenType.EOF)
            isDone = true
        locateToken()
        tokenMarker = null
    }

    private fun locateToken() {
        if (tokenMarker != null) return

        try {
            tokenMarker = flex.advance() ?: AwTokenType.EOF
            tokenText = flex.yytext().toString()
            tokenStart = flex.tokenStart
            tokenEnd = flex.tokenEnd
            tokenLine = flex.yyline + 1
            tokenColumn = flex.yycolumn + 1
        } catch (e: Throwable) {
            reportThrowing(file, "Internal lexer failure", flex.yyline, flex.yycolumn, e)
        }
    }

    companion object {
        inline fun <T> use(file: Path, reader: Reader, action: AwLexer.() -> T): T =
            reader.use { AwLexer(file, it).action() }
    }
}

