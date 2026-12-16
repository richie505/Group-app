package com.appsc.prep.ui.components

import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.Game
import com.appsc.prep.ui.theme.C
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer

private val Gold = Color(0xFFF5B301)
private val Flame = Color(0xFFE8590C)

/** Level, rank, points to the next level, the combo and the badge count: on Today and Progress. */
@Composable
fun GameCard(modifier: Modifier = Modifier) {
    val store = LocalApp.current.store
    val level = Game.levelOf(store.xp)
    val from = Game.floor(level)
    val to = Game.floor(level + 1)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF27306F), Color(0xFF3949AB)))).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(62.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("LEVEL", style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A3500), letterSpacing = 0.8.sp))
                Text("$level", style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B1F00)))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Game.rank(level), style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White), modifier = Modifier.weight(1f))
                DarkModeToggle(Modifier.size(32.dp), light = true)
                SoundToggle(Modifier.size(32.dp), light = true)
            }
            Text(
                "%,d XP · %,d more to level %d".format(store.xp, to - store.xp, level + 1),
                style = TextStyle(fontSize = 12.sp, color = Color(0xFFD5DAF7)), modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(((store.xp - from) / (to - from).toFloat()).coerceIn(0.02f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gold))
            }
            Text(
                (if (store.combo >= 2) "🔥 Combo ×${store.combo} · " else "") + "Best combo ×${store.bestCombo} · ${store.badges.size} of ${Game.BADGES.size} badges",
                style = TextStyle(fontSize = 12.sp, color = Color(0xFFD5DAF7)), modifier = Modifier.padding(top = 8.dp),
            )
            // the badge nearest to done, and how far there is to go
            val next = Game.nextBadge(store.gameStats(), store.badges)
            if (next != null) {
                val (b, g) = next
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BadgeMedal(b, on = false, size = 40.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Next badge: ${b.title}", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White))
                        Text("${b.how} · %,d / %,d".format(g.first, g.second), style = TextStyle(fontSize = 11.sp, color = Color(0xFFD5DAF7)))
                        Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x33FFFFFF))) {
                            Box(Modifier.fillMaxWidth((g.first / g.second.toFloat()).coerceIn(0.03f, 1f)).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Gold))
                        }
                    }
                }
            }
        }
    }
}

/** The badges: unlocked ones in colour, the rest grey with how to earn them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrophyShelf(modifier: Modifier = Modifier) {
    val store = LocalApp.current.store
    Column(modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            // unlocked first
            Game.BADGES.sortedBy { it.id !in store.badges }.forEach { b ->
                val on = b.id in store.badges
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) Color(0xFFFFF6DA) else C.Surface)
                        .border(1.dp, if (on) Gold else C.Line, RoundedCornerShape(12.dp)).padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BadgeMedal(b, on, 60.dp)
                    Text(b.title, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) C.Ink else C.Muted, textAlign = TextAlign.Center), maxLines = 2)
                    Text(b.how, style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, color = C.Muted, textAlign = TextAlign.Center), modifier = Modifier.padding(top = 2.dp))
                }
            }
            // keep the last row's cards the same width
            repeat((3 - Game.BADGES.size % 3) % 3) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** The combo beside the score in a quiz, from two right answers in a row. */
@Composable
fun ComboChip() {
    val combo = LocalApp.current.store.combo
    if (combo < 2) return
    Text(
        "🔥 ×$combo",
        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Flame),
        modifier = Modifier.padding(end = 10.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFE8D9)).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/**
 * Over the quiz, for each answer: a burst and "+15 XP" for a right one, a buzz for a wrong one, and a banner when a
 * level or a badge is reached. Draws nothing between answers.
 */
