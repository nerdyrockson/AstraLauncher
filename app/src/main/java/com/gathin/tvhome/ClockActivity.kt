package com.gathin.tvhome

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/** Idle clock started only from Home. Consume the wake key so it cannot launch an app. */
class ClockActivity : Activity() {
    private lateinit var scene: ClockScene

    override fun attachBaseContext(base: Context) =
        super.attachBaseContext(LauncherLocale.wrap(base))

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Liquid.theme(this)
        setContentView(R.layout.dream_clock)
        val root = window.decorView
        val config = Config.load(this)
        ClockFormat.apply(root, config.clockFormat)
        root.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE
        scene = ClockScene(root, config, config.greetingName)
    }

    override fun onResume() {
        super.onResume()
        scene.start()
    }

    override fun onPause() {
        scene.stop()
        super.onPause()
        finish()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP) finish()
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        finish()
        return true
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }
}
