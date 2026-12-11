// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
package com.rethinkqaq.gradle.aw2at

import com.rethinkqaq.gradle.aw2at.AwTokenType.*

private const val UNEXPECTED_TOKEN = "Unmatched token %s at state %d"
private const val INVALID_HEADER = "Access widener file must start with `accessWidener <version> <namespace>`"

private const val ALREADY_TRANSITIVE = "Duplicate transitive modifier"
private const val UNSUPPORTED_TRANSITIVE = "Modifier `transitive-` is not supported for access widener v1"
private const val MISSING_MODIFIER = "Expected access modifier `accessible | extendable | mutable`"

private const val MUTABLE_CLASS = "Modifier `mutable` can't be applied to `class`"
private const val MUTABLE_METHOD = "Modifier `mutable` can't be applied to `method`"
private const val EXTENDABLE_FIELD = "Modifier `extendable` can't be applied to `field`"
private const val MISSING_ELEMENT = "Expect element type `class | method | field`"

private const val CLASS_ELEMENT = "Element name cannot be specified for a class entry"
private const val FIELD_INIT = "Element `<init>` can't be used with a `field` entry"
private const val MISSING_CLASS_NAME = "Expected class name"
private const val MISSING_ELEMENT_NAME = "Expected element name"
private const val MISSING_ELEMENT_DESC = "Expected element descriptor"

private const val MISSING_RETURN_TYPE = "Expected method return type"
private const val INVALID_METHOD_DESCRIPTOR = "Invalid or incomplete method descriptor"
private val METHOD_DESCRIPTOR = Regex("\\((?:\\[{0,255}[BCDFIJSZ]|\\[{0,255}L[^.;\\[()/\\s]+(?:/[^.;\\[()/\\s]+)*;)*\\)(?:V|\\[{0,255}[BCDFIJSZ]|\\[{0,255}L[^.;\\[()/\\s]+(?:/[^.;\\[()/\\s]+)*;)")

internal class AwParser(private val lexer: AwLexer) {
    private var hasFailed = false
    private var lastFailPos = Int.MIN_VALUE

    fun parse(): AccessWidener {
        val header = parseHeader()
        val entries = parseEntries(header)
        return AccessWidener(header, entries)
    }

    private fun parseHeader(): AccessWidener.Header {
        var state = 0
        val builder = HeaderBuilder()
        while (!lexer.isDone && state >= 0) {
            state = consumeHeader(state, builder)
            lexer.advance()
        }

        if (!builder.isComplete) report(INVALID_HEADER, 1)
        if (hasFailed) throw AwProcessingException()
        return builder.build()
    }

    private fun consumeHeader(state: Int, builder: HeaderBuilder): Int = when (lexer.tokenType) {
        WHITESPACE -> state
        LINE_BREAK, EOF -> -1
        HEADER_INTRO if (state == 0) -> 1
        HEADER_VERSION if (state == 1) -> 2
            .also { builder.version = lexer.tokenText.drop(1).toInt() }

        HEADER_NAMESPACE if (state == 2) -> 3
            .also { builder.namespace = lexer.tokenText }

        else -> state
            .also { reportUnexpectedToken(state) }
    }

    private fun parseEntries(header: AccessWidener.Header): List<AccessWidener.Entry> = buildList {
        while (!lexer.isDone) parseEntry(header)?.let(::add)
        if (hasFailed) throw AwProcessingException()
    }

    private fun parseEntry(header: AccessWidener.Header): AccessWidener.Entry? {
        var state = 0
        val builder = EntryBuilder()
        while (!lexer.isDone && state >= 0) {
            state = consumeEntry(state, builder, header)
            lexer.advance()
        }

        return builder.build()
    }