@Composable
fun BoxScope.GameFeedback() {
    val store = LocalApp.current.store
    val gain = store.lastGain
    val haptic = LocalHapticFeedback.current
    // only answers given while this screen shows (not the one left over from an earlier quiz)
    val since = remember { gain?.seq ?: 0 }
    val t = remember { Animatable(1f) }
    var banner by remember { mutableStateOf<String?>(null) }
    var levelUp by remember { mutableStateOf(0) }
    var unlocked by remember { mutableStateOf(emptyList<Game.Badge>()) }
    val sfx = rememberSfx()
    LaunchedEffect(gain?.seq) {
        val g = gain ?: return@LaunchedEffect
        if (g.seq <= since) return@LaunchedEffect
        runCatching { haptic.performHapticFeedback(if (g.correct) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress) }
        // the bigger moments have their own sound, a little after the answer's own
        val big = when {
            g.levelUp > 0 -> com.appsc.prep.data.Sfx.LEVEL
            g.badges.isNotEmpty() -> com.appsc.prep.data.Sfx.BADGE
            g.chest > 0 || g.quests.isNotEmpty() -> com.appsc.prep.data.Sfx.QUEST
            g.lucky -> com.appsc.prep.data.Sfx.LUCKY
            g.combo > 0 && g.combo % 10 == 0 -> com.appsc.prep.data.Sfx.COMBO
            else -> null
        }
        if (big != null) launch { kotlinx.coroutines.delay(260); sfx(big) }
        if (g.levelUp > 0) levelUp = g.levelUp
        if (g.badges.isNotEmpty()) unlocked = g.badges
        banner = when {
            g.chest > 0 -> "🎁  All 3 quests done · chest +${g.chest} XP"
            g.quests.isNotEmpty() -> g.quests.joinToString("   ") { "${it.icon} Quest done: ${it.title} +${it.xp} XP" }
            g.badges.isNotEmpty() -> g.badges.joinToString("   ") { "${it.icon} ${it.title}" } + "  unlocked"
            g.lucky -> "🍀  Lucky answer · points ×2"
            g.combo > 0 && g.combo % 10 == 0 -> "🔥  ${g.combo} right in a row!"
            else -> null
        }
        if (g.correct) {
            t.snapTo(0f)
            t.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
        if (banner != null) {
            kotlinx.coroutines.delay(2200)
            banner = null
        }
    }
    val g = gain
    val p = t.value
    if (g != null && g.seq > since && g.correct && p < 1f) {
        // the burst: dots flying out from the middle, and the points rising
        Canvas(Modifier.align(Alignment.Center).size(260.dp)) {
            val colors = listOf(Gold, C.Green, C.Accent, Flame)
            repeat(16) { i ->
                val a = (i / 16f) * 6.2832f
                val r = size.minDimension / 2 * (0.15f + 0.85f * p)
                drawCircle(colors[i % colors.size].copy(alpha = (1f - p).coerceIn(0f, 1f)), radius = (7f - 3f * p) * density, center = center + Offset(cos(a) * r, sin(a) * r))
            }
        }
        Text(
            (if (g.lucky) "🍀 " else "") + "+${g.points} XP" + if (g.combo >= 2) "  🔥×${g.combo}" else "",
            style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.Green),
            modifier = Modifier.align(Alignment.Center).offset(y = (-70 * p).dp).alpha((1f - p * p).coerceIn(0f, 1f))
                .clip(RoundedCornerShape(14.dp)).background(C.Card.copy(alpha = 0.92f)).padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
    // a level, badge or streak: a toast that slides up just above Previous / Next, clear of the question
    var shownText by remember { mutableStateOf("") }
    if (banner != null) shownText = banner!!
    androidx.compose.animation.AnimatedVisibility(
        visible = banner != null,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp, start = 24.dp, end = 24.dp),
        enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.8f),
        exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
    ) {
        Row(
            Modifier.shadow(10.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFF59F00), Flame)))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(shownText, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center))
        }
    }
    if (levelUp > 0) LevelUp(levelUp) { levelUp = 0 }
    else unlocked.firstOrNull()?.let { b -> androidx.compose.runtime.key(b.id) { BadgeUnlock(b) { unlocked = unlocked.drop(1) } } }
}

