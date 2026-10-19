// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
package com.rethinkqaq.gradle.aw2at

import com.rethinkqaq.gradle.aw2at.AwTokenType.EXTENDABLE
import com.rethinkqaq.gradle.aw2at.AwTokenType.MUTABLE

internal data class AccessWidener(val header: Header, val entries: List<Entry>) {
    fun convert(): AccessTransformer = AccessTransformer(entries.map(Entry::convert))

    data class Header(val version: Int, val namespace: String)

    sealed interface Entry {
        val transitive: Boolean
        val modifier: AwTokenType

        fun convert(): AccessTransformer.Entry
    }

    data class ClassEntry(
        override val transitive: Boolean,
        override val modifier: AwTokenType,
        val className: String,
    ) : Entry {
        override fun convert(): AccessTransformer.ClassEntry = AccessTransformer
            .ClassEntry(modifier, modifier == EXTENDABLE, className)
    }

    data class FieldEntry(
        override val transitive: Boolean,
        override val modifier: AwTokenType,
        val className: String,
        val fieldName: String,
        val fieldDesc: String,
    ) : Entry {
        override fun convert(): AccessTransformer.FieldEntry = AccessTransformer
            .FieldEntry(modifier, modifier == MUTABLE, className, fieldName)
    }

    data class MethodEntry(
        override val transitive: Boolean,
        override val modifier: AwTokenType,
        val className: String,
        val methodName: String,
        val methodDesc: String,
    ) : Entry {
        override fun convert(): AccessTransformer.MethodEntry = AccessTransformer
            .MethodEntry(modifier, modifier == EXTENDABLE, className, methodName, methodDesc)
    }
}

