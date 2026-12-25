package com.scrollblocker.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/** The pictures on the intro slides, drawn in code (white and grey only, follows night mode). */
class IllustrationView(context: Context) : View(context) {

    var kind: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        if (s <= 0f) return
        canvas.save()
        canvas.translate((width - s) / 2f, (height - s) / 2f)

        fillCircle(canvas, s / 2f, s / 2f, s * 0.47f, CARD)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.012f
        p.color = DARK
        canvas.drawCircle(s / 2f, s / 2f, s * 0.47f, p)

        when (kind) {
            0 -> drawBlock(canvas, s)
            1 -> drawLimit(canvas, s)
            2 -> drawChoose(canvas, s)
            else -> drawPrivacy(canvas, s)
        }
        canvas.restore()
    }

    // ---- small drawing helpers ----

    private fun fillRound(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
        c.drawRoundRect(RectF(l, t, r, b), rad, rad, p)
    }

    private fun fillCircle(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
        c.drawCircle(x, y, r, p)
    }

    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, color: Int) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = w
        p.color = color
        c.drawLine(x1, y1, x2, y2, p)
    }

    private fun drawShield(c: Canvas, cx: Float, cy: Float, w: Float, h: Float, fill: Int, tick: Int) {
        val l = cx - w / 2f
        val r = cx + w / 2f
        val t = cy - h / 2f
        val b = cy + h / 2f
        val path = Path()
        path.moveTo(cx, t)
        path.lineTo(r, t + h * 0.15f)
        path.lineTo(r, t + h * 0.5f)
        path.cubicTo(r, t + h * 0.78f, cx + w * 0.2f, t + h * 0.92f, cx, b)
        path.cubicTo(cx - w * 0.2f, t + h * 0.92f, l, t + h * 0.78f, l, t + h * 0.5f)
        path.lineTo(l, t + h * 0.15f)
        path.close()
        p.style = Paint.Style.FILL
        p.color = fill
        c.drawPath(path, p)

        val mark = Path()
        mark.moveTo(cx - w * 0.22f, cy - h * 0.02f)
        mark.lineTo(cx - w * 0.05f, cy + h * 0.12f)
        mark.lineTo(cx + w * 0.24f, cy - h * 0.16f)
        p.style = Paint.Style.STROKE
        p.strokeWidth = w * 0.11f
        p.color = tick
        c.drawPath(mark, p)
    }

    // ---- slide 1: a feed with a "no" sign ----

    private fun drawBlock(c: Canvas, s: Float) {
        val pw = s * 0.34f
        val ph = s * 0.62f
        val left = (s - pw) / 2f
        val top = (s - ph) / 2f
        fillRound(c, left, top, left + pw, top + ph, s * 0.05f, BG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.014f
        p.color = TEXT
        c.drawRoundRect(RectF(left, top, left + pw, top + ph), s * 0.05f, s * 0.05f, p)

        for (i in 0 until 3) {
            val y = top + s * 0.05f + i * s * 0.18f
            fillRound(c, left + s * 0.03f, y, left + pw - s * 0.03f, y + s * 0.15f, s * 0.02f, CARD2)
            fillCircle(c, left + s * 0.07f, y + s * 0.04f, s * 0.017f, LIGHT)
            fillRound(c, left + s * 0.1f, y + s * 0.03f, left + pw - s * 0.08f, y + s * 0.05f, s * 0.01f, LIGHT)
            fillRound(c, left + s * 0.05f, y + s * 0.08f, left + pw - s * 0.05f, y + s * 0.13f, s * 0.012f, DARK)
        }

        val cx = s / 2f
        val cy = s / 2f
        val r = s * 0.2f
        fillCircle(c, cx, cy, r, (BG and 0x00FFFFFF) or (0xDD shl 24))
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.04f
        p.color = TEXT
        c.drawCircle(cx, cy, r, p)
        val d = r * 0.7071f
        c.drawLine(cx - d, cy - d, cx + d, cy + d, p)
    }

    // ---- slide 2: a time ring with a padlock ----

    private fun drawLimit(c: Canvas, s: Float) {
        val cx = s / 2f
        val cy = s / 2f
        val r = s * 0.33f
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.05f
        p.color = DARK
        c.drawCircle(cx, cy, r, p)
        p.color = LIGHT
        c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 270f, false, p)

        val bw = s * 0.2f
        val bh = s * 0.15f
        val bl = cx - bw / 2f
        val bt = cy - s * 0.005f
        fillRound(c, bl, bt, bl + bw, bt + bh, s * 0.025f, TEXT)

        val sr = s * 0.062f
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.03f
        p.color = TEXT
        c.drawArc(RectF(cx - sr, bt - sr * 1.7f, cx + sr, bt + sr * 0.3f), 180f, 180f, false, p)
        c.drawLine(cx - sr, bt - sr * 0.7f, cx - sr, bt, p)
        c.drawLine(cx + sr, bt - sr * 0.7f, cx + sr, bt, p)
        fillCircle(c, cx, bt + bh * 0.45f, s * 0.017f, BG)
    }

    // ---- slide 3: pick your apps + protection shield ----

    private fun drawChoose(c: Canvas, s: Float) {
        val t = s * 0.15f
        val gap = s * 0.035f
        val x0 = (s - (3 * t + 2 * gap)) / 2f
        val y0 = s * 0.15f
        val ticked = setOf(0, 4, 5)
        for (i in 0 until 9) {
            val x = x0 + (i % 3) * (t + gap)
            val y = y0 + (i / 3) * (t + gap)
            fillRound(c, x, y, x + t, y + t, s * 0.03f, CARD2)
            fillCircle(c, x + t / 2f, y + t / 2f, t * 0.22f, LIGHT)
            if (i in ticked) {
                val bx = x + t
                val by = y
                fillCircle(c, bx, by, s * 0.034f, TEXT)
                p.style = Paint.Style.STROKE
                p.strokeWidth = s * 0.008f
                p.color = BG
                val mark = Path()
                mark.moveTo(bx - s * 0.015f, by)
                mark.lineTo(bx - s * 0.004f, by + s * 0.011f)
                mark.lineTo(bx + s * 0.017f, by - s * 0.012f)
                c.drawPath(mark, p)
            }
        }
        drawShield(c, s / 2f, s * 0.79f, s * 0.2f, s * 0.24f, TEXT, BG)
    }

    // ---- slide 4: nothing leaves your phone ----

    private fun drawPrivacy(c: Canvas, s: Float) {
        drawShield(c, s / 2f, s * 0.58f, s * 0.36f, s * 0.42f, TEXT, BG)

        fillCircle(c, s * 0.43f, s * 0.225f, s * 0.05f, LIGHT)
        fillCircle(c, s * 0.5f, s * 0.19f, s * 0.065f, LIGHT)
        fillCircle(c, s * 0.57f, s * 0.225f, s * 0.05f, LIGHT)
        fillRound(c, s * 0.43f, s * 0.2f, s * 0.57f, s * 0.275f, s * 0.035f, LIGHT)
        line(c, s * 0.63f, s * 0.12f, s * 0.37f, s * 0.31f, s * 0.05f, CARD)
        line(c, s * 0.63f, s * 0.12f, s * 0.37f, s * 0.31f, s * 0.026f, TEXT)
    }
}

