package org.projectcontinuum.feature.base.analytics.node

import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScriptContextReportTest {

    private val report = ScriptContextReport.fromClasspath().toMap()

    @Test
    fun `report has the language, the two bindings and the declarations`() {
        assertEquals(expected = setOf("language", "bindings", "declarations"), actual = report.keys)
        assertEquals(expected = "kotlin", actual = report["language"])
        assertEquals(
            expected = listOf(
                mapOf("name" to "row", "type" to "Map<String, Any>"),
                mapOf("name" to "flow", "type" to "ScriptFlowVariables")
            ),
            actual = report["bindings"]
        )
    }

    @Test
    fun `declarations carry the interface and the documentation of its members but no package or import line`() {
        val declarations = report["declarations"] as String

        assertContains(charSequence = declarations, other = "interface ScriptFlowVariables")
        assertContains(charSequence = declarations, other = "Returns the current value of flow variable")
        assertContains(charSequence = declarations, other = "Sets or updates flow variable")
        assertContains(charSequence = declarations, other = "All flow variables visible to the script")
        assertTrue(actual = declarations.lines().none { it.trimStart().startsWith("package ") })
        assertTrue(actual = declarations.lines().none { it.trimStart().startsWith("import ") })
    }

    @Test
    fun `the reported context stays below the size the workbench accepts`() {
        val size = (report["declarations"] as String).toByteArray().size

        assertTrue(actual = size < 64 * 1024, message = "declarations are $size bytes")
    }

    @Test
    fun `a source with an import is refused`() {
        val failure = assertFailsWith<IllegalStateException> {
            ScriptContextReport(declarationsSource = "package a\nimport b.C\ninterface X")
        }

        assertContains(charSequence = failure.message.orEmpty(), other = "import")
    }

    @Test
    fun `only the package line is removed from a source`() {
        val declarations = ScriptContextReport(declarationsSource = "package a.b\n\ninterface X\n")
            .toMap()["declarations"] as String

        assertFalse(actual = declarations.contains("package"))
        assertContains(charSequence = declarations, other = "interface X")
    }
}
