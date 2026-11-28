package org.projectcontinuum.feature.base.analytics.node

import org.projectcontinuum.core.commons.context.ExecutionContext

/** The runtime [ScriptFlowVariables] of a Kotlin script run, backed by the node's [ExecutionContext]. */
class ExecutionContextFlowVariables(private val executionContext: ExecutionContext) : ScriptFlowVariables {

  override fun get(name: String): Any? =
    executionContext.getOutputFlowVariables()[name] ?: executionContext.getFlowVariable(name)

  override fun set(name: String, value: Any?) {
    requireNotNull(value) { "Flow variable '$name' cannot be set to null" }
    executionContext.setFlowVariable(name = name, value = value)
  }

  override fun all(): Map<String, Any> =
    executionContext.inputFlowVariables + executionContext.getOutputFlowVariables()
}
