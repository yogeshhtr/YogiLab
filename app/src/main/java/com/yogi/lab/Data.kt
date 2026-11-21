package com.yogi.lab

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** Everything stays on the phone. Parsed JSON is kept in memory. */
object Store {
    private lateinit var sp: SharedPreferences
    private val cache = HashMap<String, Any>()

    fun init(ctx: Context) {
        if (!::sp.isInitialized) sp = ctx.applicationContext.getSharedPreferences("yogilab", Context.MODE_PRIVATE)
    }

    fun str(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun setStr(k: String, v: String) {
        synchronized(cache) { cache.remove(k) }
        sp.edit().putString(k, v).apply()
    }
    fun int(k: String, d: Int = 0): Int = sp.getInt(k, d)
    fun setInt(k: String, v: Int) { sp.edit().putInt(k, v).apply() }

    fun obj(k: String): JSONObject = synchronized(cache) {
        (cache[k] as? JSONObject) ?: (try { JSONObject(str(k, "{}")) } catch (_: Exception) { JSONObject() }).also { cache[k] = it }
    }
    fun setObj(k: String, o: JSONObject) {
        setStr(k, o.toString())
        synchronized(cache) { cache[k] = o }
    }
    fun arr(k: String): JSONArray = synchronized(cache) {
        (cache[k] as? JSONArray) ?: (try { JSONArray(str(k, "[]")) } catch (_: Exception) { JSONArray() }).also { cache[k] = it }
    }
    fun setArr(k: String, a: JSONArray) {
        setStr(k, a.toString())
        synchronized(cache) { cache[k] = a }
    }
}

object Day {
    private val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fun key(t: Long = System.currentTimeMillis()): String = synchronized(keyFmt) { keyFmt.format(Date(t)) }
    fun cal(daysAgo: Int): Calendar {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return c
    }
    fun ago(n: Int): String = key(cal(n).timeInMillis)

    /** "2026-11-21" + n days */
    fun plus(day: String, n: Int): String {
        val c = Calendar.getInstance()
        try {
            c.time = synchronized(keyFmt) { keyFmt.parse(day) } ?: Date()
        } catch (_: Exception) {
        }
        c.add(Calendar.DAY_OF_YEAR, n)
        return key(c.timeInMillis)
    }

    fun parse(day: String): Date = try { synchronized(keyFmt) { keyFmt.parse(day) } ?: Date() } catch (_: Exception) { Date() }
}

/** One measured ability. Each is turned into 0..100 between [worst] and [best]. */
class Metric(
    val key: String, val icon: String, val name: String, val unit: String,
    val worst: Double, val best: Double, val logScale: Boolean = false, val color: Int
) {
    val lowerIsBetter: Boolean get() = best < worst

    fun points(v: Double): Double {
        if (v.isNaN() || v <= 0 && logScale) return 0.0
        val t = if (logScale) (ln(worst) - ln(v)) / (ln(worst) - ln(best)) else (v - worst) / (best - worst)
        return (t * 100).coerceIn(0.0, 100.0)
    }

    fun format(v: Double): String = when (key) {
        "rt" -> "${v.toInt()} ms"
        "tap" -> String.format(Locale.US, "%.1f /s", v)
        "jit" -> String.format(Locale.US, "%.1f mg", v)
        "span" -> "${v.toInt()} items"
        else -> "${v.toInt()} /min"
    }
}

/** Basic statistics for "is this difference real?" */
object Stat {
    fun mean(x: List<Double>): Double = if (x.isEmpty()) Double.NaN else x.sum() / x.size

    fun variance(x: List<Double>): Double {
        if (x.size < 2) return 0.0
        val m = mean(x)
        return x.sumOf { (it - m) * (it - m) } / (x.size - 1)
    }

    /** Welch's t: difference of two means divided by its standard error. */
    fun welchT(a: List<Double>, b: List<Double>): Double {
        if (a.size < 2 || b.size < 2) return 0.0
        val se = sqrt(variance(a) / a.size + variance(b) / b.size)
        return if (se < 1e-9) 0.0 else (mean(a) - mean(b)) / se
    }

