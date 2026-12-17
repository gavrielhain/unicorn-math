package com.unicornmath.app.game

import androidx.compose.ui.graphics.Color
import com.unicornmath.app.art.Area
import com.unicornmath.app.art.UnicornLook

enum class ShopCat(val title: String, val emoji: String) {
    FOOD("אוכל ופינוקים", "🍎"),
    HAT("כתרים וכובעים", "👑"),
    GLASSES("משקפיים", "🕶️"),
    NECK("שרשראות", "📿"),
    SADDLE("אוכפים", "🎀"),
    WINGS("כנפיים", "🪽"),
    MANE("צבעי רעמה", "🌈"),
    HORN("צבעי קרן", "✨"),
    DECOR("קישוטים לבית", "🏡"),
    AREA("מקומות חדשים", "🗺️"),
}

/** Something to buy with magic stars. [value] is the accessory kind, decor id or area name. */
data class ShopItem(val id: String, val cat: ShopCat, val name: String, val price: Int, val value: String = "", val colors: List<Long> = emptyList(), val happiness: Int = 0)

/** The unicorn's mood: it slowly gets hungry (never below 10) and is happy again after a treat. */
object Pet {
    private const val HOURS_PER_HEART = 6L
    fun happiness(s: GameState, now: Long): Int {
        val since = if (s.lastFedAt == 0L) 0L else (now - s.lastFedAt).coerceAtLeast(0)
        val drop = (since / (HOURS_PER_HEART * 3_600_000L)).toInt() * 10
        return (s.happiness - drop).coerceIn(10, 100)
    }
}

object Catalog {
    val items = listOf(
        ShopItem("food_apple", ShopCat.FOOD, "תפוח פריך", 5, "apple", happiness = 10),
        ShopItem("food_carrot", ShopCat.FOOD, "גזר מתוק", 5, "carrot", happiness = 10),
        ShopItem("food_cupcake", ShopCat.FOOD, "קאפקייק ורוד", 10, "cupcake", happiness = 20),
        ShopItem("food_cookie", ShopCat.FOOD, "עוגיית כוכב", 12, "cookie", happiness = 22),
        ShopItem("food_candy", ShopCat.FOOD, "סוכריית קשת", 15, "candy", happiness = 28),
        ShopItem("food_cake", ShopCat.FOOD, "עוגת קסמים", 25, "cake", happiness = 45),

        ShopItem("hat_bow", ShopCat.HAT, "פפיון ורוד", 30, "bow"),
        ShopItem("hat_party", ShopCat.HAT, "כובע מסיבה", 35, "party"),
        ShopItem("hat_flowers", ShopCat.HAT, "זר פרחים", 40, "flowers"),
        ShopItem("hat_crown", ShopCat.HAT, "כתר זהב", 80, "crown"),
        ShopItem("hat_tiara", ShopCat.HAT, "נזר קריסטל", 120, "tiara"),

        ShopItem("gl_round", ShopCat.GLASSES, "משקפיים עגולים", 30, "round"),
        ShopItem("gl_heart", ShopCat.GLASSES, "משקפי לב", 40, "heart"),
        ShopItem("gl_star", ShopCat.GLASSES, "משקפי כוכב", 45, "star"),

        ShopItem("neck_bell", ShopCat.NECK, "פעמון זהב", 25, "bell"),
        ShopItem("neck_beads", ShopCat.NECK, "שרשרת חרוזים", 30, "beads"),
        ShopItem("neck_pearls", ShopCat.NECK, "שרשרת פנינים", 60, "pearls"),

        ShopItem("saddle_pink", ShopCat.SADDLE, "אוכף ורוד", 50, "pink"),
        ShopItem("saddle_star", ShopCat.SADDLE, "אוכף כוכבים", 70, "star"),
        ShopItem("saddle_gold", ShopCat.SADDLE, "אוכף מלכותי", 100, "gold"),

        ShopItem("wings_cloud", ShopCat.WINGS, "כנפי ענן", 250, "wings"),

        ShopItem("mane_mine", ShopCat.MANE, "הרעמה שלי", 0),
        ShopItem("mane_rainbow", ShopCat.MANE, "קשת בענן", 60, colors = listOf(0xFFFF8A9A, 0xFFFFB48F, 0xFFFFE27A, 0xFF8EE08A, 0xFF8FD3FF, 0xFFB79CFF)),
        ShopItem("mane_sunset", ShopCat.MANE, "שקיעה", 50, colors = listOf(0xFFFF8A9A, 0xFFFFB48F, 0xFFFFD54F)),
        ShopItem("mane_ocean", ShopCat.MANE, "אוקיינוס", 50, colors = listOf(0xFF5EC8F0, 0xFF7FE3C4, 0xFF8FD3FF)),
        ShopItem("mane_candy", ShopCat.MANE, "צמר גפן מתוק", 50, colors = listOf(0xFFFF8FC7, 0xFFFFFFFF, 0xFFFFC2E0)),
        ShopItem("mane_galaxy", ShopCat.MANE, "גלקסיה", 80, colors = listOf(0xFF6E5BD6, 0xFF3B2A7A, 0xFFFF8FC7, 0xFF8FD3FF)),

        ShopItem("horn_mine", ShopCat.HORN, "הקרן שלי", 0),
        ShopItem("horn_gold", ShopCat.HORN, "זהב נוצץ", 25, colors = listOf(0xFFFFB300)),
        ShopItem("horn_pink", ShopCat.HORN, "ורוד", 30, colors = listOf(0xFFFF8FC7)),
        ShopItem("horn_ice", ShopCat.HORN, "קרח כחלחל", 30, colors = listOf(0xFFA8E6FF)),
        ShopItem("horn_mint", ShopCat.HORN, "מנטה", 30, colors = listOf(0xFF7FE3C4)),
        ShopItem("horn_purple", ShopCat.HORN, "סגול", 30, colors = listOf(0xFFB79CFF)),

        ShopItem("decor_flowers", ShopCat.DECOR, "ערוגת פרחים", 40, "flowers"),
        ShopItem("decor_table", ShopCat.DECOR, "שולחן עוגות", 50, "table"),
        ShopItem("decor_lanterns", ShopCat.DECOR, "פנסי קסם", 60, "lanterns"),
        ShopItem("decor_swing", ShopCat.DECOR, "נדנדה", 70, "swing"),
        ShopItem("decor_bed", ShopCat.DECOR, "מיטת ענן", 80, "bed"),
        ShopItem("decor_fountain", ShopCat.DECOR, "מזרקה", 90, "fountain"),
        ShopItem("decor_mushroom", ShopCat.DECOR, "בית פטרייה", 100, "mushroom"),
        ShopItem("decor_tree", ShopCat.DECOR, "עץ קריסטל", 120, "tree"),

        ShopItem("area_clouds", ShopCat.AREA, "ממלכת העננים", 300, "CLOUDS"),
        ShopItem("area_beach", ShopCat.AREA, "חוף הקשת", 350, "BEACH"),
        ShopItem("area_crystal", ShopCat.AREA, "מערת הקריסטלים", 450, "CRYSTAL"),
    )

