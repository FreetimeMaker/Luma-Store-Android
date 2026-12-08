package com.freetime.lumastore.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LumaStoreApiTest {
    @Test
    fun ratingValidationMatchesApi() {
        assertEquals("review", normalizedStoreReview(5, "  review  "))
        assertEquals("", normalizedStoreReview(1, null))
        assertEquals(
            2000,
            normalizedStoreReview(3, " " + "x".repeat(2000) + " ").length,
        )
        for (rating in listOf(0, 6)) {
            assertThrows(
                IllegalArgumentException::class.java,
            ) {
                normalizedStoreReview(rating, null)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            normalizedStoreReview(3, "x".repeat(2001))
        }
    }
}
