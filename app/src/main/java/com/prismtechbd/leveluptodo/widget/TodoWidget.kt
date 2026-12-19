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

private val TaskIdKey = ActionParameters.Key<Long>("taskId")

class TodoWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = Store.flow(context).first()
        provideContent {
            val state by Store.flow(context).collectAsState(initial = initial)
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

    val left = s.tasks.count { !it.done }
    val done = s.tasks.size - left
    val allDone = s.tasks.isNotEmpty() && left == 0
    val party = Rules.partyActive(s)
    val glow = allDone || party
    val level = Rules.level(s.xp)
    val into = Rules.into(s.xp)
    val streak = Rules.streak(s.log)

    val hero = when {
        allDone -> "All done"
        s.tasks.isEmpty() -> "0 tasks"
        else -> "$left to go"
    }
    val meta = if (party) "Level ${s.partyLevel} reached" else "Level $level · $into/${Rules.PER_LEVEL} XP"
    val openAdd = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_ADD, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    )

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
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
            Text(text = meta, style = TextStyle(color = if (party) accent else soft, fontSize = 12.sp), maxLines = 1)
            Spacer(GlanceModifier.height(8.dp))
            LinearProgressIndicator(
                progress = if (glow) 1f else into / Rules.PER_LEVEL.toFloat(),
                modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
                color = accent,
                backgroundColor = track,
            )
        }
        Spacer(GlanceModifier.height(8.dp))

        if (s.tasks.isEmpty()) {
            Text(text = "No tasks yet", style = TextStyle(color = soft, fontSize = 14.sp))
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                items(s.tasks, itemId = { it.id }) { task ->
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
                                colorFilter = ColorFilter.tint(soft), modifier = GlanceModifier.size(22.dp),
                            )
                        }
                        Spacer(GlanceModifier.width(10.dp))
                        Text(
                            text = task.text,
                            style = TextStyle(color = if (task.done) soft else ink, fontSize = 14.sp),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}
