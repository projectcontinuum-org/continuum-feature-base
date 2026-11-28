package org.projectcontinuum.feature.base.analytics.node

/**
 * Describes to the workbench what a Kotlin script can see, so its editor can offer completion, hover and diagnostics
 * without a hand-written copy of the API: the names and types of the bindings the script runs with, and the Kotlin
 * source of the declarations those types refer to.
 *
 * The declarations are the compiled [ScriptFlowVariables] source file, read from the classpath resource it is shipped
 * as. The workbench adds its own package line and rejects declarations that contain a `package` or an `import`, so
 * the package line is removed here and a file with an import fails fast.
 *
 * @param declarationsSource Kotlin source of the declarations, as shipped (with its package line).
 */
class ScriptContextReport(declarationsSource: String) {

  private val declarations: String = stripPackageLine(source = declarationsSource)

  /** The `scriptContext` option of the script control: `language`, `bindings` (name and type) and `declarations`. */
  fun toMap(): Map<String, Any> = mapOf(
    "language" to LANGUAGE,
    "bindings" to listOf(
      binding(name = KotlinScriptNodeModel.ROW_BINDING, type = KotlinScriptNodeModel.ROW_BINDING_TYPE),
      binding(name = KotlinScriptNodeModel.FLOW_BINDING, type = KotlinScriptNodeModel.FLOW_BINDING_TYPE)
    ),
    "declarations" to declarations
  )

  private fun binding(name: String, type: String): Map<String, String> = mapOf("name" to name, "type" to type)

  private fun stripPackageLine(source: String): String {
    val lines = source.lines()
    val importLine = lines.firstOrNull { it.trimStart().startsWith(prefix = "import ") }
    check(importLine == null) {
      "$RESOURCE_PATH must not contain imports (found '${importLine?.trim()}'): the workbench rejects them"
    }
    return lines
      .filterNot { it.trimStart().startsWith(prefix = "package ") }
      .joinToString(separator = "\n")
      .trimStart('\n')
  }

  companion object {
    const val LANGUAGE = "kotlin"

    /** Classpath location of the shipped [ScriptFlowVariables] source file. */
    const val RESOURCE_PATH = "script-context/ScriptFlowVariables.kt"

    /** Reads the shipped declarations from the classpath; a missing resource is an error, never an empty context. */
    fun fromClasspath(): ScriptContextReport {
      val stream = ScriptContextReport::class.java.classLoader.getResourceAsStream(RESOURCE_PATH)
        ?: error("Classpath resource $RESOURCE_PATH is missing: the Kotlin script context cannot be reported")
      val source = stream.use { it.readBytes().toString(charset = Charsets.UTF_8) }
      return ScriptContextReport(declarationsSource = source)
    }
  }
}
