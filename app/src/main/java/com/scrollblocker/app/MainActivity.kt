package com.scrollblocker.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

// Only black, grey and white
private val BG = 0xFF000000.toInt()
private val CARD = 0xFF161616.toInt()
private val CARD2 = 0xFF1F1F1F.toInt()
private val WHITE = 0xFFFFFFFF.toInt()
private val LIGHT = 0xFFBDBDBD.toInt()
private val GREY = 0xFF9A9A9A.toInt()
private val DARK = 0xFF2A2A2A.toInt()
private val BTN = 0xFF3A3A3A.toInt()

enum class IconKind { CLOCK, GRID, HOME, GEAR, CHECK, BOLT, SHIELD, PHONE, CHEVRON }

/** Simple line icons drawn in code, so no image files are needed. */
class IconView(context: Context, private val kind: IconKind, private var tint: Int = WHITE) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun setTint(c: Int) {
        tint = c
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        if (s <= 0f) return
        canvas.save()
        canvas.translate((width - s) / 2f, (height - s) / 2f)
        p.color = tint
        p.strokeWidth = s * 0.08f
        p.style = Paint.Style.STROKE
        when (kind) {
            IconKind.CLOCK -> {
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.4f, p)
                canvas.drawLine(s * 0.5f, s * 0.5f, s * 0.5f, s * 0.26f, p)
                canvas.drawLine(s * 0.5f, s * 0.5f, s * 0.68f, s * 0.5f, p)
            }
            IconKind.GRID -> {
                p.style = Paint.Style.FILL
                val a = s * 0.14f
                val b = s * 0.54f
                val z = s * 0.32f
                val r = s * 0.07f
                canvas.drawRoundRect(RectF(a, a, a + z, a + z), r, r, p)
                canvas.drawRoundRect(RectF(b, a, b + z, a + z), r, r, p)
                canvas.drawRoundRect(RectF(a, b, a + z, b + z), r, r, p)
                canvas.drawRoundRect(RectF(b, b, b + z, b + z), r, r, p)
            }
            IconKind.HOME -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(s * 0.5f, s * 0.1f)
                    lineTo(s * 0.92f, s * 0.48f)
                    lineTo(s * 0.8f, s * 0.48f)
                    lineTo(s * 0.8f, s * 0.88f)
                    lineTo(s * 0.6f, s * 0.88f)
                    lineTo(s * 0.6f, s * 0.62f)
                    lineTo(s * 0.4f, s * 0.62f)
                    lineTo(s * 0.4f, s * 0.88f)
                    lineTo(s * 0.2f, s * 0.88f)
                    lineTo(s * 0.2f, s * 0.48f)
                    lineTo(s * 0.08f, s * 0.48f)
                    close()
                }
                canvas.drawPath(path, p)
            }
            IconKind.GEAR -> {
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.26f, p)
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.09f, p)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    val c = Math.cos(ang).toFloat()
                    val sn = Math.sin(ang).toFloat()
                    canvas.drawLine(
                        s * 0.5f + c * s * 0.3f, s * 0.5f + sn * s * 0.3f,
                        s * 0.5f + c * s * 0.44f, s * 0.5f + sn * s * 0.44f, p
                    )
                }
            }
            IconKind.CHECK -> {
                p.style = Paint.Style.FILL
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.42f, p)
                p.style = Paint.Style.STROKE
                p.color = BG
                p.strokeWidth = s * 0.09f
                val path = Path().apply {
                    moveTo(s * 0.3f, s * 0.52f)
                    lineTo(s * 0.45f, s * 0.66f)
                    lineTo(s * 0.71f, s * 0.36f)
                }
                canvas.drawPath(path, p)
            }
            IconKind.BOLT -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(s * 0.6f, s * 0.06f)
                    lineTo(s * 0.22f, s * 0.56f)
                    lineTo(s * 0.46f, s * 0.56f)
                    lineTo(s * 0.38f, s * 0.94f)
                    lineTo(s * 0.78f, s * 0.42f)
                    lineTo(s * 0.54f, s * 0.42f)
                    close()
                }
                canvas.drawPath(path, p)
            }
            IconKind.SHIELD -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(s * 0.5f, s * 0.08f)
                    lineTo(s * 0.86f, s * 0.22f)
                    lineTo(s * 0.86f, s * 0.5f)
                    cubicTo(s * 0.86f, s * 0.74f, s * 0.68f, s * 0.88f, s * 0.5f, s * 0.95f)
                    cubicTo(s * 0.32f, s * 0.88f, s * 0.14f, s * 0.74f, s * 0.14f, s * 0.5f)
                    lineTo(s * 0.14f, s * 0.22f)
                    close()
                }
                canvas.drawPath(path, p)
                p.style = Paint.Style.STROKE
                p.color = BG
                p.strokeWidth = s * 0.08f
                val tick = Path().apply {
                    moveTo(s * 0.32f, s * 0.5f)
                    lineTo(s * 0.45f, s * 0.63f)
                    lineTo(s * 0.68f, s * 0.36f)
                }
                canvas.drawPath(tick, p)
            }
            IconKind.PHONE -> {
                canvas.drawRoundRect(RectF(s * 0.27f, s * 0.07f, s * 0.73f, s * 0.93f), s * 0.09f, s * 0.09f, p)
                canvas.drawLine(s * 0.44f, s * 0.8f, s * 0.56f, s * 0.8f, p)
            }
            IconKind.CHEVRON -> {
                val path = Path().apply {
                    moveTo(s * 0.36f, s * 0.2f)
                    lineTo(s * 0.66f, s * 0.5f)
                    lineTo(s * 0.36f, s * 0.8f)
                }
                canvas.drawPath(path, p)
            }
        }
        canvas.restore()
    }
}

