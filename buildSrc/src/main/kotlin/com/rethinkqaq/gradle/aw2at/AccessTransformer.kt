// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
package com.rethinkqaq.gradle.aw2at

import com.rethinkqaq.gradle.aw2at.AwTokenType.ACCESSIBLE
import com.rethinkqaq.gradle.aw2at.AwTokenType.EXTENDABLE
import com.rethinkqaq.gradle.aw2at.AwTokenType.MUTABLE

private val AwTokenType.modifier: String get() = when(this) {
    ACCESSIBLE -> "public"
    EXTENDABLE -> "protected"
    MUTABLE -> "default"
    else -> ""
}

private val AccessTransformer.Entry.modifier: String
    get() = "${visibility.modifier}${if (nonFinal) "-f" else ""}"

internal data class AccessTransformer(val entries: List<Entry>) {
    sealed interface Entry {
        val visibility: AwTokenType
        val nonFinal: Boolean

        fun merge(other: Entry?): Entry
        fun toAtString(): String
    }

    data class ClassEntry(
        override val visibility: AwTokenType,
        override val nonFinal: Boolean,
        val className: String,
    ) : Entry {
        override fun merge(other: Entry?): ClassEntry = if (other !is ClassEntry) this else
            copy(visibility = minOf(visibility, other.visibility), nonFinal = nonFinal || other.nonFinal)

        override fun toAtString(): String = "$modifier ${className.replace('/', '.')}"
    }

    data class FieldEntry(
        override val visibility: AwTokenType,
        override val nonFinal: Boolean,
        val className: String,
        val fieldName: String,
    ) : Entry {
        override fun merge(other: Entry?): FieldEntry = if (other !is FieldEntry) this else
            copy(visibility = minOf(visibility, other.visibility), nonFinal = nonFinal || other.nonFinal)

        override fun toAtString(): String = "$modifier ${className.replace('/', '.')} $fieldName"
    }

    data class MethodEntry(
        override val visibility: AwTokenType,
        override val nonFinal: Boolean,
        val className: String,
        val methodName: String,
        val methodDesc: String,
    ) : Entry {
        override fun merge(other: Entry?): MethodEntry = if (other !is MethodEntry) this else
            copy(visibility = minOf(visibility, other.visibility), nonFinal = nonFinal || other.nonFinal)

        override fun toAtString(): String = "$modifier ${className.replace('/', '.')} $methodName$methodDesc"
    }
}