    /**
     * Handles next token based on the current [state], which maps to:
     * ```
     * 0: accessible | extendable | mutable -> 1
     * 1: class | method | field -> 2
     * 2: <class-name> -> if (class) 6 else 3
     * 3: <element-name> -> if (method) 4 else 5
     * 4: <method-descriptor> -> 6
     * 5: <field-descriptor> -> 6
     * 6: (done)
     * 7: (error recovery)
     * ```
     */
    private fun consumeEntry(state: Int, builder: EntryBuilder, header: AccessWidener.Header): Int = when (val type = lexer.tokenType) {
        WHITESPACE -> state
        LINE_BREAK, EOF -> if (state == 0) 0 else (-1)
            .also { handleIncompleteEntry(state) }

        TRANSITIVE -> when (state) {
            0 -> 0.also {
                if (header.version < 2) report(UNSUPPORTED_TRANSITIVE)
                if (builder.transitive) report(ALREADY_TRANSITIVE)
                builder.transitive = true
            }

            else -> state.also { reportUnexpectedToken(state) }
        }

        ACCESSIBLE,
        EXTENDABLE,
        MUTABLE -> when (state) {
            0 -> 1.also {
                builder.modifier = type
            }
            else -> state.also { reportUnexpectedToken(state) }
        }

        CLASS,
        METHOD,
        FIELD -> when (state) {
            1 -> 2.also {
                if (type == CLASS && builder.modifier == MUTABLE) report(MUTABLE_CLASS)
                else if (type == METHOD && builder.modifier == MUTABLE) report(MUTABLE_METHOD)
                else if (type == FIELD && builder.modifier == EXTENDABLE) report(EXTENDABLE_FIELD)
                builder.element = type
            }
            0 -> 0.also { report(MISSING_MODIFIER) }
            else -> state.also { reportUnexpectedToken(state) }
        }

        CLASS_NAME if (state == 2) -> (if (builder.element == CLASS) 6 else 3).also {
            builder.className = lexer.tokenText
        }

        ELEMENT_NAME if (state == 3) -> (if (builder.element == METHOD) 4 else 5).also {
            if (builder.element == FIELD && lexer.tokenText == "<init>") report(FIELD_INIT)
            builder.elementName = lexer.tokenText
        }

        LB if (state == 4) -> 6.also {
            builder.elementDesc = parseMethodDescriptor()
        }

        PRIMITIVE if (state == 5) -> 6.also {
            builder.elementDesc = lexer.tokenText
        }

        REFERENCE if (state == 5) -> 6.also {
            builder.elementDesc = lexer.tokenText
        }

        else if (state == 7) -> state
        else if (handleIncompleteEntry(state)) -> 7
        else -> state.also { reportUnexpectedToken(state) }
    }

    private fun handleIncompleteEntry(state: Int) = when (state) {
        1 -> true.also { report(MISSING_ELEMENT) }
        2 -> true.also { report(MISSING_CLASS_NAME) }
        3 -> true.also { report(MISSING_ELEMENT_NAME) }
        4,
        5 -> true.also { report(MISSING_ELEMENT_DESC) }
        else -> false
    }

    private fun parseMethodDescriptor(): String = buildString {
        var state = 0
        while (!lexer.isDone) {
            state = consumeMethodDescriptor(state, this)
            if (state < 0 || state == 3) break
            lexer.advance()
        }
        if (state != 3 || !METHOD_DESCRIPTOR.matches(this)) report(INVALID_METHOD_DESCRIPTOR)
    }

    /**
     * Handles next token based on the current [state], which maps to:
     * ```
     * 0: '(' -> 1
     * 1: ')' | <primitive> | <class-reference> -> 2
     * 2: <primitive> | <class-reference> -> 3
     * 3: (done)
     * 4: (error recovery)
     * ```
     */
    private fun consumeMethodDescriptor(state: Int, builder: StringBuilder): Int = when (lexer.tokenType) {
        WHITESPACE -> state.also { report(INVALID_METHOD_DESCRIPTOR) }
        LINE_BREAK, EOF -> (-1).also { handleIncompleteDescriptor(state) }

        LB if (state == 0) -> 1.also {
            builder.append('(')
        }

        RB if (state == 1) -> 2.also {
            builder.append(')')
        }

        PRIMITIVE if (state in 1..2) -> (if (state == 1) 1 else 3).also {
            builder.append(lexer.tokenText)
        }

        REFERENCE if (state in 1..2) -> (if (state == 1) 1 else 3).also {
            builder.append(lexer.tokenText)
        }

        else if (state == 4) -> state
        else if (handleIncompleteDescriptor(state)) -> 4
        else -> state.also { reportUnexpectedToken(state) }
    }

    private fun handleIncompleteDescriptor(state: Int): Boolean = when(state) {
        2 -> true.also { report(MISSING_RETURN_TYPE) }
        else -> false
    }

    private fun reportUnexpectedToken(state: Int) {
        val range = lexer.tokenRange
        if (range.first != lastFailPos)
            report(UNEXPECTED_TOKEN.format(lexer.tokenType, state))
        lastFailPos = range.last + 1
    }

    private fun report(message: String) {
        report(lexer, message)
        hasFailed = true
    }

    private fun report(message: String, line: Int) {
        report(lexer.file, message, line)
        hasFailed = true
    }

    private class HeaderBuilder(
        var version: Int = -1,
        var namespace: String = "",
    ) {
        val isComplete: Boolean get() = version >= 1 && namespace.isNotEmpty()
        fun build(): AccessWidener.Header = AccessWidener.Header(version, namespace)
    }

    private class EntryBuilder(
        var transitive: Boolean = false,
        var modifier: AwTokenType = INVALID,
        var element: AwTokenType = INVALID,
        var className: String = "",
        var elementName: String = "",
        var elementDesc: String = "",
    ) {
        fun build(): AccessWidener.Entry? = when (element) {
            CLASS -> AccessWidener.ClassEntry(transitive, modifier, className)
            FIELD -> AccessWidener.FieldEntry(transitive, modifier, className, elementName, elementDesc)
            METHOD -> AccessWidener.MethodEntry(transitive, modifier, className, elementName, elementDesc)
            else -> null
        }
    }
}

