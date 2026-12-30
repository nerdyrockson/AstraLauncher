package com.gathin.tvhome

import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.View
import android.view.ViewGroup
import android.widget.TextClock

/** Older TVs can lose TIME_TICK after sleep. Android 12+ clocks schedule their own updates. */
class ClockRefresh(private val root: View) : Runnable, DisplayManager.DisplayListener {
    private val displays = root.context.getSystemService(DisplayManager::class.java)
    private var on = true

    fun start() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        displays?.registerDisplayListener(this, null)
        schedule()
    }

    fun stop() {
        root.removeCallbacks(this)
        displays?.unregisterDisplayListener(this)
    }

    override fun run() {
        redraw(root)
        schedule()
    }

    override fun onDisplayChanged(displayId: Int) {
        val display = root.display ?: return
        if (display.displayId != displayId) return
        val awake = display.state == Display.STATE_ON
        if (awake && !on) run()
        on = awake
    }

    override fun onDisplayAdded(displayId: Int) = Unit

    override fun onDisplayRemoved(displayId: Int) = Unit

    private fun schedule() {
        root.removeCallbacks(this)
        root.postDelayed(this, delayUntilTick(System.currentTimeMillis()))
    }

    private fun redraw(view: View) {
        when (view) {
            // Reapplying the same pattern forces TextClock to read the time again.
            is TextClock -> view.format12Hour = view.format12Hour
            is ViewGroup -> for (i in 0 until view.childCount) redraw(view.getChildAt(i))
        }
    }

    companion object {
        internal fun delayUntilTick(now: Long) = 60_000L - now % 60_000L + 250L
    }
}
