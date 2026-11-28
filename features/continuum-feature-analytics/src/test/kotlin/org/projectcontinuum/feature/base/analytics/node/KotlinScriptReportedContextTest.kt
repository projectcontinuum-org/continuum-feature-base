package org.projectcontinuum.feature.base.analytics.node

import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.projectcontinuum.core.commons.context.ExecutionContext
import org.projectcontinuum.core.commons.exception.NodeRuntimeException
import org.projectcontinuum.core.commons.utils.NodeInputReader
import org.projectcontinuum.core.commons.utils.NodeOutputWriter
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.io.File
import kotlin.reflect.KVisibility
import kotlin.reflect.full.declaredMemberProperties
import kotlin.reflect.full.isSubclassOf
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The Kotlin Script node reports to the workbench what a script can see. These tests keep that report equal to what
 * the node really executes with, so the editor never offers a name the script cannot use or hides one it can.
 */
class KotlinScriptReportedContextTest {

    private val nodeModel = KotlinScriptNodeModel(jacksonObjectMapper())

    @Suppress("UNCHECKED_CAST")
    private val reportedContext: Map<String, Any> = run {
        val controls = nodeModel.metadata.propertiesUISchema["elements"] as List<Map<String, Any>>
        val options = controls.single { it["scope"] == "#/properties/script" }["options"] as Map<String, Any>
        options["scriptContext"] as Map<String, Any>
    }

    @Suppress("UNCHECKED_CAST")
    private val reportedBindings: List<Map<String, String>> = reportedContext["bindings"] as List<Map<String, String>>

    private val reportedDeclarations: String = reportedContext["declarations"] as String

    @Test
    fun `the node reports the names it binds for the row and the flow variables`() {
        val names = reportedBindings.map { it.getValue("name") }

        assertEquals(
            expected = listOf(KotlinScriptNodeModel.ROW_BINDING, KotlinScriptNodeModel.FLOW_BINDING),
            actual = names
        )
        assertEquals(expected = "kotlin", actual = reportedContext["language"])
    }

    @Test
    fun `every reported name resolves in a running script`() {
        reportedBindings.map { it.getValue("name") }.forEach { name ->
            val result = runScript(script = "$name.toString()")

            assertTrue(actual = result is String, message = "binding '$name' did not resolve")
        }
    }

    @Test
    fun `a name that is not reported does not resolve in a running script`() {
        assertFailsWith<NodeRuntimeException> { runScript(script = "unreportedBinding.toString()") }
    }

    @Test
    fun `every reported binding type is a standard library type or declared in the reported declarations`() {
        val stdlibTypes = setOf("Map", "List", "Set", "String", "Int", "Long", "Double", "Boolean", "Any")

        reportedBindings.map { it.getValue("type") }.forEach { type ->
            val typeName = type.substringBefore(delimiter = "<")
            val declared = Regex("""\b(interface|class|object)\s+$typeName\b""").containsMatchIn(reportedDeclarations)
            assertTrue(actual = typeName in stdlibTypes || declared, message = "type '$type' is not resolvable")
        }
    }

    @Test
    fun `reported declarations equal the shipped resource and the repository source without the package line`() {
        val sourceFile = File("src/main/kotlin/org/projectcontinuum/feature/base/analytics/node/ScriptFlowVariables.kt")
        val repositorySource = sourceFile.readText()
        val shippedSource = checkNotNull(
            ScriptContextReport::class.java.classLoader.getResourceAsStream(ScriptContextReport.RESOURCE_PATH)
        ).use { it.readBytes().toString(charset = Charsets.UTF_8) }

        assertEquals(expected = repositorySource, actual = shippedSource)
        assertEquals(
            expected = withoutPackageLine(source = repositorySource),
            actual = reportedDeclarations
        )
    }

    @Test
    fun `the runtime flow variables implement the reported interface`() {
        assertTrue(actual = ExecutionContextFlowVariables::class.isSubclassOf(base = ScriptFlowVariables::class))
    }

    @Test
    fun `the reported interface has no public property`() {
        val publicProperties = ScriptFlowVariables::class.declaredMemberProperties
            .filter { it.visibility == KVisibility.PUBLIC }
            .map { it.name }

        assertEquals(expected = emptyList(), actual = publicProperties)
    }

    private fun withoutPackageLine(source: String): String =
        source.lines().filterNot { it.startsWith(prefix = "package ") }.joinToString(separator = "\n").trimStart('\n')

    private fun runScript(script: String): Any? {
        val reader: NodeInputReader = mock()
        val outputWriter: NodeOutputWriter = mock()
        val portWriter: NodeOutputWriter.OutputPortWriter = mock()
        whenever(reader.read()).thenReturn(mapOf("a" to 1)).thenReturn(null)
        whenever(outputWriter.createOutputPortWriter("data")).thenReturn(portWriter)

        nodeModel.execute(
            properties = mapOf("script" to script),
            inputs = mapOf("data" to reader),
            nodeOutputWriter = outputWriter,
            nodeProgressCallback = mock(),
            executionContext = ExecutionContext()
        )

        val rowCaptor = argumentCaptor<Map<String, Any>>()
        verify(portWriter).write(any(), rowCaptor.capture())
        return rowCaptor.firstValue["script_result"]
    }
}
