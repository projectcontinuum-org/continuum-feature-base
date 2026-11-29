package org.projectcontinuum.feature.base.analytics.node

import org.projectcontinuum.core.commons.context.ExecutionContext
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import kotlin.reflect.KVisibility
import kotlin.reflect.full.declaredMemberFunctions
import kotlin.reflect.full.declaredMemberProperties
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pins what the workbench's Kotlin editor assumes about a Kotlin script: the binding names and the public API of
 * [ScriptFlowVariables]. The editor declares both in a hidden prelude
 * (`language-server-extension/src/kotlin/KotlinScriptPrelude.ts` in the workbench repository); when this test has to
 * change, change that prelude to match.
 */
class KotlinScriptBindingsContractTest {

    @Test
    fun `scripts see the current row as row and the flow variables as flow`() {
        assertEquals(expected = "row", actual = KotlinScriptNodeModel.ROW_BINDING)
        assertEquals(expected = "flow", actual = KotlinScriptNodeModel.FLOW_BINDING)
    }

    @Test
    fun `flow variables expose exactly the members the editor prelude declares`() {
        val members = ScriptFlowVariables::class.declaredMemberFunctions
            .filter { it.visibility == KVisibility.PUBLIC }
            .map { function ->
                val parameters = function.parameters
                    .drop(n = 1)
                    .joinToString(separator = ", ") { "${it.name}: ${it.type}" }
                "${function.name}($parameters): ${function.returnType}"
            }
            .sorted()

        assertEquals(
            expected = listOf(
                "all(): kotlin.collections.Map<kotlin.String, kotlin.Any>",
                "get(name: kotlin.String): kotlin.Any?",
                "set(name: kotlin.String, value: kotlin.Any?): kotlin.Unit"
            ),
            actual = members
        )
    }

    @Test
    fun `flow variables expose no public properties`() {
        val publicProperties = ScriptFlowVariables::class.declaredMemberProperties
            .filter { it.visibility == KVisibility.PUBLIC }
            .map { it.name }

        assertEquals(expected = emptyList(), actual = publicProperties)
    }

    @Test
    fun `setting a flow variable to null is refused although the declared type allows null`() {
        val flow = ScriptFlowVariables(executionContext = mock<ExecutionContext>())

        val failure = assertFailsWith<IllegalArgumentException> { flow.set(name = "x", value = null) }

        assertEquals(expected = "Flow variable 'x' cannot be set to null", actual = failure.message)
    }
}
