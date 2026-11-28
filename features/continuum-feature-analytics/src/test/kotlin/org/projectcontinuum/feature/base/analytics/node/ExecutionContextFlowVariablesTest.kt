package org.projectcontinuum.feature.base.analytics.node

import org.junit.jupiter.api.Test
import org.projectcontinuum.core.commons.context.ExecutionContext
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ExecutionContextFlowVariablesTest {

    private val context = ExecutionContext(inputFlowVariables = mapOf("a" to "inherited", "b" to 1))
    private val flow = ExecutionContextFlowVariables(executionContext = context)

    @Test
    fun `get returns an inherited variable and null for an unknown one`() {
        assertEquals(expected = "inherited", actual = flow.get(name = "a"))
        assertNull(actual = flow.get(name = "missing"))
    }

    @Test
    fun `get prefers the value this node set over the inherited one`() {
        flow.set(name = "a", value = "own")

        assertEquals(expected = "own", actual = flow.get(name = "a"))
    }

    @Test
    fun `set records the variable in the execution context`() {
        flow.set(name = "c", value = 3)

        assertEquals(expected = mapOf("c" to 3), actual = context.getOutputFlowVariables())
    }

    @Test
    fun `setting a flow variable to null is refused although the declared type allows null`() {
        val failure = assertFailsWith<IllegalArgumentException> { flow.set(name = "x", value = null) }

        assertEquals(expected = "Flow variable 'x' cannot be set to null", actual = failure.message)
    }

    @Test
    fun `all merges inherited variables with the own ones and the own ones win`() {
        flow.set(name = "a", value = "own")
        flow.set(name = "c", value = 3)

        assertEquals(expected = mapOf("a" to "own", "b" to 1, "c" to 3), actual = flow.all())
    }
}
