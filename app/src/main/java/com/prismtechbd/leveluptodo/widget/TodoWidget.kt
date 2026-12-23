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
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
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
import androidx.glance.text.TextDecoration
import androidx.glance.unit.ColorProvider
import com.prismtechbd.leveluptodo.MainActivity
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Pal
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.Themes
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.flow.first
import androidx.glance.color.ColorProvider as DayNight

internal val TaskIdKey = ActionParameters.Key<Long>("taskId")

class TodoWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = Store.flow(context).first()
        val states = Store.flow(context)
        provideContent {
            val state by states.collectAsState(initial = initial)
            WidgetContent(context, state)
        }
    }
}

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoWidget()
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskIdKey] ?: return
        Store.update(context) { Rules.toggle(it, id).state }
    }
}

class ClearDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Store.update(context) { Rules.clearDone(it) }
    }
}

@Composable
private fun WidgetContent(context: Context, s: TodoState) {
    when (s.widgetStyle) {
        "ring" -> { RingStyle(context, s); return }
        "cards" -> { CardsStyle(context, s); return }
        "block" -> { BlockStyle(context, s); return }
    }
    val def = Themes.byId(s.theme)
    fun color(pick: (Pal) -> Long): ColorProvider =
        if (def.glass) ColorProvider(Color(pick(def.light)))
        else DayNight(day = Color(pick(def.light)), night = Color(pick(def.dark)))

    val ground = def.widgetGround?.let { ColorProvider(Color(it)) } ?: color { it.ground }
    val ink = color { it.ink }
    val soft = color { it.soft }
    val accent = color { it.accent }
    val onAccent = color { it.onAccent }
    val track = color { it.track }

    val size = LocalSize.current
    val compact = size.height < 150.dp
    val narrow = size.width < 200.dp

    val today = Rules.today()
    val planned = Rules.plannedToday(s, today)
    val doneDue = Rules.doneDueToday(s, today)
    val left = planned - doneDue
    val done = s.tasks.count { it.done }
    val goal = Rules.goalMet(s, today)
    val off = Rules.onBreak(s, today)
    val party = Rules.partyActive(s)
    val glow = party
    val level = Rules.level(s.xp)
    val into = Rules.into(s.xp)
    val streak = Rules.streak(s, today)
    val shown = s.tasks.filter { !it.done && it.dueDay != null && it.dueDay <= today }
        .sortedWith(compareBy<com.prismtechbd.leveluptodo.data.Task> { it.dueMinute ?: Int.MAX_VALUE }.thenByDescending { it.priority }) +
        s.tasks.filter { !it.done && it.dueDay == null }.sortedByDescending { it.priority } +
        s.tasks.filter { it.done && it.doneDay == today }
    val high = ColorProvider(Color(0xFFD9483B))

    val hero = when {
        off -> "Day off"
        goal -> "Goal met"
        planned == 0 -> "No goal today"
        else -> "$left to go"
    }
    val meta = when {
        s.session != null -> sessionLine(s.session!!)
        com.prismtechbd.leveluptodo.data.Countdowns.widgetLine(s, today) != null -> com.prismtechbd.leveluptodo.data.Countdowns.widgetLine(s, today)!!
        party -> "Level ${s.partyLevel} reached"
        planned > 0 -> "Goal $doneDue/$planned · Lv $level ${Rules.title(level)}"
        else -> "Lv $level ${Rules.title(level)} · $into/${Rules.need(level)} XP"
    }
    val openAdd = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ADD, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    )

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .clickable(openAction(context))
            .cornerRadius(24.dp)
            .background(ground)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                ImageProvider(R.drawable.ic_flame), contentDescription = null,
                colorFilter = ColorFilter.tint(accent), modifier = GlanceModifier.size(18.dp),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = if (narrow) "$streak" else "$streak-day streak",
                style = TextStyle(color = soft, fontSize = 13.sp),
                modifier = GlanceModifier.defaultWeight(),
            )
            if (done > 0) {
                Image(
                    ImageProvider(R.drawable.ic_clear_done),
                    contentDescription = "Clear $done done",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = GlanceModifier.size(28.dp).padding(4.dp).clickable(actionRunCallback<ClearDoneAction>()),
                )
            }
        }

        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = hero,
                style = TextStyle(color = ink, fontSize = if (narrow) 22.sp else 28.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Box(
                modifier = GlanceModifier.size(40.dp).cornerRadius(20.dp).background(accent).clickable(openAdd),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    ImageProvider(R.drawable.ic_add), contentDescription = "Add task",
                    colorFilter = ColorFilter.tint(onAccent), modifier = GlanceModifier.size(22.dp),
                )
            }
        }

        if (!compact) {
            Text(text = meta, style = TextStyle(color = if (party || s.session != null) accent else soft, fontSize = 12.sp), maxLines = 1)
            Spacer(GlanceModifier.height(8.dp))
            LinearProgressIndicator(
                progress = if (glow) 1f else if (planned > 0) doneDue / planned.toFloat() else into / Rules.need(level).toFloat(),
                modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
                color = accent,
                backgroundColor = track,
            )
        }
        Spacer(GlanceModifier.height(8.dp))

        if (shown.isEmpty()) {
            Text(text = "Nothing due today", style = TextStyle(color = soft, fontSize = 14.sp))
        } else {
            TaskRows(context, s, shown, if (compact) 104 else 134, 44, soft, GlanceModifier.fillMaxWidth().defaultWeight()) { task ->
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable(actionRunCallback<ToggleTaskAction>(actionParametersOf(TaskIdKey to task.id))),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (task.done) {
                            Box(
                                modifier = GlanceModifier.size(22.dp).cornerRadius(11.dp).background(accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    ImageProvider(R.drawable.ic_tick), contentDescription = "Done",
                                    colorFilter = ColorFilter.tint(onAccent), modifier = GlanceModifier.size(16.dp),
                                )
                            }
                        } else {
                            Image(
                                ImageProvider(R.drawable.ic_ring), contentDescription = "Not done",
                                colorFilter = ColorFilter.tint(if (task.priority == 2) high else soft), modifier = GlanceModifier.size(22.dp),
                            )
                        }
                        Spacer(GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = task.text,
                                style = TextStyle(color = if (task.done) soft else ink, fontSize = 14.sp, textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None),
                                maxLines = if (s.widgetScroll) 2 else 1,
                            )
                            val time = task.dueMinute
                            if (time != null && !task.done) {
                                val h = time / 60
                                val label = "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, time % 60, if (h < 12) "AM" else "PM")
                                Text(text = label, style = TextStyle(color = soft, fontSize = 12.sp), maxLines = 1)
                            }
                        }
                    }
            }
        }
    }
}
