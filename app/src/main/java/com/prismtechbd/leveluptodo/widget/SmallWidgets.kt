package com.prismtechbd.leveluptodo.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.prismtechbd.leveluptodo.MainActivity
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Pal
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Session
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.Themes
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import androidx.glance.color.ColorProvider as DayNight

internal class Colors(s: TodoState) {
    private val def = Themes.byId(s.theme)
    val glass = def.glass
    fun c(pick: (Pal) -> Long): ColorProvider = c(pick, 1f)
    fun c(pick: (Pal) -> Long, alpha: Float): ColorProvider =
        if (def.glass) ColorProvider(Color(pick(def.light)).copy(alpha = Color(pick(def.light)).alpha * alpha))
        else DayNight(day = Color(pick(def.light)).copy(alpha = alpha), night = Color(pick(def.dark)).copy(alpha = alpha))
    /** Plain ARGB ints for pictures drawn by the app, matching day or night mode now. */
    fun ints(context: Context): Pal {
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        return if (def.glass || !night) def.light else def.dark
    }
    val ground = def.widgetGround?.let { ColorProvider(Color(it)) } ?: c { it.ground }
    val ink = c { it.ink }
    val soft = c { it.soft }
    val accent = c { it.accent }
    val onAccent = c { it.onAccent }
    val track = c { it.track }
    val box = c { it.box }
}

/** When the whole session ends, counting pauses so far. */
internal fun sessionEnd(se: Session): Long = se.startedAt + se.segs.sumOf { abs(it) } * 60_000L + se.pausedMs

internal fun clock(ms: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val h = c.get(java.util.Calendar.HOUR_OF_DAY)
    return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, c.get(java.util.Calendar.MINUTE), if (h < 12) "AM" else "PM")
}

internal fun sessionLine(se: Session): String =
    if (se.pausedAt != null) "Focus paused" else "Focus · ends ${clock(sessionEnd(se))}"

private fun openApp(context: Context, extra: String?) = actionStartActivity(
    Intent(context, MainActivity::class.java).apply {
        if (extra != null) putExtra(extra, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
)

// ---------- Goal widget (2x2) ----------

class GoalWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = Store.flow(context).first()
        val states = Store.flow(context)
        provideContent {
            val s by states.collectAsState(initial = initial)
            GoalContent(context, s)
        }
    }
}

class GoalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GoalWidget()
}

@Composable
private fun GoalContent(context: Context, s: TodoState) {
    val k = Colors(s)
    val today = Rules.today()
    val planned = Rules.plannedToday(s, today)
    val done = Rules.doneDueToday(s, today)
    val off = Rules.onBreak(s, today)
    val met = Rules.goalMet(s, today)
    val streak = Rules.streak(s, today)
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp).background(k.ground)
            .padding(16.dp).clickable(openApp(context, null)),
    ) {
        if (s.widgetStyle != "classic") {
            val pal = k.ints(context)
            Text("Today's goal", style = TextStyle(color = k.soft, fontSize = 13.sp), maxLines = 1)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    ImageProvider(ringBitmap(context, 64, if (planned > 0) done / planned.toFloat() else 0f, pal.track.toInt(), pal.accent.toInt(), pal.ink.toInt(), if (off) "off" else if (planned == 0) "–" else "$done/$planned")),
                    contentDescription = "Goal $done of $planned", modifier = GlanceModifier.size(64.dp),
                )
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(
                        when { off -> "Day off"; planned == 0 -> "Free day"; met -> "Goal met"; else -> "${planned - done} to go" },
                        style = TextStyle(color = if (met) k.accent else k.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold), maxLines = 2,
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(R.drawable.ic_flame), contentDescription = null, colorFilter = ColorFilter.tint(k.accent), modifier = GlanceModifier.size(16.dp))
                Spacer(GlanceModifier.width(4.dp))
                Text("$streak-day streak" + if (s.freezes > 0) " · ❄${s.freezes}" else "", style = TextStyle(color = k.soft, fontSize = 12.sp), maxLines = 1)
            }
            return@Column
        }
        Text("Today's goal", style = TextStyle(color = k.soft, fontSize = 13.sp), maxLines = 1)
        Text(
            when { off -> "Day off"; planned == 0 -> "—"; else -> "$done/$planned" },
            style = TextStyle(color = k.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold), maxLines = 1,
        )
        Text(
            when { off -> "Streak is safe"; planned == 0 -> "No tasks due"; met -> "Goal met"; else -> "${planned - done} to go" },
            style = TextStyle(color = if (met) k.accent else k.soft, fontSize = 13.sp), maxLines = 1,
        )
        Spacer(GlanceModifier.defaultWeight())
        LinearProgressIndicator(
            progress = if (planned > 0) done / planned.toFloat() else 0f,
            modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
            color = k.accent, backgroundColor = k.track,
        )
        Spacer(GlanceModifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.ic_flame), contentDescription = null, colorFilter = ColorFilter.tint(k.accent), modifier = GlanceModifier.size(16.dp))
            Spacer(GlanceModifier.width(4.dp))
            Text("$streak-day streak" + if (s.freezes > 0) " · ❄${s.freezes}" else "", style = TextStyle(color = k.soft, fontSize = 12.sp), maxLines = 1)
        }
    }
}

// ---------- Focus widget (2x1) ----------

class FocusWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = Store.flow(context).first()
        val states = Store.flow(context)
        provideContent {
            val s by states.collectAsState(initial = initial)
            FocusContent(context, s)
        }
    }
}

class FocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FocusWidget()
}

@Composable
private fun FocusContent(context: Context, s: TodoState) {
    val k = Colors(s)
    val se = s.session
    val today = Focus.focusToday(s)
    Row(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp).background(k.ground)
            .padding(horizontal = 14.dp, vertical = 10.dp).clickable(openApp(context, MainActivity.EXTRA_FOCUS)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.glance.layout.Box(
            GlanceModifier.size(40.dp).cornerRadius(20.dp).background(k.accent),
            contentAlignment = Alignment.Center,
        ) {
            Image(ImageProvider(R.drawable.ic_clock), contentDescription = null, colorFilter = ColorFilter.tint(k.onAccent), modifier = GlanceModifier.size(22.dp))
        }
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                if (se != null) se.title else "Start focus",
                style = TextStyle(color = k.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1,
            )
            Text(
                if (se != null) sessionLine(se) else "Today: " + Focus.label(today) + if (s.focusGoalMin > 0) " / " + Focus.label(s.focusGoalMin) else "",
                style = TextStyle(color = k.soft, fontSize = 12.sp), maxLines = 1,
            )
        }
    }
}
