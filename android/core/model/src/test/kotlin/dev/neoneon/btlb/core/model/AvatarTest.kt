package dev.neoneon.btlb.core.model

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class AvatarTest {

    @Test
    fun theIdsAreTheImageNamesOfIos() {
        assertEquals("avatar-cat", Avatar.CAT.id)
        assertEquals("avatar-turtle", Avatar.TURTLE.id)
        assertEquals(12, Avatar.entries.size)
    }

    @Test
    fun storedIdsAreReadBack() {
        Avatar.entries.forEach { assertEquals(it, Avatar.fromId(it.id)) }
    }

    @Test
    fun anUnknownOrMissingIdIsTheCatAsOnIos() {
        assertEquals(Avatar.CAT, Avatar.fromId(null))
        assertEquals(Avatar.CAT, Avatar.fromId("avatar-chick"))
    }

    @Test
    fun randomAvatarsComeFromAllOfThem() {
        val random = Random(42)
        val picked = (1..500).map { Avatar.random(random) }.toSet()

        assertEquals(Avatar.entries.toSet(), picked)
    }
}