/** The big circle on the Home screen. */
class RingView(context: Context) : View(context) {
    var fraction = 0f
    var title = "OFF"
    var subtitle = "Tap to Start"

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = DARK }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = LIGHT
        strokeCap = Paint.Cap.ROUND
    }
    private val t1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val t2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = GREY
        textAlign = Paint.Align.CENTER
    }

    fun update(newTitle: String, newSubtitle: String, newFraction: Float) {
        title = newTitle
        subtitle = newSubtitle
        fraction = newFraction.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val sw = w * 0.06f
        track.strokeWidth = sw
        arc.strokeWidth = sw
        val r = RectF(sw, sw, w - sw, w - sw)
        canvas.drawArc(r, 0f, 360f, false, track)
        if (fraction > 0f) canvas.drawArc(r, -90f, 360f * fraction, false, arc)
        t1.textSize = w * 0.17f
        t2.textSize = w * 0.065f
        canvas.drawText(title, w / 2f, w / 2f + t1.textSize * 0.1f, t1)
        canvas.drawText(subtitle, w / 2f, w / 2f + w * 0.16f, t2)
    }
}

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences(ScrollBlockerService.PREFS, Context.MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())
    private val refresher = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 1000)
        }
    }

    private var binding = false

    // pages
    private lateinit var homePage: View
    private lateinit var autoPage: View
    private val navIcons = mutableListOf<IconView>()
    private val navLabels = mutableListOf<TextView>()
    private val navLines = mutableListOf<View>()

    // home
    private lateinit var ring: RingView
    private lateinit var blockingInLabel: TextView
    private lateinit var blockingInValue: TextView
    private lateinit var useValue: TextView
    private lateinit var autoSwitch: Switch
    private lateinit var lastBlocked: TextView

    // auto block / timer
    private lateinit var tabAuto: TextView
    private lateinit var tabTimer: TextView
    private lateinit var autoPanel: LinearLayout
    private lateinit var timerPanel: LinearLayout
    private lateinit var setupDesc: TextView
    private lateinit var limitValue: TextView
    private lateinit var igSwitch: Switch
    private lateinit var timerStatus: TextView
    private lateinit var startTimerBtn: TextView
    private val chips = mutableListOf<Pair<Int, TextView>>()
    private var pendingLimitMin = 240
    private var timerMin = 60

    // ---- Small helpers ---------------------------------------------------------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = t
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun column(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        views.forEach { addView(it) }
    }

    private fun cardBox(color: Int = CARD): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(color, 22)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun rowBox(color: Int = CARD): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(color, 22)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(top) }

    private fun greySwitch(): Switch = Switch(this).apply {
        val checked = intArrayOf(android.R.attr.state_checked)
        val none = intArrayOf()
        thumbTintList = ColorStateList(arrayOf(checked, none), intArrayOf(WHITE, LIGHT))
        trackTintList = ColorStateList(arrayOf(checked, none), intArrayOf(0xFF6B6B6B.toInt(), BTN))
    }

    private fun fmtMs(ms: Long): String {
        val m = ms / 60000
        return "${m / 60}h ${m % 60}m"
    }

    private fun fmtMin(min: Int): String = "${min / 60}h ${min % 60}m"

    private fun timeText(ms: Long): String =
        SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(ms))

    // ---- Build screens ---------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }
        root.addView(topBar(), LinearLayout.LayoutParams(MATCH, dp(56)))

        val content = FrameLayout(this)
        homePage = buildHome()
        autoPage = buildAuto()
        content.addView(homePage, FrameLayout.LayoutParams(MATCH, MATCH))
        content.addView(autoPage, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(bottomNav(), LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(root)

        showPage(0)
        showTab(false)
    }

    private fun topBar(): View {
        val bar = FrameLayout(this)
        bar.addView(
            tv("Scroll Blocker", 22f, WHITE, true),
            FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER)
        )
        val gear = IconView(this, IconKind.GEAR, WHITE).apply {
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        bar.addView(
            gear,
            FrameLayout.LayoutParams(dp(28), dp(28), Gravity.END or Gravity.CENTER_VERTICAL).apply {
                rightMargin = dp(20)
            }
        )
        return bar
    }

    private fun buildHome(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }

        ring = RingView(this).apply { setOnClickListener { onRingTap() } }
        col.addView(ring, LinearLayout.LayoutParams(dp(250), dp(250)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(16)
            bottomMargin = dp(28)
        })

        // stats card
        blockingInLabel = tv("Blocking in", 13f, GREY)
        blockingInValue = tv("4h 0m", 24f, WHITE, true)
        useValue = tv("0h 0m", 24f, WHITE, true)
        val stats = rowBox()
        stats.addView(IconView(this, IconKind.CLOCK, GREY), LinearLayout.LayoutParams(dp(32), dp(32)))
        stats.addView(
            column(blockingInLabel, blockingInValue),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12) }
        )
        stats.addView(
            View(this).apply { setBackgroundColor(0xFF333333.toInt()) },
            LinearLayout.LayoutParams(dp(1), dp(48))
        )
        stats.addView(
            IconView(this, IconKind.PHONE, GREY),
            LinearLayout.LayoutParams(dp(28), dp(32)).apply { leftMargin = dp(14) }
        )
        stats.addView(
            column(tv("Phone use today", 13f, GREY), useValue),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12) }
        )
        col.addView(stats, lp())

        // Auto Block Mode card
        autoSwitch = greySwitch().apply {
            setOnCheckedChangeListener { _, on ->
                if (binding) return@setOnCheckedChangeListener
                if (!on && ScrollBlockerService.lockUntilMs(prefs) > 0L) {
                    Toast.makeText(this@MainActivity, "Can't turn off while a block is running", Toast.LENGTH_SHORT).show()
                    refresh()
                    return@setOnCheckedChangeListener
                }
                prefs.edit().putBoolean(ScrollBlockerService.KEY_LIMIT_ENABLED, on).apply()
                refresh()
            }
        }
        val autoCard = rowBox()
        autoCard.addView(IconView(this, IconKind.SHIELD, GREY), LinearLayout.LayoutParams(dp(38), dp(38)))
        autoCard.addView(
            column(
                tv("Auto Block Mode", 19f, WHITE, true),
                tv("Block everything except your allowed apps after the limit", 13f, GREY)
            ),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(14); rightMargin = dp(8) }
        )
        autoCard.addView(autoSwitch)
        col.addView(autoCard, lp(16))

        // footer
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        footer.addView(View(this).apply { setBackgroundColor(0xFF333333.toInt()) }, LinearLayout.LayoutParams(0, dp(1), 1f))
        footer.addView(
            tv("Stay focused. Be productive.", 16f, GREY),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(14); rightMargin = dp(14) }
        )
        footer.addView(View(this).apply { setBackgroundColor(0xFF333333.toInt()) }, LinearLayout.LayoutParams(0, dp(1), 1f))
        col.addView(footer, lp(32))

        lastBlocked = tv("", 12f, GREY).apply { gravity = Gravity.CENTER }
        col.addView(lastBlocked, lp(16))

        return ScrollView(this).apply { addView(col) }
    }

    private fun buildAuto(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }

        // Timer | Auto Block tabs
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(0xFF111111.toInt(), 26)
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        tabTimer = tv("Timer", 17f, GREY, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener { showTab(true) }
        }
        tabAuto = tv("Auto Block", 17f, WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener { showTab(false) }
        }
        tabs.addView(tabTimer, LinearLayout.LayoutParams(0, WRAP, 1f))
        tabs.addView(tabAuto, LinearLayout.LayoutParams(0, WRAP, 1f))
        col.addView(tabs, lp())

        // ---------- Auto Block panel ----------
        autoPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        setupDesc = tv("", 14f, GREY)
        val setup = rowBox()
        setup.addView(IconView(this, IconKind.BOLT, LIGHT), LinearLayout.LayoutParams(dp(34), dp(34)))
        setup.addView(
            column(tv("Auto Block Setup", 20f, WHITE, true), setupDesc),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(14) }
        )
        autoPanel.addView(setup, lp(16))

        limitValue = tv("4h 0m", 30f, WHITE, true)
        val limitRow = rowBox(CARD2).apply { setOnClickListener { showLimitDialog() } }
        limitRow.addView(IconView(this, IconKind.CLOCK, GREY), LinearLayout.LayoutParams(dp(36), dp(36)))
        limitRow.addView(
            column(limitValue, tv("Set time limit", 14f, GREY)),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(14) }
        )
        limitRow.addView(IconView(this, IconKind.CHEVRON, GREY), LinearLayout.LayoutParams(dp(24), dp(24)))
        autoPanel.addView(limitRow, lp(12))

        val apps = cardBox()
        val appsHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        appsHead.addView(IconView(this, IconKind.GRID, GREY), LinearLayout.LayoutParams(dp(32), dp(32)))
        appsHead.addView(
            column(
                tv("Apps to Block", 19f, WHITE, true),
                tv("Everything except your allowed apps", 14f, GREY)
            ),
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(14) }
        )
        apps.addView(appsHead)
        val allowedBox = rowBox(CARD2)
        allowedBox.gravity = Gravity.TOP
        allowedBox.addView(IconView(this, IconKind.CHECK, WHITE), 
