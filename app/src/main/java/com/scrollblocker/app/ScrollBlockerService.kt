package com.scrollblocker.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView

class ScrollBlockerService : AccessibilityService() {

    private var lastActionAt = 0L
    private var lastScanAt = 0L
    private val covers = mutableListOf<View>()
    private var homeCover: View? = null

    private val prefs: SharedPreferences
        get() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Reacts the moment a switch in the app is flipped
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_ENABLED || key == KEY_BLOCK_HOME) applyState()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        applyState()
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        clearCovers()
        super.onDestroy()
    }

    /** OFF = remove every box now and stop listening to screen events completely. */
    private fun applyState() {
        val on = prefs.getBoolean(KEY_ENABLED, true)
        if (!on) clearCovers()
        else if (!prefs.getBoolean(KEY_BLOCK_HOME, true)) clearHomeCover()
        serviceInfo?.let { info ->
            info.eventTypes = if (on) EVENT_TYPES else 0
            serviceInfo = info
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return

        if (!prefs.getBoolean(KEY_ENABLED, true)) {
            clearCovers()
            return
        }
        val blockHome = prefs.getBoolean(KEY_BLOCK_HOME, true)

        if (pkg != INSTAGRAM) clearCovers()
        if (pkg != INSTAGRAM && pkg != YOUTUBE && pkg != SNAPCHAT) return

        if (pkg == SNAPCHAT && event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val src = event.source
            if (src != null && labelHas(src, "spotlight", 3)) {
                rootInActiveWindow?.let { leaveSpotlight(it) }
                return
            }
        }

        val now = System.currentTimeMillis()
        if (now - lastScanAt < SCAN_INTERVAL_MS) return
        lastScanAt = now

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        when (pkg) {
            INSTAGRAM -> {
                if (selectedBottomTab(root, "reels")) {
                    clearCovers()
                    leaveReelsTab(root, blockHome)
                } else if (anyBigVisible(root, INSTAGRAM_REELS_IDS)) {
                    clearCovers()
                    goBack()
                } else if (blockHome && selectedBottomTab(root, "home")) {
                    clearReelCovers()
                    val r = homeFeedRect(root)
                    if (r != null) updateHomeCover(r) else clearHomeCover()
                } else {
                    clearHomeCover()
                    val rects = mutableListOf<Rect>()
                    collectInlineReels(root, rects)
                    updateCovers(rects)
                }
            }
            YOUTUBE -> {
                if (anyBigVisible(root, YOUTUBE_SHORTS_IDS) || selectedBottomTab(root, "shorts")) {
                    tapHome(root, pkg)
                }
            }
            SNAPCHAT -> {
                if (selectedBottomTab(root, "spotlight", loose = true)) leaveSpotlight(root)
            }
        }
    }

    override fun onInterrupt() {
        clearCovers()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        clearCovers()
        return super.onUnbind(intent)
    }

    // ---- Detection -------------------------------------------------------------------

    private fun anyBigVisible(root: AccessibilityNodeInfo, ids: List<String>): Boolean {
        val h = resources.displayMetrics.heightPixels
        for (id in ids) {
            for (n in root.findAccessibilityNodeInfosByViewId(id)) {
                if (!n.isVisibleToUser) continue
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.height() > h * 0.5) return true
            }
        }
        return false
    }

    private fun selectedBottomTab(
        node: AccessibilityNodeInfo?, name: String, depth: Int = 0, loose: Boolean = false
    ): Boolean {
        if (node == null || depth > MAX_DEPTH) return false

        if (node.isSelected || (loose && node.isChecked)) {
            val label = (node.contentDescription ?: node.text)?.toString()?.trim()?.lowercase()
            val match = label != null &&
                (label == name || label.startsWith("$name,") || label.startsWith("$name tab") ||
                    (loose && label.contains(name)))
            if (match) {
                val r = Rect()
                node.getBoundsInScreen(r)
                if (r.centerY() > resources.displayMetrics.heightPixels * 0.75) return true
            }
        }
        for (i in 0 until node.childCount) {
            if (selectedBottomTab(node.getChild(i), name, depth + 1, loose)) return true
        }
        return false
    }

    private fun labelHas(node: AccessibilityNodeInfo?, word: String, levels: Int): Boolean {
        if (node == null) return false
        val label = (node.contentDescription ?: node.text)?.toString()?.lowercase()
        if (label != null && label.contains(word)) return true
        if (levels <= 0) return false
        for (i in 0 until node.childCount) {
            if (labelHas(node.getChild(i), word, levels - 1)) return true
        }
        return false
    }

    private fun collectInlineReels(node: AccessibilityNodeInfo?, out: MutableList<Rect>, depth: Int = 0) {
        if (node == null || depth > MAX_DEPTH + 10) return

        val desc = node.contentDescription?.toString()?.trim()?.lowercase()
        if (desc != null && desc.startsWith("reel by")) {
            val r = Rect()
            node.getBoundsInScreen(r)
            val dm = resources.displayMetrics
            if (r.height() > dm.heightPixels * 0.25) {
                val pad = (COVER_PAD_DP * dm.density).toInt()
                r.inset(0, -pad)
                if (r.intersect(0, 0, dm.widthPixels, dm.heightPixels) && r.height() > 0) out.add(r)
                return
            }
        }
        for (i in 0 until node.childCount) collectInlineReels(node.getChild(i), out, depth + 1)
    }

    // ---- Covers ----------------------------------------------------------------------

    private fun updateCovers(rects: List<Rect>) {
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

            while (covers.size > rects.size) wm.removeView(covers.removeAt(covers.size - 1))

            rects.forEachIndexed { i, r ->
                val params = WindowManager.LayoutParams(
                    r.width(), r.height(),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.OPAQUE
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = r.left
                    y = r.top
                }
                if (i < covers.size) {
                    wm.updateViewLayout(covers[i], params)
                } else {
                    val v = TextView(this).apply {
                        setBackgroundColor(Color.parseColor("#121212"))
                        setTextColor(Color.parseColor("#555555"))
                        text = "Reel hidden"
                        textSize = 14f
                        gravity = Gravity.CENTER
                    }
                    wm.addView(v, params)
                    covers.add(v)
                }
            }
        } catch (_: Exception) {
            clearCovers()
        }
    }

    private fun clearCovers() {
        clearReelCovers()
        clearHomeCover()
    }

    /** Area of the Instagram Home screen between the top bar (logo / DMs) and the bottom tab bar. */
    private fun homeFeedRect(root: AccessibilityNodeInfo): Rect? {
        val dm = resources.displayMetrics
        val tab = root.findAccessibilityNodeInfosByViewId("$INSTAGRAM:id/feed_tab").firstOrNull()
        val bottom = if (tab != null) {
            val tr = Rect()
            tab.getBoundsInScreen(tr)
            tr.top
        } else {
            (dm.heightPixels * 0.92f).toInt()
        }
        val sbId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBar = if (sbId > 0) resources.getDimensionPixelSize(sbId) else (24 * dm.density).toInt()
        val top = statusBar + (HOME_TOP_BAR_DP * dm.density).toInt()
        return if (bottom - top > dm.heightPixels * 0.3f) Rect(0, top, dm.widthPixels, bottom) else null
    }

    private fun updateHomeCover(r: Rect) {
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val params = WindowManager.LayoutParams(
                r.width(), r.height(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                // Touchable on purpose: swallows scrolls/taps so the hidden feed can't be used
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = r.left
                y = r.top
            }
            val existing = homeCover
            if (existing != null) {
                wm.updateViewLayout(existing, params)
            } else {
                val v = TextView(this).apply {
                    setBackgroundColor(Color.parseColor("#121212"))
                    setTextColor(Color.parseColor("#777777"))
                    text = "Home feed blocked\nUse Search, Messages or Profile"
                    textSize = 16f
                    gravity = Gravity.CENTER
                }
                wm.addView(v, params)
                homeCover = v
            }
        } catch (_: Exception) {
            clearHomeCover()
        }
    }

    private fun clearHomeCover() {
        val v = homeCover ?: return
        homeCover = null
        runCatching { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) }
    }

    private fun clearReelCovers() {
        if (covers.isEmpty()) return
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            covers.forEach { runCatching { wm.removeView(it) } }
        } finally {
            covers.clear()
        }
    }

    // ---- Actions ---------------------------------------------------------------------

    private fun count() {
        val p = prefs
        p.edit().putInt(KEY_COUNT, p.getInt(KEY_COUNT, 0) + 1).apply()
    }

    private fun tapHome(root: AccessibilityNodeInfo, pkg: String) {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        val home = findBottomTab(root, "Home", if (pkg == INSTAGRAM) "$INSTAGRAM:id/feed_tab" else null) ?: return
        lastActionAt = System.currentTimeMillis()
        if (clickNode(home)) count()
    }

    /** Reels tab -> Search tab when Home is blocked too, otherwise Home. */
    private fun leaveReelsTab(root: AccessibilityNodeInfo, blockHome: Boolean) {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        val tab = (if (blockHome) findBottomTab(root, "Search", "$INSTAGRAM:id/search_tab") else null)
            ?: findBottomTab(root, "Home", "$INSTAGRAM:id/feed_tab")
            ?: return
        lastActionAt = System.currentTimeMillis()
        if (clickNode(tab)) count()
    }

    private fun goBack() {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        lastActionAt = System.currentTimeMillis()
        if (performGlobalAction(GLOBAL_ACTION_BACK)) count()
    }

    private fun leaveSpotlight(root: AccessibilityNodeInfo) {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        lastActionAt = System.currentTimeMillis()
        val chat = findBottomTab(root, "Chat", null)
        if (chat != null && clickNode(chat)) count()
        else if (performGlobalAction(GLOBAL_ACTION_BACK)) count()
    }

    private fun findBottomTab(root: AccessibilityNodeInfo, label: String, viewId: String?): AccessibilityNodeInfo? {
        if (viewId != null) {
            root.findAccessibilityNodeInfosByViewId(viewId).firstOrNull()?.let { return it }
        }
        val h = resources.displayMetrics.heightPixels
        return root.findAccessibilityNodeInfosByText(label).firstOrNull { n ->
            val r = Rect()
            n.getBoundsInScreen(r)
            r.centerY() > h * 0.75
        }
    }

    private fun clickNode(start: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = start
        var hops = 0
        while (n != null && hops < 6) {
            if (n.isClickable) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
            hops++
        }
        return false
    }

    companion object {
        const val PREFS = "scroll_blocker"
        const val KEY_COUNT = "blocked_count"
        const val KEY_ENABLED = "blocking_enabled"
        const val KEY_BLOCK_HOME = "block_instagram_home"

        private const val INSTAGRAM = "com.instagram.android"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val SNAPCHAT = "com.snapchat.android"

        private const val EVENT_TYPES = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
            AccessibilityEvent.TYPE_VIEW_SCROLLED or
            AccessibilityEvent.TYPE_VIEW_CLICKED

        private const val COOLDOWN_MS = 1200L
        private const val SCAN_INTERVAL_MS = 30L
        private const val COVER_PAD_DP = 48
        private const val HOME_TOP_BAR_DP = 56
        private const val MAX_DEPTH = 25

        private val INSTAGRAM_REELS_IDS = listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_viewer_fragment_container",
            "com.instagram.android:id/root_clips_layout",
        )

        private val YOUTUBE_SHORTS_IDS = listOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_fragment_root",
        )
    }
}
