package com.prismtechbd.leveluptodo.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.TodoState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsTab(s: TodoState) {
    val p = LocalPalette.current
    val today = Rules.today()
    val progress by animateFloatAsState(Rules.into(s.xp) / Rules.PER_LEVEL.toFloat(), tween(700), label = "xp")
    val streak = Rules.streak(s, today)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text("Stats", color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp))

        Column(Modifier.fillMaxWidth().group(p).padding(16.dp)) {
            Text("Level ${Rules.level(s.xp)}", color = p.soft, fontSize = 14.sp)
            Text("${s.xp} XP", color = p.ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.track)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceAtLeast(0.03f)).clip(CircleShape).background(p.accent))
            }
            Spacer(Modifier.height(6.dp))
            Text("${Rules.PER_LEVEL - Rules.into(s.xp)} XP to level ${Rules.level(s.xp) + 1}", color = p.soft, fontSize = 13.sp)
        }

        Row(Modifier.fillMaxWidth()) {
            Tile("Current streak", "$streak day${if (streak == 1) "" else "s"}", Modifier.weight(1f))
            Tile("Best streak", "${maxOf(Rules.bestStreak(s), streak)} days", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Tile("Done this week", "${Rules.doneThisWeek(s, today)}", Modifier.weight(1f))
            Tile("Done all time", "${s.totalDone}", Modifier.weight(1f))
        }

        Text("Last 7 days", color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        val days = (6 downTo 0).map { today - it }
        val most = maxOf(3, days.maxOf { s.log[it] ?: 0 })
        Row(
            Modifier.fillMaxWidth().group(p).padding(horizontal = 16.dp, vertical = 14.dp).height(150.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { day ->
                val n = s.log[day] ?: 0
                val isToday = day == today
                val h by animateFloatAsState(maxOf(10f, n / most.toFloat() * 96f), tween(500), label = "bar")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n", color = p.soft, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(16.dp).height(h.dp).clip(CircleShape).background(if (n > 0) p.accent else p.track))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        color = if (isToday) p.ink else p.soft, fontSize = 12.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.group(p).padding(14.dp)) {
        Text(label, color = p.soft, fontSize = 13.sp)
        Text(value, color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}
