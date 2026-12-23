package com.prismtechbd.leveluptodo.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.prismtechbd.leveluptodo.MainActivity
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Priority
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HIGH = ColorProvider(Color(0xFFD9483B))
private val MID = ColorProvider(Color(0xFFE0A85C))

// ---------- Pictures drawn by the app ----------

/** Pictures are kept, so a widget redraw only paints what changed. */
private val pictures = android.util.LruCache<String, Bitmap>(24)
private inline fun cached(key: String, make: () -> Bitmap): Bitmap = pictures.get(key) ?: make().also { pictures.put(key, it) }

private fun px(context: Context, dp: Int) = (dp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)

/** A progress ring with a bold label in the middle. */
internal fun ringBitmap(context: Context, dp: Int, frac: Float, track: Int, accent: Int, ink: Int, label: String): Bitmap =
    cached("r$dp/$frac/$track/$accent/$ink/$label") { drawRing(context, dp, frac, track, accent, ink, label) }

private fun drawRing(context: Context, dp: Int, frac: Float, track: Int, accent: Int, ink: Int, label: String): Bitmap {
    val size = px(context, dp)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val stroke = size * 0.12f
    val r = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
    p.color = track; c.drawArc(r, 0f, 360f, false, p)
    val f = frac.coerceIn(0f, 1f)
    if (f >= 1f) { p.color = accent; c.drawArc(r, 0f, 360f, false, p) }
    else if (f > 0f) { p.color = accent; c.drawArc(r, -90f, 360f * f, false, p) }
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        textSize = size * 0.27f
    }
    val maxW = size * 0.64f
    val w = t.measureText(label)
    if (w > maxW) t.textSize *= maxW / w
    c.drawText(label, size / 2f, size / 2f - (t.descent() + t.ascent()) / 2, t)
    return bmp
}

/** A soft quarter circle for the top corner. */
private fun blobBitmap(context: Context, dp: Int, color: Int): Bitmap = cached("b$dp/$color") {
    val size = px(context, dp)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawCircle(size * 0.85f, size * 0.15f, size * 0.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    bmp
}

/** The big number drawn in a heavier font than widgets allow. */
private fun numberBitmap(context: Context, text: String, sp: Int, color: Int): Bitmap = cached("n$text/$sp/$color") {
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        textSize = sp * context.resources.displayMetrics.scaledDensity
    }
    val w = t.measureText(text).toInt() + 4
    val h = (t.descent() - t.ascent()).toInt() + 2
    val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawText(text, 2f, -t.ascent(), t)
    bmp
}

// ---------- Shared data ----------

internal fun shownTasks(s: TodoState, today: Long): List<Task> =
    s.tasks.filter { !it.done && it.dueDay != null && it.dueDay <= today }
        .sortedWith(compareBy<Task> { it.dueMinute ?: Int.MAX_VALUE }.thenByDescending { it.priority }) +
        s.tasks.filter { !it.done && it.dueDay == null }.sortedByDescending { it.priority } +
        s.tasks.filter { it.done && it.doneDay == today }

private fun timeLabel(min: Int): String {
    val h = min / 60
    return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, min % 60, if (h < 12) "AM" else "PM")
}

private class Day(s: TodoState) {
    val today = Rules.today()
    val planned = Rules.plannedToday(s, today)
    val done = Rules.doneDueToday(s, today)
    val left = planned - done
    val off = Rules.onBreak(s, today)
    val met = Rules.goalMet(s, today)
    val streak = Rules.streak(s, today)
    val level = Rules.level(s.xp)
    val shown = shownTasks(s, today)
    val hero = when { off -> "Day off"; met -> "Goal met"; planned == 0 -> "Free day"; else -> "$left to go" }
    val frac = if (planned > 0) done / planned.toFloat() else 0f
    val countdown = com.prismtechbd.leveluptodo.data.Countdowns.widgetLine(s, today)
    val meta = s.session?.let { sessionLine(it) } ?: countdown ?: "$streak-day streak · Lv $level ${Rules.title(level)}"
}

internal fun openAction(context: Context) = actionStartActivity(
    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
)

/**
 * The task rows. By default they don't scroll, so a swipe up over the widget still opens the
 * app drawer: as many rows as fit are shown, then "+N more", which opens the app.
 * With "Scroll the widget list" on in Settings, they scroll as before.
 */
@Composable
internal fun TaskRows(context: Context, s: TodoState, tasks: List<Task>, headerDp: Int, rowDp: Int, soft: ColorProvider, modifier: GlanceModifier, row: @Composable (Task) -> Unit) {
    if (s.widgetScroll) {
        LazyColumn(modifier) { items(tasks, itemId = { it.id }) { t -> row(t) } }
        return
    }
    val fit = ((LocalSize.current.height.value - headerDp) / rowDp).toInt().coerceIn(1, 9)
    val show = if (tasks.size > fit) tasks.take((fit - 1).coerceAtLeast(1)) else tasks
    val more = tasks.size - show.size
    Column(modifier) {
        show.forEach { row(it) }
        if (more > 0) Text(
            "+$more more", style = TextStyle(color = soft, fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 1,
            modifier = GlanceModifier.padding(vertical = 4.dp).clickable(openAction(context)),
        )
    }
}

private fun addAction(context: Context) = actionStartActivity(
    Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ADD, true)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
)

