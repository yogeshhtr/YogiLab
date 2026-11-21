package com.yogi.lab

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.util.Locale
import java.util.Random
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The daily 90-second measurement: 5 short tests in a row, then the result and today's life tags.
 * Timing uses the touch events' own timestamps (uptime clock), not the screen refresh.
 */
class TestActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private val h = Handler(Looper.getMainLooper())
    private val rnd = Random()
    private val results = LinkedHashMap<String, Double>()
    private val extra = JSONObject()
    private var stage = 0
    private var sensorManager: SensorManager? = null
    private var listener: SensorEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = C.BG
        root = FrameLayout(this)
        root.setBackgroundColor(C.BG)
        setContentView(root)
        intro(0)
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        stopSensor()
        super.onDestroy()
    }

    private fun stopSensor() {
        val l = listener
        if (l != null) sensorManager?.unregisterListener(l)
        listener = null
    }

    private fun setScreen(v: View) {
        root.removeAllViews()
        root.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun next() {
        h.removeCallbacksAndMessages(null)
        stopSensor()
        intro(stage + 1)
    }

    private fun centered(): LinearLayout {
        val col = vbox()
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(dp(24), dp(28), dp(24), dp(24))
        return col
    }

    // ================= intro of each test

    private val howTo = mapOf(
        "rt" to "When the screen turns GREEN, tap anywhere as fast as you can.\n5 tries. Tapping too early restarts the try.",
        "tap" to "Tap the circle with ONE finger, as fast as you can, for 10 seconds.\nThe timer starts with your first tap.",
        "jit" to "Hold the phone in one hand, arm stretched out in front of you.\nKeep it as still as you can for 10 seconds.",
        "span" to "Watch the tiles light up, then tap them in the same order.\nThe pattern grows each round. Two mistakes end the test.",
        "stroop" to "A colour word appears in a coloured ink.\nTap the colour of the INK, not the word. 20 seconds, fast but correct."
    )

    private fun intro(i: Int) {
        if (i >= Lab.METRICS.size) {
            showResults()
            return
        }
        stage = i
        val m = Lab.METRICS[i]
        val col = centered()
        val dots = hbox()
        dots.gravity = Gravity.CENTER
        for (k in Lab.METRICS.indices) {
            val d = View(this)
            d.background = rounded(if (k < i) C.ACCENT2 else if (k == i) C.ACCENT else C.CARD2, dpf(5f))
            dots.addView(d, LinearLayout.LayoutParams(dp(if (k == i) 26 else 10), dp(10)).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        col.addView(dots)
        col.addView(label("Test ${i + 1} of ${Lab.METRICS.size}", 13f, C.SUB, true).apply { gravity = Gravity.CENTER }.lin(t = dp(14)))
        col.addView(label(m.icon, 72f).apply { gravity = Gravity.CENTER }.lin(t = dp(30)))
        col.addView(label(m.name, 30f, C.TEXT, true).apply { gravity = Gravity.CENTER })
        col.addView(label(howTo[m.key] ?: "", 16f, C.SUB).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) }.lin(t = dp(16)))
        col.addView(pill("▶  Start", m.color) {
            when (m.key) {
                "rt" -> reaction()
                "tap" -> tapping()
                "jit" -> steadiness()
                "span" -> memory()
                else -> stroop()
            }
        }.lin(t = dp(36)))
        col.addView(label("Skip this test", 14f, C.SUB).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(18))
            setOnClickListener { next() }
        })
        setScreen(col)
    }

    // ================= ⚡ reaction time

    private fun reaction() {
        val times = ArrayList<Long>()
        val area = FrameLayout(this)
        val box = vbox()
        box.gravity = Gravity.CENTER
        val msg = label("", 34f, Color.WHITE, true)
        msg.gravity = Gravity.CENTER
        val sub = label("", 15f, 0xDDFFFFFF.toInt())
        sub.gravity = Gravity.CENTER
        box.addView(msg)
        box.addView(sub.lin(t = dp(8)))
        area.addView(box, FrameLayout.LayoutParams(MATCH, MATCH))
        val waitColor = 0xFF7F1D1D.toInt()
        val goColor = 0xFF16A34A.toInt()
        var state = 0          // 0 = waiting, 1 = green, 2 = showing a message
        var greenAt = 0L
        val go = Runnable {
            state = 1
            area.setBackgroundColor(goColor)
            msg.text = "TAP!"
            sub.text = ""
            greenAt = SystemClock.uptimeMillis()
            // the colour is really on screen at the next frame
            area.postOnAnimation { if (state == 1) greenAt = SystemClock.uptimeMillis() }
        }
        fun arm() {
            state = 0
            area.setBackgroundColor(waitColor)
            msg.text = "Wait for green…"
            sub.text = "Try ${times.size + 1} of 5"
            h.postDelayed(go, 1500L + rnd.nextInt(2500))
        }
        fun tooSoon() {
            h.removeCallbacks(go)
            state = 2
            area.setBackgroundColor(0xFF9A3412.toInt())
            msg.text = "Too soon! ✋"
            sub.text = "Wait for the green"
            h.postDelayed({ arm() }, 1300)
        }
        area.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                when (state) {
                    0 -> tooSoon()
                    1 -> {
                        val rt = e.eventTime - greenAt
                        if (rt < 100) {
                            tooSoon()   // nobody reacts in < 100 ms: that was a guess
                        } else {
                            state = 2
                            times.add(rt)
                            area.setBackgroundColor(C.CARD)
                            msg.text = "$rt ms"
                            sub.text = if (rt < 250) "Lightning! ⚡" else if (rt < 330) "Good" else "Keep going"
                            if (times.size >= 5) {
                                h.postDelayed({
                                    val sorted = times.sorted()
                                    results["rt"] = sorted[sorted.size / 2].toDouble()   // median: one slow try doesn't ruin it
                                    extra.put("rt_best", sorted[0])
                                    next()
                                }, 900)
                            } else {
                                h.postDelayed({ arm() }, 900)
                            }
                        }
                    }
                }
            }
            true
        }
        setScreen(area)
        arm()
    }

    // ================= 👆 tapping speed

    private fun tapping() {
        val col = centered()
        val count = label("0", 60f, C.TEXT, true)
        count.gravity = Gravity.CENTER
        val timer = label("Tap to start", 16f, C.SUB, true)
        timer.gravity = Gravity.CENTER
        col.addView(count.lin(t = dp(20)))
        col.addView(timer)
        val circle = label("TAP", 30f, Color.WHITE, true)
        circle.gravity = Gravity.CENTER
        circle.background = rounded(C.ACCENT, dpf(120f))
        val size = dp(230)
        col.addView(circle, LinearLayout.LayoutParams(size, size).apply { topMargin = dp(40) })
        var n = 0
        var startAt = 0L
        var over = false
        val stamps = ArrayList<Long>()
        val tick = object : Runnable {
            override fun run() {
                val left = 10_000L - (SystemClock.uptimeMillis() - startAt)
                if (left <= 0) {
                    over = true
                    circle.background = rounded(C.CARD2, dpf(120f))
                    circle.text = "✓"
                    timer.text = "Done"
                    results["tap"] = n / 10.0
                    if (stamps.size > 3) {
                        val gaps = stamps.zipWithNext { x, y -> (y - x).toDouble() }
                        val m = gaps.average()
                        val sd = sqrt(gaps.sumOf { (it - m) * (it - m) } / gaps.size)
                        extra.put("tap_cv", if (m > 0) sd / m else 0.0)   // rhythm: lower = steadier
                    }
                    h.postDelayed({ next() }, 900)
                    return
                }
                timer.text = String.format(Locale.US, "%.1f s", left / 1000.0)
                h.postDelayed(this, 50)
            }
        }
        circle.setOnTouchListener { v, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN && !over &&
                (startAt == 0L || e.eventTime - startAt < 10_000L)) {
                if (startAt == 0L) {
                    startAt = e.eventTime
                    h.post(tick)
                }
                n++
                stamps.add(e.eventTime)
                count.text = "$n"
                v.scaleX = 0.94f
                v.scaleY = 0.94f
            } else if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                v.scaleX = 1f
                v.scaleY = 1f
            }
            true
        }
        setScreen(col)
    }

    // ================= ✋ steadiness (accelerometer)

    /** Shows the hand's shake as a moving dot. */
    private class Wobble(ctx: Context) : View(ctx) {
        var dx = 0f
        var dy = 0f
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = C.LINE }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.ACCENT2 }

        override fun onDraw(c: Canvas) {
            val d = resources.displayMetrics.density
            val cx = width / 2f
            val cy = height / 2f
            val r = min(width, height) / 2f - 6 * d
            ring.strokeWidth = 2 * d
            c.drawCircle(cx, cy, r, ring)
            c.drawCircle(cx, cy, r * 0.5f, ring)
            c.drawCircle(cx, cy, r * 0.15f, ring)
            // 0.6 m/s² of shake reaches the edge
            val x = (dx / 0.6f).coerceIn(-1f, 1f) * r
            val y = (dy / 0.6f).coerceIn(-1f, 1f) * r
            c.drawCircle(cx - x, cy + y, 12 * d, dot)
        }
    }

    private fun steadiness() {
        val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (acc == null) {
            toast("This phone has no motion sensor — skipped")
            next()
            return
        }
        sensorManager = sm
        val col = centered()
        val status = label("Get ready…", 22f, C.TEXT, true)
        status.gravity = Gravity.CENTER
        col.addView(status.lin(t = dp(10)))
        val hint = label("Arm out straight · breathe softly", 14f, C.SUB)
        hint.gravity = Gravity.CENTER
        col.addView(hint)
        val wob = Wobble(this)
        val size = dp(260)
        col.addView(wob, LinearLayout.LayoutParams(size, size).apply { topMargin = dp(30) })
        setScreen(col)

        val lp = FloatArray(3)
        var init = false
        var recording = false
        var recStart = 0L
        var sumSq = 0.0
        var n = 0
        var finished = false
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val v = e.values
                if (!init) {
                    for (k in 0..2) lp[k] = v[k]
                    init = true
                }
                // remove gravity and slow arm drift: what is left is the fast shake of the hand
                for (k in 0..2) lp[k] += 0.08f * (v[k] - lp[k])
                val hx = v[0] - lp[0]
                val hy = v[1] - lp[1]
                val hz = v[2] - lp[2]
                wob.dx = wob.dx * 0.6f + hx * 0.4f
                wob.dy = wob.dy * 0.6f + hy * 0.4f
                wob.invalidate()
                if (recording && !finished) {
                    val t = SystemClock.uptimeMillis() - recStart
                    if (t > 1000) {   // first second: settling in
                        sumSq += (hx * hx + hy * hy + hz * hz).toDouble()
                        n++
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        listener = l
        sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_GAME)
        var countdown = 3
        val count = object : Runnable {
            override fun run() {
                if (countdown > 0) {
                    status.text = "Starting in $countdown"
                    countdown--
                    h.postDelayed(this, 1000)
                    return
                }
                recording = true
                recStart = SystemClock.uptimeMillis()
                h.post(object : Runnable {
                    override fun run() {
                        val left = 11_000L - (SystemClock.uptimeMillis() - recStart)
                        if (left <= 0) {
                            finished = true
                            stopSensor()
                            if (n > 20) {
                                val rms = sqrt(sumSq / n)
                                results["jit"] = (rms / 9.80665 * 1000.0).coerceAtLeast(0.5)
                                extra.put("jit_hz", (n / 10.0).roundToInt())
                            }
                            status.text = "✓ Done"
                            h.postDelayed({ next() }, 700)
                            return
                        }
                        status.text = String.format(Locale.US, "Hold still… %.0f", Math.ceil(left / 1000.0))
                        h.postDelayed(this, 100)
                    }
                })
            }
        }
        h.postDelayed(count, 600)
    }

    // ================= 🧠 memory span

    private fun memory() {
        val col = centered()
        val status = label("Watch…", 22f, C.TEXT, true)
        status.gravity = Gravity.CENTER
        val livesText = label("", 14f, C.SUB)
        livesText.gravity = Gravity.CENTER
        col.addView(status.lin(t = dp(10)))
        col.addView(livesText)
        val tiles = ArrayList<TextView>()
        val grid = vbox()
        val ts = dp(92)
        for (r in 0..2) {
            val row = hbox()
            for (c in 0..2) {
                val t = TextView(this)
                t.background = rounded(C.CARD2, dpf(18f))
                tiles.add(t)
                row.addView(t, LinearLayout.LayoutParams(ts, ts).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
            }
            grid.addView(row)
        }
        col.addView(grid.lin(WRAP, WRAP, t = dp(30)))
        setScreen(col)

        var len = 3
        var lives = 2
        var best = 0
        var seq = listOf<Int>()
        var pos = 0
        var accepting = false
        fun light(i: Int, on: Boolean, color: Int = C.PURPLE) {
            tiles[i].background = rounded(if (on) color else C.CARD2, dpf(18f))
        }
        fun end() {
            accepting = false
            results["span"] = maxOf(best, 2).toDouble()
            status.text = "Memory span: ${maxOf(best, 2)}"
            h.postDelayed({ next() }, 1000)
        }
        fun play() {
            accepting = false
            livesText.text = "Length $len · " + "❤️".repeat(lives)
            status.text = "Watch…"
            val s = ArrayList<Int>()
            while (s.size < len) {
                val x = rnd.nextInt(9)
                if (s.isEmpty() || s[s.size - 1] != x) s.add(x)
            }
            seq = s
            for (k in s.indices) {
                h.postDelayed({ light(s[k], true) }, 700L + k * 650L)
                h.postDelayed({ light(s[k], false) }, 700L + k * 650L + 430L)
            }
            h.postDelayed({
                accepting = true
                pos = 0
                status.text = "Your turn"
            }, 700L + s.size * 650L)
        }
        tiles.forEachIndexed { i, t ->
            t.setOnClickListener {
                if (!accepting) return@setOnClickListener
                if (i == seq[pos]) {
                    light(i, true, C.ACCENT)
                    h.postDelayed({ light(i, false) }, 180)
                    pos++
                    if (pos == seq.size) {
                        accepting = false
                        best = len
                        status.text = "✓ Correct!"
                        len++
                        if (len > 12) end() else h.postDelayed({ play() }, 900)
                    }
                } else {
                    light(i, true, C.RED)
                    h.postDelayed({ light(i, false) }, 300)
                    accepting = false
                    lives--
                    status.text = "✗ Not that one"
                    if (lives <= 0) h.postDelayed({ end() }, 500) else h.postDelayed({ play() }, 1100)
                }
            }
        }
        h.postDelayed({ play() }, 300)
    }

    // ================= 🎯 focus (colour-word test)

    private fun stroop() {
        val names = listOf("RED", "GREEN", "BLUE", "YELLOW")
        val inks = listOf(0xFFEF4444.toInt(), 0xFF22C55E.toInt(), 0xFF3B82F6.toInt(), 0xFFFACC15.toInt())
        val col = centered()
        val timer = label("20.0 s", 16f, C.SUB, true)
        timer.gravity = Gravity.CENTER
        val score = label("", 14f, C.SUB)
        score.gravity = Gravity.CENTER
        val word = label("", 56f, Color.WHITE, true)
        word.gravity = Gravity.CENTER
        col.addView(timer.lin(t = dp(6)))
        col.addView(score)
        col.addView(word.lin(t = dp(40), b = dp(40)))
        var ink = 0
        var right = 0
        var wrong = 0
        var over = false
        fun newWord() {
            val w = rnd.nextInt(4)
            ink = if (rnd.nextInt(10) < 7) (w + 1 + rnd.nextInt(3)) % 4 else w   // 70 % the word and ink disagree
            word.text = names[w]
            word.setTextColor(inks[ink])
        }
        val grid = vbox()
        for (r in 0..1) {
            val row = hbox()
            for (c in 0..1) {
                val i = r * 2 + c
                val b = View(this)
                b.background = ripple(inks[i], 60f)
                b.setOnClickListener {
                    if (over) return@setOnClickListener
                    if (i == ink) right++ else {
                        wrong++
                        b.tick()
                    }
                    score.text = "✓ $right   ✗ $wrong"
                    newWord()
                }
                row.addView(b, LinearLayout.LayoutParams(dp(120), dp(120)).apply { setMargins(dp(10), dp(10), dp(10), dp(10)) })
            }
            grid.addView(row)
        }
        col.addView(grid.lin(WRAP, WRAP))
        setScreen(col)
        newWord()
        val startAt = SystemClock.uptimeMillis()
        h.post(object : Runnable {
            override fun run() {
                val left = 20_000L - (SystemClock.uptimeMillis() - startAt)
                if (left <= 0) {
                    over = true
                    word.text = "✓"
                    word.setTextColor(C.ACCENT2)
                    results["stroop"] = (right - wrong).coerceAtLeast(0) * 3.0
                    extra.put("stroop_acc", if (right + wrong > 0) right.toDouble() / (right + wrong) else 0.0)
                    h.postDelayed({ next() }, 800)
                    return
                }
                timer.text = String.format(Locale.US, "%.1f s", left / 1000.0)
                h.postDelayed(this, 50)
            }
        })
    }

    // ================= result + today's tags

    private fun showResults() {
        if (results.isEmpty()) {
            toast("Nothing measured")
            finish()
            return
        }
        Lab.saveSession(results, extra)
        val today = Day.key()
        val s = Lab.session(today) ?: JSONObject()
        val score = s.optDouble("score", 0.0)
        val base = Lab.baseline(today) { it.optDouble("score", Double.NaN) }

        val sv = android.widget.ScrollView(this)
        val col = centered()
        sv.addView(col)
        col.addView(label("Today's result", 15f, C.SUB, true).apply { gravity = Gravity.CENTER })
        val g = Gauge(this)
        g.value = score
        g.big = "${score.roundToInt()}"
        g.small = if (base == null) "first days: building your baseline" else {
            val d = score - base
            (if (d >= 0) "▲ " else "▼ ") + String.format(Locale.US, "%.1f", kotlin.math.abs(d)) + " vs your normal"
        }
        g.tint = if (base == null || score >= base) C.ACCENT2 else C.ORANGE
        val size = dp(230)
        col.addView(g, LinearLayout.LayoutParams(size, size).apply { topMargin = dp(10) })

        val card = card()
        for (m in Lab.METRICS) {
            val v = Lab.value(s, m)
            if (v.isNaN()) continue
            val b = Lab.baseline(today) { Lab.value(it, m) }
            val better = b != null && (if (m.lowerIsBetter) v < b else v > b)
            val arrow = if (b == null) "" else if (better) "  ▲" else "  ▼"
            val row = hbox()
            row.setPadding(0, dp(7), 0, dp(7))
            row.addView(label(m.icon, 20f).lin(WRAP, WRAP, r = dp(10)))
            row.addView(label(m.name, 15f, C.TEXT, true).lin(0, WRAP, 1f))
            row.addView(label(m.format(v) + arrow, 15f, if (b == null) C.TEXT else if (better) C.ACCENT2 else C.ORANGE, true))
            card.addView(row)
        }
        col.addView(card.lin(t = dp(10)))

        // experiment status
        val e = Lab.active()
        if (e != null) {
            val yesterday = Lab.condition(e, Day.ago(1))
            if (yesterday != null) {
                col.addView(label("🔬 This counts for “${e.optString("name")}”: yesterday was a " +
                    (if (yesterday == 'B') "DO-IT day (B)" else "normal day (A)") + ".", 13f, C.SUB).lin(t = dp(8)))
            }
        }

        col.addView(label("TAG TODAY (for your insights)", 12f, C.SUB, true).lin(t = dp(18)))
        val tagBox = vbox()
        col.addView(tagBox)
        TagPicker.fill(this, tagBox, today)
        col.addView(pill("✓  Done") { finish() }.lin(t = dp(16)))
        root.removeAllViews()
        root.addView(sv, FrameLayout.LayoutParams(MATCH, MATCH))
    }
}

/** Sleep hours + life tags for one day (used on the result screen and the Today tab). */
object TagPicker {
    fun fill(ctx: Context, box: LinearLayout, day: String) {
        box.removeAllViews()
        val t = Lab.dayTags(day)
        val sleep = if (t.has("sleep")) t.optDouble("sleep") else -1.0
        box.addView(ctx.label("😴 Hours of sleep last night", 14f, C.TEXT, true).lin(t = ctx.dp(6)))
        val sr = ctx.hbox()
        for (hrs in listOf(4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0)) {
            val txt = if (hrs == 10.0) "10+" else hrs.toInt().toString()
            sr.addView(ctx.chip(txt, sleep == hrs) {
                Lab.setSleep(day, hrs)
                fill(ctx, box, day)
            })
        }
        box.addView(ctx.hscroll(sr).lin(t = ctx.dp(6)))
        box.addView(ctx.label("Tap what is true today", 14f, C.TEXT, true).lin(t = ctx.dp(6)))
        val tags = Lab.tags()
        for (rowTags in tags.chunked(2)) {
            val r = ctx.hbox()
            for (tag in rowTags) {
                val on = Lab.hasTag(day, tag.id)
                val c = ctx.chip("${tag.icon} ${tag.name}", on) {
                    Lab.toggleTag(day, tag.id)
                    fill(ctx, box, day)
                }
                val lp = c.layoutParams as LinearLayout.LayoutParams
                lp.width = 0
                lp.weight = 1f
                r.addView(c)
            }
            if (rowTags.size == 1) r.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            box.addView(r)
        }
    }
}
