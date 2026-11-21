package com.yogi.lab

import android.app.TimePickerDialog
import android.content.DialogInterface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// ===================================================================== 🧪 TODAY

class TodayTab(private val a: MainActivity) {
    fun build(): View {
        val (sv, col) = a.page()
        val today = Day.key()
        col.addView(a.header("Yogi Lab", "You are the experiment. " +
            SimpleDateFormat("EEEE, d MMM", Locale.US).format(Calendar.getInstance().time)))

        // ---------- experiment of the day
        val e = Lab.active()
        if (e != null) {
            val cnd = Lab.condition(e, today)
            val i = Lab.dayIndex(e, today)
            val ec = a.card(if (cnd == 'B') 0xFF1D3B12.toInt() else C.CARD)
            ec.addView(a.label("🔬 ${e.optString("icon")} ${e.optString("name")} · day ${minOf(i + 1, e.optInt("len"))} of ${e.optInt("len")}", 13f, C.SUB, true))
            ec.addView(a.label(
                when (cnd) {
                    'B' -> "Today: DO IT → ${e.optString("action")}"
                    'A' -> "Today: a normal day (don't do it)"
                    else -> "Final day: just take today's test to finish"
                },
                18f, if (cnd == 'B') C.ACCENT2 else C.TEXT, true).lin(t = a.dp(4)))
            ec.addView(a.label("The dice chose this, not you, so the result can be trusted. Tomorrow's test measures it.", 12f, C.SUB).lin(t = a.dp(4)))
            ec.setOnClickListener { a.show(3) }
            col.addView(ec)
        }

        // ---------- today's score
        val s = Lab.session(today)
        val main = a.card()
        main.gravity = Gravity.CENTER_HORIZONTAL
        val g = Gauge(a)
        if (s == null) {
            g.value = 0.0
            g.big = "?"
            g.small = "not measured yet today"
        } else {
            val sc = s.optDouble("score", 0.0)
            val base = Lab.baseline(today) { it.optDouble("score", Double.NaN) }
            g.value = sc
            g.big = "${sc.roundToInt()}"
            g.small = if (base == null) "building your baseline" else
                (if (sc >= base) "▲ " else "▼ ") + String.format(Locale.US, "%.1f", abs(sc - base)) + " vs normal"
            g.tint = if (base == null || sc >= base) C.ACCENT2 else C.ORANGE
        }
        val size = a.dp(210)
        main.addView(g, LinearLayout.LayoutParams(size, size))
        main.addView(a.label("Body & Brain Index (0–100)", 12f, C.SUB).apply { gravity = Gravity.CENTER })
        main.addView(a.pill(if (s == null) "🧪  Start today's 90-second test" else "↻  Measure again") { a.startTest() }.lin(t = a.dp(12)))
        col.addView(main)

        if (s != null) {
            val mc = a.card()
            for (m in Lab.METRICS) {
                val v = Lab.value(s, m)
                if (v.isNaN()) continue
                val row = a.hbox()
                row.setPadding(0, a.dp(5), 0, a.dp(5))
                row.addView(a.label(m.icon, 18f).lin(WRAP, WRAP, r = a.dp(10)))
                row.addView(a.label(m.name, 14f, C.TEXT, true).lin(0, WRAP, 1f))
                row.addView(a.label(m.format(v), 14f, m.color, true))
                mc.addView(row)
            }
            col.addView(mc)
        }

        // ---------- streak
        val st = a.hbox()
        st.setPadding(a.dp(14), 0, a.dp(14), 0)
        st.addView(a.statBox("🔥", "${Lab.streak()}", "day streak", C.GOLD))
        st.addView(a.statBox("🧪", "${Lab.days().size}", "tests"))
        st.addView(a.statBox("🔬", "${Lab.experiments().length()}", "experiments"))
        col.addView(st.lin(t = a.dp(8)))

        // ---------- tags
        col.addView(a.section("TODAY'S LIFE TAGS"))
        val tc = a.card()
        val tagBox = a.vbox()
        tc.addView(tagBox)
        TagPicker.fill(a, tagBox, today)
        tc.addView(a.chip("＋ Add your own tag", false) { addTag() })
        col.addView(tc)

        val rr = a.hbox()
        rr.setPadding(a.dp(20), a.dp(8), a.dp(20), 0)
        rr.addView(a.chip("⏰ Morning reminder: ${Remind.text()}", Remind.minutes() >= 0) { reminder() })
        col.addView(rr)

        val how = a.card()
        how.addView(a.label("🧭 How it works", 15f, C.TEXT, true))
        how.addView(a.label(
            "1. Take the 90-second test every morning, at about the same time.\n" +
                "2. Tag your day: sleep, tea, screens, exercise…\n" +
                "3. After a week, 💡 Insights shows what really changes YOUR performance.\n" +
                "4. Want proof? Start a 🔬 experiment: the app flips a coin for each day, like a real medical trial.",
            13f, C.SUB).lin(t = a.dp(6)))
        col.addView(how)
        return sv
    }

