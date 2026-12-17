package com.unicornmath.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unicornmath.app.art.Area
import com.unicornmath.app.art.UnicornPose
import com.unicornmath.app.art.drawDecorItem
import com.unicornmath.app.art.drawFood
import com.unicornmath.app.art.drawHome
import com.unicornmath.app.art.drawItem
import com.unicornmath.app.art.drawUnicorn
import com.unicornmath.app.game.Catalog
import com.unicornmath.app.game.GameState
import com.unicornmath.app.game.ShopCat
import com.unicornmath.app.game.ShopItem
import com.unicornmath.app.learn.Food
import com.unicornmath.app.learn.Item
import com.unicornmath.app.ui.theme.Magic

/** The magic shop: buy treats, accessories, colors, decorations and new places with stars. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopScreen(s: GameState, onEdit: ((GameState) -> GameState) -> Unit, onBack: () -> Unit, startCat: ShopCat = ShopCat.FOOD) {
    var cat by remember { mutableStateOf(startCat) }
    var selected by remember { mutableStateOf<ShopItem?>(null) }
    var bubble by remember { mutableStateOf("מה נקנה היום? ✨") }
    var confettiAt by remember { mutableFloatStateOf(-100f) }
    val actions = remember { UnicornActions() }
    val t = rememberTime()
    val sel = selected?.takeIf { it.cat == cat }
    val look = if (sel != null) Catalog.tryOn(s, sel) else Catalog.lookOf(s)
    val area = if (sel?.cat == ShopCat.AREA) Area.valueOf(sel.value) else Catalog.area(s)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFFF0F8), Color(0xFFF3ECFF))))) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            ScreenHeader("החנות הקסומה 🛍️", onBack) { StarPill(s.stars) }
            // Preview of the unicorn at home, wearing what is selected.
            Box(
                Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .height(210.dp)
                    .shadow(6.dp, RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp)),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    clipRect { drawHome(area, false, t) }
                }
                UnicornView(look, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(180.dp), happy = 0.7f, actions = actions)
                SpeechBubble(bubble, Modifier.align(Alignment.TopStart).padding(10.dp))
            }
            // Categories.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (c in ShopCat.entries) {
                    val on = c == cat
                    Text(
                        "${c.emoji} ${c.title}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) Color.White else Magic.Ink,
                        modifier = Modifier
                            .background(if (on) Magic.Purple else Color.White, RoundedCornerShape(50))
                            .border(2.dp, if (on) Magic.Purple else Magic.Lavender, RoundedCornerShape(50))
                            .clickable { Sfx.tap(); cat = c; selected = null }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            FlowRow(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3,
            ) {
                for (item in Catalog.items.filter { it.cat == cat }) {
                    ItemCard(s, item, item == sel, t, Modifier.weight(1f)) { Sfx.pop(); selected = item }
                }
                Spacer(Modifier.height(8.dp).fillMaxWidth())
            }
            sel?.let { item -> ActionBar(s, item) { kind ->
                val now = System.currentTimeMillis()
                when (kind) {
                    Action.BUY -> {
                        val ns = Catalog.buy(s, item, now)
                        if (ns != null) {
                            onEdit { cur -> Catalog.buy(cur, item, now) ?: cur }
                            if (item.cat == ShopCat.FOOD) {
                                actions.eat(); Sfx.chew(); bubble = listOf("יאמי! תודה! 💖", "טעים טעים! 😋", "איזה פינוק! 🥰").random()
                            } else {
                                Sfx.fanfare(); confettiAt = t; actions.hop(); bubble = "וואו! תודה! אני כל כך יפה! 🦄"
                            }
                        }
                    }
                    Action.EQUIP -> { onEdit { Catalog.equip(it, item) }; actions.hop(); Sfx.giggle(); bubble = "איך אני נראית? 😍" }
                    Action.REMOVE -> { onEdit { Catalog.unequip(it, item) }; Sfx.pop() }
                }
            } }
        }
        Confetti(confettiAt, confettiAt, t)
    }
}

private enum class Action { BUY, EQUIP, REMOVE }

@Composable
private fun ActionBar(s: GameState, item: ShopItem, onAction: (Action) -> Unit) {
    val owned = Catalog.owns(s, item)
    val worn = Catalog.isEquipped(s, item)
    MagicCard(Modifier.padding(12.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.name, style = MaterialTheme.typography.titleLarge, color = Magic.Ink, modifier = Modifier.weight(1f))
            when {
                item.cat == ShopCat.FOOD ->
                    if (s.stars >= item.price) MagicButton("להאכיל ${item.price} ⭐", color = Magic.HotPink, height = 56.dp, fontSize = 20) { onAction(Action.BUY) }
                    else NeedMore(item.price - s.stars)
                !owned -> if (s.stars >= item.price) MagicButton("לקנות ${item.price} ⭐", color = Magic.HotPink, height = 56.dp, fontSize = 20) { onAction(Action.BUY) }
                    else NeedMore(item.price - s.stars)
                item.cat == ShopCat.DECOR -> Text("כבר בבית ✓", style = MaterialTheme.typography.titleMedium, color = Magic.Purple)
                worn && Catalog.isDefault(item) -> Text("עכשיו ✓", style = MaterialTheme.typography.titleMedium, color = Magic.Purple)
                worn -> MagicButton(if (item.cat == ShopCat.AREA) "חזרה לאחו" else "להוריד", color = Magic.Lavender, height = 56.dp, fontSize = 20) { onAction(Action.REMOVE) }
                else -> MagicButton(if (item.cat == ShopCat.AREA) "לעבור לשם" else "ללבוש", color = Magic.Purple, height = 56.dp, fontSize = 20) { onAction(Action.EQUIP) }
            }
        }
    }
}

@Composable
private fun NeedMore(n: Int) {
    Text("עוד $n ⭐\nפתרי עוד תרגילים!", style = MaterialTheme.typography.bodyMedium, color = Magic.InkSoft, textAlign = TextAlign.Center)
}

@Composable
private fun ItemCard(s: GameState, item: ShopItem, selected: Boolean, t: Float, modifier: Modifier, onClick: () -> Unit) {
    val owned = Catalog.owns(s, item) && item.cat != ShopCat.FOOD
    val worn = Catalog.isEquipped(s, item)
    Column(
        modifier
            .shadow(if (selected) 8.dp else 3.dp, RoundedCornerShape(22.dp))
            .background(if (selected) Color(0xFFFFF0F8) else Color.White, RoundedCornerShape(22.dp))
            .border(if (selected) 3.dp else 2.dp, if (selected) Magic.HotPink else Magic.Lavender.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(78.dp)) { drawShopIcon(s, item, t) }
        Text(item.name, style = MaterialTheme.typography.labelLarge, color = Magic.Ink, textAlign = TextAlign.Center, maxLines = 2)
        when {
            worn -> Text("✓ עכשיו", style = MaterialTheme.typography.labelMedium, color = Magic.Purple)
            owned -> Text("שלי 💜", style = MaterialTheme.typography.labelMedium, color = Magic.Purple)
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.price}", style = MaterialTheme.typography.titleMedium, color = Magic.Ink)
                Spacer(Modifier.width(2.dp))
                StarIcon(Modifier.size(18.dp))
            }
        }
    }
}

private fun DrawScope.drawShopIcon(s: GameState, item: ShopItem, t: Float) {
    val c = center
    val sz = size.width
    when (item.cat) {
        ShopCat.FOOD -> when (item.value) {
            "apple" -> drawItem(Item.APPLE, c, sz * 0.9f)
            "cupcake" -> drawItem(Item.CUPCAKE, c, sz * 0.9f)
            "cookie" -> drawItem(Item.COOKIE, c, sz * 0.85f)
            "candy" -> drawItem(Item.CANDY, c, sz * 0.95f)
            "cake" -> drawFood(Food.CAKE, c, sz * 0.38f, 1, emptySet())
            else -> drawCarrot(c, sz)
        }
        ShopCat.DECOR -> {
            drawCircle(Color(0xFFEDE4FF), sz * 0.48f, c)
            drawDecorItem(item.value, Offset(c.x, sz * 0.9f), sz / 32f, t)
        }
        ShopCat.AREA -> clipRect { drawHome(Area.valueOf(item.value), false, t) }
        ShopCat.SADDLE, ShopCat.WINGS -> drawUnicorn(Catalog.tryOn(s, item).copy(stage = 2), UnicornPose(time = t), Offset(-sz * 0.05f, -sz * 0.02f), sz * 1.08f)
        // Close-up of the head for hats, glasses, necklaces and colors.
        else -> {
            drawCircle(Color(0xFFEDE4FF), sz * 0.48f, c)
            clipRect { drawUnicorn(Catalog.tryOn(s, item).copy(stage = 2), UnicornPose(time = t), Offset(-sz * 0.2f, -sz * 0.22f), sz * 2f) }
        }
    }
}

private fun DrawScope.drawCarrot(c: Offset, s: Float) {
    val body = Path().apply {
        moveTo(c.x - s * 0.16f, c.y - s * 0.2f); lineTo(c.x + s * 0.16f, c.y - s * 0.2f); lineTo(c.x, c.y + s * 0.42f); close()
    }
    drawPath(body, Color(0xFFFF9A3C))
    for (k in 0..2) drawLine(Color(0xFFE07B22), Offset(c.x - s * 0.1f + k * s * 0.03f, c.y - s * 0.05f + k * s * 0.12f), Offset(c.x + s * 0.02f + k * s * 0.02f, c.y - s * 0.05f + k * s * 0.12f), s * 0.025f)
    for (k in -1..1) drawOval(Color(0xFF6CC56A), Offset(c.x + k * s * 0.09f - s * 0.05f, c.y - s * 0.42f), Size(s * 0.1f, s * 0.24f))
}
