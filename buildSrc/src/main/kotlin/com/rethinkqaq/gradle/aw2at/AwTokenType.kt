// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
package com.rethinkqaq.gradle.aw2at

internal enum class AwTokenType {
    HEADER_INTRO, HEADER_VERSION, HEADER_NAMESPACE,

    TRANSITIVE, ACCESSIBLE, EXTENDABLE, MUTABLE,
    CLASS, METHOD, FIELD,
    CLASS_NAME, ELEMENT_NAME, LB, RB, REFERENCE, PRIMITIVE,
    WHITESPACE, LINE_BREAK, INVALID, EOF,
}