/** A new level: the whole screen celebrates - confetti, the level in gold, the rank. Tap or wait to go on. */
@Composable
private fun BoxScope.LevelUp(level: Int, onDone: () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(level) {
        t.snapTo(0f)
        t.animateTo(1f, tween(3200, easing = androidx.compose.animation.core.LinearEasing))
        onDone()
    }
    val p = t.value
    val pop = remember { Animatable(0.3f) }
    LaunchedEffect(level) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 300f)) }
    Box(
        Modifier.matchParentSize().background(Color(0xCC101433))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDone),
    ) {
        // confetti falling from the top
        Canvas(Modifier.matchParentSize()) {
            val colors = listOf(Gold, C.Green, Color(0xFF64B5F6), Flame, Color(0xFFE040FB))
            repeat(60) { i ->
                val x = ((i * 73) % 100) / 100f * size.width
                val speed = 0.6f + ((i * 37) % 40) / 100f
                val y = ((p * speed * 1.4f + (i % 10) / 10f * 0.3f) % 1.1f) * size.height
                val w = (6 + i % 5) * density
                rotate(degrees = p * 720f * (if (i % 2 == 0) 1 else -1) + i * 20, pivot = Offset(x, y)) {
                    drawRect(colors[i % colors.size], topLeft = Offset(x, y), size = androidx.compose.ui.geometry.Size(w, w * 0.5f))
                }
            }
        }
        Column(Modifier.align(Alignment.Center).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LEVEL UP!", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Gold, letterSpacing = 3.sp))
            Spacer(Modifier.height(14.dp))
            Box(Modifier.size(140.dp).shadow(16.dp, CircleShape).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFFE082), Gold))), contentAlignment = Alignment.Center) {
                Text("$level", style = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B1F00)))
            }
            Spacer(Modifier.height(16.dp))
            Text(Game.rank(level), style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White))
            Text("Tap to keep going", style = TextStyle(fontSize = 13.sp, color = Color(0xFFD5DAF7)), modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Today's three quests with their progress, the chest for all three, and the XP of the last 7 days. */
@Composable
fun QuestsCard(modifier: Modifier = Modifier) {
    val store = LocalApp.current.store
    val day = store.today()
    val quests = Game.quests(day.date)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, C.Line, RoundedCornerShape(16.dp)).background(C.Card).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TODAY'S QUESTS", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp), modifier = Modifier.weight(1f))
            Text("${quests.count { it.id in day.claimed }} / 3 done", style = TextStyle(fontSize = 12.sp, color = C.Muted))
        }
        quests.forEach { q ->
            val now = q.of(day).coerceAtMost(q.target)
            val done = q.id in day.claimed
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(if (done) C.GreenSoft else C.Surface), contentAlignment = Alignment.Center) {
                    Text(if (done) "✓" else q.icon, style = TextStyle(fontSize = if (done) 18.sp else 17.sp, fontWeight = FontWeight.Bold, color = C.Green))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(q.title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (done) C.Muted else C.Ink))
                    Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Surface)) {
                        Box(Modifier.fillMaxWidth((now / q.target.toFloat()).coerceIn(0.02f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (done) C.Green else Gold))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(if (done) "+${q.xp} ✓" else "$now/${q.target}", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (done) C.Green else C.Muted))
            }
        }
        // the chest: closed until all three are done
        Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (day.chest) Color(0xFFFFF6DA) else C.Surface).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (day.chest) "🎉" else "🎁", style = TextStyle(fontSize = 22.sp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (day.chest) "Chest opened: +${Game.CHEST_XP} XP. New quests tomorrow!" else "Do all three to open the chest: +${Game.CHEST_XP} XP",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (day.chest) Color(0xFF8A5A00) else C.Body),
            )
        }
        // the week
        Text("XP THIS WEEK", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp), modifier = Modifier.padding(top = 16.dp))
        val today = java.time.LocalDate.now()
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val vals = days.map { store.xpDays[it.toString()] ?: 0 }
        val top = (vals.maxOrNull() ?: 0).coerceAtLeast(1)
        Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(96.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.zip(vals).forEach { (d, v) ->
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (v > 0) Text("$v", style = TextStyle(fontSize = 10.sp, color = C.Muted), maxLines = 1)
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v / top.toFloat() * 0.7f).coerceAtLeast(0.03f)).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (d == today) Gold else Color(0xFF9FA8DA)),
                    )
                    Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.ENGLISH), style = TextStyle(fontSize = 11.sp, fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal, color = if (d == today) C.Ink else C.Muted), modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

// ---- badge medals: drawn in the app (no image files) ----

/** Rim colours by tier: bronze, silver, gold, platinum. */
private val TIER_RIMS = listOf(
    listOf(Color(0xFFE0A06A), Color(0xFF8C5428), Color(0xFFC98249)),
    listOf(Color(0xFFF4F6F8), Color(0xFF8E99A4), Color(0xFFD0D6DC)),
    listOf(Color(0xFFFFE58A), Color(0xFFB8860B), Color(0xFFF2C230)),
    listOf(Color(0xFFE9F7FF), Color(0xFF6FA8C9), Color(0xFFB6E3FA)),
)

