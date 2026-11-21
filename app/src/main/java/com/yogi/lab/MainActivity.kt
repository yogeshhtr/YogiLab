package com.yogi.lab

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** Four tabs: Today · Trends · Insights · Experiments. */
class MainActivity : AppCompatActivity() {
    private lateinit var content: FrameLayout
    private val nav = mutableListOf<Pair<TextView, TextView>>()
    private var current = 0
    private val tabs = listOf("🧪" to "Today", "📈" to "Trends", "💡" to "Insights", "🔬" to "Experiments")

    private val back = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (current != 0) {
                show(0)
            } else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        window.statusBarColor = C.BG
        window.navigationBarColor = C.CARD
        val root = vbox()
        root.setBackgroundColor(C.BG)
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        val bar = hbox()
        bar.setBackgroundColor(C.CARD)
        bar.setPadding(0, dp(6), 0, dp(6))
        tabs.forEachIndexed { i, (icon, name) ->
            val item = vbox()
            item.gravity = Gravity.CENTER
            item.background = ripple(C.CARD, 14f)
            item.setPadding(0, dp(4), 0, dp(4))
            item.setOnClickListener { if (i != current) { item.tick(); show(i) } }
            val ic = label(icon, 21f)
            ic.gravity = Gravity.CENTER
            val tx = label(name, 11f, C.SUB, true)
            tx.gravity = Gravity.CENTER
            item.addView(ic)
            item.addView(tx)
            bar.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f))
            nav.add(ic to tx)
        }
        root.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(root)
        onBackPressedDispatcher.addCallback(this, back)
        show(0)
        Remind.schedule(this)
    }

    override fun onResume() {
        super.onResume()
        back.isEnabled = true
        refresh()   // coming back from a test
    }

    fun show(i: Int) {
        current = i
        content.removeAllViews()
        val v: View = when (i) {
            0 -> TodayTab(this).build()
            1 -> TrendsTab(this).build()
            2 -> InsightsTab(this).build()
            else -> ExperimentsTab(this).build()
        }
        content.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
        nav.forEachIndexed { j, (ic, tx) ->
            val on = j == i
            tx.setTextColor(if (on) C.ACCENT else C.SUB)
            ic.alpha = if (on) 1f else 0.5f
            ic.scaleX = if (on) 1.15f else 1f
            ic.scaleY = if (on) 1.15f else 1f
        }
    }

    fun refresh() {
        if (!::content.isInitialized) return
        val y = (content.getChildAt(0) as? ScrollView)?.scrollY ?: 0
        show(current)
        val sv = content.getChildAt(0) as? ScrollView
        sv?.post { sv.scrollTo(0, y) }
    }

    fun startTest() {
        startActivity(Intent(this, TestActivity::class.java))
    }

    fun askNotify() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 5)
        }
    }
}