/** The little dots under the slide. */
class DotsView(context: Context) : View(context) {
    var count: Int = 4
    var index: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val step = width.toFloat() / count
        val cy = height / 2f
        for (i in 0 until count) {
            val active = i == index
            p.color = if (active) TEXT else DARK
            canvas.drawCircle(step * (i + 0.5f), cy, if (active) height * 0.38f else height * 0.26f, p)
        }
    }
}

/** Four intro slides shown the first time the app opens. Swipe or use the buttons. */
class OnboardingView(context: Context, private val onDone: () -> Unit) : LinearLayout(context) {

    private val titles = arrayOf(
        "Stop endless scrolling",
        "Set a limit. Then it locks.",
        "You are in control",
        "Your data stays with you"
    )

    private val bodies = arrayOf(
        "Scroll Blocker keeps you away from Instagram Reels and YouTube Shorts. " +
            "Instagram Home and Search can send you straight to Messages instead.",
        "Pick a daily screen-time limit (4 hours to start). When you reach it, the apps you chose " +
            "are blocked for 24 hours. You can also start a timer any time. Once locked, there is no way back.",
        "Choose exactly which apps to block. Turn on the ad blocker. Protect the app from being " +
            "uninstalled with your own secret question. Night mode is one tap away.",
        "We save nothing about you. No account, no internet, no tracking. " +
            "Everything stays on your phone, so feel free to use it."
    )