/** 0 bronze .. 3 platinum: the first badge of a run is bronze, the hardest platinum. */
fun badgeTier(id: String): Int = when (id) {
    "a10", "a100", "a500", "r500", "c5", "d50", "s3", "p10", "n10", "l5", "early", "night", "g25" -> 0
    "a1k", "a5k", "r5k", "c10", "c25", "d100", "s7", "s14", "p100", "n100", "acc90", "l10", "dperfect" -> 1
    "a10k", "a25k", "r25k", "c50", "d250", "s30", "s60", "p1k", "n500", "acc95", "l20", "l30", "g250" -> 2
    else -> 3 // a50k, a75k, c100, s100, p5k, n1k, l40
}

/** The centre colour (light, dark) by the badge's group. */
private fun badgeHue(id: String): Pair<Color, Color> = when {
    id.startsWith("acc") -> Color(0xFF4DD0E1) to Color(0xFF00838F)
    id.startsWith("a") -> Color(0xFF7986CB) to Color(0xFF283593)
    id.startsWith("r") -> Color(0xFF81C784) to Color(0xFF1B5E20)
    id.startsWith("c") -> Color(0xFFFFB74D) to Color(0xFFD84315)
    id.startsWith("d") -> Color(0xFFFFD54F) to Color(0xFFEF6C00)
    id.startsWith("g") -> Color(0xFFBA68C8) to Color(0xFF6A1B9A)
    id.startsWith("s") -> Color(0xFFE57373) to Color(0xFFB71C1C)
    id.startsWith("p") -> Color(0xFFA1887F) to Color(0xFF4E342E)
    id.startsWith("n") -> Color(0xFF4FC3F7) to Color(0xFF01579B)
    id == "early" -> Color(0xFFFFCC80) to Color(0xFFE65100)
    id == "night" -> Color(0xFF7E57C2) to Color(0xFF1A237E)
    else -> Color(0xFFFFE082) to Color(0xFFFF8F00) // levels
}

private fun Color.grey(): Color {
    val l = 0.3f * red + 0.59f * green + 0.11f * blue
    return Color(l, l, l, alpha)
}

/**
 * A badge as a medal: ribbon tails, a rim in its tier's metal, a centre in its group's colour with the symbol, a
 * highlight. Locked: grey, faded, with a padlock. [shine] 0..1 sweeps a band of light across it (the unlock moment).
 */
@Composable
fun BadgeMedal(b: Game.Badge, on: Boolean, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, shine: Float = -1f) {
    val rim = TIER_RIMS[badgeTier(b.id)].map { if (on) it else it.grey() }
    val (lite, dark) = badgeHue(b.id).let { (l, d) -> if (on) l to d else l.grey() to d.grey() }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val r = this.size.minDimension / 2 * 0.80f
            val c = Offset(this.size.width / 2, this.size.height / 2 - this.size.height * 0.04f)
            // ribbon tails behind the medal
            for (side in listOf(-1f, 1f)) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(c.x + side * r * 0.15f, c.y + r * 0.4f)
                    lineTo(c.x + side * r * 0.75f, c.y + r * 1.22f)
                    lineTo(c.x + side * r * 0.48f, c.y + r * 1.08f)
                    lineTo(c.x + side * r * 0.32f, c.y + r * 1.3f)
                    lineTo(c.x - side * r * 0.1f, c.y + r * 0.5f)
                    close()
                }
                drawPath(p, if (side < 0) dark else dark.copy(alpha = 0.85f))
            }
            // the rim: a metal ring, light at the top left
            drawCircle(Brush.linearGradient(listOf(rim[0], rim[1], rim[2], rim[1]), start = c - Offset(r, r), end = c + Offset(r, r)), radius = r, center = c)
            // notches round the rim
            repeat(24) { i ->
                val a = i / 24f * 6.2832f
                drawCircle(rim[1].copy(alpha = 0.35f), radius = r * 0.035f, center = c + Offset(cos(a) * r * 0.9f, sin(a) * r * 0.9f))
            }
            // the centre
            drawCircle(Brush.radialGradient(listOf(lite, dark), center = c - Offset(r * 0.25f, r * 0.3f), radius = r * 1.1f), radius = r * 0.76f, center = c)
            drawCircle(Color.White.copy(alpha = 0.35f), radius = r * 0.76f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.04f))
            // the highlight
            drawArc(
                Color.White.copy(alpha = 0.28f), startAngle = 200f, sweepAngle = 110f, useCenter = false,
                topLeft = c - Offset(r * 0.62f, r * 0.62f), size = androidx.compose.ui.geometry.Size(r * 1.24f, r * 1.24f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.12f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
            // the unlock: a band of light sweeping across
            if (shine in 0f..1f) {
                val x = c.x - r * 1.4f + shine * r * 2.8f
                clipPath(androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }) {
                    rotate(25f, pivot = c) {
                        drawRect(
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent), startX = x - r * 0.3f, endX = x + r * 0.3f),
                            topLeft = Offset(x - r * 0.3f, c.y - r * 1.5f), size = androidx.compose.ui.geometry.Size(r * 0.6f, r * 3f),
                        )
                    }
                }
            }
        }
        Text(
            b.icon,
            style = TextStyle(fontSize = (size.value * 0.34f).sp),
            modifier = Modifier.offset(y = -(size.value * 0.04f).dp).alpha(if (on) 1f else 0.35f),
        )
        if (!on) Text("🔒", style = TextStyle(fontSize = (size.value * 0.2f).sp), modifier = Modifier.align(Alignment.BottomEnd))
    }
}