    fun pearson(x: List<Double>, y: List<Double>): Double {
        if (x.size < 3 || x.size != y.size) return 0.0
        val mx = mean(x)
        val my = mean(y)
        var sxy = 0.0
        var sxx = 0.0
        var syy = 0.0
        for (i in x.indices) {
            sxy += (x[i] - mx) * (y[i] - my)
            sxx += (x[i] - mx) * (x[i] - mx)
            syy += (y[i] - my) * (y[i] - my)
        }
        return if (sxx < 1e-12 || syy < 1e-12) 0.0 else sxy / sqrt(sxx * syy)
    }

    /** Words for a t value. */
    fun verdict(t: Double, nA: Int, nB: Int): Pair<String, Int> = when {
        nA < 3 || nB < 3 -> "Need more days" to C.SUB
        abs(t) >= 2.5 -> "Very likely real" to C.GREEN
        abs(t) >= 1.7 -> "Probably real" to C.ACCENT2
        abs(t) >= 1.0 -> "Maybe — keep measuring" to C.GOLD
        else -> "No clear effect" to C.SUB
    }
}

/** Tests, sessions, life tags and experiments. */
object Lab {
    val METRICS = listOf(
        Metric("rt", "⚡", "Reaction", "ms", 450.0, 210.0, color = C.GOLD),
        Metric("tap", "👆", "Tap speed", "taps/s", 4.0, 9.0, color = C.ACCENT),
        Metric("jit", "✋", "Steadiness", "mg", 60.0, 4.0, logScale = true, color = C.ACCENT2),
        Metric("span", "🧠", "Memory", "items", 3.0, 9.0, color = C.PURPLE),
        Metric("stroop", "🎯", "Focus", "/min", 15.0, 70.0, color = C.PINK)
    )

    class Tag(val id: String, val icon: String, val name: String)

    val BUILT_IN_TAGS = listOf(
        Tag("coffee", "☕", "Tea / coffee"),
        Tag("exercise", "🏃", "Exercised yesterday"),
        Tag("screens", "📱", "Screens late last night"),
        Tag("meditate", "🧘", "Meditated"),
        Tag("breakfast", "🍳", "Had breakfast"),
        Tag("stress", "😰", "Stressed"),
        Tag("alcohol", "🍺", "Alcohol yesterday"),
        Tag("outside", "🌳", "Time outside yesterday")
    )

    fun tags(): List<Tag> {
        val custom = Store.arr("custom_tags")
        return BUILT_IN_TAGS + (0 until custom.length()).mapNotNull { i ->
            val o = custom.optJSONObject(i) ?: return@mapNotNull null
            Tag(o.optString("id"), o.optString("icon", "🏷️"), o.optString("name"))
        }
    }

    fun addTag(icon: String, name: String) {
        val a = Store.arr("custom_tags")
        a.put(JSONObject().put("id", "c" + System.currentTimeMillis()).put("icon", icon).put("name", name))
        Store.setArr("custom_tags", a)
    }

    // ---------- sessions: one per day (a retake replaces it)

    fun session(day: String): JSONObject? = Store.obj("sessions").optJSONObject(day)

    fun saveSession(values: Map<String, Double>, extra: JSONObject) {
        val all = Store.obj("sessions")
        val o = JSONObject()
        for ((k, v) in values) if (!v.isNaN()) o.put(k, v)
        val keys = extra.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            o.put(k, extra.get(k))
        }
        o.put("score", score(o))
        o.put("time", System.currentTimeMillis())
        all.put(Day.key(), o)
        Store.setObj("sessions", all)
    }

    fun value(s: JSONObject, m: Metric): Double = if (s.has(m.key)) s.optDouble(m.key, Double.NaN) else Double.NaN

    /** 0..100: the average of the metrics that were measured. */
    fun score(s: JSONObject): Double {
        val pts = METRICS.mapNotNull { m -> value(s, m).takeIf { !it.isNaN() }?.let { m.points(it) } }
        return if (pts.isEmpty()) 0.0 else pts.average()
    }