    fun byId(id: String) = items.firstOrNull { it.id == id }

    /** Free items that mean "my own colors" (equipping them removes the bought colors). */
    fun isDefault(item: ShopItem) = item.price == 0 && item.cat != ShopCat.FOOD

    fun owns(s: GameState, item: ShopItem) = isDefault(item) || item.id in s.owned

    fun isEquipped(s: GameState, item: ShopItem): Boolean {
        val slot = slot(item.cat) ?: return item.cat == ShopCat.AREA && s.area == item.value
        return if (isDefault(item)) slot !in s.equipped else s.equipped[slot] == item.id
    }

    /** Buys an item (food is eaten right away). Returns null if there are not enough stars. */
    fun buy(s: GameState, item: ShopItem, now: Long): GameState? {
        if (s.stars < item.price) return null
        if (item.cat == ShopCat.FOOD) return feed(s.copy(stars = s.stars - item.price), item, now)
        if (owns(s, item)) return s
        val bought = s.copy(stars = s.stars - item.price, owned = s.owned + item.id)
        return equip(bought, item)
    }

    /** Wears an accessory / moves to an area. Decorations are always shown once owned. */
    fun equip(s: GameState, item: ShopItem): GameState {
        if (!owns(s, item)) return s
        if (item.cat == ShopCat.AREA) return s.copy(area = item.value)
        val slot = slot(item.cat) ?: return s
        return if (isDefault(item)) s.copy(equipped = s.equipped - slot) else s.copy(equipped = s.equipped + (slot to item.id))
    }

    fun unequip(s: GameState, item: ShopItem): GameState {
        if (item.cat == ShopCat.AREA) return s.copy(area = "MEADOW")
        val slot = slot(item.cat) ?: return s
        return if (s.equipped[slot] == item.id) s.copy(equipped = s.equipped - slot) else s
    }

    fun feed(s: GameState, item: ShopItem, now: Long): GameState =
        s.copy(happiness = (Pet.happiness(s, now) + item.happiness).coerceAtMost(100), lastFedAt = now)

    /** The look with one item tried on (for the shop preview). */
    fun tryOn(s: GameState, item: ShopItem): UnicornLook {
        val slot = slot(item.cat) ?: return lookOf(s)
        val eq = if (isDefault(item)) s.equipped - slot else s.equipped + (slot to item.id)
        return lookOf(s.copy(equipped = eq))
    }

    /** Slot an accessory category is worn in (one item per slot). */
    fun slot(cat: ShopCat): String? = when (cat) {
        ShopCat.HAT -> "hat"; ShopCat.GLASSES -> "glasses"; ShopCat.NECK -> "neck"
        ShopCat.SADDLE -> "saddle"; ShopCat.WINGS -> "wings"; ShopCat.MANE -> "mane"; ShopCat.HORN -> "horn"
        else -> null
    }

    fun ownedDecor(s: GameState): List<String> = items.filter { it.cat == ShopCat.DECOR && it.id in s.owned }.map { it.value }

    fun area(s: GameState): Area = runCatching { Area.valueOf(s.area) }.getOrDefault(Area.MEADOW)

    /** How the unicorn looks with its profile colors, growth stage and equipped items. */
    fun lookOf(s: GameState): UnicornLook {
        val p = s.profile
        fun eq(slot: String) = s.equipped[slot]?.let { byId(it) }
        val mane = eq("mane")?.colors ?: p.mane
        val horn = eq("horn")?.colors?.firstOrNull() ?: p.horn
        return UnicornLook(
            body = Color(p.body),
            mane = mane.map { Color(it) },
            horn = Color(horn),
            stage = Learning.stageFor(s.totalStars),
            hat = eq("hat")?.value,
            glasses = eq("glasses")?.value,
            neck = eq("neck")?.value,
            saddle = eq("saddle")?.value,
            wings = eq("wings") != null,
        )
    }
}
