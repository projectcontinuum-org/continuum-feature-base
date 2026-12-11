package org.projectcontinuum.feature.base.analytics.node

import kotlin.reflect.KClass
import kotlin.script.experimental.api.CompiledScript
import kotlin.script.experimental.api.KotlinType
import kotlin.script.experimental.api.ResultValue
import kotlin.script.experimental.api.ResultWithDiagnostics
import kotlin.script.experimental.api.ScriptCompilationConfiguration
import kotlin.script.experimental.api.ScriptDiagnostic
import kotlin.script.experimental.api.ScriptEvaluationConfiguration
import kotlin.script.experimental.api.providedProperties
import kotlin.script.experimental.host.toScriptSource
import kotlin.script.experimental.jvm.dependenciesFromCurrentContext
import kotlin.script.experimental.jvm.jvm
import kotlin.script.experimental.jvmhost.BasicJvmScriptingHost

/**
 * Compiles a user's Kotlin script once and evaluates the compiled form for every row.
 *
 * Compiling per row would load a new script class for each row and keep all of them alive, which exhausts the heap
 * on larger tables; compiling once keeps memory flat and is far faster. The row and the flow variables are handed
 * to the script as the typed properties `row` ([ScriptRow]) and `flow` ([ScriptFlowVariables]) instead of through
 * untyped bindings, so no per-row state is retained by the compiled script.
 *
 * Compilation is lazy: it happens on the first [evaluate] call, so a script that cannot compile fails on the first
 * row (and a table with no rows compiles nothing). Not thread safe; one instance serves one node execution.
 *
 * @param scriptText the Kotlin source of the user's script; its last expression is the result
 */
class KotlinRowScript(private val scriptText: String) {

  /** The scripting host that performs both the compilation and the evaluation. */
  private val host = BasicJvmScriptingHost()

  /**
   * The compiled script, created on first use and then reused for every row. The scripting host would otherwise
   * define a fresh class in a fresh class loader on every evaluation (slow, and it piles up metaspace); wrapping
   * the compiled script so that its class is loaded exactly once avoids that.
   */
  private var compiledScript: CompiledScript? = null

  /**
   * Runs the script for one row.
   *
   * @param row the current input row, bound to `row`
   * @param flow the flow variables of the run, bound to `flow`
   * @return the value of the script's last expression, or null when the script produced no value
   * @throws IllegalStateException when the script does not compile or throws while running
   */
  fun evaluate(row: ScriptRow, flow: ScriptFlowVariables): Any? {
    // Hand this row's values to the already compiled script as its provided properties
    val evaluationConfiguration = ScriptEvaluationConfiguration {
      providedProperties(ROW_PROPERTY to row, FLOW_PROPERTY to flow)
    }

    // Evaluate; the host reports failures as diagnostics rather than throwing
    val evaluation = host.runInCoroutineContext {
      host.evaluator(prepareScript(evaluationConfiguration), evaluationConfiguration)
    }
    val returnValue = when (evaluation) {
      is ResultWithDiagnostics.Failure -> throw IllegalStateException(describe(evaluation.reports))
      is ResultWithDiagnostics.Success -> evaluation.value.returnValue
    }

    // Translate the script's outcome: a thrown exception fails the row, no value (Unit/Nothing) means null
    return when (returnValue) {
      is ResultValue.Error -> throw IllegalStateException(returnValue.error.message ?: returnValue.error.toString(), returnValue.error)
      is ResultValue.Value -> returnValue.value
      else -> null
    }
  }

  /** Returns the compiled script with its class already loaded, compiling and loading it on the first call. */
  private fun prepareScript(evaluationConfiguration: ScriptEvaluationConfiguration): CompiledScript {
    compiledScript?.let { return it }
    val compiled = compile()

    // Load the script class once; a failure to load is reported like any other script failure
    val loadedClass = host.runInCoroutineContext { compiled.getClass(evaluationConfiguration) }
    val scriptClass = when (loadedClass) {
      is ResultWithDiagnostics.Success -> loadedClass.value
      is ResultWithDiagnostics.Failure -> throw IllegalStateException(describe(loadedClass.reports))
    }

    // Serve the already loaded class on every later evaluation instead of loading it again
    val prepared = object : CompiledScript by compiled {
      override suspend fun getClass(
        scriptEvaluationConfiguration: ScriptEvaluationConfiguration?
      ): ResultWithDiagnostics<KClass<*>> = ResultWithDiagnostics.Success(value = scriptClass)
    }
    compiledScript = prepared
    return prepared
  }

  /** Compiles [scriptText] against the `row` and `flow` property types and the current classpath. */
  private fun compile(): CompiledScript {
    // Declare the properties the script may use and let it see everything the worker itself can see
    val compilationConfiguration = ScriptCompilationConfiguration {
      providedProperties(
        ROW_PROPERTY to KotlinType(kclass = ScriptRow::class),
        FLOW_PROPERTY to KotlinType(kclass = ScriptFlowVariables::class)
      )
      jvm {
        dependenciesFromCurrentContext(wholeClasspath = true)
      }
    }

    // Compile; syntax and type errors come back as diagnostics
    val compilation = host.runInCoroutineContext {
      host.compiler(scriptText.toScriptSource(), compilationConfiguration)
    }
    return when (compilation) {
      is ResultWithDiagnostics.Success -> compilation.value
      is ResultWithDiagnostics.Failure -> throw IllegalStateException(describe(compilation.reports))
    }
  }

  /** Builds one readable message from the error diagnostics (location included when known). */
  private fun describe(reports: List<ScriptDiagnostic>): String {
    val errors = reports.filter { it.severity >= ScriptDiagnostic.Severity.ERROR }
    return errors.ifEmpty { reports }.joinToString(separator = "; ") { diagnostic ->
      val location = diagnostic.location?.start?.let { " (${it.line}:${it.col})" } ?: ""
      diagnostic.message + location
    }
  }

  companion object {
    /** Name under which the current row is visible to the script. */
    const val ROW_PROPERTY = "row"

    /** Name under which the flow variables are visible to the script. */
    const val FLOW_PROPERTY = "flow"
  }
}
