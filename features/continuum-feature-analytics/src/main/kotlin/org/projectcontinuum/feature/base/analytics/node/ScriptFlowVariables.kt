package org.projectcontinuum.feature.base.analytics.node

import org.projectcontinuum.core.commons.context.ExecutionContext

/**
 * The `flow` object of a Kotlin script: reads the flow variables of the workflow and sets or updates this node's own.
 * A value set by one row is visible to the next row and, after the node finishes, to all downstream nodes.
 *
 * The workbench's Kotlin editor mirrors the public members of this class in a hidden prelude
 * (`language-server-extension/src/kotlin/KotlinScriptPrelude.ts` in the workbench repository). Adding, removing or
 * changing a public member means updating that prelude; `KotlinScriptBindingsContractTest` pins the current API.
 */
class ScriptFlowVariables(private val executionContext: ExecutionContext) {

  /** Returns the current value of flow variable [name], or null when it is not set. */
  fun get(name: String): Any? = executionContext.getOutputFlowVariables()[name] ?: executionContext.getFlowVariable(name)

  /** Sets or updates flow variable [name] for downstream nodes. [value] must not be null. */
  fun set(name: String, value: Any?) {
    requireNotNull(value) { "Flow variable '$name' cannot be set to null" }
    executionContext.setFlowVariable(name = name, value = value)
  }

  /** All flow variables visible to the script: inherited ones overridden by those set by this node. */
  fun all(): Map<String, Any> = executionContext.inputFlowVariables + executionContext.getOutputFlowVariables()
}
