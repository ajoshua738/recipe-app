package com.ajoshua.recipeexplorer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchQueryTest {

    @Test
    fun `blank queries become null`() {
        assertNull(normalizeQuery(""))
        assertNull(normalizeQuery("   \n\t "))
    }

    @Test
    fun `whitespace is trimmed and collapsed`() {
        assertEquals("butter chicken", normalizeQuery("  butter   chicken "))
    }

    @Test
    fun `queries are capped`() {
        assertEquals(MAX_QUERY_LENGTH, normalizeQuery("a".repeat(200))!!.length)
    }

    @Test
    fun `LIKE wildcards are escaped`() {
        assertEquals("100\\% \\_x\\\\", escapeLike("100% _x\\"))
    }
}
