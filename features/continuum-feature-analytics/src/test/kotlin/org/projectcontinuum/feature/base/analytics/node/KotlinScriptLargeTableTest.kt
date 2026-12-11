package org.projectcontinuum.feature.base.analytics.node

import org.projectcontinuum.core.commons.context.ExecutionContext
import org.projectcontinuum.core.commons.utils.NodeInputReader
import org.projectcontinuum.core.commons.utils.NodeOutputWriter
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.assertEquals

/**
 * Guards the memory behaviour of the Kotlin Script node: a table of tens of thousands of rows must run inside the
 * default test heap because the script is compiled once instead of once per row.
 */
class KotlinScriptLargeTableTest {

    @Test
    fun `twenty thousand rows run in the default heap with correct per-row results`() {
        // Given an input that produces ROW_COUNT distinct rows and an output that records what it receives
        val rowCount = 20_000
        var nextRow = 0
        val reader: NodeInputReader = mock()
        whenever(reader.read()).thenAnswer {
            if (nextRow < rowCount) mapOf("message" to "m${nextRow++}") else null
        }
        var writtenRows = 0
        var mismatches = 0
        val portWriter: NodeOutputWriter.OutputPortWriter = mock()
        doAnswer { invocation ->
            val rowIndex = invocation.getArgument<Long>(0)
            val row = invocation.getArgument<Map<String, Any?>>(1)
            // Each result must be derived from that row's own message, never from an earlier row
            if (row["script_result"] != "m${rowIndex}_x") mismatches++
            writtenRows++
        }.whenever(portWriter).write(any(), any())
        val outputWriter: NodeOutputWriter = mock()
        whenever(outputWriter.createOutputPortWriter(portId = "data")).thenReturn(portWriter)

        // When the node runs the script over every row
        KotlinScriptNodeModel(objectMapper = jacksonObjectMapper()).execute(
            properties = mapOf("script" to "row[\"message\"].toString() + \"_x\""),
            inputs = mapOf("data" to reader),
            nodeOutputWriter = outputWriter,
            nodeProgressCallback = mock(),
            executionContext = ExecutionContext()
        )

        // Then every row was written and none carried a stale value
        assertEquals(expected = rowCount, actual = writtenRows)
        assertEquals(expected = 0, actual = mismatches)
    }
}
