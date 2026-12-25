package com.scrollblocker.app

import android.app.Activity
import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.security.MessageDigest

/** Uninstall protection: the app can only be removed or switched off after the quiz is answered. */
object Guard {
    const val KEY_ON = "guard_on"
    const val KEY_HASH = "guard_answer_hash"
    const val KEY_UNLOCK_UNTIL = "guard_unlock_until"
    const val KEY_FAILS = "guard_fails"
    const val KEY_COOLDOWN_UNTIL = "guard_cooldown_until"

    const val UNLOCK_MS = 5L * 60 * 1000       // a right answer unlocks for 5 minutes
    const val COOLDOWN_MS = 10L * 60 * 1000    // 3 wrong answers = wait 10 minutes
    const val MAX_FAILS = 3

    const val OK = 0
    const val WRONG = 1
    const val COOLING = 2

    const val QUESTION = "What's your favourite app?"

    /** The answer is never stored as text, only as a hash. */
    fun hash(answer: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(answer.trim().lowercase().toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun isArmed(p: SharedPreferences): Boolean =
        p.getBoolean(KEY_ON, false) && (p.getString(KEY_HASH, "") ?: "").isNotEmpty()

    fun unlockLeftMs(p: SharedPreferences): Long {
        val left = p.getLong(KEY_UNLOCK_UNTIL, 0L) - System.currentTimeMillis()
        return if (left > 0L) left else 0L
    }

    fun isUnlocked(p: SharedPreferences): Boolean = unlockLeftMs(p) > 0L

    fun tryAnswer(p: SharedPreferences, answer: String): Int {
        val now = System.currentTimeMillis()
        if (now < p.getLong(KEY_COOLDOWN_UNTIL, 0L)) return COOLING
        if (hash(answer) == p.getString(KEY_HASH, "")) {
            p.edit().putLong(KEY_UNLOCK_UNTIL, now + UNLOCK_MS).putInt(KEY_FAILS, 0).apply()
            return OK
        }
        val fails = p.getInt(KEY_FAILS, 0) + 1
        val ed = p.edit()
        if (fails >= MAX_FAILS) {
            ed.putInt(KEY_FAILS, 0).putLong(KEY_COOLDOWN_UNTIL, now + COOLDOWN_MS)
        } else {
            ed.putInt(KEY_FAILS, fails)
        }
        ed.apply()
        return if (fails >= MAX_FAILS) COOLING else WRONG
    }
}

/** Needed so Android refuses to uninstall the app until the device admin is switched off. */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Open Scroll Blocker and answer your security question first."
    }
}

/** The one-question quiz. */
class QuizActivity : Activity() {

    private val prefs by lazy { getSharedPreferences(ScrollBlockerService.PREFS, Context.MODE_PRIVATE) }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        night = prefs.getBoolean("night_mode", false)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        if (!night) {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()
        fun box(color: Int, radius: Int): GradientDrawable {
            val d = GradientDrawable()
            d.setColor(color)
            d.cornerRadius = dp(radius).toFloat()
            return d
        }

        val title = TextView(this)
        title.text = "Security question"
        title.textSize = 26f
        title.setTextColor(TEXT)
        title.setTypeface(title.typeface, Typeface.BOLD)

        val explain = TextView(this)
        explain.text = "Answer to uninstall or switch off Scroll Blocker."
        explain.textSize = 14f
        explain.setTextColor(GREY)

        val question = TextView(this)
        question.text = Guard.QUESTION
        question.textSize = 20f
        question.setTextColor(TEXT)

        val input = EditText(this)
        input.hint = "Your answer"
        input.setHintTextColor(GREY)
        input.setTextColor(TEXT)
        input.textSize = 18f
        input.setSingleLine()
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.background = box(CARD2, 14)
        input.setPadding(dp(16), dp(14), dp(16), dp(14))

        val message = TextView(this)
        message.textSize = 14f
        message.setTextColor(GREY)

        val confirm = TextView(this)
        confirm.text = "Confirm"
        confirm.textSize = 18f
        confirm.setTextColor(TEXT)
        confirm.setTypeface(confirm.typeface, Typeface.BOLD)
        confirm.gravity = Gravity.CENTER
        confirm.background = box(BTN, 30)
        confirm.setPadding(0, dp(16), 0, dp(16))
        confirm.setOnClickListener {
            when (Guard.tryAnswer(prefs, input.text.toString())) {
                Guard.OK -> {
                    Toast.makeText(this, "Correct. Unlocked for 5 minutes", Toast.LENGTH_LONG).show()
                    finish()
                }
                Guard.WRONG -> message.text = "Wrong answer. Try again."
                else -> message.text = "Too many wrong answers. Try again in 10 minutes."
            }
        }

        val cancel = TextView(this)
        cancel.text = "Cancel"
        cancel.textSize = 16f
        cancel.setTextColor(GREY)
        cancel.gravity = Gravity.CENTER
        cancel.setPadding(0, dp(14), 0, dp(14))
        cancel.setOnClickListener { finish() }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER_VERTICAL
        root.setBackgroundColor(BG)
        root.setPadding(dp(28), dp(28), dp(28), dp(28))
        root.addView(title)
        root.addView(explain, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        root.addView(question, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(32) })
        root.addView(input, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        root.addView(message, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        root.addView(confirm, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(20) })
        root.addView(cancel, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        setContentView(root)
    }
}
