package com.scrollblocker.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScrollBlockerService : AccessibilityService() {

    private var lastActionAt = 0L
    private var lastScanAt = 0L

    private val prefs: SharedPreferences
        get() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Reacts the moment the ON/OFF switch in the app is flipped
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_ENABLED) applyState()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        applyState()
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onDestroy()
    }

    /** OFF = stop listening to screen events completely. */
    private fun applyState() {
        val on = prefs.getBoolean(KEY_ENABLED, true)
        serviceInfo?.let { info ->
            info.eventTypes = if (on) EVENT_TYPES else 0
            serviceInfo = info
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return

        if (!prefs.getBoolean(KEY_ENABLED, true)) return
        val blockHomeSearch = prefs.getBoolean(KEY_BLOCK_HOME, true)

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
                    // Reels tab -> Messages
                    goToMessages(root)
                } else if (anyBigVisible(root, INSTAGRAM_REELS_IDS)) {
                    // A reel opened from anywhere -> go back (landing on a blocked tab then goes to Messages)
                    goBack()
                } else if (blockHomeSearch &&
                    (selectedBottomTab(root, "home") || selectedBottomTab(root, "search"))
                ) {
                    // Home or Search/Explore tab -> Messages
                    goToMessages(root)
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

    override fun onInterrupt() {}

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
                    label.startsWith("$name ") || (loose && label.contains(name)))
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

    /** Opens Instagram Messages: bottom tab first, then the inbox icon at the top. */
    private fun goToMessages(root: AccessibilityNodeInfo) {
        if (System.currentTimeMillis() - lastActionAt < REDIRECT_COOLDOWN_MS) return
        val h = resources.displayMetrics.heightPixels
        val target =
            findBottomTab(root, "Messages", "$INSTAGRAM:id/direct_tab")
                ?: root.findAccessibilityNodeInfosByViewId("$INSTAGRAM:id/action_bar_inbox_button").firstOrNull()
                ?: root.findAccessibilityNodeInfosByText("Message").firstOrNull { n ->
                    val r = Rect()
                    n.getBoundsInScreen(r)
                    r.centerY() < h * 0.25
                }
                ?: return
        lastActionAt = System.currentTimeMillis()
        if (clickNode(target)) count()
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
        private const val REDIRECT_COOLDOWN_MS = 500L
        private const val SCAN_INTERVAL_MS = 30L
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
