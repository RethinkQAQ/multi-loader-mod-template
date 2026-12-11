package com.rethinkqaq.gradle.aw2at

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AccessWidenerConverterTest {
    private fun convert(entries: String, namespace: String = "named"): Set<String> {
        val dir = Files.createTempDirectory("aw2at-test").toFile()
        try {
            val input = dir.resolve("test.accesswidener")
            val output = dir.resolve("accesstransformer.cfg")
            input.writeText("accessWidener v2 $namespace\n$entries")
            AccessWidenerConverter.convert(input, output, namespace)
            return output.readLines().filter(String::isNotBlank).toSet()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun extendableClassesAndMethodsArePublicAndNonFinal() {
        val result = convert("""
            extendable class example/Hidden
            accessible class example/Hidden
            extendable method example/Other run ()V
            accessible method example/Other run ()V
        """.trimIndent())
        assertEquals(setOf("public-f example.Hidden", "public-f example.Other", "public-f example.Other run()V"), result)
    }

    @Test fun distinctMembersDoNotCollideAndDuplicatesMerge() {
        val result = convert("""
            accessible field example/A bc I
            mutable field example/A bc I
            accessible field example/Ab c I
            accessible method example/A bc ()V
            extendable method example/A bc ()V
            accessible method example/Ab c ()V
            accessible method example/A bc (I)V
        """.trimIndent())
        assertTrue("public-f example.A bc" in result)
        assertTrue("public example.Ab c" in result)
        assertTrue("public-f example.A bc()V" in result)
        assertTrue("public example.Ab c()V" in result)
        assertTrue("public example.A bc(I)V" in result)
        assertEquals(7, result.size)
    }

    @Test fun validDescriptorsAndNamespaces() {
        for (namespace in listOf("named", "official")) {
            val result = convert("""
                accessible method example/A empty ()V
                accessible method example/A object (Ljava/lang/String;I)Ljava/lang/Object;
                accessible method example/A array ([[I[Ljava/lang/String;)[[Ljava/lang/Object;
            """.trimIndent(), namespace)
            assertEquals(4, result.size)
            assertTrue("public example.A array([[I[Ljava/lang/String;)[[Ljava/lang/Object;" in result)
            assertTrue(convert("", namespace).isEmpty())
        }
    }

    @Test fun invalidDescriptorsFailEvenWithoutTrailingNewline() {
        for (descriptor in listOf("(I", "()", "(V)V", "([V)V", "(Ljava/lang/String)V", "()[", "(I )V")) {
            assertFailsWith<AwProcessingException>(descriptor) {
                convert("accessible method example/A run $descriptor")
            }
        }
    }
}
