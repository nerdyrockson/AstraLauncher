package com.gathin.tvhome

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/**
 * consume_volume_keys: some firmware (TCL G03, Android 11, #1100) applies a volume key before the
 * key services' filter and again when the service hands it back, so one tap moved two steps. The
 * services swallow Volume Up/Down instead, which leaves the firmware's first step; a swallowed key
 * gets no auto-repeat, so a held one is repeated here, from the same delay and at about the rate
 * Android uses.
 *
 * The state is per process, not per service: with HomeKeyService and InputKeyService both bound,
 * each sees the same press, and the second call restarts the same repeat instead of adding a second
 * one.
 */
final internal class VolumeKeys {

    private constructor() {}

    companion object {
        @JvmField internal val REPEAT_DELAY_MS: Long = 500

        @JvmField internal val REPEAT_INTERVAL_MS: Long = 60

        /**
         * Created on first use, so the class loads in JVM tests that only call the pure methods.
         */
        private var handler: Handler? = null

        private var step: Runnable? = null

        /** AudioManager direction for a volume key, or 0 for any other key. */
        @JvmStatic
        internal fun direction(keyCode: Int): Int {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) return AudioManager.ADJUST_RAISE
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) return AudioManager.ADJUST_LOWER
            return 0
        }

        /** Whether this event starts or ends a press; a repeated down event changes nothing. */
        @JvmStatic
        internal fun changesPress(action: Int, repeatCount: Int): Boolean {
            return action != KeyEvent.ACTION_DOWN || repeatCount == 0
        }

        /**
         * Swallows a volume key (true) and repeats it while held; any other key is left alone
         * (false).
         */
        @JvmStatic
        internal fun handle(context: Context, event: KeyEvent): Boolean {
            val direction: Int = direction(event.getKeyCode())
            if (direction == 0) return false
            if (!changesPress(event.getAction(), event.getRepeatCount())) return true
            stop()
            if (event.getAction() != KeyEvent.ACTION_DOWN) return true
            val audio: AudioManager? = context.getSystemService(AudioManager::class.java)
            if (audio == null) return true
            if (handler == null) handler = Handler(Looper.getMainLooper())
            step =
                object : Runnable {

                    public override fun run() {
                        audio.adjustVolume(direction, AudioManager.FLAG_SHOW_UI)
                        handler!!.postDelayed(this, REPEAT_INTERVAL_MS)
                    }
                }
            handler!!.postDelayed(step!!, REPEAT_DELAY_MS)
            return true
        }

        /** Ends a repeat in progress, e.g. when the service goes away while a key is held. */
        @JvmStatic
        internal fun stop() {
            if (handler != null && step != null) handler!!.removeCallbacks(step!!)
            step = null
        }
    }
}
