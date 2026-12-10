package com.appsc.prep.ui.components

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
            Text(Game.rank(level), style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White))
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
                    Text(b.icon, style = TextStyle(fontSize = 20.sp))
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
                    Text(b.icon, style = TextStyle(fontSize = 26.sp), modifier = Modifier.alpha(if (on) 1f else 0.25f))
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
    LaunchedEffect(gain?.seq) {
        val g = gain ?: return@LaunchedEffect
        if (g.seq <= since) return@LaunchedEffect
        runCatching { haptic.performHapticFeedback(if (g.correct) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress) }
        banner = when {
            g.levelUp > 0 -> "⬆  Level ${g.levelUp} · ${Game.rank(g.levelUp)}"
            g.badges.isNotEmpty() -> g.badges.joinToString("   ") { "${it.icon} ${it.title}" } + "  unlocked"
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
            "+${g.points} XP" + if (g.combo >= 2) "  🔥×${g.combo}" else "",
            style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.Green),
            modifier = Modifier.align(Alignment.Center).offset(y = (-70 * p).dp).alpha((1f - p * p).coerceIn(0f, 1f))
                .clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.92f)).padding(horizontal = 14.dp, vertical = 6.dp),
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
}