    private fun addTag() {
        val body = a.vbox()
        val name = a.input("e.g. Ate rice for lunch")
        val icon = a.input("Emoji, e.g. 🍚", value = "🏷️")
        body.addView(name)
        body.addView(icon)
        AlertDialog.Builder(a)
            .setTitle("New life tag")
            .setView(a.padded(body))
            .setPositiveButton("Add") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isNotEmpty()) {
                    Lab.addTag(icon.text.toString().trim().ifEmpty { "🏷️" }, n)
                    a.refresh()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun reminder() {
        val m = Remind.minutes().let { if (it < 0) 7 * 60 + 30 else it }
        val d = TimePickerDialog(a, { _, h, min ->
            Store.setInt("rem", h * 60 + min)
            Remind.schedule(a)
            a.askNotify()
            a.toast("⏰ Reminder at ${Remind.text()}")
            a.refresh()
        }, m / 60, m % 60, false)
        d.setTitle("Daily test reminder")
        if (Remind.minutes() >= 0) {
            d.setButton(DialogInterface.BUTTON_NEUTRAL, "Turn off") { _, _ ->
                Store.setInt("rem", -1)
                Remind.schedule(a)
                a.refresh()
            }
        }
        d.show()
    }
}

// ===================================================================== 📈 TRENDS

class TrendsTab(private val a: MainActivity) {
    fun build(): View {
        val (sv, col) = a.page()
        col.addView(a.header("Trends", "Your last 30 days. The dashed line is your average."))
        val days = (29 downTo 0).map { Day.ago(it) }
        val fmt = SimpleDateFormat("d MMM", Locale.US)
        val labels = fmt.format(Day.parse(days.first())) to "today"

        fun chartCard(title: String, color: Int, pick: (JSONObject) -> Double, format: (Double) -> String, lowerBetter: Boolean) {
            val c = a.card()
            val vals = days.map { d -> Lab.session(d)?.let { s -> pick(s).takeIf { v -> !v.isNaN() } } }
            val got = vals.filterNotNull()
            val head = a.hbox()
            head.addView(a.label(title, 16f, C.TEXT, true).lin(0, WRAP, 1f))
            if (got.isNotEmpty()) head.addView(a.label(format(got.last()), 15f, color, true))
            c.addView(head)
            val ch = LineChart(a)
            ch.values = vals
            ch.color = color
            ch.labels = labels
            c.addView(ch, LinearLayout.LayoutParams(MATCH, a.dp(120)).apply { topMargin = a.dp(8) })
            if (got.size >= 2) {
                val best = if (lowerBetter) got.minOrNull() ?: 0.0 else got.maxOrNull() ?: 0.0
                val avg7 = got.takeLast(7).average()
                c.addView(a.label("Best ${format(best)} · last 7 average ${format(avg7)}", 12f, C.SUB).lin(t = a.dp(4)))
            }
            col.addView(c)
        }

        if (Lab.days().isEmpty()) {
            val c = a.card()
            c.addView(a.label("📈 No measurements yet. Take your first test on the Today tab.", 15f, C.TEXT))
            col.addView(c)
            return sv
        }
        chartCard("🧪 Body & Brain Index", C.ACCENT, { it.optDouble("score", Double.NaN) }, { "${it.roundToInt()}" }, false)
        for (m in Lab.METRICS) {
            chartCard("${m.icon} ${m.name}", m.color, { Lab.value(it, m) }, { m.format(it) }, m.lowerIsBetter)
        }
        col.addView(a.pill("⇪  Export all data (CSV)", C.CARD2) { a.shareText(Lab.csv()) }.lin(l = a.dp(14), t = a.dp(10), r = a.dp(14)))
        return sv
    }
}

// ===================================================================== 💡 INSIGHTS

class InsightsTab(private val a: MainActivity) {
    fun build(): View {
        val (sv, col) = a.page()
        col.addView(a.header("Insights", "What really changes your performance — from your own data."))
        val n = Lab.days().size
        if (n < 7) {
            val c = a.card()
            c.addView(a.label("🔒 Unlocks after 7 measured days", 16f, C.TEXT, true))
            c.addView(a.bar(n / 7f, C.ACCENT, 10))
            c.addView(a.label("$n of 7 days. Tag each day (sleep, tea, screens…) so the app can compare.", 13f, C.SUB).lin(t = a.dp(6)))
            col.addView(c)
            return sv
        }

        // ---------- sleep correlation
        val (r, k) = Lab.sleepCorrelation()
        if (k >= 5) {
            val c = a.card()
            c.addView(a.label("😴 Sleep and you", 16f, C.TEXT, true))
            val strength = when {
                abs(r) >= 0.5 -> "strongly"
                abs(r) >= 0.3 -> "clearly"
                abs(r) >= 0.15 -> "slightly"
                else -> "hardly"
            }
            val dir = if (r >= 0) "more sleep → better scores" else "more sleep → lower scores (surprising!)"
            c.addView(a.label("Sleep hours are $strength linked to your score: $dir.", 14f, C.SUB).lin(t = a.dp(4)))
            c.addView(a.label(String.format(Locale.US, "correlation r = %.2f over %d days", r, k), 11f, C.SUB).lin(t = a.dp(4)))
            col.addView(c)
        }

        // ---------- tag effects
        col.addView(a.section("WHAT MOVES YOUR SCORE"))
        val effects = Lab.effects()
        if (effects.isEmpty()) {
            val c = a.card()
            c.addView(a.label("Tag your days on the Today tab to see effects here.", 14f, C.SUB))
            col.addView(c)
        }
        for (ef in effects) {
            val c = a.card()
            val head = a.hbox()
            head.addView(a.label("${ef.icon} ${ef.name}", 15f, C.TEXT, true).lin(0, WRAP, 1f))
            val (word, color) = Stat.verdict(ef.t, ef.nWith, ef.nWithout)
            if (ef.nWith >= 3 && ef.nWithout >= 3) {
                head.addView(a.label((if (ef.diff >= 0) "+" else "") + String.format(Locale.US, "%.1f", ef.diff), 18f,
                    if (ef.diff >= 0) C.ACCENT2 else C.ORANGE, true))
            }
            c.addView(head)
            c.addView(a.label("$word · ${ef.nWith} days with, ${ef.nWithout} without", 12f, color).lin(t = a.dp(2)))
            if (ef.nWith >= 3 && ef.nWithout >= 3) {
                val mag = (abs(ef.diff) / 20.0).coerceIn(0.03, 1.0).toFloat()
                c.addView(a.bar(mag, if (ef.diff >= 0) C.ACCENT2 else C.ORANGE, 6))
            }
            col.addView(c)
        }

        // ---------- time of day & weekday
        val byPart = HashMap<String, ArrayList<Double>>()
        val byWeekday = HashMap<Int, ArrayList<Double>>()
        val cal = Calendar.getInstance()
        for (d in Lab.days()) {
            val s = Lab.session(d) ?: continue
            cal.timeInMillis = s.optLong("time")
            val hr = cal.get(Calendar.HOUR_OF_DAY)
            val part = when { hr < 12 -> "🌅 Morning"; hr < 17 -> "☀️ Afternoon"; else -> "🌙 Evening" }
            byPart.getOrPut(part) { ArrayList() }.add(s.optDouble("score", 0.0))
            byWeekday.getOrPut(cal.get(Calendar.DAY_OF_WEEK)) { ArrayList() }.add(s.optDouble("score", 0.0))
        }
        col.addView(a.section("WHEN YOU ARE SHARPEST"))
        val tc = a.card()
        for ((part, v) in byPart.entries.sortedByDescending { it.value.average() }) {
            tc.addView(a.resultRow("$part (${v.size})", "${v.average().roundToInt()}"))
        }
        val names = arrayOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val bestDay = byWeekday.entries.filter { it.value.size >= 2 }.maxByOrNull { it.value.average() }
        if (bestDay != null) tc.addView(a.label("Best weekday so far: ${names[bestDay.key]}", 13f, C.ACCENT2, true).lin(t = a.dp(6)))
        col.addView(tc)

        val note = a.card()
        note.addView(a.label("🧠 Read this wisely", 14f, C.TEXT, true))
        note.addView(a.label("Tags show links, not proof: maybe you drink coffee on days you slept badly. To find real causes, " +
            "run an experiment in 🔬 — the coin flip removes that trap.", 12f, C.SUB).lin(t = a.dp(4)))
        col.addView(note)
        return sv
    }
}

// ===================================================================== 🔬 EXPERIMENTS

class ExperimentsTab(private val a: MainActivity) {
    private class Template(val icon: String, val name: String, val action: String)

