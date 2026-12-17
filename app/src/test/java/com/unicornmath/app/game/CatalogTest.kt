package com.unicornmath.app.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    private val now = 1_800_000_000_000L
    private fun item(id: String) = Catalog.byId(id)!!

    @Test fun buyingNeedsEnoughStars() {
        assertNull(Catalog.buy(GameState(stars = 10), item("hat_crown"), now))
        val s = Catalog.buy(GameState(stars = 100), item("hat_crown"), now)!!
        assertEquals(20, s.stars)
        assertTrue("hat_crown" in s.owned)
        assertEquals("hat_crown", s.equipped["hat"])
        assertEquals("crown", Catalog.lookOf(s).hat)
    }

    @Test fun buyingTwiceDoesNotChargeAgain() {
        val s = Catalog.buy(GameState(stars = 100), item("hat_bow"), now)!!
        assertEquals(s.stars, Catalog.buy(s, item("hat_bow"), now)!!.stars)
    }

    @Test fun foodIsEatenAndRaisesHappiness() {
        val s = Catalog.buy(GameState(stars = 30, happiness = 50, lastFedAt = now), item("food_cake"), now)!!
        assertEquals(5, s.stars)
        assertEquals(95, s.happiness)
        assertFalse("food_cake" in s.owned)
    }

    @Test fun defaultColorsRemoveBoughtColors() {
        var s = Catalog.buy(GameState(stars = 100), item("mane_rainbow"), now)!!
        assertEquals(6, Catalog.lookOf(s).mane.size)
        s = Catalog.equip(s, item("mane_mine"))
        assertEquals(s.profile.mane.size, Catalog.lookOf(s).mane.size)
        assertTrue(Catalog.isEquipped(s, item("mane_mine")))
    }

    @Test fun areasAndUnequip() {
        var s = Catalog.buy(GameState(stars = 400), item("area_clouds"), now)!!
        assertEquals("CLOUDS", s.area)
        s = Catalog.unequip(s, item("area_clouds"))
        assertEquals("MEADOW", s.area)
        assertNotNull(Catalog.byId("decor_fountain"))
    }

    @Test fun happinessDropsSlowlyButNotBelowTen() {
        val s = GameState(happiness = 80, lastFedAt = now)
        assertEquals(80, Pet.happiness(s, now + 3_600_000L))
        assertEquals(70, Pet.happiness(s, now + 7 * 3_600_000L))
        assertEquals(10, Pet.happiness(s, now + 1000 * 3_600_000L))
    }

    @Test fun everyItemHasAUniqueId() {
        assertEquals(Catalog.items.size, Catalog.items.map { it.id }.toSet().size)
    }
}
