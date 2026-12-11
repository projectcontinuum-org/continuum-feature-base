package org.projectcontinuum.feature.base.analytics.node

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.mock
import org.projectcontinuum.core.commons.context.ExecutionContext
import org.projectcontinuum.core.commons.utils.NodeInputReader
import org.projectcontinuum.core.commons.utils.NodeOutputWriter
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.nio.file.Path
import kotlin.test.assertEquals

/**
 * Runs the Kotlin Script node against the real parquet writer and reader (not mocks), because the writer rejects
 * null cells and only a real round trip shows what a script without a value actually produces.
 */
class KotlinScriptRealWriterTest {

    @TempDir
    lateinit var tempDir: Path

    /** Writes [rows] as the node's input table and returns the reader the node will consume. */
    private fun inputReaderFor(rows: List<Map<String, Any>>): NodeInputReader {
        val inputDirectory = tempDir.resolve("in").also { it.toFile().mkdirs() }
        val inputWriter = NodeOutputWriter(outputDirectoryPath = inputDirectory)
        inputWriter.createOutputPortWriter(portId = "data").use { portWriter ->
            rows.forEachIndexed { index, row -> portWriter.write(rowNumber = index.toLong(), row = row) }
        }
        return NodeInputReader(inputFilePath = inputDirectory.resolve("output.data.parquet"))
    }

    /** Runs [script] over [rows] and returns the rows read back from the node's real output file. */
    private fun runNode(script: String, rows: List<Map<String, Any>>): List<Map<String, Any>> {
        val outputDirectory = tempDir.resolve("out").also { it.toFile().mkdirs() }
        KotlinScriptNodeModel(objectMapper = jacksonObjectMapper()).execute(
            properties = mapOf("script" to script),
            inputs = mapOf("data" to inputReaderFor(rows = rows)),
            nodeOutputWriter = NodeOutputWriter(outputDirectoryPath = outputDirectory),
            nodeProgressCallback = mock(),
            executionContext = ExecutionContext()
        )
        return NodeInputReader(inputFilePath = outputDirectory.resolve("output.data.parquet")).use { reader ->
            generateSequence { reader.read() }.toList()
        }
    }

    @Test
    fun `a script that returns no value writes an empty result cell and does not fail`() {
        // Given two rows and a script that ends in a declaration, so it has no value
        val rows = listOf(mapOf("id" to 1), mapOf("id" to 2))

        // When the node runs with the real writer
        val output = runNode(script = "val unused = 1", rows = rows)

        // Then every row is written with an empty script_result and its original columns
        assertEquals(expected = listOf(1, 2), actual = output.map { it["id"] })
        assertEquals(expected = listOf("", ""), actual = output.map { it["script_result"] })
    }

    @Test
    fun `a script that reads a missing column writes an empty result cell`() {
        val output = runNode(script = "row[\"missing\"]", rows = listOf(mapOf("id" to 1)))

        assertEquals(expected = listOf(""), actual = output.map { it["script_result"] })
    }

    @Test
    fun `a script with a value is written unchanged`() {
        val output = runNode(script = "(row[\"id\"] as Int) * 2", rows = listOf(mapOf("id" to 4)))

        assertEquals(expected = listOf(8), actual = output.map { it["script_result"] })
    }
}