private fun toggle(t: Task) = actionRunCallback<ToggleTaskAction>(actionParametersOf(TaskIdKey to t.id))

@Composable
private fun Tick(t: Task, k: Colors, size: Int = 22) {
    if (t.done) {
        Box(GlanceModifier.size(size.dp).cornerRadius((size / 2).dp).background(k.accent), contentAlignment = Alignment.Center) {
            Image(ImageProvider(R.drawable.ic_tick), contentDescription = "Done", colorFilter = ColorFilter.tint(k.onAccent), modifier = GlanceModifier.size((size - 6).dp))
        }
    } else {
        Image(
            ImageProvider(R.drawable.ic_ring), contentDescription = "Not done",
            colorFilter = ColorFilter.tint(if (t.priority == Priority.HIGH) HIGH else k.soft), modifier = GlanceModifier.size(size.dp),
        )
    }
}

@Composable
private fun AddButton(context: Context, bg: ColorProvider, fg: ColorProvider, size: Int = 40) {
    Box(GlanceModifier.size(size.dp).cornerRadius((size / 2).dp).background(bg).clickable(addAction(context)), contentAlignment = Alignment.Center) {
        Image(ImageProvider(R.drawable.ic_add), contentDescription = "Add task", colorFilter = ColorFilter.tint(fg), modifier = GlanceModifier.size((size * 0.55f).toInt().dp))
    }
}

@Composable
private fun Empty(k: Colors, d: Day) {
    Text(if (d.off) "Enjoy the day off" else "Nothing due. Tap + to plan", style = TextStyle(color = k.soft, fontSize = 14.sp), maxLines = 2)
}

// ---------- A · Ring ----------

@Composable
internal fun RingStyle(context: Context, s: TodoState) {
    val k = Colors(s)
    val pal = k.ints(context)
    val d = Day(s)
    val lines = if (s.widgetScroll) 2 else 1
    val compact = LocalSize.current.height < 150.dp
    val ring = if (compact) 52 else 70
    Box(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp).background(k.ground).clickable(openAction(context)), contentAlignment = Alignment.TopEnd) {
        Image(ImageProvider(blobBitmap(context, 130, pal.box.toInt())), contentDescription = null, modifier = GlanceModifier.size(130.dp), contentScale = ContentScale.Fit)
        Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    ImageProvider(ringBitmap(context, ring, d.frac, pal.track.toInt(), pal.accent.toInt(), pal.ink.toInt(), if (d.planned == 0) "${d.streak}🔥" else "${d.done}/${d.planned}")),
                    contentDescription = "Goal ${d.done} of ${d.planned}", modifier = GlanceModifier.size(ring.dp),
                )
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(d.hero, style = TextStyle(color = k.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(d.meta, style = TextStyle(color = if (s.session != null) k.accent else k.soft, fontSize = 12.sp), maxLines = 1)
                }
                AddButton(context, k.accent, k.onAccent)
            }
            Spacer(GlanceModifier.height(10.dp))
            if (d.shown.isEmpty()) Empty(k, d)
            else TaskRows(context, s, d.shown, if (compact) 92 else 110, 36, k.soft, GlanceModifier.fillMaxWidth().defaultWeight()) { t ->
                    Row(GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(toggle(t)), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            GlanceModifier.width(4.dp).height(26.dp).cornerRadius(2.dp).background(
                                when { t.done -> k.track; t.priority == Priority.HIGH -> HIGH; t.priority == Priority.NORMAL -> MID; else -> k.track }
                            ),
                        ) {}
                        Spacer(GlanceModifier.width(10.dp))
                        Tick(t, k)
                        Spacer(GlanceModifier.width(10.dp))
                        Text(
                            t.text, modifier = GlanceModifier.defaultWeight(), maxLines = lines,
                            style = TextStyle(color = if (t.done) k.soft else k.ink, fontSize = 14.sp, textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None),
                        )
                        val m = t.dueMinute
                        if (m != null && !t.done) Text(timeLabel(m), style = TextStyle(color = k.soft, fontSize = 12.sp), maxLines = 1)
                    }
            }
        }
    }
}

// ---------- B · Cards ----------

