// Adapted from Fletching Table 0.1.0-alpha.22; see buildSrc/third-party/fletching-table/LICENSE.
package com.rethinkqaq.gradle.aw2at

import com.rethinkqaq.gradle.aw2at.AwTokenType.*

private val AwTokenType.classVisibility
    get() = if (this == EXTENDABLE) ACCESSIBLE else this

internal fun AccessTransformer.collect(): String {
    val classes = mutableMapOf<String, AccessTransformer.ClassEntry>()
    val methods = mutableMapOf<Triple<String, String, String>, AccessTransformer.MethodEntry>()
    val fields = mutableMapOf<Pair<String, String>, AccessTransformer.FieldEntry>()

    for (it in entries) when (it) {
        is AccessTransformer.ClassEntry -> classes.compute(it.className) { _, old ->
            it.copy(visibility = it.visibility.classVisibility).merge(old)
        }

        is AccessTransformer.FieldEntry -> {
            val field = fields.compute(it.className to it.fieldName) { _, old -> it.merge(old) }
            if (field!!.visibility != MUTABLE) classes.compute(it.className) { _, old ->
                AccessTransformer.ClassEntry(field.visibility.classVisibility, false, it.className).merge(old)
            }
        }

        is AccessTransformer.MethodEntry -> {
            val method = methods.compute(Triple(it.className, it.methodName, it.methodDesc)) { _, old -> it.merge(old) }
            classes.compute(it.className) { _, old ->
                AccessTransformer.ClassEntry(method!!.visibility.classVisibility, method.nonFinal, it.className).merge(old)
            }
        }
    }

    return buildString {
        for (it in classes.values) appendLine(it.toAtString())
        for (it in methods.values) appendLine(it.toAtString())
        for (it in fields.values) appendLine(it.toAtString())
    }
}

