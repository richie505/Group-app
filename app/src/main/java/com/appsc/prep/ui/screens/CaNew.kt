package com.appsc.prep.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsc.prep.data.Repository
import com.appsc.prep.ui.components.Card
import com.appsc.prep.ui.components.LocalApp
import com.appsc.prep.ui.theme.C

/**
 * "New current affairs" on the Today tab: the latest update of the Current Affairs notes (built in or downloaded) -
 * its pages, each opening at its "Update" lines, and one button for just its MCQs. Earlier updates are a tap away.
 */
@Composable
fun CaNewCard(nav: Nav) {
    val app = LocalApp.current
    if (app.repo.caUpTo == null) return
    val updates by produceState<List<Repository.CaUpdate>?>(null) { value = app.repo.caUpdates() }
    val list = updates ?: return
    if (list.isEmpty()) return
    var pick by rememberSaveable { mutableIntStateOf(0) }
    val u = list[pick.coerceIn(0, list.lastIndex)]
    val counts: Pair<Int, Int>? = u.mcqIds.size to u.mcqIds.count { app.store.attempted(it) }
    var all by rememberSaveable(u.label) { mutableStateOf(false) }
    Card {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NEW CURRENT AFFAIRS", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.8.sp), modifier = Modifier.weight(1f))
                if (pick == 0) Text(
                    "LATEST", style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White),
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(C.Green).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(u.label, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = C.Ink), modifier = Modifier.padding(top = 2.dp))
            Text(
                "${u.pages.size} topic page${if (u.pages.size == 1) "" else "s"} updated" + (counts?.let { (n, d) -> " · $n MCQs" + if (d > 0) " ($d done)" else "" } ?: ""),
                style = TextStyle(fontSize = 13.sp, color = C.Muted),
            )
            counts?.let { (n, d) ->
                if (n > 0) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { nav.quiz("canew", 6, pick, if (d >= n) "all" else "new") },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = C.AccentFill, disabledContainerColor = C.AccentSoft, disabledContentColor = C.Accent.copy(alpha = 0.75f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        ) { Text(if (d >= n) "Practise again" else "Practise ${n - d} new", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1) }
                        // every MCQ of the update with its answer and explanation, to read or listen to
                        androidx.compose.material3.OutlinedButton(
                            onClick = { nav.quiz("canew", 6, pick, "review") },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        ) { Text("Review all $n", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.Accent), maxLines = 1) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val shown = if (all) u.pages else u.pages.take(5)
            shown.forEach { (r, s, title) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { nav.read(6, r, s) }.padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("•", style = TextStyle(fontSize = 14.sp, color = C.Accent), modifier = Modifier.padding(end = 8.dp))
                    Text(title, style = TextStyle(fontSize = 14.sp, color = C.Ink), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.Faint, modifier = Modifier.size(20.dp))
                }
            }
            if (u.pages.size > 5) Text(
                if (all) "Show fewer" else "Show all ${u.pages.size} pages",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = C.Accent),
                modifier = Modifier.clickable { all = !all }.padding(vertical = 6.dp),
            )
            Text(
                "New items sit under \"Update: ${u.label}\" at the end of each page.",
                style = TextStyle(fontSize = 12.sp, color = C.Muted), modifier = Modifier.padding(top = 4.dp),
            )
            if (list.size > 1) {
                Spacer(Modifier.height(8.dp))
                Text("Earlier updates", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.Muted))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.forEachIndexed { i, x ->
                        val on = i == pick
                        Text(
                            x.label, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (on) Color.White else C.Accent),
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) C.AccentFill else C.AccentSoft).clickable { pick = i }.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}