    private var index = 0
    private var downX = 0f

    private val art = IllustrationView(context)
    private val titleView = TextView(context)
    private val bodyView = TextView(context)
    private val dots = DotsView(context)
    private val skip = TextView(context)
    private val back = TextView(context)
    private val next = TextView(context)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun pill(color: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = dp(30).toFloat()
        return d
    }

    init {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(BG)
        setPadding(dp(24), dp(12), dp(24), dp(24))
        isClickable = true

        skip.text = "Skip"
        skip.textSize = 16f
        skip.setTextColor(GREY)
        skip.gravity = Gravity.END
        skip.setPadding(dp(8), dp(8), dp(8), dp(8))
        skip.setOnClickListener { onDone() }
        addView(skip, LinearLayout.LayoutParams(MATCH, WRAP))

        addView(art, LinearLayout.LayoutParams(MATCH, 0, 1f))

        titleView.textSize = 26f
        titleView.setTextColor(TEXT)
        titleView.setTypeface(titleView.typeface, Typeface.BOLD)
        titleView.gravity = Gravity.CENTER
        addView(titleView, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(16) })

        bodyView.textSize = 16f
        bodyView.setTextColor(GREY)
        bodyView.gravity = Gravity.CENTER
        bodyView.setLineSpacing(0f, 1.15f)
        addView(bodyView, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        addView(dots, LinearLayout.LayoutParams(dp(90), dp(12)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(20)
        })

        val buttons = LinearLayout(context)
        buttons.orientation = LinearLayout.HORIZONTAL

        back.text = "Back"
        back.textSize = 17f
        back.setTextColor(TEXT)
        back.setTypeface(back.typeface, Typeface.BOLD)
        back.gravity = Gravity.CENTER
        back.background = pill(CARD2)
        back.setPadding(0, dp(16), 0, dp(16))
        back.setOnClickListener { goBack() }

        next.textSize = 17f
        next.setTextColor(BG)
        next.setTypeface(next.typeface, Typeface.BOLD)
        next.gravity = Gravity.CENTER
        next.background = pill(TEXT)
        next.setPadding(0, dp(16), 0, dp(16))
        next.setOnClickListener { goNext() }

        buttons.addView(back, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(10) })
        buttons.addView(next, LinearLayout.LayoutParams(0, WRAP, 2f))
        addView(buttons, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(20) })

        // swipe left / right
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> downX = e.x
                MotionEvent.ACTION_UP -> {
                    val dx = e.x - downX
                    if (dx < -dp(60)) goNext() else if (dx > dp(60)) goBack()
                }
            }
            true
        }

        update()
    }

    private fun goNext() {
        if (index < titles.size - 1) {
            index++
            update()
        } else {
            onDone()
        }
    }

    private fun goBack() {
        if (index > 0) {
            index--
            update()
        }
    }

    private fun update() {
        art.kind = index
        titleView.text = titles[index]
        bodyView.text = bodies[index]
        dots.index = index
        back.visibility = if (index == 0) View.INVISIBLE else View.VISIBLE
        skip.visibility = if (index == titles.size - 1) View.INVISIBLE else View.VISIBLE
        next.text = if (index == titles.size - 1) "Get started" else "Next"
    }
}

/** A vertical layout that reports left / right swipes (used to change pages without buttons). */
class SwipeLayout(context: Context) : LinearLayout(context) {

    var onSwipe: ((Int) -> Unit)? = null

    private var downX = 0f
    private var downY = 0f
    private var swiping = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
    private val minDistance = 60 * resources.displayMetrics.density

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                swiping = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - downX
                val dy = e.y - downY
                if (!swiping && abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) swiping = true
            }
        }
        return swiping
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = e.x - downX
                if (swiping && abs(dx) > minDistance) onSwipe?.invoke(if (dx < 0f) 1 else -1)
                swiping = false
            }
            MotionEvent.ACTION_CANCEL -> swiping = false
        }
        return true
    }
}
