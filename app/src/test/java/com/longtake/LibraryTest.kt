package com.longtake

import com.longtake.data.UserVideoEntity
import com.longtake.data.ranksWithNewRating
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryTest {
    private fun rated(id: String, rank: Double, note: String = "") = UserVideoEntity(id, rating = 3, rank = rank, note = note)

    private fun orderAfterAdding(tier: List<UserVideoEntity>): List<String> {
        val ranks = tier.associate { it.videoId to it.rank } + ranksWithNewRating("new", tier, 1000)
        return ranks.entries.sortedBy { it.value }.map { it.key }
    }

    @Test fun `new rating goes below notes and above the rest`() {
        assertEquals(listOf("a", "b", "new", "c", "d"),
            orderAfterAdding(listOf(rated("a", -9.0, "x"), rated("b", -8.0, "y"), rated("c", -7.0), rated("d", -6.0))))
    }

    @Test fun `works with only notes, no notes or nothing`() {
        assertEquals(listOf("a", "new"), orderAfterAdding(listOf(rated("a", 1.0, "x"))))
        assertEquals(listOf("new", "a"), orderAfterAdding(listOf(rated("a", -5000.0))))
        assertEquals(listOf("new"), orderAfterAdding(emptyList()))
    }

    @Test fun `renumbers when neighbours share a rank`() {
        assertEquals(listOf("a", "new", "b"), orderAfterAdding(listOf(rated("a", 2.0, "x"), rated("b", 2.0))))
    }
}