    private val templates = listOf(
        Template("📵", "Screens off before bed", "No phone or laptop after 10 pm"),
        Template("☕", "Morning tea / coffee", "Have tea or coffee before the test"),
        Template("🏃", "Evening exercise", "30 minutes of exercise in the evening"),
        Template("🧘", "Meditation", "10 minutes of meditation before sleep"),
        Template("💧", "Water", "Drink 2 litres of water during the day"),
        Template("🍽️", "Early dinner", "Finish dinner 3 hours before sleep"),
        Template("🚶", "Morning walk", "15-minute walk in daylight before the test")
    )

    fun build(): View {
        val (sv, col) = a.page()
        col.addView(a.header("Experiments", "Real science on yourself: randomized, balanced, measured."))
        val e = Lab.active()
        if (e != null) showActive(col, e) else {
            val c = a.card(0xFF12303A.toInt())
            c.addView(a.label("🎲 How a personal trial works", 15f, C.TEXT, true))
            c.addView(a.label(
                "You choose something to test. Each day the app randomly decides: DO IT (B) or a normal day (A). " +
                    "The next morning's test measures the effect. Because chance picks the days, not your mood, " +
                    "the comparison is fair, just like a medical trial.",
                13f, C.SUB).lin(t = a.dp(6)))
            col.addView(c)
            col.addView(a.section("START AN EXPERIMENT"))
            for (t in templates) {
                val c2 = a.card()
                val row = a.hbox()
                row.addView(a.label(t.icon, 26f).lin(WRAP, WRAP, r = a.dp(12)))
                val mid = a.vbox()
                mid.addView(a.label(t.name, 15f, C.TEXT, true))
                mid.addView(a.label(t.action, 12f, C.SUB))
                row.addView(mid.lin(0, WRAP, 1f))
                row.addView(a.label("▶", 18f, C.ACCENT, true))
                c2.addView(row)
                c2.setOnClickListener { setup(t.icon, t.name, t.action) }
                col.addView(c2)
            }
            col.addView(a.pill("＋  Design your own experiment", C.CARD2) { custom() }.lin(l = a.dp(14), t = a.dp(8), r = a.dp(14)))
        }

        // ---------- past experiments
        val all = Lab.experiments()
        val past = (0 until all.length()).mapNotNull { all.optJSONObject(it) }.filter { it != e }.reversed()
        if (past.isNotEmpty()) {
            col.addView(a.section("PAST EXPERIMENTS"))
            for (p in past) col.addView(resultCard(p, false))
        }
        return sv
    }