    fun days(): List<String> = Store.obj("sessions").keys().asSequence().toList().sorted()

    /** Your normal: average of the last 14 measured days before [day]. */
    fun baseline(day: String, pick: (JSONObject) -> Double): Double? {
        val prev = days().filter { it < day }.takeLast(14).mapNotNull { session(it) }.map(pick).filter { !it.isNaN() }
        return if (prev.size >= 3) prev.average() else null
    }

    fun streak(): Int {
        val all = Store.obj("sessions")
        var i = if (all.has(Day.key())) 0 else 1
        var n = 0
        while (all.has(Day.ago(i))) { n++; i++ }
        return n
    }

    // ---------- life tags per day: {"sleep": 7.5, "t": ["coffee", ...]}

    fun dayTags(day: String): JSONObject = Store.obj("daytags").optJSONObject(day) ?: JSONObject()

    fun setSleep(day: String, h: Double) {
        val all = Store.obj("daytags")
        val d = all.optJSONObject(day) ?: JSONObject()
        d.put("sleep", h)
        all.put(day, d)
        Store.setObj("daytags", all)
    }

    fun hasTag(day: String, id: String): Boolean {
        val t = dayTags(day).optJSONArray("t") ?: return false
        for (i in 0 until t.length()) if (t.optString(i) == id) return true
        return false
    }

    fun toggleTag(day: String, id: String) {
        val all = Store.obj("daytags")
        val d = all.optJSONObject(day) ?: JSONObject()
        val t = d.optJSONArray("t") ?: JSONArray()
        val out = JSONArray()
        var found = false
        for (i in 0 until t.length()) if (t.optString(i) == id) found = true else out.put(t.optString(i))
        if (!found) out.put(id)
        d.put("t", out)
        all.put(day, d)
        Store.setObj("daytags", all)
    }

    // ---------- insights

    class Effect(val icon: String, val name: String, val diff: Double, val t: Double, val nWith: Int, val nWithout: Int)

    /** Score with a tag minus score without it, for every tag (and sleep ≥ 7 h). */
    fun effects(): List<Effect> {
        val ds = days()
        val out = ArrayList<Effect>()
        fun add(icon: String, name: String, test: (String) -> Boolean?) {
            val yes = ArrayList<Double>()
            val no = ArrayList<Double>()
            for (d in ds) {
                val s = session(d) ?: continue
                when (test(d)) {
                    true -> yes.add(s.optDouble("score", 0.0))
                    false -> no.add(s.optDouble("score", 0.0))
                    null -> Unit
                }
            }
            if (yes.isEmpty() && no.isEmpty()) return
            val diff = if (yes.isNotEmpty() && no.isNotEmpty()) Stat.mean(yes) - Stat.mean(no) else 0.0
            out.add(Effect(icon, name, diff, Stat.welchT(yes, no), yes.size, no.size))
        }
        add("😴", "Slept 7 hours or more") { d ->
            val t = dayTags(d)
            if (t.has("sleep")) t.optDouble("sleep") >= 7.0 else null
        }
        for (tag in tags()) {
            add(tag.icon, tag.name) { d -> if (dayTags(d).has("t") || dayTags(d).has("sleep")) hasTag(d, tag.id) else null }
        }
        return out.sortedByDescending { if (it.nWith >= 3 && it.nWithout >= 3) abs(it.t) else -1.0 }
    }

    /** Correlation of sleep hours with the score. */
    fun sleepCorrelation(): Pair<Double, Int> {
        val x = ArrayList<Double>()
        val y = ArrayList<Double>()
        for (d in days()) {
            val t = dayTags(d)
            val s = session(d) ?: continue
            if (t.has("sleep")) {
                x.add(t.optDouble("sleep"))
                y.add(s.optDouble("score", 0.0))
            }
        }
        return Stat.pearson(x, y) to x.size
    }

    // ---------- experiments (n-of-1 randomized trials)
    // {id, name, icon, action, start: day, len, plan: "ABBA..." (B = do it), done: bool}

    fun experiments(): JSONArray = Store.arr("exps")

