package com.yogi.lab

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.View
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar
import java.util.Locale
import kotlin.math.min

/** Big score ring 0..100. */
class Gauge(ctx: Context) : View(ctx) {
    var value = 0.0
    var big = "—"
    var small = ""
    var tint = C.ACCENT
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = C.CARD2; strokeCap = Paint.Cap.ROUND }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val bigP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = C.TEXT; typeface = Typeface.DEFAULT_BOLD }
    private val smallP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = C.SUB }
    private val box = RectF()

    override fun onDraw(c: Canvas) {
        val s = min(width, height).toFloat()
        val sw = s * 0.07f
        track.strokeWidth = sw
        arc.strokeWidth = sw
        arc.color = tint
        val cx = width / 2f
        val cy = height / 2f
        val r = s / 2f - sw
        box.set(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(box, 135f, 270f, false, track)
        c.drawArc(box, 135f, (270f * (value / 100.0).coerceIn(0.0, 1.0)).toFloat(), false, arc)
        bigP.textSize = s * 0.26f
        c.drawText(big, cx, cy + bigP.textSize * 0.32f, bigP)
        smallP.textSize = s * 0.065f
        c.drawText(small, cx, cy + s * 0.3f, smallP)
    }
}

/** Line chart with gaps (null = no test that day) and a dashed average line. */
class LineChart(ctx: Context) : View(ctx) {
    var values: List<Double?> = emptyList()
    var color = C.ACCENT
    var labels: Pair<String, String> = "" to ""
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val avg = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = C.LINE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.SUB }
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val pts = values.withIndex().filter { it.value != null }
        txt.textSize = 10 * d
        if (pts.isEmpty()) {
            c.drawText("No data yet", 8 * d, height / 2f, txt)
            return
        }
        val vs = pts.map { it.value!! }
        var lo = vs.minOrNull() ?: 0.0
        var hi = vs.maxOrNull() ?: 1.0
        if (hi - lo < 1e-6) { lo -= 1; hi += 1 }
        val pad = (hi - lo) * 0.15
        lo -= pad
        hi += pad
        val left = 4 * d
        val right = width - 4 * d
        val yTop = 6 * d
        val yBottom = height - 16 * d
        val n = values.size.coerceAtLeast(2)
        fun x(i: Int) = left + (right - left) * i / (n - 1).toFloat()
        fun y(v: Double) = (yBottom - (yBottom - yTop) * ((v - lo) / (hi - lo))).toFloat()
        val mean = vs.average()
        avg.strokeWidth = 1 * d
        avg.pathEffect = DashPathEffect(floatArrayOf(6 * d, 5 * d), 0f)
        c.drawLine(left, y(mean), right, y(mean), avg)
        line.color = color
        line.strokeWidth = 2.5f * d
        path.reset()
        var first = true
        for ((i, v) in pts) {
            val px = x(i)
            val py = y(v!!)
            if (first) path.moveTo(px, py) else path.lineTo(px, py)
            first = false
        }
        c.drawPath(path, line)
        dot.color = color
        for ((i, v) in pts) c.drawCircle(x(i), y(v!!), 3 * d, dot)
        txt.textAlign = Paint.Align.LEFT
        c.drawText(labels.first, left, height - 3 * d, txt)
        txt.textAlign = Paint.Align.RIGHT
        c.drawText(labels.second, right, height - 3 * d, txt)
    }
}

/** Two bars side by side: "normal days" (A) vs "experiment days" (B). */
class AbBars(ctx: Context) : View(ctx) {
    var a = 0.0
    var b = 0.0
    var nA = 0
    var nB = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = C.TEXT; typeface = Typeface.DEFAULT_BOLD }
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val hi = maxOf(a, b, 1.0)
        val yBottom = height - 22 * d
        val yTop = 22 * d
        t.textSize = 13 * d
        val w = width / 2f
        for ((i, pair) in listOf(Triple(a, nA, "Normal (A)"), Triple(b, nB, "Did it (B)")).withIndex()) {
            val (v, n, name) = pair
            val cx = w * i + w / 2
            val h = ((yBottom - yTop) * (v / hi)).toFloat()
            p.color = if (i == 0) C.LINE else C.ACCENT2
            r.set(cx - w * 0.25f, yBottom - h, cx + w * 0.25f, yBottom)
            c.drawRoundRect(r, 8 * d, 8 * d, p)
            c.drawText(if (n == 0) "—" else String.format(Locale.US, "%.1f", v), cx, yBottom - h - 6 * d, t)
            t.color = C.SUB
            c.drawText("$name · $n", cx, height - 4 * d, t)
            t.color = C.TEXT
        }
    }
}

/** Morning reminder to take the test. */
object Remind {
    fun minutes(): Int = Store.int("rem", -1)

    fun text(): String {
        val m = minutes()
        if (m < 0) return "Off"
        val h = m / 60
        return String.format(Locale.US, "%d:%02d %s", if (h % 12 == 0) 12 else h % 12, m % 60, if (h < 12) "AM" else "PM")
    }

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 41, Intent(ctx, RemindReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx)
        val m = minutes()
        if (m < 0) {
            am.cancel(pi)
            return
        }
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, m / 60)
        c.set(Calendar.MINUTE, m % 60)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= System.currentTimeMillis() + 1000) c.add(Calendar.DAY_OF_YEAR, 1)
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
            else am.set(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
        } catch (_: Exception) {
        }
    }

    fun notifyNow(ctx: Context) {
        if (Lab.session(Day.key()) != null) return   // already measured today
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("remind", "Daily test reminder", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val e = Lab.active()
        val extra = if (e != null) {
            when (Lab.condition(e, Day.key())) {
                'B' -> " Experiment day: today you DO “${e.optString("action")}”."
                'A' -> " Experiment day: a normal day today."
                else -> " Last experiment measurement today."
            }
        } else ""
        val open = PendingIntent.getActivity(ctx, 42, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = "90 seconds: how sharp are you today?$extra"
        val n = NotificationCompat.Builder(ctx, "remind")
            .setSmallIcon(R.drawable.ic_stat)
            .setColor(C.ACCENT)
            .setContentTitle("🧪 Time for today's measurement")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(43, n)
        } catch (_: SecurityException) {
        }
    }
}

class RemindReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Remind.notifyNow(ctx)
        Remind.schedule(ctx)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Remind.schedule(ctx)
    }
}
