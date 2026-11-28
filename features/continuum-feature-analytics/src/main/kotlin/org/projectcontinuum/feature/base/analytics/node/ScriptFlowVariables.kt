package org.projectcontinuum.feature.base.analytics.node

/**
 * The `flow` object of a Kotlin script: reads the flow variables of the workflow and sets or updates this node's own.
 * A value set by one row is visible to the next row and, after the node finishes, to all downstream nodes.
 *
 * This file is shipped verbatim (minus its package line) to the workbench so the script editor can offer completion,
 * hover and diagnostics for `flow`. Keep it free of imports and of anything but the API a script can use.
 */
interface ScriptFlowVariables {

  /** Returns the current value of flow variable [name], or null when it is not set. */
  fun get(name: String): Any?

  /** Sets or updates flow variable [name] for downstream nodes. [value] must not be null. */
  fun set(name: String, value: Any?)

  /** All flow variables visible to the script: inherited ones overridden by those set by this node. */
  fun all(): Map<String, Any>
}