/** A badge just unlocked: its medal pops in, turns and catches the light, with its name. */
@Composable
fun BoxScope.BadgeUnlock(b: Game.Badge, onDone: () -> Unit) {
    val pop = remember { Animatable(0f) }
    val shine = remember { Animatable(0f) }
    LaunchedEffect(b.id) {
        pop.snapTo(0f); shine.snapTo(0f)
        pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 260f))
        shine.animateTo(1f, tween(700))
        kotlinx.coroutines.delay(1300)
        onDone()
    }
    Column(
        Modifier.align(Alignment.Center).graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationY = (1f - pop.value) * 180f; alpha = pop.value.coerceIn(0f, 1f) }
            .shadow(18.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color(0xFF1C2259)).padding(horizontal = 28.dp, vertical = 20.dp)
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onDone),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("BADGE UNLOCKED", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Gold, letterSpacing = 2.sp))
        BadgeMedal(b, on = true, size = 128.dp, modifier = Modifier.padding(vertical = 10.dp), shine = shine.value)
        Text(b.title, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White))
        Text(b.how, style = TextStyle(fontSize = 13.sp, color = Color(0xFFD5DAF7), textAlign = TextAlign.Center), modifier = Modifier.padding(top = 4.dp))
    }
}

// ---- sounds ----

/** A function that plays a sound effect, or nothing when the reader has muted sounds. */
@Composable
fun rememberSfx(): (com.appsc.prep.data.Sfx) -> Unit {
    val app = LocalApp.current
    return { s -> if (app.store.soundOn) app.platform.sounds?.invoke(s) }
}

/** The dark-mode switch: a moon (dark) or sun (light); a tap goes to the other one. [light] for a dark background. */
@Composable
fun DarkModeToggle(modifier: Modifier = Modifier, light: Boolean = false) {
    val app = LocalApp.current
    val dark = C.dark
    val tint = if (light) Color.White else C.Ink
    androidx.compose.material3.IconButton(onClick = { app.store.changeDarkMode(if (dark) "light" else "dark") }, modifier = modifier) {
        androidx.compose.material3.Icon(
            if (dark) androidx.compose.material.icons.Icons.Filled.LightMode else androidx.compose.material.icons.Icons.Filled.DarkMode,
            if (dark) "Dark mode on. Tap for light mode" else "Light mode. Tap for dark mode",
            tint = tint,
        )
    }
}

/** The sound switch: a speaker, struck through when muted. [light] for a dark background. */
@Composable
fun SoundToggle(modifier: Modifier = Modifier, light: Boolean = false) {
    val app = LocalApp.current
    if (app.platform.sounds == null) return
    val on = app.store.soundOn
    val sfx = rememberSfx()
    val tint = if (light) Color.White else C.Ink
    androidx.compose.material3.IconButton(
        onClick = { app.store.changeSound(!on); if (!on) app.platform.sounds?.invoke(com.appsc.prep.data.Sfx.TAP) },
        modifier = modifier,
    ) {
        androidx.compose.material3.Icon(
            if (on) androidx.compose.material.icons.Icons.AutoMirrored.Filled.VolumeUp else androidx.compose.material.icons.Icons.AutoMirrored.Filled.VolumeOff,
            if (on) "Sounds on. Tap to mute" else "Sounds muted. Tap to turn on",
            tint = if (on) tint else tint.copy(alpha = 0.55f),
        )
    }
}
