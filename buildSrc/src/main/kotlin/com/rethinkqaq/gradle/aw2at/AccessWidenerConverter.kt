package com.rethinkqaq.gradle.aw2at

import java.io.File
import java.io.StringReader

/** Stable buildSrc facade over the vendored Fletching Table parser/converter. */
object AccessWidenerConverter {
    fun convert(input: File, output: File, expectedNamespace: String) {
        val source = input.readText(Charsets.UTF_8)
        val namespaceToken = Regex(
            """(?m)^accessWidener[ \t]+v[12][ \t]+([A-Za-z][A-Za-z0-9_-]*)[ \t]*(?:#.*)?(?=\r?$)"""
        ).find(source)?.groups?.get(1)
            ?: error("Invalid Access Widener header in $input")
        val declaredNamespace = namespaceToken.value
        require(declaredNamespace == expectedNamespace) {
            "Expected '$expectedNamespace' Access Widener namespace in $input, found '$declaredNamespace'"
        }

        // Fletching Table alpha.22's lexer predates the `official` namespace.
        // Normalize only the header token for its parser; entry names/descriptors
        // remain byte-for-byte unchanged, so Mojang names are never remapped here.
        val parserSource = if (declaredNamespace == "official") {
            source.replaceRange(namespaceToken.range, "named")
        } else {
            source
        }
        val accessWidener = AwLexer.use(input.toPath(), StringReader(parserSource)) {
            AwParser(this).parse()
        }

        val accessTransformer = accessWidener.convert().collect()
        check(accessWidener.entries.isEmpty() || accessTransformer.isNotBlank()) {
            "Non-empty Access Widener produced an empty Access Transformer: $input"
        }
        output.parentFile.mkdirs()
        output.writeText(accessTransformer, Charsets.UTF_8)
    }
}
