package org.projectcontinuum.feature.base.analytics.node

import org.projectcontinuum.core.commons.context.ExecutionContext
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests for [KotlinRowScript]: compile once, evaluate per row with typed `row` and `flow`. */
class KotlinRowScriptTest {

    private fun rowOf(vararg columns: Pair<String, Any>) = ScriptRow(row = mapOf(*columns))

    private fun newFlow(context: ExecutionContext = ExecutionContext()) = ScriptFlowVariables(executionContext = context)

    @Test
    fun `each row is evaluated with its own values`() {
        // Given one script instance used for several rows
        val script = KotlinRowScript(scriptText = "row[\"message\"].toString() + \"_x\"")
        val flow = newFlow()

        // When it is evaluated for different rows
        val results = listOf("a", "b", "c").map { message ->
            script.evaluate(row = rowOf("message" to message), flow = flow)
        }

        // Then no row sees the values of the first one
        assertEquals(expected = listOf("a_x", "b_x", "c_x"), actual = results)
    }

    @Test
    fun `a conditional expression yields the branch for the row`() {
        val script = KotlinRowScript(scriptText = "if ((row[\"age\"] as Int) >= 18) \"adult\" else \"minor\"")
        val flow = newFlow()

        assertEquals(expected = "adult", actual = script.evaluate(row = rowOf("age" to 40), flow = flow))
        assertEquals(expected = "minor", actual = script.evaluate(row = rowOf("age" to 7), flow = flow))
    }

    @Test
    fun `a script without a value returns null`() {
        // A trailing declaration and a Unit-returning call both produce no value
        val declaration = KotlinRowScript(scriptText = "val unused = 1")
        val unitCall = KotlinRowScript(scriptText = "flow.set(\"k\", 1)")

        assertNull(actual = declaration.evaluate(row = rowOf("a" to 1), flow = newFlow()))
        assertNull(actual = unitCall.evaluate(row = rowOf("a" to 1), flow = newFlow()))
    }

    @Test
    fun `an explicit null result stays null`() {
        val script = KotlinRowScript(scriptText = "row[\"missing\"]")

        assertNull(actual = script.evaluate(row = rowOf("a" to 1), flow = newFlow()))
    }

    @Test
    fun `a flow variable set for one row is visible to the next row`() {
        // Given a script that counts rows through a flow variable
        val context = ExecutionContext()
        val flow = newFlow(context = context)
        val script = KotlinRowScript(
            scriptText = "val n = ((flow.get(\"n\") as? Int) ?: 0) + 1; flow.set(\"n\", n); n"
        )

        // When it runs for three rows
        val results = (1..3).map { script.evaluate(row = rowOf("i" to it), flow = flow) }

        // Then the counter carried over and the context holds the final value
        assertEquals(expected = listOf(1, 2, 3), actual = results)
        assertEquals(expected = mapOf("n" to 3), actual = context.getOutputFlowVariables())
    }

    @Test
    fun `a compile error is reported on the first evaluation`() {
        // Construction compiles nothing, so it must not fail
        val script = KotlinRowScript(scriptText = "invalid kotlin code !! @@")

        val failure = assertFailsWith<IllegalStateException> { script.evaluate(row = rowOf("a" to 1), flow = newFlow()) }

        assertTrue(actual = failure.message!!.isNotBlank())
    }

    @Test
    fun `a type error against the typed row is a compile error`() {
        // row is a Map<String, Any>, so calling an unknown member does not compile
        val script = KotlinRowScript(scriptText = "row.doesNotExist()")

        assertFailsWith<IllegalStateException> { script.evaluate(row = rowOf("a" to 1), flow = newFlow()) }
    }

    @Test
    fun `an exception thrown by the script is surfaced with its message`() {
        val script = KotlinRowScript(scriptText = "error(\"boom\")")

        val failure = assertFailsWith<IllegalStateException> { script.evaluate(row = rowOf("a" to 1), flow = newFlow()) }

        assertEquals(expected = "boom", actual = failure.message)
    }

    @Test
    fun `a runtime failure on one row does not break the compiled script for the next`() {
        // Given a script that only fails for one particular row
        val script = KotlinRowScript(scriptText = "(row[\"v\"] as Int) * 2")
        val flow = newFlow()

        // When a row with a wrong type fails
        assertFailsWith<IllegalStateException> { script.evaluate(row = rowOf("v" to "text"), flow = flow) }

        // Then a later valid row still evaluates
        assertEquals(expected = 4, actual = script.evaluate(row = rowOf("v" to 2), flow = flow))
    }
}
