package org.projectcontinuum.feature.base.analytics.node

/**
 * The `row` object of a Kotlin script: a read-only view of the input row currently being processed, keyed by
 * column name.
 *
 * It is a dedicated public type (instead of a bare `Map<String, Any>`) because the script is compiled once against
 * this exact type and then evaluated for every row; the compiled code therefore needs a stable, named type for the
 * `row` property. Each row gets its own instance, so a script can never observe values of an earlier row.
 *
 * The workbench's Kotlin editor declares `row` as a `Map<String, Any>` in its hidden prelude
 * (`language-server-extension/src/kotlin/KotlinScriptPrelude.ts` in the workbench repository), which this type
 * satisfies; keep it a `Map<String, Any>`.
 *
 * @param row the column values of the current input row; it is not copied, so callers must not mutate it while the
 *   script runs
 */
class ScriptRow(private val row: Map<String, Any>) : Map<String, Any> by row {

  /** Two rows are equal when they hold the same columns and values, like any other map. */
  override fun equals(other: Any?): Boolean = row == other

  /** Consistent with [equals]: the hash code of the underlying column map. */
  override fun hashCode(): Int = row.hashCode()

  /** Prints like the underlying map so `"$row"` in a script stays readable when debugging. */
  override fun toString(): String = row.toString()
}
