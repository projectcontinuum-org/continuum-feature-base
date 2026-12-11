package org.projectcontinuum.feature.base.analytics.node

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A script row must behave exactly like the plain map of column values it wraps. */
class ScriptRowTest {

    @Test
    fun `reads delegate to the wrapped columns`() {
        // Given a row with two columns
        val row = ScriptRow(row = mapOf("name" to "Alice", "age" to 30))

        // Then lookups, size and key/value views mirror the wrapped map
        assertEquals(expected = "Alice", actual = row["name"])
        assertEquals(expected = 30, actual = row["age"])
        assertNull(actual = row["missing"])
        assertEquals(expected = 2, actual = row.size)
        assertEquals(expected = setOf("name", "age"), actual = row.keys)
        assertTrue(actual = row.containsKey(key = "name"))
        assertTrue(actual = row.containsValue(value = 30))
    }

    @Test
    fun `rows with the same columns are equal and share a hash code`() {
        // Given a script row and plain maps with the same and different content
        val columns = mapOf("id" to 1, "text" to "x")
        val row = ScriptRow(row = columns)

        // Then equality follows normal map equality, in both directions where defined
        assertEquals(expected = ScriptRow(row = mapOf("id" to 1, "text" to "x")), actual = row)
        assertEquals(expected = columns, actual = row as Map<String, Any>)
        assertEquals(expected = columns.hashCode(), actual = row.hashCode())
        assertNotEquals(illegal = ScriptRow(row = mapOf("id" to 2)), actual = row)
    }

    @Test
    fun `toString prints like the wrapped map`() {
        val row = ScriptRow(row = mapOf("a" to 1))

        assertEquals(expected = "{a=1}", actual = row.toString())
    }
}
