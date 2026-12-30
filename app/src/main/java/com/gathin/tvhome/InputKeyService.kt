package com.gathin.tvhome

import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import java.util.Collections
import java.util.function.BooleanSupplier

/**
 * Maps the remote's Input button to the system input switcher, from any app. Remotes such as the
 * Chromecast voice remote send KEYCODE_TV for it, others (KTC and Kalley Realtek Google TV remotes)
 * KEYCODE_TV_INPUT; on Google TV the stock launcher handles both, so with the stock launcher
 * disabled the button does nothing. Buttons listed in input_key_keycodes (config.xml or a theme)
 * open the input switcher the same way, and app_keys start an app (a YouTube button that only the
 * stock launcher answered). Every other key passes through untouched. Opt-in: INPUT_KEY_SERVICE=1
 * build-and-install.sh (or -InputKeyService on Windows) enables it.
 */
public open class InputKeyService : AccessibilityService() {

    private var inputKeycodes: IntArray = IntArray(0)

    private lateinit var config: Config

    private var appKeys: MutableMap<Int, String> = Collections.emptyMap()

    private var appScancodes: MutableMap<Int, String> = Collections.emptyMap()

    private var holdAppKeys: MutableMap<Int, String> = Collections.emptyMap()

    private var holdAppScancodes: MutableMap<Int, String> = Collections.emptyMap()

    /** app_keys "front:" entries, chosen the way HomeKeyService chooses them (RemoteKeys.tap). */
    private var frontAppKeys: MutableMap<Int, String> = Collections.emptyMap()

    private var frontAppScancodes: MutableMap<Int, String> = Collections.emptyMap()

    /**
     * restore_key_services was on when the config was read: this helper is noted for ServiceRepair.
     */
    private var repairRecord: Boolean = false

    /** consume_volume_keys: Volume Up/Down go to VolumeKeys instead of on to the firmware. */
    private var consumeVolumeKeys: Boolean = false

    /**
     * Stops key filtering while a game controller is connected or after a volume change; null
     * unless gamepad_passthrough or volume_pauses_filter, and key_filter.
     */
    private var gamepads: GamepadPassthrough? = null

    protected open override fun onServiceConnected() {
        super.onServiceConnected()
        running = this
        // From config.xml or a theme's config.json; theme.sh rebinds this service after a push.
        config = Config.load(this)
        // restore_key_services: note that this helper runs, so Home can put it back after a force
        // stop.
        repairRecord = config.restoreKeyServices
        if (repairRecord) ServiceRepair.connected(this, javaClass)
        inputKeycodes = config.inputKeycodes
        consumeVolumeKeys = config.consumeVolumeKeys
        appKeys = RemoteKeys.parseAppKeys(config.appKeys)
        appScancodes = RemoteKeys.parseAppScancodes(config.appKeys)
        RemoteKeys.applyKeyFilter(this, config.keyFilter)
        holdAppKeys = RemoteKeys.parseHoldAppKeys(config.appKeys)
        holdAppScancodes = RemoteKeys.parseHoldAppScancodes(config.appKeys)
        frontAppKeys = RemoteKeys.parseFrontAppKeys(config.appKeys)
        frontAppScancodes = RemoteKeys.parseFrontAppScancodes(config.appKeys)
        // gamepad_passthrough and volume_pauses_filter, off by default.
        if (gamepads == null) gamepads = GamepadPassthrough.start(this, config)
    }

    private fun isInputKey(keyCode: Int): Boolean {
        if (keyCode == KeyEvent.KEYCODE_TV || keyCode == KeyEvent.KEYCODE_TV_INPUT) return true
        for (code: Int in inputKeycodes) if (keyCode == code) return true
        return false
    }

    protected open override fun onKeyEvent(event: KeyEvent): Boolean {
        if (consumeVolumeKeys && VolumeKeys.handle(this, event)) return true
        // A scancode entry is more specific than any keycode, so it goes first.
        if (
            RemoteKeys.handle(
                this,
                event,
                RemoteKeys.tap(
                    appScancodes.get(event.getScanCode()),
                    frontAppScancodes.get(event.getScanCode()),
                ),
                holdAppScancodes.get(event.getScanCode()),
            )
        )
            return true
        if (
            RemoteKeys.handle(
                this,
                event,
                RemoteKeys.tap(
                    appKeys.get(event.getKeyCode()),
                    frontAppKeys.get(event.getKeyCode()),
                ),
                holdAppKeys.get(event.getKeyCode()),
            )
        )
            return true
        if (!isInputKey(event.getKeyCode())) return false
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            try {
                if (
                    needsInputsFallback(
                        config.sourcePanelService,
                        {
                            HomeScreenActivity.openSourcePanel(
                                this,
                                config.sourcePanelService,
                                config.sourcePanelAction,
                                config.sourcePanelExtra,
                            )
                        },
                    )
                ) {
                    startActivity(
                        Intent(ACTION_VIEW_INPUTS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            } catch (ignored: ActivityNotFoundException) {} catch (ignored: SecurityException) {}
        }
        return true
    }

    /**
     * Unbound by Android: the user turned the helper off, so Home doesn't put it back
     * (ServiceRepair).
     */
    public open override fun onUnbind(intent: Intent): Boolean {
        RemoteKeys.release(this)
        if (repairRecord) ServiceRepair.disconnected(this, javaClass)
        return super.onUnbind(intent)
    }

    public open override fun onDestroy() {
        if (running === this) running = null
        RemoteKeys.release(this)
        if (gamepads != null) gamepads!!.stop()
        if (consumeVolumeKeys) VolumeKeys.stop()
        super.onDestroy()
    }

    public open override fun onAccessibilityEvent(event: AccessibilityEvent) {}

    public open override fun onInterrupt() {}

    companion object {
        private val ACTION_VIEW_INPUTS: String = "com.android.tv.action.VIEW_INPUTS"

        /** The bound helper, for global actions Home's own key path asks for (RemoteKeys). */
        @JvmField internal var running: InputKeyService? = null

        /**
         * True when the stock input switcher must open: no vendor panel is configured or it did not
         * start.
         */
        @JvmStatic
        internal fun needsInputsFallback(
            panelService: String,
            openPanel: BooleanSupplier,
        ): Boolean {
            return panelService.isEmpty() || !openPanel.getAsBoolean()
        }
    }
}