    private fun showActive(col: LinearLayout, e: JSONObject) {
        val today = Day.key()
        val i = Lab.dayIndex(e, today)
        val len = e.optInt("len")
        col.addView(a.section("RUNNING NOW"))
        val c = a.card(0xFF12303A.toInt())
        c.addView(a.label("${e.optString("icon")} ${e.optString("name")}", 18f, C.TEXT, true))
        c.addView(a.label("B = ${e.optString("action")}", 13f, C.SUB))
        c.addView(a.bar(minOf(i + 1, len) / len.toFloat(), C.ACCENT, 8))
        c.addView(a.label(if (i >= len) "All $len days done · today's test is the last measurement" else "Day ${i + 1} of $len", 12f, C.SUB).lin(t = a.dp(4)))
        // calendar strip
        val plan = e.optString("plan")
        val strip = a.hbox()
        strip.setPadding(0, a.dp(10), 0, 0)
        for (k in plan.indices) {
            val v = a.label(plan[k].toString(), 10f, if (k == i) C.BG else C.TEXT, true)
            v.gravity = Gravity.CENTER
            val bg = when {
                k > i -> C.CARD2
                plan[k] == 'B' -> C.ACCENT2
                else -> C.LINE
            }
            v.background = rounded(if (k == i) C.GOLD else bg, a.dpf(6f))
            if (k > i) v.text = "?"
            strip.addView(v.lin(0, a.dp(22), 1f, a.dp(1), 0, a.dp(1), 0))
        }
        c.addView(strip)
        c.addView(a.label("Future days stay hidden (?) so you can't plan around them.", 11f, C.SUB).lin(t = a.dp(4)))
        val today2 = Lab.condition(e, today)
        c.addView(a.label(when (today2) { 'B' -> "👉 Today: DO IT"; 'A' -> "👉 Today: normal day"; else -> "👉 Take today's test to finish" }, 16f,
            if (today2 == 'B') C.ACCENT2 else C.TEXT, true).lin(t = a.dp(8)))
        col.addView(c)
        col.addView(resultCard(e, true))
        col.addView(a.pill("■  Stop this experiment", 0xFF7F1D1D.toInt()) {
            AlertDialog.Builder(a)
                .setMessage("Stop the experiment now? The result so far is kept.")
                .setPositiveButton("Stop") { _, _ -> Lab.stopExperiment(e.optLong("id")); a.refresh() }
                .setNegativeButton("Cancel", null)
                .show()
        }.lin(l = a.dp(14), t = a.dp(8), r = a.dp(14)))
    }

