package org.projectcontinuum.feature.base.analytics.node

import org.projectcontinuum.core.commons.exception.NodeRuntimeException

/**
 * Helpers for reading typed data from the untyped `Map<String, Any>` that node properties arrive as.
 *
 * Node properties are deserialised from JSON (or built by the workbench) into a `Map<String, Any?>`, so
 * every element is an untyped `Any?` at compile time. Reading a `List<Map<String, String>>` from that map
 * involves an unchecked generic cast that the compiler warns about. These helpers replace the unchecked
 * cast with a validated safe-cast that throws a structured [NodeRuntimeException] naming the mismatch,
 * instead of letting a bad value surface as a raw [ClassCastException] at runtime.
 */
internal object NodeProperties {

  /**
   * Reads a property as a `List<Map<String, String>>`, validating every element at runtime.
   *
   * This is used by nodes whose `propertiesSchema` declares an array of objects with string-valued
   * fields (for example the Column Splitter's `outputs` and the Column Join's `inputs`). The
   * deserialised value may be a `List<*>` whose elements are `Map<*, *>`; we check that each element
   * is a map whose keys and values are all strings, and return them as a `List<Map<String, String>>`.
   *
   * @param properties the node properties map (may be null if no properties were supplied).
   * @param key the property key to read.
   * @param isRetriable whether the thrown [NodeRuntimeException] should be retriable — matches the
   *   error policy of the calling node (the Column Splitter treats bad properties as non-retriable;
   *   the Column Join leaves the default retriable behaviour).
   * @param missingMessage the error message used when the property is absent or not a list.
   * @return the validated list of string-keyed, string-valued maps.
   * @throws NodeRuntimeException if the property is missing, not a list, or any element is not a
   *   `Map<String, String>`.
   */
  fun readStringListOfMaps(
    properties: Map<String, Any>?,
    key: String,
    isRetriable: Boolean = true,
    missingMessage: String = "$key is not provided",
  ): List<Map<String, String>> {
    // Step 1: fetch the raw value; a null properties map or missing key yields the "not provided" error.
    val raw = properties?.get(key)
      ?: throw NodeRuntimeException(
        isRetriable = isRetriable,
        workflowId = "",
        nodeId = "",
        message = missingMessage,
      )

    // Step 2: the value must be a List; a wrong top-level type (e.g. a String) is a type mismatch.
    if (raw !is List<*>) {
      throw NodeRuntimeException(
        isRetriable = isRetriable,
        workflowId = "",
        nodeId = "",
        message = "$key must be a list, got: ${raw::class.simpleName}",
      )
    }

    // Step 3: validate each element is a Map<String, String>. An element that is a Map but with
    // non-string keys or values, or not a Map at all, is a type mismatch named with the element index.
    val result = mutableListOf<Map<String, String>>()
    raw.forEachIndexed { index, element ->
      if (element !is Map<*, *>) {
        throw NodeRuntimeException(
          isRetriable = isRetriable,
          workflowId = "",
          nodeId = "",
          message = "$key element at index $index must be a map, got: ${element?.javaClass?.simpleName ?: "null"}",
        )
      }
      // Check that every key and value in the element map is a String.
      val stringMap = mutableMapOf<String, String>()
      for ((mapKey, mapValue) in element) {
        if (mapKey !is String || mapValue !is String) {
          throw NodeRuntimeException(
            isRetriable = isRetriable,
            workflowId = "",
            nodeId = "",
            message = "$key element at index $index must contain only string keys and values, " +
              "but found key of type ${mapKey?.javaClass?.simpleName ?: "null"} " +
              "and value of type ${mapValue?.javaClass?.simpleName ?: "null"}",
          )
        }
        stringMap[mapKey] = mapValue
      }
      result.add(stringMap)
    }

    return result
  }
}