    fun active(): JSONObject? {
        val a = experiments()
        for (i in 0 until a.length()) {
            val e = a.optJSONObject(i) ?: continue
            // still active on the morning after the last day: that test is the final measurement
            if (!e.optBoolean("done") && dayIndex(e, Day.key()) <= e.optInt("len")) return e
        }
        return null
    }

    fun dayIndex(e: JSONObject, day: String): Int {
        val start = Day.parse(e.optString("start")).time
        val d = Day.parse(day).time
        return ((d - start + 43_200_000L) / 86_400_000L).toInt()
    }

    /** Condition of a day: 'A' (normal), 'B' (do it) or null (outside the experiment). */
    fun condition(e: JSONObject, day: String): Char? {
        val i = dayIndex(e, day)
        val plan = e.optString("plan")
        return if (i in plan.indices) plan[i] else null
    }

    /** Balanced random plan: half A, half B, shuffled; never more than 3 of the same in a row. */
    fun makePlan(len: Int): String {
        val rnd = java.util.Random()
        repeat(200) {
            val list = ArrayList<Char>()
            repeat(len / 2) { list.add('A'); list.add('B') }
            if (len % 2 == 1) list.add(if (rnd.nextBoolean()) 'A' else 'B')
            java.util.Collections.shuffle(list, rnd)
            val s = list.joinToString("")
            if (!s.contains("AAAA") && !s.contains("BBBB")) return s
        }
        return (0 until len).joinToString("") { if (it % 2 == 0) "A" else "B" }
    }

    fun startExperiment(icon: String, name: String, action: String, len: Int) {
        val a = experiments()
        for (i in 0 until a.length()) a.optJSONObject(i)?.put("done", true)
        a.put(JSONObject().put("id", System.currentTimeMillis()).put("icon", icon).put("name", name)
            .put("action", action).put("start", Day.key()).put("len", len).put("plan", makePlan(len)).put("done", false))
        Store.setArr("exps", a)
    }

    fun stopExperiment(id: Long) {
        val a = experiments()
        for (i in 0 until a.length()) {
            val e = a.optJSONObject(i) ?: continue
            if (e.optLong("id") == id) e.put("done", true)
        }
        Store.setArr("exps", a)
    }

    class Result(val a: List<Double>, val b: List<Double>) {
        val diff: Double get() = if (a.isEmpty() || b.isEmpty()) 0.0 else Stat.mean(b) - Stat.mean(a)
        val t: Double get() = Stat.welchT(b, a)
    }

    /**
     * The effect of a day's condition shows in the NEXT morning's test
     * (e.g. no phone tonight → better test tomorrow).
     */
    fun result(e: JSONObject, pick: (JSONObject) -> Double): Result {
        val a = ArrayList<Double>()
        val b = ArrayList<Double>()
        val len = e.optInt("len")
        val start = e.optString("start")
        for (i in 0 until len) {
            val day = Day.plus(start, i)
            val c = condition(e, day) ?: continue
            val s = session(Day.plus(day, 1)) ?: continue
            val v = pick(s)
            if (v.isNaN()) continue
            if (c == 'A') a.add(v) else b.add(v)
        }
        return Result(a, b)
    }

    // ---------- export

    fun csv(): String {
        val sb = StringBuilder("date,score")
        for (m in METRICS) sb.append(',').append(m.key)
        sb.append(",sleep,tags\n")
        for (d in days()) {
            val s = session(d) ?: continue
            sb.append(d).append(',').append(String.format(Locale.US, "%.1f", s.optDouble("score", 0.0)))
            for (m in METRICS) {
                val v = value(s, m)
                sb.append(',').append(if (v.isNaN()) "" else String.format(Locale.US, "%.2f", v))
            }
            val t = dayTags(d)
            sb.append(',').append(if (t.has("sleep")) t.optDouble("sleep").toString() else "")
            val arr = t.optJSONArray("t")
            val names = (0 until (arr?.length() ?: 0)).map { arr!!.optString(it) }
            sb.append(',').append(names.joinToString(";")).append('\n')
        }
        return sb.toString()
    }
}