    private fun resultCard(e: JSONObject, running: Boolean): View {
        val c = a.card()
        if (!running) c.addView(a.label("${e.optString("icon")} ${e.optString("name")} · ${e.optInt("len")} days", 15f, C.TEXT, true))
        val res = Lab.result(e) { it.optDouble("score", Double.NaN) }
        val bars = AbBars(a)
        bars.a = if (res.a.isEmpty()) 0.0 else Stat.mean(res.a)
        bars.b = if (res.b.isEmpty()) 0.0 else Stat.mean(res.b)
        bars.nA = res.a.size
        bars.nB = res.b.size
        c.addView(bars, LinearLayout.LayoutParams(MATCH, a.dp(150)).apply { topMargin = a.dp(6) })
        val (word, color) = Stat.verdict(res.t, res.a.size, res.b.size)
        val diff = res.diff
        val headline = when {
            res.a.size < 3 || res.b.size < 3 -> "Collecting data: ${res.a.size} normal and ${res.b.size} do-it mornings so far (3 + 3 needed)."
            diff >= 0 -> "Doing it gave you +${String.format(Locale.US, "%.1f", diff)} points the next morning."
            else -> "Doing it cost you ${String.format(Locale.US, "%.1f", abs(diff))} points the next morning."
        }
        c.addView(a.label(headline, 14f, C.TEXT, true).lin(t = a.dp(4)))
        c.addView(a.label("Verdict: $word" + String.format(Locale.US, "  (t = %.2f)", res.t), 13f, color, true).lin(t = a.dp(2)))
        // per ability
        if (res.a.size >= 2 && res.b.size >= 2) {
            for (m in Lab.METRICS) {
                val r = Lab.result(e) { Lab.value(it, m) }
                if (r.a.size < 2 || r.b.size < 2) continue
                val better = if (m.lowerIsBetter) r.diff < 0 else r.diff > 0
                c.addView(a.resultRow("${m.icon} ${m.name}",
                    m.format(Stat.mean(r.a)) + " → " + m.format(Stat.mean(r.b)), if (better) C.ACCENT2 else C.ORANGE))
            }
        }
        return c
    }

    private fun setup(icon: String, name: String, action: String) {
        val body = a.vbox()
        var len = 14
        val lr = a.hbox()
        fun draw() {
            lr.removeAllViews()
            for (n in listOf(14, 20, 28)) lr.addView(a.chip("$n days", n == len) { len = n; draw() })
        }
        draw()
        body.addView(a.label("B = $action", 14f, C.TEXT, true))
        body.addView(a.label("Half of the days will be B, half A, in a random order. Take the test every morning.", 12f, C.SUB).lin(t = a.dp(4)))
        body.addView(a.label("LENGTH (longer = more certain)", 11f, C.SUB, true).lin(t = a.dp(12)))
        body.addView(lr.lin(t = a.dp(6)))
        var dlg: AlertDialog? = null
        body.addView(a.pill("🎲  Flip the coins and start", C.ACCENT) {
            Lab.startExperiment(icon, name, action, len)
            dlg?.dismiss()
            a.toast("🔬 Experiment started. Check the Today tab every morning.")
            a.refresh()
        }.lin(t = a.dp(12)))
        dlg = a.sheet("$icon $name", body)
    }

    private fun custom() {
        val body = a.vbox()
        val name = a.input("Name, e.g. Cold shower")
        val action = a.input("What you do on B days")
        val icon = a.input("Emoji", value = "🧪")
        body.addView(name)
        body.addView(action)
        body.addView(icon)
        AlertDialog.Builder(a)
            .setTitle("Design your experiment")
            .setView(a.padded(body))
            .setPositiveButton("Next") { _, _ ->
                val n = name.text.toString().trim()
                val ac = action.text.toString().trim()
                if (n.isEmpty() || ac.isEmpty()) a.toast("Give it a name and an action")
                else setup(icon.text.toString().trim().ifEmpty { "🧪" }, n, ac)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