@Composable
internal fun CardsStyle(context: Context, s: TodoState) {
    val k = Colors(s)
    val d = Day(s)
    val lines = if (s.widgetScroll) 2 else 1
    val card = if (k.glass) ColorProvider(Color(0x24FFFFFF)) else k.box
    Column(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp).background(k.ground).clickable(openAction(context)).padding(10.dp)) {
        Row(
            GlanceModifier.fillMaxWidth().cornerRadius(18.dp).background(k.accent).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    s.session?.let { sessionLine(it) } ?: d.countdown ?: "Today · Lv ${d.level}" + if (d.planned > 0) " · ${d.done}/${d.planned}" else "",
                    style = TextStyle(color = k.c({ it.onAccent }, 0.8f), fontSize = 12.sp), maxLines = 1,
                )
                Text(d.hero, style = TextStyle(color = k.onAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            }
            Box(GlanceModifier.cornerRadius(12.dp).background(k.c({ it.onAccent }, 0.2f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("🔥 ${d.streak}", style = TextStyle(color = k.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.width(8.dp))
            AddButton(context, k.onAccent, k.accent, 34)
        }
        Spacer(GlanceModifier.height(8.dp))
        if (d.shown.isEmpty()) Box(GlanceModifier.padding(6.dp)) { Empty(k, d) }
        else TaskRows(context, s, d.shown, 95, 46, k.soft, GlanceModifier.fillMaxWidth().defaultWeight()) { t ->
                Column {
                    Row(
                        GlanceModifier.fillMaxWidth().cornerRadius(14.dp).background(card).padding(horizontal = 12.dp, vertical = 9.dp).clickable(toggle(t)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Tick(t, k)
                        Spacer(GlanceModifier.width(10.dp))
                        Text(
                            t.text, modifier = GlanceModifier.defaultWeight(), maxLines = lines,
                            style = TextStyle(color = if (t.done) k.soft else k.ink, fontSize = 14.sp, textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None),
                        )
                        val m = t.dueMinute
                        val badge = when {
                            t.done -> null
                            m != null -> timeLabel(m)
                            t.steps.isNotEmpty() -> "${t.steps.count { it.done }}/${t.steps.size} steps"
                            else -> null
                        }
                        if (badge != null) {
                            Box(GlanceModifier.cornerRadius(8.dp).background(k.ground).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                Text(badge, style = TextStyle(color = if (m != null && t.priority == Priority.HIGH) HIGH else k.soft, fontSize = 11.sp), maxLines = 1)
                            }
                        }
                    }
                    Spacer(GlanceModifier.height(6.dp))
                }
        }
    }
}

// ---------- C · Colour block ----------

@Composable
internal fun BlockStyle(context: Context, s: TodoState) {
    val k = Colors(s)
    val pal = k.ints(context)
    val d = Day(s)
    val lines = if (s.widgetScroll) 2 else 1
    val compact = LocalSize.current.height < 170.dp
    val date = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date()).uppercase()
    Column(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp).background(k.ground).clickable(openAction(context))) {
        Column(GlanceModifier.fillMaxWidth().background(k.accent).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.session?.let { sessionLine(it) } ?: d.countdown ?: "$date · 🔥 ${d.streak}",
                    style = TextStyle(color = k.c({ it.onAccent }, 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                )
                AddButton(context, k.onAccent, k.accent, 34)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                val big = when { d.off -> "Off"; d.met -> "Done"; d.planned == 0 -> "Free"; else -> "${d.left}" }
                Image(
                    ImageProvider(numberBitmap(context, big, if (compact) 34 else 44, pal.onAccent.toInt())),
                    contentDescription = d.hero, modifier = GlanceModifier.height(if (compact) 44.dp else 56.dp), contentScale = ContentScale.Fit,
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    when { d.off -> "streak is safe"; d.met -> "all ${d.planned} finished"; d.planned == 0 -> "no tasks due"; else -> "to go of ${d.planned}" },
                    style = TextStyle(color = k.c({ it.onAccent }, 0.85f), fontSize = 15.sp), maxLines = 1,
                    modifier = GlanceModifier.padding(bottom = 8.dp),
                )
            }
            if (d.planned in 1..10) {
                Row(GlanceModifier.fillMaxWidth()) {
                    for (i in 0 until d.planned) {
                        if (i > 0) Spacer(GlanceModifier.width(4.dp))
                        Box(GlanceModifier.defaultWeight().height(6.dp).cornerRadius(3.dp).background(if (i < d.done) k.onAccent else k.c({ it.onAccent }, 0.3f))) {}
                    }
                }
            } else if (d.planned > 10) {
                LinearProgressIndicator(
                    progress = d.frac, modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp),
                    color = k.onAccent, backgroundColor = k.c({ it.onAccent }, 0.3f),
                )
            }
        }
        Box(GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (d.shown.isEmpty()) Empty(k, d)
            else TaskRows(context, s, d.shown, if (compact) 126 else 138, 34, k.soft, GlanceModifier.fillMaxSize()) { t ->
                    Row(GlanceModifier.fillMaxWidth().padding(vertical = 6.dp).clickable(toggle(t)), verticalAlignment = Alignment.CenterVertically) {
                        Tick(t, k)
                        Spacer(GlanceModifier.width(10.dp))
                        Text(
                            t.text, modifier = GlanceModifier.defaultWeight(), maxLines = lines,
                            style = TextStyle(color = if (t.done) k.soft else k.ink, fontSize = 14.sp, textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None),
                        )
                        val m = t.dueMinute
                        if (m != null && !t.done) Text(timeLabel(m), style = TextStyle(color = k.soft, fontSize = 12.sp), maxLines = 1)
                    }
            }
        }
    }
}
