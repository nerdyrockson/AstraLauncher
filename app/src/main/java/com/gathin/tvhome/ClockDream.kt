package com.gathin.tvhome

import android.content.Context
import android.service.dreams.DreamService

/** Android's system screensaver keeps its own wake handling and brightness policy. */
class ClockDream : DreamService() {
    private var scene: ClockScene? = null

    override fun attachBaseContext(base: Context) =
        super.attachBaseContext(LauncherLocale.wrap(base))

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        setContentView(R.layout.dream_clock)
        val root = window.decorView
        val config = Config.load(this)
        ClockFormat.apply(root, config.clockFormat)
        scene = ClockScene(root, config, null)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        scene?.start()
    }

    override fun onDreamingStopped() {
        scene?.stop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        scene?.stop()
        scene = null
        super.onDetachedFromWindow()
    }
}
