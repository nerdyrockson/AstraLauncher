package com.gathin.tvhome

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/** One short, user-requested focus change. Never activate a control. */
public final class AppControlFocus : AccessibilityService() {

    private val handler: Handler = Handler(android.os.Looper.getMainLooper())

    private var label: String? = null

    private var tries: Int = 0

    private var scrolled: Boolean = false

    private val attempt: Runnable = Runnable { seek() }

    protected override fun onServiceConnected() {
        active = this
    }

    public override fun onDestroy() {
        if (active === this) active = null
        cancel()
        super.onDestroy()
    }

    private fun cancel() {
        handler.removeCallbacks(attempt)
        label = null
    }

    public override fun onInterrupt() {
        cancel()
    }

    public override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (
            label != null &&
                SETTINGS.contentEquals(e.getPackageName()) &&
                "com.android.tv.settings.device.apps.AppManagementActivity"
                    .contentEquals(e.getClassName())
        ) {
            handler.removeCallbacks(attempt)
            handler.postDelayed(attempt, 320)
        }
    }

    private fun seek() {
        if (label == null) return
        val root: AccessibilityNodeInfo? = getRootInActiveWindow()
        if (root != null && SETTINGS.equals(root.getPackageName().toString())) {
            for (text: AccessibilityNodeInfo in root.findAccessibilityNodeInfosByText(label)) {
                if (!label.equals(text.getText().toString())) continue
                run {
                    var row: AccessibilityNodeInfo? = text
                    while (row != null) {
                        if (!row.isFocusable()) {
                            row = row.parent
                            continue
                        }
                        if (
                            row.isEnabled() &&
                                (row.isFocused() ||
                                    row.performAction(AccessibilityNodeInfo.ACTION_FOCUS))
                        ) {
                            cancel()
                            return
                        }
                        break
                    }
                }
            }
            if (!scrolled && tries >= 1 && label.equals(getString(R.string.tile_cache))) {
                run {
                    var row: AccessibilityNodeInfo? =
                        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    while (row != null) {
                        if (
                            row.isScrollable() &&
                                row.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                        ) {
                            scrolled = true
                            break
                        }
                        row = row.parent
                    }
                }
            }
        }
        if (++tries < 8) handler.postDelayed(attempt, 240)
        else {
            Toast.makeText(this, "Look for " + label + " in App info", Toast.LENGTH_SHORT).show()
            cancel()
        }
    }

    companion object {
        private var active: AppControlFocus? = null

        private val SETTINGS: String = "com.android.tv.settings"

        @JvmStatic
        internal fun request(target: String): Boolean {
            if (active == null) return false
            active!!.cancel()
            active!!.label = target
            active!!.tries = 0
            active!!.scrolled = false
            active!!.handler.postDelayed(active!!.attempt, 550)
            return true
        }
    }
}
