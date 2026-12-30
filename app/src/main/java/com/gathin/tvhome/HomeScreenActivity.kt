package com.gathin.tvhome

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.ChangedPackages
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.animation.AnimationUtils
import android.view.animation.LayoutAnimationController
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.IOException
import java.time.LocalDate
import java.util.ArrayList
import java.util.Arrays
import java.util.Calendar
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.Locale

/**
 * tvOS style home: black, a pinned dock row, an app grid, and one glass highlight that springs
 * between tiles.
 */
public abstract class HomeScreenActivity : Activity(), AppAdapter.TileListener {

    private var rtlAppGrid: Boolean = false

    private lateinit var liveTvPkg: String

    private var homeIgnoreChannelKeys: Boolean = false

    /** Launcher settings' change count this Home was built with (see onResume). */
    private var settingsRevision: Long = 0L

    /** Idle time on Home before ClockActivity; 0 is off (config.xml, home_idle_clock_minutes). */
    private var idleClockMs: Long = 0L

    /** Back on Home opens ClockActivity (config.xml, back_opens_clock). */
    private var backOpensClock: Boolean = false

    private val showIdleClock: Runnable = Runnable {
        startActivity(Intent(this, ClockActivity::class.java))
    }

    private lateinit var liveTvAction: String

    private lateinit var liveTvInputId: String

    /**
     * The app library is on (config.xml, app_library): only then can the tile menu take an app off
     * Home.
     */
    private var appLibraryEnabled: Boolean = false

    /** The same opt-in menu is available from either hold-OK or the remote's Menu key. */
    private var tileMenuEnabled: Boolean = false

    private lateinit var inputAction: String

    private lateinit var inputSources: MutableList<String>

    private lateinit var inputUriScheme: String

    private lateinit var sourcePanelService: String

    private lateinit var sourcePanelAction: String

    private lateinit var sourcePanelExtra: String

    private var coocaaSources: Boolean = false

    private var adapter: AppAdapter? = null

    private lateinit var grid: RecyclerView

    private fun updateDockVisibility(pos: Int) {
        if (grid is DockGrid) {
            (grid as DockGrid).visibleLimit(
                if (dockRow && !singleRow && !reordering && pos < COLUMNS) COLUMNS
                else Integer.MAX_VALUE
            )
        }
    }

    private lateinit var root: FrameLayout

    private var dockSnow: DockSnow? = null

    private var christmasLights: ChristmasLights? = null

    private var dashboard: Dashboard? = null

    private var splash: AstraSplash? = null

    private fun dismissSplash() {
        if (splash != null) {
            splash!!.dismiss()
            splash = null
        }
    }

    private var wallpaperPlayer: WallpaperPlayer? = null

    private lateinit var glass: GlassView

    private lateinit var ambient: View

    private lateinit var heroName: TextView

    /**
     * The top shelf: heroName, plus the cinematic shelf's "Last opened" line and dock position
     * dots.
     */
    private lateinit var hero: View

    private var heroMeta: TextView? = null

    private lateinit var heroDots: LinearLayout

    /**
     * Cinematic top shelf (config.xml, cinematic_home): the focused dock app's artwork behind a
     * larger shelf.
     */
    private var cinematic: Boolean = false

    /**
     * config.xml ambient_glow, overridable by a theme. Off: the glow view is gone and no fade or
     * colour animator is started for it, so a focus move costs nothing extra on a launcher that
     * runs all day.
     */
    private var ambientGlow: Boolean = false

    /** config.xml app_glow: the highlight takes the focused app's colour on every tile. */
    private var appGlow: Boolean = false

    /** config.xml glow_style: the shape setAmbient paints the glow mask in. */
    private lateinit var glowStyle: String

    /** config.xml cinematic_white_focus: the cinematic shelf keeps the white highlight. */
    private var cinematicWhiteFocus: Boolean = false

    private lateinit var heroArt: ImageView

    /**
     * config.xml cinematic_dots: false leaves the dock position dots out of the cinematic shelf.
     */
    private var heroDotsShown: Boolean = true

    /**
     * The artwork's opacity behind the cinematic shelf (config.xml cinematic_art); 0 leaves it out.
     */
    private var heroArtAlpha: Float = 0.5f

    /**
     * Softened artwork per app (HeroArt, about 5 KB each), made the first time its dock tile is
     * focused.
     */
    private val heroArtCache: MutableMap<String, Bitmap> = HashMap()

    /** The app whose artwork heroArt shows, so focusing it again only fades it back in. */
    private var heroArtKey: String? = null

    /** The focus glow's colour while the cinematic shelf tints it, 0 for plain white glass. */
    private var glassAccent: Int = 0

    private var ambientColor: Int = -1

    private var ambientAnimator: ValueAnimator? = null

    /**
     * config.xml glow_snap: the glow takes a new colour in one frame instead of the dip-and-fade.
     */
    private var glowSnap: Boolean = false

    private var heroShown: Boolean = false

    private var animations: Boolean = false

    private var advancedEffects: Boolean = false

    private lateinit var greeting: TextView

    private lateinit var clockBlock: View

    private lateinit var btnInputs: View

    /** config show_inputs_pill: false keeps the Inputs pill hidden even when the TV has inputs. */
    private var showInputsPill: Boolean = true

    private lateinit var btnWifi: TextView

    private var networkPanel: java.lang.ref.WeakReference<ControlCenter> =
        java.lang.ref.WeakReference(null)

    /**
     * The network pill's icon as last set, so a refresh that changes nothing does not lay the top
     * bar out again.
     */
    private var wifiIcon: Int = 0

    /** The pills have been filled in once; later resumes refresh them after the first frame. */
    private var pillsShown: Boolean = false

    private lateinit var shamsiDate: TextView

    /** lunar_date: the lunisolar date under the date line, and the time zone it is computed for. */
    private lateinit var lunarDate: TextView

    private var lunar: Boolean = false

    private var lunarOffset: Int = 0

    private var stats: TextView? = null

    private lateinit var raceCalendar: MutableList<RaceWeekend.Race>

    private lateinit var racePanel: View

    private lateinit var raceKicker: TextView
    private lateinit var raceHeadline: TextView
    private lateinit var raceSessions: TextView
    private lateinit var raceWhen: TextView

    /**
     * game_day: each team's next game from an add-on, rotating in the race panel; null when the key
     * is off.
     */
    private var gameDay: GameDay? = null

    private lateinit var raceBar: View

    private lateinit var racePager: LinearLayout

    private var rotationStart: Long = 0L

    private var lastEndedRead: Long = 0L

    private val turnTick: Runnable = Runnable { updatePanel() }

    /** config.xml show_stats, overridable by a theme. Off: the line is gone and nothing is read. */
    private var showStats: Boolean = false

    /**
     * config.xml inputs_connected_only: the Inputs menu lists only connected inputs, the rest
     * behind "More inputs".
     */
    private var inputsConnectedOnly: Boolean = false

    /**
     * config.xml inputs_cec_state_only: only CEC device rows show a connection state, bare HDMI
     * ports none.
     */
    private var inputsCecStateOnly: Boolean = false

    private var shamsi: Boolean = false

    /** greeting_name: said after the greeting, which is shown in capitals. */
    private var greetingName: String = ""

    /** Optional time-of-day backdrop (config.xml, sky_intensity); 0 keeps it hidden. */
    private lateinit var sky: SkyView

    private lateinit var vpnApp: String

    /**
     * vpn_pill: the VPN shown as its own pill (btnVpn) instead of a badge in the network pill. Off
     * with top_menu.
     */
    private var vpnPill: Boolean = false

    private lateinit var btnVpn: TextView

    /**
     * The VpnBadge pill state btnVpn shows, so a refresh that changes nothing does not restyle it.
     */
    private var vpnPillState: Int = VpnBadge.PILL_HIDDEN

    /**
     * icon_only_vpn: the VPN pill is a round lock button; off, it keeps the plain glass look saved
     * here.
     */
    private var iconOnlyVpn: Boolean = false

    private var vpnPlainBackground: Drawable.ConstantState? = null

    private var vpnPlainInk: ColorStateList? = null

    private lateinit var springX: SpringAnimation
    private lateinit var springY: SpringAnimation

    private var glassTargetX: Float = 0f
    private var glassTargetY: Float = 0.0f

    // How far the grid has scrolled the glass. springY works without it, in grid content space, so
    // a
    // scroll moves the glass in lockstep with its tile instead of becoming a moving spring target.
    private var glassScrollShift: Float = 0.0f

    /** The same for springX, when single_row scrolls the grid sideways. */
    private var glassScrollShiftX: Float = 0.0f

    private var glassCardW: Int = 0
    // width of the tile the glass was last fitted to
    /**
     * The focused tile's rect in root coordinates as {@link #onTileFocused} last fitted the glass
     * to it. The size alone cannot say whether the glass is on its tile: a cold start can run
     * onTileFocused once the tile has its final width but before the grid has its top padding,
     * which leaves the right size at the old Y.
     */
    private val glassCardRect: Rect = Rect()

    private var glassShown: Boolean = false

    private val tileRect: Rect = Rect()

    private val revealRect: Rect = Rect()

    private var density: Float = 0.0f

    /**
     * Module cards (res/values/config.xml, module_cards): discovered on resume, shown only after
     * the owner's Show.
     */
    private var moduleCards: Boolean = false

    /**
     * config settings_key_keycodes / settings_key_panel, so the Settings button works on Home
     * without HomeKeyService.
     */
    private var settingsKeycodes: IntArray = IntArray(0)

    private var settingsKeyPanel: Boolean = false

    private var settingsKeyClearTask: Boolean = false

    /**
     * Calmer motion for weak GPUs (config.xml, reduced_motion): stiff spring, short fades, no
     * replay.
     */
    private var reducedMotion: Boolean = false

    /**
     * config.xml dock_row: the first row is a separate dock (band, parked low, top shelf) rather
     * than plain grid.
     */
    private var dockRow: Boolean = false

    /** config single_row: every app in the dock's row, scrolling sideways, no grid below. */
    private var singleRow: Boolean = false

    /**
     * The highlight springs past its target (config.xml, focus_overshoot); false goes straight
     * there.
     */
    private var focusOvershoot: Boolean = false

    /** Festive skin from the theme (see Festival); applied while it is active today. */
    private var festival: Festival = Festival.NONE

    private var festive: Boolean = false

    /** The network pill's festive light: the diya, or the jack-o'-lantern for Halloween. */
    private var lamp: FestiveLamp? = null

    private lateinit var bell: BellDrawable

    private lateinit var marigold: MarigoldDrawable

    private var greetingColor: Int = 0

    /** boot_to_live_tv: open the Live TV app on the first Home of each boot. */
    private var bootToLiveTv: Boolean = false

    /**
     * The input in the Live TV tile's launch_actions ("input:<id>"), opened at power-on instead of
     * the Live TV app.
     */
    private var bootInputId: String? = null

    /**
     * open_on_start_choice: the app picked in Launcher settings may open on the first Home of each
     * boot.
     */
    private var openOnStartChoice: Boolean = false

    /**
     * open_on_start_network_wait, in ms; the boot's app while it waits for the network, and until
     * when.
     */
    private var openOnStartWaitMs: Long = 0L

    /** open_on_start_on_wake: wakeReceiver is registered for this activity's life. */
    private var openOnStartOnWake: Boolean = false

    @Volatile private var startPending: Intent? = null

    private var startDeadline: Long = 0L

    /**
     * Opens the boot's app once the network is validated (networkCallback posts this) or the wait
     * is over.
     */
    private val openWhenOnline: Runnable =
        object : Runnable {

            public override fun run() {
                if (startPending == null) return
                if (
                    !OpenOnStart.opensNow(
                        OpenOnStart.online(this@HomeScreenActivity),
                        SystemClock.elapsedRealtime(),
                        startDeadline,
                    )
                )
                    return
                handler.removeCallbacks(this)
                // the deadline's run, when the network came first
                val i: Intent? = startPending
                startPending = null
                open(i)
            }
        }

    private val wakeReceiver: BroadcastReceiver =
        object : BroadcastReceiver() {

            public override fun onReceive(context: Context, intent: Intent) {
                openStartAppOnWake()
            }
        }

    /**
     * wait_storage: true until storage has mounted or the timeout fires, then false for the rest of
     * the process.
     */
    private var waitingForStorage: Boolean = false

    private val storageTimeout: Runnable = Runnable { onStorageMounted() }

    private val storageReceiver: BroadcastReceiver =
        object : BroadcastReceiver() {

            public override fun onReceive(context: Context, intent: Intent) {
                onStorageMounted()
            }
        }

    /**
     * hidden_apps as the adapter sees them (config.xml or a theme's config.json): a hidden app gets
     * no card either.
     */
    private var hiddenApps: MutableSet<String> = Collections.emptySet()

    /** library_excluded_apps: packages the App library catalogue never offers. */
    private var libraryExcludedApps: MutableSet<String> = Collections.emptySet()

    private var cards: MutableList<Cards.Card> = Collections.emptyList()

    /**
     * The grid has been laid out and focused since the last resume; the card prompt waits for this.
     */
    private var tilesReady: Boolean = false

    private var settingsRecreationPending: Boolean = false

    private var cardPrompt: Dialog? = null

    /**
     * Set when a decision could not be saved: no more prompts until the next resume, instead of
     * asking in a loop.
     */
    private var promptsPaused: Boolean = false

    /**
     * Between onStop and onStart: Home was fully covered by an app, not just by the translucent
     * quick panel.
     */
    private var stopped: Boolean = false

    /** Between onStart and onStop: Home is (at least partly) on screen. */
    private var started: Boolean = false

    /**
     * Between onResume and onPause: Home is in front. The idle clock only runs then; a key's
     * ACTION_UP can still reach Home after onPause, when that key opened another app, and must not
     * start the clock over the app.
     */
    private var resumed: Boolean = false

    /** Rebuild the tiles on the way back to Home only when apps changed meanwhile (TileRefresh). */
    private val tileRefresh: TileRefresh = TileRefresh()

    /**
     * PackageManager's change counter at the last rebuild, to catch a package broadcast that never
     * arrived.
     */
    private var packageSequence: Int = 0

    /** The Inputs or Module cards dropdown while one is open, so onPause can close it. */
    private var openPopup: PopupWindow? = null

    /** Reorder mode is on (top-bar button). */
    private var reordering: Boolean = false

    /** Key of the tile being carried in reorder mode, or null. */
    private var movingKey: String? = null

    /** Tile order when reorder mode started, to save only when something moved. */
    private var orderAtStart: MutableList<String>? = null

    /**
     * fill_dock false: tiles in the dock when reorder mode started, plus those carried or swapped
     * into it since (#499). A grid app that only slid into a free slot, which reorder mode does not
     * show, is not one of them.
     */
    private var dockInSession: MutableSet<String>? = null

    /** fill_dock false: how many dock slots held an app when reorder mode started. */
    private var dockedAtStart: Int = 0

    private lateinit var btnReorder: View

    /**
     * dock_apps as loaded (config.xml or a theme): a saved Order only applies while these are
     * unchanged.
     */
    private lateinit var dockApps: MutableList<String>

    /**
     * fill_dock false: the dock can have empty slots, which reorder mode leaves out and restores
     * afterwards.
     */
    private var fillDockLeavesSlots: Boolean = false

    /**
     * Edit-dock mode (Settings menu): a reorder session that swaps one chosen app into one dock
     * place.
     */
    private var dockEditing: Boolean = false

    /** Dock place being changed in edit-dock mode, or -1 while the place is still being chosen. */
    private var dockEditSlot: Int = -1

    /** Tile menu's "Add to dock": the app waiting for a dock place in edit-dock mode, or null. */
    private var dockEditAppKey: String? = null

    private var appLibrary: AppLibraryDialog? = null

    private var appLibrarySelection: Boolean = false

    private var libraryOkOpens: Boolean = false

    private var libraryFocusPending: Boolean = false

    private var pendingFocusScroll: RecyclerView.OnScrollListener? = null

    private val handler: Handler = Handler(Looper.getMainLooper())

    /**
     * Refreshes the network pill when the connection changes: at boot Wi-Fi often connects after
     * Home is shown.
     */
    // Track physical Wi-Fi even when a VPN or Ethernet is the default route.
    private val wifiLinks = mutableSetOf<Network>()
    private val wifiStatusCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handler.post { wifiLinks.add(network); renderWifiStatus() }
        }

        override fun onLost(network: Network) {
            handler.post { wifiLinks.remove(network); renderWifiStatus() }
        }
    }

    private fun renderWifiStatus() {
        val indicator = findViewById<android.widget.ImageView>(R.id.homeWifiStatus)
        val connected = wifiLinks.isNotEmpty()
        indicator.setImageResource(if (connected) R.drawable.ic_wifi else R.drawable.ic_wifi_disconnected)
        indicator.contentDescription = getString(
            if (connected) R.string.home_wifi_connected else R.string.home_wifi_disconnected
        )
        indicator.setColorFilter(
            if (BlueWaves.white(this)) 0xff172844.toInt() else android.graphics.Color.WHITE
        )
        indicator.alpha = if (connected) 1f else .7f
    }

    private val networkCallback: ConnectivityManager.NetworkCallback =
        object : ConnectivityManager.NetworkCallback() {

            public override fun onAvailable(network: Network) {
                handler.post(this@HomeScreenActivity::updateWifiLabel)
            }

            public override fun onLost(network: Network) {
                handler.post(this@HomeScreenActivity::updateWifiLabel)
            }

            /**
             * wifi_status_warnings follows validation; signal-strength updates also land here, so
             * skip those.
             */
            private var lastValidated: Boolean = false

            public override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val validated: Boolean =
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                // open_on_start_network_wait: the boot's app opens on the first validated network.
                if (validated && startPending != null) handler.post(openWhenOnline)
                if (validated == lastValidated) return
                lastValidated = validated
                if (wifiNoInternetTint != null)
                    handler.post(this@HomeScreenActivity::updateWifiLabel)
            }
        }

    /**
     * Shows the Inputs pill once the TV registers an input: at boot HDMI inputs can appear after
     * Home is shown.
     */
    private val inputCallback: TvInputManager.TvInputCallback =
        object : TvInputManager.TvInputCallback() {

            public override fun onInputAdded(inputId: String) {
                updateInputsButton()
            }

            public override fun onInputRemoved(inputId: String) {
                updateInputsButton()
            }
        }

    /**
     * Listens for any VPN coming up or going down, even one this app's traffic is excluded from.
     */
    private val vpnCallback: ConnectivityManager.NetworkCallback =
        object : ConnectivityManager.NetworkCallback() {

            public override fun onAvailable(network: Network) {
                handler.post(this@HomeScreenActivity::updateWifiLabel)
            }

            public override fun onLost(network: Network) {
                handler.post(this@HomeScreenActivity::updateWifiLabel)
            }
        }

    private val packageFilter: IntentFilter = IntentFilter()

    private val packageReceiver: BroadcastReceiver =
        object : BroadcastReceiver() {

            public override fun onReceive(context: Context, intent: Intent) {
                // Updates send REMOVED followed by ADDED; keep the tile until the new APK is ready.
                if (
                    Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction()) &&
                        intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                )
                    return
                // In the background this only marks the tiles stale; onResume rebuilds them once.
                if (!tileRefresh.onPackagesChanged()) return
                reloadApps(false)
                if (appLibrary != null) appLibrary!!.refresh()
            }
        }

    // Right after boot the clock is often wrong until network time arrives; don't wait a minute to
    // catch up.
    private val timeFilter: IntentFilter = IntentFilter(Intent.ACTION_TIME_CHANGED)

    private val timeReceiver: BroadcastReceiver =
        object : BroadcastReceiver() {

            public override fun onReceive(context: Context, intent: Intent) {
                updateClockVisibility()
                clockRefresh.start()
                // the wall clock was set: line the redraw up with the new minute
            }
        }

    /**
     * Keeps the Home clocks moving on Android before 12 when the firmware stops ACTION_TIME_TICK
     * (see ClockRefresh).
     */
    private lateinit var clockRefresh: ClockRefresh

    private val minuteTick: Runnable =
        object : Runnable {

            public override fun run() {
                updateGreeting()
                updatePanel()
                // The pill follows the network callbacks and each return to Home; only the festive
                // light follows the
                // signal level, so only it needs this minute's binder calls (about 7 ms on the UI
                // thread).
                if (festive) updateWifiLabel()
                sky.update()
                wallpaperPlayer!!.update()
                handler.postDelayed(this, MINUTE_MS)
            }
        }

    private var homeAppKeys: MutableMap<Int, String> = java.util.Collections.emptyMap()

    /** clock_format, for the race panel's session times (the TextClocks take it in onCreate). */
    private var clockFormat: String = "system"

    private var homeHoldAppKeys: MutableMap<Int, String> = java.util.Collections.emptyMap()

    protected final fun initializeHome(prefs: android.content.SharedPreferences) {
        density = getResources().getDisplayMetrics().density
        // config.xml, overlaid by config.json from a pushed theme (see Config and tools/theme.sh).
        val cfg: Config = Config.load(this)
        homeAppKeys = RemoteKeys.parseAppKeys(cfg.appKeys)
        clockFormat = cfg.clockFormat
        ClockFormat.apply(getWindow().getDecorView(), clockFormat)
        homeHoldAppKeys = RemoteKeys.parseHoldAppKeys(cfg.appKeys)
        appLibrarySelection = cfg.appLibrarySelection
        libraryOkOpens = cfg.libraryOkOpens
        // restore_key_services: after a force stop, put back the remote's accessibility helpers
        // that Android took
        // off the list (needs WRITE_SECURE_SETTINGS, granted by build-and-install with
        // RESTORE_KEY_SERVICES=1).
        if (cfg.restoreKeyServices) ServiceRepair.restore(this)
        settingsRevision = settingsRevision()
        applyViewInputsHandler(cfg.handleViewInputs)
        settingsKeycodes = cfg.settingsKeycodes
        settingsKeyPanel = cfg.settingsKeyPanel
        settingsKeyClearTask = cfg.settingsKeyClearTask
        HomeKeyService.powerMenuViaSettings = cfg.powerMenuViaSettings
        COLUMNS = cfg.columns
        animations = cfg.animations
        advancedEffects = cfg.animations && cfg.advancedEffects
        reducedMotion = cfg.reducedMotion
        dockRow = cfg.dockRow
        singleRow = cfg.singleRow
        focusOvershoot = cfg.focusOvershoot
        festival = cfg.festival
        festive = festival.active(LocalDate.now())
        liveTvPkg = cfg.liveTvPackage
        homeIgnoreChannelKeys = cfg.homeIgnoreChannelKeys
        idleClockMs = cfg.homeIdleClockMinutes * MINUTE_MS
        backOpensClock = cfg.backOpensClock
        bootToLiveTv = cfg.bootToLiveTv
        bootInputId = LaunchActions.inputId(cfg.launchActions.get(cfg.liveTvPackage))
        openOnStartChoice = cfg.openOnStartChoice
        openOnStartWaitMs = cfg.openOnStartNetworkWait * 1000L
        openOnStartOnWake = OpenOnStart.onWake(cfg.openOnStartChoice, cfg.openOnStartOnWake)
        liveTvAction = cfg.liveTvAction
        liveTvInputId = cfg.liveTvInputId
        appLibraryEnabled = cfg.appLibrary
        tileMenuEnabled = cfg.tileMenu
        inputAction = cfg.inputAction
        inputSources = cfg.inputSources
        inputUriScheme = cfg.inputUriScheme
        sourcePanelService = cfg.sourcePanelService
        sourcePanelAction = cfg.sourcePanelAction
        sourcePanelExtra = cfg.sourcePanelExtra
        coocaaSources = cfg.coocaaSources

        root = findViewById(R.id.root)
        root.setBackground(BlueWaves(this))
        // root fills the window with an opaque colour (Config keeps background_color opaque), so
        // the window's own
        // black under it is a second full-screen fill on every frame for nothing. The starting
        // window still uses
        // the theme's background, so launch looks the same.
        getWindow().setBackgroundDrawable(null)
        wallpaperPlayer = WallpaperPlayer(this, root, cfg)
        splash = AstraSplash.show(this, wallpaperPlayer!!)
        sky = findViewById(R.id.sky)
        sky.setIntensity(cfg.skyIntensity)
        glass = findViewById(R.id.glass)
        if (festive) glass.setAccent(festival.accentColor())
        ambient = findViewById(R.id.ambient)
        // The glow is one bitmap, so its alpha can be applied while drawing it. Otherwise every
        // frame of
        // a fade renders it into a full-screen offscreen buffer first.
        ambient.forceHasOverlappingRendering(false)
        ambientGlow = cfg.ambientGlow
        glowSnap = cfg.glowSnap
        appGlow = cfg.appGlow
        if (!ambientGlow) ambient.setVisibility(View.GONE)
        heroName = findViewById(R.id.heroName)
        hero = findViewById(R.id.hero)
        // The hero is now a group (name, and the cinematic lines): without this every fade of the
        // default
        // shelf would render it through an offscreen buffer first, as the glow above notes.
        hero.forceHasOverlappingRendering(false)
        heroMeta = findViewById(R.id.heroMeta)
        heroDots = findViewById(R.id.heroDots)
        heroArt = findViewById(R.id.heroArt)
        cinematic = cfg.cinematicHome
        glowStyle = cfg.glowStyle
        heroDotsShown = cfg.cinematicDots
        cinematicWhiteFocus = cfg.cinematicWhiteFocus
        heroArtAlpha = cfg.cinematicArt / 100f
        if (cinematic) setUpCinematicShelf(cfg.cinematicScrim)
        // dock_title false: the name above the dock (and the cinematic lines under it) never shows;
        // the glow
        // still follows the dock.
        hero.setVisibility(View.GONE)
        dashboard = Dashboard(this, animations && !reducedMotion)
        dashboard!!.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        val panels: FrameLayout.LayoutParams =
            FrameLayout.LayoutParams(-1, Math.round(222 * density))
        val homeOffset: Int = if (cfg.rowsBelowDock == 0 && cfg.dockRow && !cfg.singleRow) 20 else 0
        panels.setMargins(
            Math.round(56 * density),
            Math.round((122 + homeOffset) * density),
            Math.round(56 * density),
            0,
        )
        root.addView(dashboard, panels)
        if (prefs.getBoolean(ChristmasLights.KEY, true)) {
            christmasLights = ChristmasLights(this, reducedMotion)
            root.addView(christmasLights, FrameLayout.LayoutParams(-1, Math.round(62 * density)))
            (findViewById<android.view.View>(R.id.leftBlock).getParent() as View).setTranslationY(
                21 * density
            )
            if (!BlueWaves.white(this)) {
                for (id: Int in
                    intArrayOf(R.id.clock, R.id.ampm, R.id.date, R.id.greeting)) (findViewById(id)
                        as TextView)
                    .setShadowLayer(3 * density, 0f, density, 0xc0221020.toInt())
            }
        }
        dashboard!!.setOnKeyListener({ v, k, e ->
            run {
                if (e.getAction() != KeyEvent.ACTION_DOWN) return@run false
                if (k == KeyEvent.KEYCODE_BACK && backOpensClock) {
                    onBackPressed()
                    return@run true
                }
                if (k == KeyEvent.KEYCODE_DPAD_DOWN || k == KeyEvent.KEYCODE_BACK) {
                    focusTile(lastFocused % COLUMNS)
                    return@run true
                }
                if (k == KeyEvent.KEYCODE_DPAD_UP) {
                    firstTopButton().requestFocus()
                    return@run true
                }
                if (e.getRepeatCount() > 0 && isOkKey(k)) return@run true
                return@run dashboard!!.handle(k)
            }
        })
        greeting = findViewById(R.id.greeting)
        clockBlock = findViewById(R.id.leftBlock)
        clockRefresh = ClockRefresh(clockBlock)
        greetingColor = greeting.getCurrentTextColor()
        if (!cfg.showGreeting) greeting.setVisibility(View.GONE)
        // Keep the other header layouts as designed: their extra lines change the block's centre.
        if (
            !cfg.showGreeting &&
                !cfg.dateBelowClock &&
                !cfg.shamsiDate &&
                !cfg.lunarDate &&
                !cfg.topMenu &&
                !getResources().getBoolean(R.bool.rtl_menu_bar)
        ) {
            centerCompactHeader()
        }
        if (BlueWaves.white(this)) {
            greetingColor = 0xff4a5a70.toInt()
            for (id: Int in intArrayOf(R.id.clock, R.id.ampm, R.id.date, R.id.greeting)) {
                val text: TextView = findViewById(id)
                text.setTextColor(if (id == R.id.clock) 0xff172841.toInt() else greetingColor)
                text.setShadowLayer(0f, 0f, 0f, 0)
            }
            findViewById<android.view.View>(R.id.clockDivider).setBackgroundColor(0x664a5a70)
        } else if (cfg.headerWhite) {
            // The clock's own white for the date and the line before it, instead of their dimmed
            // whites.
            (findViewById(R.id.date) as TextView).setTextColor(Color.WHITE)
            findViewById<android.view.View>(R.id.clockDivider).setBackgroundColor(Color.WHITE)
        }
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            // Center Hebrew greetings over the numeric time, independent of a visible AM/PM label.
            // The clock's row
            // is watched too: date_below_clock can move the whole row right under a wider date.
            val clock: View = findViewById(R.id.clock)
            val clockRow: View = clock.getParent() as View
            val centerGreeting: View.OnLayoutChangeListener =
                View.OnLayoutChangeListener { v, l, t, right, bottom, ol, ot, or, ob ->
                    run {
                        val params: ViewGroup.LayoutParams = greeting.getLayoutParams()
                        if (params.width != clock.getWidth()) {
                            params.width = clock.getWidth()
                            greeting.setLayoutParams(params)
                        }
                        greeting.setTranslationX((clockRow.getLeft() + clock.getLeft()).toFloat())
                    }
                }
            clock.addOnLayoutChangeListener(centerGreeting)
            clockRow.addOnLayoutChangeListener(centerGreeting)
        }
        btnWifi = findViewById(R.id.btnWifi)
        shamsiDate = findViewById(R.id.shamsiDate)
        stats = findViewById(R.id.stats)
        raceCalendar = cfg.raceCalendar
        racePanel = findViewById(R.id.racePanel)
        raceKicker = findViewById(R.id.raceKicker)
        raceHeadline = findViewById(R.id.raceHeadline)
        raceSessions = findViewById(R.id.raceSessions)
        raceWhen = findViewById(R.id.raceWhen)
        raceBar = findViewById(R.id.raceBar)
        racePager = findViewById(R.id.racePager)
        gameDay = GameDay.create(this, cfg.gameDay, handler, this::updatePanel)
        // The rotation runs on the clock that never jumps: setting the TV's time must not stall or
        // stretch a turn.
        rotationStart = SystemClock.elapsedRealtime()
        showStats = cfg.showStats
        inputsConnectedOnly = cfg.inputsConnectedOnly
        inputsCecStateOnly = cfg.inputsCecStateOnly
        shamsi = cfg.shamsiDate
        lunarDate = findViewById(R.id.lunarDate)
        lunar = cfg.lunarDate
        lunarOffset = Lunar.offsetFor(cfg.lunarUtcOffset, Locale.getDefault())
        if (lunar) lunarDate.setVisibility(View.VISIBLE)
        greetingName = cfg.greetingName
        if (cfg.dateBelowClock) moveDateBelowClock()
        if (
            cfg.dateBelowClock &&
                cfg.iconOnlyButtons &&
                !cfg.topMenu &&
                !getResources().getBoolean(R.bool.rtl_menu_bar)
        ) {
            alignDateBelowIconsWithClock()
        }
        if (shamsi) {
            shamsiDate.setVisibility(View.VISIBLE)
            val date: TextView = findViewById(R.id.date)
            date.setTextSize(11f)
            lunarDate.setTextSize(11f)
            date.setPadding(0, (4 * density).toInt(), 0, 0)
        }
        vpnApp = cfg.vpnApp
        vpnPill = cfg.vpnPill && !cfg.topMenu
        btnVpn = findViewById(R.id.btnVpn)
        moduleCards = cfg.moduleCards
        hiddenApps = HashSet(cfg.hiddenApps)
        libraryExcludedApps = HashSet(cfg.libraryExcludedApps)

        grid = findViewById(R.id.grid)
        updateDockVisibility(0)
        rtlAppGrid = getResources().getBoolean(R.bool.rtl_app_grid)
        // Mirror only the app grid; the header and other locales keep their own layouts.
        // single_row: one span laid out sideways, so the same adapter, glass and dock band serve a
        // scrolling row.
        grid.setLayoutManager(
            object :
                GridLayoutManager(
                    this,
                    if (singleRow) 1 else COLUMNS,
                    if (singleRow) RecyclerView.HORIZONTAL else RecyclerView.VERTICAL,
                    false,
                ) {

                protected override fun isLayoutRTL(): Boolean {
                    return rtlAppGrid
                }

                /**
                 * Every "bring this tile on screen" scroll lands here, both RecyclerView's own on
                 * focus and onTileFocused's. The stock version treats the grid's top padding as the
                 * visible top, but that padding only pushes the dock down the screen: grid rows
                 * scroll up into it. With the stock rule, Up into a row above the padding dragged
                 * that row down to the padding line, cut it off at the bottom of the screen and
                 * could scroll the focused tile out entirely, dropping focus into the top bar. Grid
                 * tiles now scroll just enough to show the rect between the grid's top edge and its
                 * bottom; dock tiles are left to onTileFocused, which parks the dock row on the
                 * padding line.
                 */
                public override fun requestChildRectangleOnScreen(
                    parent: RecyclerView,
                    child: View,
                    rect: Rect,
                    immediate: Boolean,
                    focusedChildVisible: Boolean,
                ): Boolean {
                    if (singleRow) {
                        // Sideways: scroll just enough to bring the tile's cell inside the padding.
                        // Cells are a
                        // column wide, so the row moves a whole tile at a time and the tiles stay
                        // on the columns.
                        // The whole cell, not the card rect passed in: the card is narrower and
                        // centred in it.
                        val left: Int = child.getLeft()
                        val right: Int = child.getRight()
                        var dx: Int
                        if (left < getPaddingLeft()) dx = left - getPaddingLeft()
                        else if (right > getWidth() - getPaddingRight())
                            dx = right - (getWidth() - getPaddingRight())
                        else dx = 0
                        if (dx == 0) return false
                        if (immediate || reducedMotion || !animations) parent.scrollBy(dx, 0)
                        else parent.smoothScrollBy(dx, 0, Motion.GLIDE, 160)
                        return true
                    }
                    if (dockRow && getPosition(child) < COLUMNS) return false
                    val top: Int = child.getTop() + rect.top
                    val bottom: Int = top + rect.height()
                    // A row already fully on screen stays put, even inside the bottom padding (the
                    // last row
                    // rows_below_dock leaves visible ends there; nudging it up was the bug). A row
                    // that has to scroll
                    // in still stops at the padding line, clear of the screen edge, as before.
                    val limitBottom: Int = getHeight() - getPaddingBottom()
                    var dy: Int
                    if (top < 0) dy = top
                    else if (bottom <= getHeight()) dy = 0
                    else dy = Math.min(top, bottom - limitBottom)
                    if (dy == 0) return false
                    if (immediate || reducedMotion || !animations) parent.scrollBy(0, dy)
                    else parent.smoothScrollBy(0, dy, Motion.GLIDE, 160)
                    return true
                }
            }
        )
        (grid.getLayoutManager() as GridLayoutManager).setSpanSizeLookup(
            object : GridLayoutManager.SpanSizeLookup() {
                public override fun getSpanSize(position: Int): Int {
                    return if (!singleRow && adapter != null && adapter!!.isLibraryAt(position))
                        COLUMNS
                    else 1
                }
            }
        )
        grid.setHasFixedSize(true)
        grid.setItemAnimator(null)
        // Tiles that scroll out while reordering come back from the view cache without a rebind;
        // set their
        // dimming again whenever one attaches, so alpha matches the current mode.
        grid.addOnChildAttachStateChangeListener(
            object : RecyclerView.OnChildAttachStateChangeListener {

                public override fun onChildViewAttachedToWindow(v: View) {
                    v.setAlpha(tileAlpha(grid.getChildAdapterPosition(v)))
                }

                public override fun onChildViewDetachedFromWindow(v: View) {}
            }
        )
        var shelf: DockDecoration? = null
        if (dockRow) {
            shelf =
                DockDecoration(
                    COLUMNS,
                    density,
                    cinematic,
                    cfg.alwaysShowNames,
                    cfg.dockOpacity,
                    cfg.dockGlass,
                    cfg.dockEvenPadding,
                    cfg.dockBand,
                    singleRow,
                    cfg.dockBandAll,
                )
            grid.addItemDecoration(shelf!!)
        }
        if (prefs.getBoolean(DockSnow.KEY, true) && !reducedMotion) {
            dockSnow = DockSnow(this, grid, dashboard!!, shelf)
            root.addView(dockSnow, FrameLayout.LayoutParams(-1, -1))
        }
        if (cfg.fadeRows) TopFade.attach(grid, 48 * density)
        // Reduced motion: the tiles are simply there, with no entrance (reloadApps skips it there
        // too).
        if (animations && !reducedMotion) {
            grid.setLayoutAnimation(
                LayoutAnimationController(
                    AnimationUtils.loadAnimation(this, R.anim.tile_enter),
                    0.06f,
                )
            )
        }
        adapter = AppAdapter(this, this, COLUMNS, cfg)
        dockApps = cfg.dockApps
        fillDockLeavesSlots = !cfg.fillDock
        val savedOrder: Order? = Order.load(Order.file(this))
        adapter!!.setSavedOrder(
            Order.ranks(savedOrder, dockApps),
            Order.docked(savedOrder, dockApps),
        )
        grid.setAdapter(adapter)

        // tvOS layout: push the dock row towards the bottom of the screen, leaving room for
        // rows_below_dock grid rows under it; the rest of the grid stays below until you press
        // Down.
        val rowsBelowDock: Int = cfg.rowsBelowDock
        grid.addOnLayoutChangeListener({ v, l, t, r, b, ol, ot, or, ob ->
            run {
                val h: Int = b - t
                // Item height follows the tile size, which follows the columns and the rows that
                // must fit (AppAdapter.tileWidthPx).
                val inner: Int = (r - l) - grid.getPaddingLeft() - grid.getPaddingRight()
                val tileW: Int =
                    AppAdapter.tileWidthPx(
                        inner,
                        h,
                        COLUMNS,
                        rowsBelowDock,
                        cfg.dockTitle,
                        cfg.dockRow,
                        density,
                    )
                val itemH: Int = AppAdapter.itemHeightPx(AppAdapter.tileHeightPx(tileW), density)
                val dockRow: Int = itemH + (AppAdapter.DOCK_EXTRA_DP * density).toInt()
                // item height plus DockDecoration offsets
                val gridRows: Int = itemH * rowsBelowDock
                // Keep the hero below the header when the library is enabled on a short screen,
                // even when the theme requests an extra visible row below the dock.
                val shelfClearance: Int =
                    if (cfg.appLibrary) hero.getMeasuredHeight() + (40 * density).toInt() else 0
                var want: Int =
                    Math.max(
                        shelfClearance,
                        h -
                            dockRow -
                            gridRows -
                            ((AppAdapter.BOTTOM_ROOM_DP - homeOffset) * density).toInt(),
                    )
                // Where the rows cannot fit even at the smallest tile (3 rows with the title on),
                // the title keeps its
                // room above the dock and the last rows run off the bottom instead of the title
                // drawing over the clock.
                if (this@HomeScreenActivity.dockRow && cfg.dockTitle && rowsBelowDock > 0)
                    want = Math.max(want, (AppAdapter.TITLE_ROOM_DP * density).toInt())
                // No dock to push down: the grid starts at the top, with room for the first row's
                // zoom and glass.
                if (!this@HomeScreenActivity.dockRow)
                    want = (AppAdapter.TOP_ROOM_DP * density).toInt()
                // A single row never shows the names under its tiles (the title above the row names
                // the app), so the
                // 7dp gap and 22dp label item_app.xml keeps for them would only lift the row: sit
                // it that much lower.
                if (singleRow && !cfg.alwaysShowNames) want += (29 * density).toInt()
                if (grid.getPaddingTop() != want) {
                    grid.setPadding(
                        grid.getPaddingLeft(),
                        want,
                        grid.getPaddingRight(),
                        grid.getPaddingBottom(),
                    )
                    // A vertical grid parks the dock on the new padding line by scrolling
                    // (onTileFocused); a sideways
                    // row cannot scroll vertically, and the layout request made from inside this
                    // layout pass is
                    // dropped, so lay the row out again on the next frame. The glass and the title
                    // were placed for the
                    // old position, so fit them again once it has moved.
                    if (singleRow)
                        grid.post({
                            run {
                                grid
                                    .getViewTreeObserver()
                                    .addOnGlobalLayoutListener(
                                        object : ViewTreeObserver.OnGlobalLayoutListener {

                                            public override fun onGlobalLayout() {
                                                grid
                                                    .getViewTreeObserver()
                                                    .removeOnGlobalLayoutListener(this)
                                                val pos: Int =
                                                    Math.max(
                                                        0,
                                                        Math.min(
                                                            lastFocused,
                                                            adapter!!.appCount() - 1,
                                                        ),
                                                    )
                                                val vh: RecyclerView.ViewHolder? =
                                                    grid.findViewHolderForAdapterPosition(pos)
                                                val card: View? =
                                                    if (vh == null) null
                                                    else vh.itemView.findViewById(R.id.card)
                                                if (card != null && card.isFocused())
                                                    onTileFocused(pos, card)
                                            }
                                        }
                                    )
                                grid.requestLayout()
                            }
                        })
                }
                // Cold start or column count > 4: the first focus can run before the grid has its
                // final width or
                // padding, leaving the glass at the XML design size until a key is pressed.
                grid.post(this::refitGlass)
            }
        })

        // The wallpaper caption sits on the screen, not in the grid: fade it while the grid is
        // scrolled away from
        // the dock, so its text never lies over the tiles.
        val captionScrollSlop: Int = Math.round(12 * density)
        grid.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {

                public override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (wallpaperPlayer == null) return
                    wallpaperPlayer!!.scrolledAway(
                        rv.canScrollVertically(-1) &&
                            rv.computeVerticalScrollOffset() > captionScrollSlop
                    )
                }
            }
        )

        // Keep the glass glued to its tile while the grid scrolls.
        grid.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {

                public override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (!glassShown) return
                    glassTargetY -= dy
                    glassScrollShift -= dy
                    glass.setTranslationY(glass.getTranslationY() - dy)
                    // single_row scrolls sideways: the same bookkeeping on the other axis.
                    if (dx != 0) {
                        glassTargetX -= dx
                        glassScrollShiftX -= dx
                        glass.setTranslationX(glass.getTranslationX() - dx)
                    }
                }
            }
        )

        // game_day: the panel above the dock rides up with the cards instead of being covered by
        // them, and fades
        // out by the time it reaches the clock. The grid's own offset is read, so a jump (Home, a
        // restored focus)
        // lands right too.
        if (gameDay != null) {
            val clockBlock: View = findViewById(R.id.leftBlock)
            grid.addOnScrollListener(
                object : RecyclerView.OnScrollListener() {

                    public override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                        val shift: Int =
                            if (rv.canScrollVertically(-1)) rv.computeVerticalScrollOffset() else 0
                        racePanel.setTranslationY((-shift).toFloat())
                        val room: Int = Math.max(1, racePanel.getTop() - clockBlock.getBottom())
                        racePanel.setAlpha(Math.max(0f, 1f - shift / room.toFloat()))
                    }
                }
            )
        }

        // Liquid feel: soft springs on the highlight's position.
        springX =
            SpringAnimation(
                glass,
                object : FloatPropertyCompat<View>("glassContentX") {

                    public override fun getValue(v: View): Float {
                        return v.getTranslationX() - glassScrollShiftX
                    }

                    public override fun setValue(v: View, value: Float) {
                        v.setTranslationX(value + glassScrollShiftX)
                    }
                },
            )
        springY =
            SpringAnimation(
                glass,
                object : FloatPropertyCompat<View>("glassContentY") {

                    public override fun getValue(v: View): Float {
                        return v.getTranslationY() - glassScrollShift
                    }

                    public override fun setValue(v: View, value: Float) {
                        v.setTranslationY(value + glassScrollShift)
                    }
                },
            )
        for (s: SpringAnimation in arrayOf<SpringAnimation>(springX, springY)) {
            if (reducedMotion) {
                Motion.reduce(s)
            } else if (!focusOvershoot) {
                // Critically damped: glides straight onto the tile without swinging past it.
                s.setSpring(SpringForce().setStiffness(4100f).setDampingRatio(1f))
            } else {
                s.setSpring(SpringForce().setStiffness(3900f).setDampingRatio(0.88f))
            }
        }

        btnInputs = findViewById(R.id.btnInputs)
        val btnSettings: View = findViewById(R.id.btnSettings)
        btnInputs.setOnClickListener({ v -> showInputs() })
        btnWifi.setVisibility(View.GONE)
        btnVpn.setOnClickListener({ v -> openVpnPill() })
        launcherSettingsButton = cfg.launcherSettingsButton
        if (launcherSettingsButton) {
            (btnSettings as TextView).setText(R.string.launcher_settings)
            (btnSettings as TextView).setCompoundDrawablesRelativeWithIntrinsicBounds(
                R.drawable.ic_home_settings_pill,
                0,
                0,
                0,
            )
        }
        btnSettings.setOnClickListener({ v -> showSettingsMenu() })
        btnReorder = findViewById(R.id.btnReorder)
        btnReorder.setOnClickListener({ v -> toggleReorder() })
        btnReorder.setVisibility(if (cfg.reorderButton) View.VISIBLE else View.GONE)
        showInputsPill = cfg.showInputsPill
        btnLibraryTop = findViewById(R.id.btnLibraryTop)
        btnLibraryTop.setOnClickListener({ v ->
            run {
                onLibraryRequested()
                libraryFromTopBar = true
                // closing it goes back to this button, not to the pill after the last row
            }
        })
        btnLibraryTop.setVisibility(
            if (cfg.libraryButton && cfg.appLibrary) View.VISIBLE else View.GONE
        )
        addTopBarApps(cfg.topBarApps, cfg.launchActions)
        iconOnlyButtons = cfg.iconOnlyButtons
        topMenu = cfg.topMenu
        wifiIconOnly = iconOnlyButtons && cfg.wifiLabelWidth <= 0
        if (cfg.wifiStatusColor) {
            wifiPlainTint = btnWifi.getCompoundDrawableTintList()
            wifiOnlineTint = getColorStateList(R.color.pill_icon_online)
            if (cfg.wifiStatusWarnings) {
                wifiNoInternetTint = getColorStateList(R.color.pill_icon_no_internet)
                wifiOfflineTint = getColorStateList(R.color.pill_icon_offline)
            }
        }
        if (cfg.topMenu) {
            // One gear: Inputs and Wi-Fi move into its dropdown. The Wi-Fi pill stays hidden but
            // keeps its
            // label up to date, which the menu's Wi-Fi row shows.
            showInputsPill = false
            btnInputs.setVisibility(View.GONE)
            btnWifi.setVisibility(View.GONE)
            (btnSettings as TextView).setText(R.string.settings)
            (btnSettings as TextView).setCompoundDrawablesRelativeWithIntrinsicBounds(
                R.drawable.ic_settings,
                0,
                0,
                0,
            )
            if (!iconOnlyButtons) makeIconOnly(btnSettings as TextView)
            btnSettings.setOnClickListener({ v -> showSettingsMenu() })
            // The lone gear sits at the header's middle, not on its bottom line like the row of
            // pills.
            val topButtons: LinearLayout = findViewById(R.id.topButtons)
            val tlp: RelativeLayout.LayoutParams =
                topButtons.getLayoutParams() as RelativeLayout.LayoutParams
            tlp.addRule(RelativeLayout.ALIGN_TOP, R.id.leftBlock)
            tlp.bottomMargin = 0
            topButtons.setLayoutParams(tlp)
            topButtons.setGravity(Gravity.CENTER_VERTICAL)
        }
        if (iconOnlyButtons) {
            if (cfg.wifiLabelWidth > 0)
                btnWifi.setMaxWidth(Math.round(cfg.wifiLabelWidth * density))
            else makeIconOnly(btnWifi)
            makeIconOnly(btnSettings as TextView)
        }
        if (cfg.iconOnlyInputs) makeIconOnly(btnInputs as TextView)
        iconOnlyVpn = vpnPill && cfg.iconOnlyVpn
        if (iconOnlyVpn) {
            vpnPlainBackground = btnVpn.getBackground().getConstantState()
            vpnPlainInk = btnVpn.getCompoundDrawableTintList()
            makeIconOnly(btnVpn)
        }
        btnSettings.setOnLongClickListener({ v ->
            run {
                showSettingsMenu()
                return@run true
            }
        })

        // Keep focus on the top bar at its ends and at the top: Android's focus finder would
        // otherwise
        // jump to a tile far below when there is nothing in that direction.
        val rtlMenuBar: Boolean = getResources().getBoolean(R.bool.rtl_menu_bar)
        val pillKeys: View.OnKeyListener =
            View.OnKeyListener { v, keyCode, event ->
                run {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return@run false
                    if (keyCode == KeyEvent.KEYCODE_DPAD_UP) return@run true
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        // Back to the dock tile Up came from, not wherever the focus finder lands.
                        if (!dashboard!!.requestFocus())
                            focusTile(if (singleRow) lastFocused else lastFocused % COLUMNS)
                        return@run true
                    }
                    val firstButton: Int =
                        if (btnInputs.getVisibility() == View.VISIBLE) R.id.btnInputs
                        else firstTopButton().getId()
                    val leftButton: Int = if (rtlMenuBar) R.id.btnSettings else firstButton
                    val rightButton: Int = if (rtlMenuBar) firstButton else R.id.btnSettings
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) return@run v.getId() == leftButton
                    return@run keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && v.getId() == rightButton
                }
            }
        btnInputs.setOnKeyListener(pillKeys)
        btnWifi.setOnKeyListener(pillKeys)
        makeIconOnly(btnSettings as TextView)
        btnSettings.setContentDescription("Control Center")
        WidgetIcons.pill(btnSettings as TextView, R.drawable.ic_control_center, null)
        val weather: View? = findViewById(R.id.btnWeather)
        if (weather != null) weather.setOnKeyListener(pillKeys)
        // Secondary status pills recede until focused, leaving the artwork prominent.
        for (item: View in listOfNotNull<View>(weather, btnSettings, btnWifi)) {
            if (!(item is TextView)) continue
            val pill: TextView = item as TextView
            pill.setTypeface(getResources().getFont(R.font.outfit_medium))
            pill.setTextSize(15f)
            if (!BlueWaves.white(this) && pill.getBackground() != null) {
                val glass: Drawable = pill.getBackground().mutate()
                val bg: android.graphics.drawable.StateListDrawable =
                    android.graphics.drawable.StateListDrawable()
                bg.addState(intArrayOf(android.R.attr.state_focused), glass)
                val rest: android.graphics.drawable.GradientDrawable =
                    android.graphics.drawable.GradientDrawable()
                rest.setCornerRadius(40 * density)
                rest.setColor(Liquid.tone(0x63182439))
                rest.setStroke(Math.max(1, Math.round(.7f * density)), 0x38ffffff)
                bg.addState(intArrayOf(), rest)
                pill.setBackground(bg)
            }
        }
        if (BlueWaves.white(this)) {
            val header: MutableList<View> =
                ArrayList(
                    Arrays.asList(
                        weather,
                        btnInputs,
                        btnWifi,
                        btnVpn,
                        btnReorder,
                        btnLibraryTop,
                        btnSettings,
                    )
                )
            header.addAll(topAppButtons)
            for (pill: View in header) {
                if (pill == null || pill.getBackground() == null) continue
                val tint: android.graphics.drawable.GradientDrawable =
                    android.graphics.drawable.GradientDrawable()
                tint.setCornerRadius(100 * density)
                tint.setColor(Liquid.tone(0xe5192c47.toInt()))
                val l: Int = pill.getPaddingLeft()
                val t: Int = pill.getPaddingTop()
                val r: Int = pill.getPaddingRight()
                val b: Int = pill.getPaddingBottom()
                pill.setBackground(
                    android.graphics.drawable.LayerDrawable(
                        arrayOf<Drawable>(tint, pill.getBackground())
                    )
                )
                pill.setPadding(l, t, r, b)
            }
        }
        btnVpn.setOnKeyListener(pillKeys)
        btnSettings.setOnKeyListener(pillKeys)
        btnReorder.setOnKeyListener(pillKeys)
        btnLibraryTop.setOnKeyListener(pillKeys)
        for (button: View in topAppButtons) button.setOnKeyListener(pillKeys)
        if (advancedEffects) {
            val pills: MutableList<View> =
                ArrayList(
                    Arrays.asList(
                        weather,
                        btnInputs,
                        btnWifi,
                        btnVpn,
                        btnReorder,
                        btnLibraryTop,
                        btnSettings,
                    )
                )
            pills.addAll(topAppButtons)
            for (button: View in pills) {
                if (button == null) continue
                button.setOnFocusChangeListener({ view, focused ->
                    run {
                        view.animate().cancel()
                        val size: Float = if (focused) 1.055f else 1f
                        view
                            .animate()
                            .scaleX(size)
                            .scaleY(size)
                            .translationY(if (focused && !reducedMotion) -2 * density else 0f)
                            .setInterpolator(if (focused) Motion.GLIDE else Motion.RELEASE)
                            .setDuration(
                                if (reducedMotion) Motion.REDUCED_MS.toLong()
                                else if (focused) 145L else 95L
                            )
                            .start()
                    }
                })
            }
        }
        if (festive) applyFestiveSkin(btnInputs as TextView, btnSettings as TextView)

        // Hide the glass when focus leaves the tiles.
        // Taken off in onDestroy: recreate() keeps the window, and a listener left on it held every
        // earlier Home.
        getWindow()
            .getDecorView()
            .getViewTreeObserver()
            .addOnGlobalFocusChangeListener(glassFocusListener)

        packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED)
        packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED)
        packageFilter.addAction(Intent.ACTION_PACKAGE_CHANGED)
        packageFilter.addDataScheme("package")
        timeFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED)
        // Registered for the activity's whole life, not only while it is started: an app installed
        // or updated while
        // another app is in front must still mark the tiles stale, or Home would have to rebuild on
        // every return.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, packageFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(packageReceiver, packageFilter)
        }
        if (openOnStartOnWake) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(
                    wakeReceiver,
                    IntentFilter(Intent.ACTION_SCREEN_ON),
                    Context.RECEIVER_NOT_EXPORTED,
                )
            } else {
                registerReceiver(wakeReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))
            }
        }
        if (cfg.waitStorage) {
            waitingForStorage = true
            val storageFilter: IntentFilter = IntentFilter()
            storageFilter.addAction(Intent.ACTION_MEDIA_MOUNTED)
            storageFilter.addDataScheme("file")
            registerReceiver(storageReceiver, storageFilter)
            handler.postDelayed(storageTimeout, 10_000)
        }

        // From the application, not this activity: on Android 12 a ConnectivityManager keeps the
        // context it was
        // made with (its static sInstance, and the callback Messenger the system holds), so every
        // recreate() left
        // the previous Home and its bitmaps behind.
        val cm: ConnectivityManager? =
            getApplicationContext().getSystemService(ConnectivityManager::class.java)
        val tim: TvInputManager? = getSystemService(TV_INPUT_SERVICE) as? TvInputManager
        if (tim != null) tim.registerCallback(inputCallback, handler)
        if (cm != null) {
            wifiLinks.clear()
            renderWifiStatus()
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
                wifiStatusCallback,
            )
            cm.registerDefaultNetworkCallback(networkCallback)
            cm.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build(),
                vpnCallback,
            )
        }
    }

    /**
     * handle_view_inputs: switch InputsRequestActivity, the VIEW_INPUTS handler, on or off. It is
     * disabled in the manifest, so a TV with its own input picker never sees it; only the sets that
     * need it turn it on. Written only when the state differs, so an ordinary start does not touch
     * the package manager.
     */
    private fun applyViewInputsHandler(on: Boolean) {
        val handler: ComponentName = ComponentName(this, InputsRequestActivity::class.java)
        val pm: PackageManager = getPackageManager()
        val want: Int =
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        if (pm.getComponentEnabledSetting(handler) != want) {
            pm.setComponentEnabledSetting(handler, want, PackageManager.DONT_KILL_APP)
        }
    }

    /**
     * VIEW_INPUTS, forwarded by InputsRequestActivity while handle_view_inputs is on: open the
     * Inputs menu once the pill is on screen. The intent is replaced so a later recreate() does not
     * open it again. Nothing to do when the TV has no inputs to list (the pill is hidden then).
     * top_menu hides the pill, so the list hangs under the gear there, as in showInputs().
     */
    protected final fun openInputsIfAsked(intent: Intent?): Boolean {
        if (intent == null || !ACTION_VIEW_INPUTS.equals(intent.getAction())) return false
        setIntent(Intent(Intent.ACTION_MAIN))
        val anchor: View = if (topMenu) findViewById(R.id.btnSettings) else btnInputs
        if (anchor.getVisibility() != View.VISIBLE) return true
        if (anchor.isLaidOut()) {
            // Android 9 delivers a new intent to a paused activity with a brief resume and pause
            // around it, and
            // onPause() closes popups, so open the menu once that has run (HiSmartTV A4, Android TV
            // 9).
            anchor.post({
                run {
                    if (isFinishing() || anchor.getVisibility() != View.VISIBLE) return@run
                    anchor.requestFocus()
                    showInputs()
                }
            })
            return true
        }
        // Cold start: the popup anchors to the pill (or the gear), so wait for the first layout.
        anchor
            .getViewTreeObserver()
            .addOnGlobalLayoutListener(
                object : ViewTreeObserver.OnGlobalLayoutListener {

                    public override fun onGlobalLayout() {
                        anchor.getViewTreeObserver().removeOnGlobalLayoutListener(this)
                        anchor.post({
                            run {
                                if (isFinishing() || anchor.getVisibility() != View.VISIBLE)
                                    return@run
                                anchor.requestFocus()
                                showInputs()
                            }
                        })
                    }
                }
            )
        return true
    }

    /**
     * ACTION_APP_LIBRARY, sent by the "library" action word: open the App library once Home is on
     * screen. The intent is replaced so a later recreate() does not open it again. With app_library
     * off there is no library, so the press only brings Home forward.
     */
    protected final fun openLibraryIfAsked(intent: Intent?): Boolean {
        if (intent == null || !ACTION_APP_LIBRARY.equals(intent.getAction())) return false
        setIntent(Intent(Intent.ACTION_MAIN))
        if (!appLibraryEnabled) return true
        getWindow()
            .getDecorView()
            .post({ run { if (!isFinishing() && !isDestroyed()) onLibraryRequested() } })

        return true
    }

    protected final fun openLauncherSettingsIfAsked(intent: Intent?): Boolean {
        if (intent == null || !ACTION_LAUNCHER_SETTINGS.equals(intent.getAction())) return false
        setIntent(Intent(Intent.ACTION_MAIN))
        startActivityForResult(
            Intent(this, LauncherSettingsActivity::class.java),
            LAUNCHER_SETTINGS_REQUEST,
        )
        return true
    }

    /**
     * Home pressed while Home is already in front: singleTask delivers it here, then onResume runs.
     * Back to the top with the first dock tile focused, like the stock launcher. Back from an app
     * never comes this way, so returning to the app you left from is unchanged (#118).
     */
    protected final fun returnToFirstTile() {
        if (gameDay != null && !stopped) gameDay!!.read()
        grid.scrollToPosition(0)
        lastFocused = 0
        lastFocusedKey = if (adapter!!.getItemCount() > 0) adapter!!.keyAt(0) else null
        if (stopped) {
            tileRefresh.onHomeAgain()
        } else {
            // Still on screen (the quick panel was over it, or Home was already in front): the
            // tiles are current,
            // so only go back to the first one; rebuilding would replay the entrance animation for
            // nothing.
            grid.post({ focusTile(0) })
        }
    }

    protected open override fun onStart() {
        super.onStart()
        stopped = false
        started = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeReceiver, timeFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(timeReceiver, timeFilter)
        }
        updateClockVisibility()
        clockRefresh.start()
        // with timeReceiver: while Home is visible, paused or not
        tileRefresh.onStart()
    }

    protected open override fun onResume() {
        super.onResume()
        if (dockSnow != null) dockSnow!!.running(true)
        if (christmasLights != null) christmasLights!!.running(true)
        WeatherPill.show(this, findViewById(R.id.btnWeather))
        if (dashboard != null) dashboard!!.refresh()
        resumed = true
        inFront = true
        // A festival that started or ended while Home was in the background: rebuild with or
        // without it.
        if (festive != festival.active(LocalDate.now())) {
            recreate()
            return
        }
        // Something changed in Launcher settings: rebuild with it, however the settings were left.
        // Only Back
        // delivered their RESULT_OK; Home (the remote's button) clears them off this task and the
        // result comes
        // back cancelled, so a new wallpaper or layout waited for the next process start.
        if (Config.settingsChanged(settingsRevision, settingsRevision())) {
            recreate()
            return
        }
        updates.resume()
        restartIdleClock()
        promptsPaused = false
        if (grid.getAdapter() == null) grid.setAdapter(adapter)
        // dropped by onTrimMemory
        when (tileRefresh.onResume(packagesChangedSinceRebuild())) {
            TileRefresh.Action.REBUILD -> {
                tilesReady = false
                reloadApps(true)
            }
            TileRefresh.Action.REFOCUS
            // The same tiles: only the focus goes back, as after a rebuild, without replaying the
            // entrance.
            -> {
                tilesReady = false
                reloadApps(true, false, false)
            }
            else -> {}
        }
        if (openLiveTvAfterBoot()) return
        updateGreeting()
        updatePanel()
        // Back from an app opened from its tile, focus is still on that tile, so the cinematic
        // "Last opened" line kept
        // the time from before this launch ("2 days ago" right after opening it). Refresh it.
        if (cinematic && heroMeta != null && lastFocused >= 0 && lastFocused < adapter!!.appCount())
            updateHeroMeta(lastFocused)
        // The network and Inputs pills keep their state while Home is in the background, and
        // callbacks update them
        // when the network or the inputs change, so this refresh only catches anything missed. Its
        // binder calls
        // (about 7 ms on a TCL C755, most of it WifiManager.getConnectionInfo) would hold up the
        // first frame back
        // on Home, so after the first resume it runs once that frame is drawn.
        if (pillsShown) {
            refreshPillsAfterNextDraw()
        } else {
            updateWifiLabel()
            updateInputsButton()
            pillsShown = true
        }
        if (showStats) startStats()
        if (gameDay != null) gameDay!!.start()
        sky.update()
        wallpaperPlayer!!.start()
        handler.postDelayed(minuteTick, MINUTE_MS)
        if (festive && lamp != null) {
            lamp!!.start()
            val today: LocalDate = LocalDate.now()
            if (!reducedMotion && !today.equals(lastPetalShower)) {
                lastPetalShower = today
                handler.postDelayed(this::playPetalShower, 450)
            }
        }
    }

    /**
     * Launcher settings' change count (Config.SETTINGS_REVISION_KEY); onResume rebuilds Home when
     * it moved.
     */
    private fun settingsRevision(): Long {
        return getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
            .getLong(Config.SETTINGS_REVISION_KEY, 0)
    }

    /**
     * Only "Reorder tiles" in Launcher settings still answers with a result: Home rebuilds (the
     * saved choices are reloaded) and then enters reorder mode. Every other change is picked up in
     * onResume through the change count.
     */
    protected open override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (
            requestCode == LAUNCHER_SETTINGS_REQUEST &&
                resultCode == RESULT_OK &&
                data != null &&
                data.getBooleanExtra(LauncherSettingsActivity.EXTRA_REORDER, false)
        ) {
            getIntent().putExtra(LauncherSettingsActivity.EXTRA_REORDER, true)
            // The old activity must not consume the pending action, or rebuild a second time in
            // onResume.
            settingsRecreationPending = true
            settingsRevision = settingsRevision()
            recreate()
        }
    }

    private fun startPendingSettingsReorder() {
        if (
            settingsRecreationPending ||
                !tilesReady ||
                !hasWindowFocus() ||
                isFinishing() ||
                !getIntent().getBooleanExtra(LauncherSettingsActivity.EXTRA_REORDER, false)
        )
            return
        getIntent().removeExtra(LauncherSettingsActivity.EXTRA_REORDER)
        toggleReorder()
    }

    /** Rebuilds the tiles (and the module cards), then puts focus back where it was. */
    private fun reloadApps(animate: Boolean) {
        reloadApps(animate, true)
    }

    /**
     * @param rebuild false keeps the tiles as they are and only puts focus back
     *   (TileRefresh.Action.REFOCUS).
     */
    private fun reloadApps(animate: Boolean, rebuild: Boolean) {
        reloadApps(animate, rebuild, true)
    }

    /**
     * @param entrance false puts focus back as an animated reload would, without replaying the
     *   tiles' entrance: on a return to the same tiles it would only mark a change that didn't
     *   happen.
     */
    private fun reloadApps(animate: Boolean, rebuild: Boolean, entrance: Boolean) {
        cancelPendingFocusScroll()
        val footer: RecyclerView.ViewHolder? =
            grid.findViewHolderForAdapterPosition(adapter!!.appCount())
        val restoreLibrary: Boolean =
            adapter!!.isLibraryAt(adapter!!.appCount()) &&
                footer != null &&
                footer.itemView.findViewById<View>(R.id.btnLibrary) != null &&
                footer.itemView.findViewById<View>(R.id.btnLibrary).hasFocus()
        // Capture the app before rebinding can move focus and overwrite its key.
        val returnKey: String? = lastFocusedKey
        val returnSlot: Int = lastFocused
        val restoreFocus: Boolean = appLibrary == null && (animate || grid.hasFocus())
        if (restoreFocus) {
            glassShown = false
            glass.setAlpha(0f)
            heroShown = false
            hero.setAlpha(0f)
            ambient.setAlpha(0f)
            heroArt.animate().cancel()
            heroArt.setAlpha(0f)
        }
        if (rebuild) reloadTiles()
        if (animate && entrance && animations && !reducedMotion) {
            grid.scheduleLayoutAnimation()
            // A rebuild redraws the grid anyway; without one the entrance needs a draw to start.
            if (!rebuild) grid.invalidate()
        }

        if (restoreFocus) {
            // Keep a focused footer at the end even when the app count changes.
            if (restoreLibrary) grid.post(this::focusLibrary) else restoreFocus()
        } else {
            // A package change must not steal focus from a top button or the Inputs popup.
            val pos: Int = adapter!!.positionOf(returnKey)
            lastFocused =
                Math.max(0, Math.min(if (pos >= 0) pos else returnSlot, adapter!!.appCount() - 1))
            lastFocusedKey = adapter!!.keyAt(lastFocused)
            if (pos < 0) hideHero()
            // A newly installed app may have brought a card with it.
            tilesReady = true
            startPendingSettingsReorder()
            showCardPrompt()
        }
    }

    /** True when PackageManager reports apps changed since the last rebuild (one binder call). */
    private fun packagesChangedSinceRebuild(): Boolean {
        val changed: ChangedPackages? = getPackageManager().getChangedPackages(packageSequence)
        return changed != null && !changed.getPackageNames().isEmpty()
    }

    private fun currentPackageSequence(since: Int): Int {
        val changed: ChangedPackages? = getPackageManager().getChangedPackages(since)
        return if (changed != null) changed.getSequenceNumber() else since
    }

    /**
     * Rebuilds the tiles; the module cards the owner chose to show stand in for their app's tile.
     * Every step into the card code runs under CardFeature: if it fails, the tiles are the ordinary
     * ones and cards stay off for this process.
     */
    private fun reloadTiles() {
        if (reordering) endReorder()
        // an app installed or removed while reordering: keep the order so far
        // Read these before reload(): rebinding can move focus to the first tile and overwrite
        // them.
        val returnKey: String? = lastFocusedKey
        val returnSlot: Int = lastFocused
        val none: MutableList<Cards.Card> = Collections.emptyList()
        // An updated app may bring new artwork; the backdrop is cheap to make again.
        heroArtCache.clear()
        heroArtKey = null
        // One LEANBACK query for both the tiles and the card checks.
        val leanback: MutableList<ResolveInfo> =
            getPackageManager()
                .queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
                    0,
                )
        cards =
            if (moduleCards)
                CardFeature.run(
                    {
                        Cards.discover(
                            this,
                            hiddenApps,
                            { Cards.load(Cards.storeFile(this)) },
                            leanback,
                        )
                    },
                    none,
                )
            else none
        adapter!!.reload(
            if (cards.isEmpty()) none else CardFeature.run({ Cards.shown(cards) }, none),
            leanback,
        )
        lastFocusedKey = returnKey
        lastFocused = returnSlot
        packageSequence = currentPackageSequence(packageSequence)
    }

    /**
     * Return to the app we left from, or the same slot if that app is gone. Always refocus: after
     * reload() the view that holds focus may no longer show the app it had.
     */
    private fun restoreFocus() {
        val returnToLibrary: Boolean = libraryFocusPending
        val returnKey: String? = lastFocusedKey
        val returnSlot: Int = lastFocused
        grid.post({
            run {
                val pos: Int = adapter!!.positionOf(returnKey)
                if (returnToLibrary || libraryFocusPending) focusLibrary()
                else focusTile(if (pos >= 0) pos else returnSlot)
                tilesReady = true
                startPendingSettingsReorder()
                showCardPrompt()
            }
        })
    }

    /** Any key on Home restarts the countdown to the idle clock. */
    public open override fun onUserInteraction() {
        super.onUserInteraction()
        restartIdleClock()
    }

    private fun restartIdleClock() {
        root.removeCallbacks(showIdleClock)
        if (resumed && idleClockMs > 0) root.postDelayed(showIdleClock, idleClockMs)
    }

    protected open override fun onPause() {
        updates.pause()
        dismissSplash()
        if (dashboard != null) dashboard!!.media.stop()
        WeatherPill.close(this)
        if (dockSnow != null) dockSnow!!.running(false)
        if (christmasLights != null) christmasLights!!.running(false)
        super.onPause()
        resumed = false
        inFront = false
        // No UP reaches a paused Home, so a vendor-key hold it saw go down would still open its app
        // later.
        // Only Home's own share is dropped: a key service that saw the same DOWN keeps its hold.
        RemoteKeys.release(this)
        cancelHoldOk()
        root.removeCallbacks(showIdleClock)
        endReorder()
        // Home or another app while reordering keeps the order so far
        wallpaperPlayer!!.stop()
        stopAmbientAnimation()
        hero.animate().cancel()
        ambient.animate().cancel()
        heroArt.animate().cancel()
        handler.removeCallbacks(minuteTick)
        handler.removeCallbacks(openWhenOnline)
        startPending = null
        // leaving Home before the network came back: the boot's app stays closed
        stopStats()
        if (gameDay != null) gameDay!!.stop()
        handler.removeCallbacks(turnTick)
        if (lamp != null) lamp!!.stop()
        cancelPendingFocusScroll()
        // Nothing of ours stays on screen over another app; an undecided prompt simply returns next
        // time.
        if (cardPrompt != null) cardPrompt!!.dismiss()
        if (appLibrary != null) appLibrary!!.close()
        if (openPopup != null) openPopup!!.dismiss()
    }

    protected open override fun onStop() {
        super.onStop()
        started = false
        unregisterReceiver(timeReceiver)
        clockRefresh.stop()
        handler.removeCallbacks(clockCheck)
        stopped = true
        tileRefresh.onStop()
        // With a key helper on, the process stays in the foreground: Android sends RUNNING_LOW
        // once, often while
        // Home is still in front (which keeps everything), and calls onTrimMemory again only when
        // the level
        // changes. Read the level now that Home is gone, so the tiles go even when the callback
        // came too early.
        val state: android.app.ActivityManager.RunningAppProcessInfo =
            android.app.ActivityManager.RunningAppProcessInfo()
        android.app.ActivityManager.getMyMemoryState(state)
        if (MemoryTrimPolicy.shouldRelease(state.lastTrimLevel, started))
            onTrimMemory(state.lastTrimLevel)
    }

    /**
     * Another app needs the memory while Home is in the background: let go of every tile's artwork,
     * and rebuild it when Home comes back. Not at UI_HIDDEN, the ordinary trip to an app, where
     * keeping the tiles is what makes the return instant.
     */
    public open override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // RUNNING_LOW and CRITICAL also arrive while Home is visible when an accessibility service
        // keeps the
        // process in the foreground; never blank the screen the owner is looking at.
        if (!MemoryTrimPolicy.shouldRelease(level, started)) return
        adapter!!.clear()
        // Detach the adapter too: with Home stopped no layout pass runs, so the tile views (and the
        // bitmaps
        // they hold) would stay attached until Home comes back. setAdapter(null) recycles them now.
        grid.setAdapter(null)
        grid.getRecycledViewPool().clear()
        heroArtCache.clear()
        heroArtKey = null
        wallpaperPlayer!!.releaseForMemoryPressure()
        tileRefresh.invalidate()
    }

    private val firstSetup: Runnable = Runnable {
        run {
            if (!resumed || !hasWindowFocus() || isFinishing() || isDestroyed()) return@run
            val prefs: android.content.SharedPreferences =
                getSharedPreferences(Config.SETTINGS_NAME, 0)
            if (prefs.getBoolean(LauncherSettingsActivity.SETUP, true)) return@run
            prefs.edit().putBoolean(LauncherSettingsActivity.SETUP, true).apply()
            startActivityForResult(
                Intent(this, LauncherSettingsActivity::class.java)
                    .putExtra(LauncherSettingsActivity.SETUP, true),
                LAUNCHER_SETTINGS_REQUEST,
            )
        }
    }

    public open override fun onWindowFocusChanged(hasFocus: Boolean) {
        handler.removeCallbacks(firstSetup)
        if (
            hasFocus &&
                !getSharedPreferences(Config.SETTINGS_NAME, 0)
                    .getBoolean(LauncherSettingsActivity.SETUP, true)
        )
            handler.postDelayed(firstSetup, if (splash == null) 0 else 1350)
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            startPendingSettingsReorder()
            if (libraryFocusPending && appLibrary == null) focusLibrary()
            showCardPrompt()
        } else {
            cancelHoldOk()
            // a dialog or another window took the remote while OK was held
        }
    }

    /** Hides the glass when focus leaves the tiles (added in onCreate, removed in onDestroy). */
    private val glassFocusListener: ViewTreeObserver.OnGlobalFocusChangeListener =
        ViewTreeObserver.OnGlobalFocusChangeListener { oldF, newF ->
            run {
                val onTile: Boolean = newF != null && newF.getId() == R.id.card
                if (!onTile) hideGlass()
            }
        }

    private fun onStorageMounted() {
        if (!waitingForStorage) return
        waitingForStorage = false
        handler.removeCallbacks(storageTimeout)
        unregisterReceiver(storageReceiver)
        reloadApps(false)
        if (appLibrary != null) appLibrary!!.refresh()
    }

    protected open override fun onDestroy() {
        super.onDestroy()
        val tree: ViewTreeObserver = getWindow().getDecorView().getViewTreeObserver()
        if (tree.isAlive()) tree.removeOnGlobalFocusChangeListener(glassFocusListener)
        RemoteKeys.release(this)
        cancelHoldOk()
        if (gameDay != null) gameDay!!.shutdown()
        unregisterReceiver(packageReceiver)
        if (openOnStartOnWake) unregisterReceiver(wakeReceiver)
        if (waitingForStorage) {
            handler.removeCallbacks(storageTimeout)
            unregisterReceiver(storageReceiver)
            waitingForStorage = false
        }
        wallpaperPlayer!!.close()
        val cm: ConnectivityManager? =
            getApplicationContext().getSystemService(ConnectivityManager::class.java)
        // as? registered
        val tim: TvInputManager? = getSystemService(TV_INPUT_SERVICE) as? TvInputManager
        if (tim != null) tim.unregisterCallback(inputCallback)
        if (cm != null) {
            cm.unregisterNetworkCallback(wifiStatusCallback)
            cm.unregisterNetworkCallback(networkCallback)
            cm.unregisterNetworkCallback(vpnCallback)
        }
    }

    /**
     * A Settings button sent as a keycode (settings_key_keycodes, e.g. 83 on TCL Google TV remotes)
     * opens the same thing HomeKeyService would. While that service runs it consumes the key first;
     * without it (not enabled, or switched off by a force-stop) the stock launcher that used to
     * handle the key is gone, and the button did nothing even on Home.
     */
    private fun handleSettingsKey(event: KeyEvent): Boolean {
        for (code: Int in settingsKeycodes) {
            if (event.getKeyCode() != code) continue
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                val settings: Intent =
                    if (settingsKeyPanel) Intent(this, QuickSettingsActivity::class.java)
                    else systemIntent(Settings.ACTION_SETTINGS)
                // settings_key_clear_task, as in HomeKeyService: Back from Settings goes Home, not
                // to a vendor page.
                if (settingsKeyClearTask && !settingsKeyPanel)
                    settings.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
                open(settings)
            }
            return true
        }
        return false
    }

    // ---- reorder
    // ---------------------------------------------------------------------------------

    /**
     * Reorder mode (top-bar button). While it is on, every key comes here first:
     * - nothing carried: arrows move focus as usual; OK on a tile picks it up instead of opening
     *   the app; Back ends the mode and saves the order.
     * - a tile carried: arrows move it; Back (or OK) puts it down and the mode stays on for the
     *   next one. Other keys (volume, Home) pass through; leaving the launcher ends the mode and
     *   saves.
     */
    public open override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.getAction() == KeyEvent.ACTION_DOWN) dismissSplash()
        // A real key, not onUserInteraction: that also runs when the firmware starts Live TV over
        // Home at power-on.
        if (event.getAction() == KeyEvent.ACTION_DOWN) HomeKeyService.keyOnHome()
        if (homeIgnoreChannelKeys && RemoteKeys.isChannelKey(event.getKeyCode())) return true
        // Vendor keys (TCL Netflix button, 4062) never reach the key services, only the focused
        // window, so their
        // "hold:" entries run here too or nowhere. Only while resumed: onPause releases Home's
        // holds, and a DOWN
        // taken after that would arm one nothing releases.
        if (
            resumed &&
                event.getKeyCode() >= 1000 &&
                RemoteKeys.handle(
                    this,
                    event,
                    homeAppKeys.get(event.getKeyCode()),
                    homeHoldAppKeys.get(event.getKeyCode()),
                )
        )
            return true
        if (handleSettingsKey(event)) return true
        if (holdOk(event)) return true
        if (
            tileMenuEnabled &&
                !reordering &&
                openPopup == null &&
                cardPrompt == null &&
                event.getKeyCode() == KeyEvent.KEYCODE_MENU
        ) {
            val position: Int = focusedTilePosition()
            if (
                position >= 0 &&
                    position < adapter!!.appCount() &&
                    !getPackageName().equals(adapter!!.packageAt(position))
            ) {
                if (RemoteKeys.menuReleased(event.getAction(), event.getFlags())) {
                    onTileLongPress(position, getCurrentFocus())
                }
                return true
            }
        }
        if (!reordering) return super.dispatchKeyEvent(event)
        if (dockEditing) return dispatchDockEdit(event)
        val down: Boolean = event.getAction() == KeyEvent.ACTION_DOWN
        val code: Int = event.getKeyCode()
        val ok: Boolean =
            code == KeyEvent.KEYCODE_DPAD_CENTER ||
                code == KeyEvent.KEYCODE_ENTER ||
                code == KeyEvent.KEYCODE_NUMPAD_ENTER
        val back: Boolean = code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE
        if (movingKey != null) {
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (down) moveBy(code)
                    return true
                }
                else -> {
                    if (ok || back) {
                        if (!down) drop()
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                }
            }
        }
        if (back) {
            if (!down) endReorder()
            return true
        }
        val pos: Int = focusedTilePosition()
        val focus: View? = getCurrentFocus()
        if (ok && focus != null && focus.getId() == R.id.btnLibrary) {
            // The App library pill sits in the grid but is no tile: OK ends the mode (saving the
            // order) and opens it.
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                endReorder()
                onLibraryRequested()
            }
            return true
        }
        if (ok && grid.hasFocus()) {
            // RecyclerView can briefly report NO_POSITION during a move or rebind. Still consume
            // OK on the grid: falling through would let the focused card open its app in reorder
            // mode.
            if (!down && pos >= 0) pickUp(pos)
            return true
        }
        return super.dispatchKeyEvent(event)
        // arrows navigate; OK on a top-bar pill works as usual
    }

    /** Adapter position of the focused tile, or -1 when focus is not on a tile. */
    private fun focusedTilePosition(): Int {
        val f: View? = getCurrentFocus()
        if (f == null || f.getId() != R.id.card || !(f.getParent() is View)) return -1
        return grid.getChildAdapterPosition(f.getParent() as View)
    }

    /** The reorder button: turns the mode on (focus goes back to the last tile), or off again. */
    private fun toggleReorder() {
        if (reordering) {
            endReorder()
            return
        }
        if (!beginReorder()) return
        focusTile(Math.max(0, Math.min(lastFocused, adapter!!.movableCount() - 1)))
        Toast.makeText(this, R.string.reorder_hint, Toast.LENGTH_LONG).show()
    }

    /** The start shared by reorder and edit-dock mode. False when there is nothing to move. */
    private fun beginReorder(): Boolean {
        if (adapter!!.movableCount() < 2) return false
        // Before the reload below: once it has dropped the empty slots, the dock row also shows
        // grid apps.
        dockInSession = HashSet()
        dockedAtStart = adapter!!.dockFilled()
        run {
            var i: Int = 0
            while (i < Math.min(dockedAtStart, adapter!!.movableCount())) {
                adapter!!.keyAt(i)?.let { dockInSession!!.add(it) }
                i++
            }
        }
        adapter!!.setReordering(true)
        if (adapter!!.hasEmptySlots()) reloadTiles()
        // every position must hold a tile that can move
        reordering = true
        updateDockVisibility(lastFocused)
        orderAtStart = adapter!!.movableKeys()
        glass.setAccent(REORDER_ACCENT)
        btnReorder.setActivated(true)
        return true
    }

    /** Edit dock (Settings menu): focus goes to the first dock place, which OK then chooses. */
    private fun startDockEdit() {
        if (reordering) endReorder()
        if (!beginReorder()) return
        dockEditing = true
        dockEditSlot = -1
        focusTile(0)
        Toast.makeText(this, R.string.dock_edit_hint, Toast.LENGTH_LONG).show()
    }

    /**
     * Keys in edit-dock mode. First OK on a dock tile chooses that place (the other dock tiles dim)
     * and focus moves to the grid; then OK on any tile swaps that app into the place, saves the
     * order and ends the mode. Back goes one step back: from choosing the app to choosing the
     * place, and from there out of the mode.
     */
    private fun dispatchDockEdit(event: KeyEvent): Boolean {
        val down: Boolean = event.getAction() == KeyEvent.ACTION_DOWN
        val code: Int = event.getKeyCode()
        val ok: Boolean =
            code == KeyEvent.KEYCODE_DPAD_CENTER ||
                code == KeyEvent.KEYCODE_ENTER ||
                code == KeyEvent.KEYCODE_NUMPAD_ENTER
        val back: Boolean = code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE
        if (back) {
            if (!down) {
                if (dockEditAppKey != null) {
                    endReorder()
                    // "Add to dock" cancelled before a place was chosen
                } else if (dockEditSlot >= 0) {
                    val slot: Int = dockEditSlot
                    dockEditSlot = -1
                    dimOthers()
                    focusTile(slot)
                } else {
                    endReorder()
                }
            }
            return true
        }
        val pos: Int = focusedTilePosition()
        if (ok && pos >= 0) {
            if (!down) {
                val n: Int = adapter!!.movableCount()
                if (dockEditAppKey != null) {
                    if (pos < Math.min(COLUMNS, n)) {
                        val from: Int = adapter!!.positionOf(dockEditAppKey!!)
                        if (from >= 0) swapIntoDock(pos, from) else endReorder()
                    }
                } else if (dockEditSlot < 0) {
                    if (pos < Math.min(COLUMNS, n)) {
                        dockEditSlot = pos
                        dimOthers()
                        focusTile(Math.min(COLUMNS, n - 1))
                        Toast.makeText(this, R.string.dock_edit_pick_app, Toast.LENGTH_LONG).show()
                    }
                } else if (pos < n) {
                    swapIntoDock(dockEditSlot, pos)
                }
            }
            return true
            // never opens the app while editing
        }
        return super.dispatchKeyEvent(event)
        // arrows navigate as usual
    }

    /**
     * Edit-dock mode started from the tile menu. A dock app: its place is already chosen, so focus
     * goes to the grid for the app to put there. A grid app: it is already chosen, so focus goes to
     * the dock for the place.
     */
    private fun startDockEditFor(key: String, inDock: Boolean) {
        if (reordering) endReorder()
        if (!beginReorder()) return
        dockEditing = true
        val pos: Int = adapter!!.positionOf(key)
        // beginReorder can rebuild the tiles
        val n: Int = adapter!!.movableCount()
        if (pos < 0) {
            endReorder()
        } else if (inDock) {
            dockEditSlot = pos
            dimOthers()
            focusTile(Math.min(COLUMNS, n - 1))
            Toast.makeText(this, R.string.dock_edit_pick_app, Toast.LENGTH_LONG).show()
        } else {
            dockEditAppKey = key
            focusTile(0)
            Toast.makeText(this, R.string.dock_edit_pick_place, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Puts the app at pos into dock place slot, and the app that was there where the chosen one
     * was; then saves.
     */
    private fun swapIntoDock(slot: Int, pos: Int) {
        val slotKey: String = adapter!!.keyAt(slot) ?: return
        if (pos != slot) {
            keepScroll({
                run {
                    adapter!!.move(pos, slot)
                    adapter!!.move(adapter!!.positionOf(slotKey), pos)
                }
            })
            if (pos >= COLUMNS) dockInSession!!.remove(slotKey)
        }
        // Outside the check: with no empty slots shown, the chosen app may already sit in the free
        // place.
        adapter!!.keyAt(slot)?.let { dockInSession!!.add(it) }
        endReorder()
        refocusAfterLayout(slot)
    }

    private fun pickUp(pos: Int) {
        if (pos >= adapter!!.movableCount()) return
        // the "Default home" tile stays put
        movingKey = adapter!!.keyAt(pos)
        dimOthers()
    }

    /** Puts the carried tile down where it is; the mode stays on. */
    private fun drop() {
        movingKey = null
        dimOthers()
    }

    /**
     * Applies tileAlpha to every attached tile (carried tile bright; the rest dim while
     * reordering).
     */
    private fun dimOthers() {
        run {
            var i: Int = 0
            while (i < grid.getChildCount()) {
                val item: View = grid.getChildAt(i)
                item.setAlpha(tileAlpha(grid.getChildAdapterPosition(item)))
                i++
            }
        }
    }

    /**
     * A tile's alpha: the carried tile stays bright; every other tile is dim while reordering,
     * including after a drop, until Back ends the mode. In edit-dock mode, dock tiles other than
     * the chosen place are dimmed.
     */
    private fun tileAlpha(pos: Int): Float {
        if (movingKey != null) {
            return if (pos != RecyclerView.NO_POSITION && movingKey.equals(adapter!!.keyAt(pos))) 1f
            else 0.45f
        }
        return GridNavigation.idleAlpha(pos, COLUMNS, dockEditing, dockEditSlot, reordering)
    }

    /** Ends the mode and saves the order if it changed since the mode started. */
    private fun endReorder() {
        if (!reordering) return
        dockEditing = false
        dockEditSlot = -1
        dockEditAppKey = null
        drop()
        reordering = false
        updateDockVisibility(lastFocused)
        dimOthers()
        // drop() ran while reordering was still on; restore full brightness now the mode is off
        adapter!!.setReordering(false)
        glass.setAccent(if (festive) festival.accentColor() else 0)
        btnReorder.setActivated(false)
        var keys: List<String> = adapter!!.movableKeys()
        val before: MutableList<String>? = orderAtStart
        orderAtStart = null
        // fill_dock false: the dock is what the owner put there, saved with its size, so the empty
        // slots that
        // come back after the mode go after it (#499). With fill_dock true every dock slot holds an
        // app anyway.
        var docked: Int = -1
        if (fillDockLeavesSlots) {
            docked = DockSlots.dockCount(keys, COLUMNS, dockInSession!!)
            keys = DockSlots.dockFirst(keys, COLUMNS, dockInSession!!)
        }
        dockInSession = null
        if (!keys.equals(before) || (fillDockLeavesSlots && docked != dockedAtStart)) {
            val order: Order = Order(Order.dockKey(dockApps), keys.toMutableList(), docked)
            if (Order.save(Order.file(this), order)) {
                adapter!!.setSavedOrder(Order.ranks(order, dockApps), Order.docked(order, dockApps))
            } else {
                Toast.makeText(this, R.string.reorder_not_saved, Toast.LENGTH_SHORT).show()
            }
        }
        if (fillDockLeavesSlots) reloadTiles()
        // the empty dock slots left out while reordering come back
    }

    /**
     * Moves the carried tile one step. Left and Right wrap across rows, like a list; Up and Down
     * move a whole row, and Down into a short last row lands on its last tile. Nothing moves past
     * either end or up into the top bar.
     */
    private fun moveBy(keyCode: Int) {
        val from: Int = adapter!!.positionOf(movingKey!!)
        val n: Int = adapter!!.movableCount()
        if (from < 0 || from >= n) {
            drop()
            return
        }
        // A single row has no rows to move between: Up and Down leave the carried tile where it is.
        if (
            singleRow &&
                (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN)
        )
            return
        var to: Int
        // rtl_app_grid (Hebrew) mirrors the grid: position 0 is on the right, so Left moves towards
        // the end.
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) to = if (rtlAppGrid) from + 1 else from - 1
        else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) to = if (rtlAppGrid) from - 1 else from + 1
        else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) to = from - COLUMNS
        else if (from + COLUMNS < n) to = from + COLUMNS
        else to = if (from / COLUMNS < (n - 1) / COLUMNS) n - 1 else from
        if (to < 0 || to >= n || to == from) return
        keepScroll({ adapter!!.move(from, to) })
        // The owner carries this tile: where it lands decides whether it is in the dock, not
        // dock_apps (#499).
        if (to < COLUMNS) dockInSession!!.add(movingKey!!) else dockInSession!!.remove(movingKey)

        refocusAfterLayout(to)
    }

    /**
     * Applies an adapter change without the grid jumping. After a move the layout manager anchors
     * on the focused tile, keeping it at its old place on screen and shifting every other row;
     * pinning the first visible row at its current offset as the next layout's anchor keeps the
     * scroll where it was. onTileFocused still scrolls afterwards if the moved tile itself ends up
     * off screen.
     */
    private fun keepScroll(change: Runnable) {
        val lm: GridLayoutManager? = grid.getLayoutManager() as GridLayoutManager?
        val first: Int = lm!!.findFirstVisibleItemPosition()
        val firstView: View? =
            if (first != RecyclerView.NO_POSITION) lm.findViewByPosition(first) else null
        // single_row scrolls sideways, so its first visible tile is pinned by its left edge
        // instead; mirrored by
        // rtl_app_grid, the row is laid out from the right, and the offset counts from the right
        // edge.
        val offset: Int =
            if (firstView == null) 0
            else if (singleRow && rtlAppGrid)
                grid.getWidth() - grid.getPaddingRight() - lm.getDecoratedRight(firstView)
            else if (singleRow) lm.getDecoratedLeft(firstView) - grid.getPaddingLeft()
            else lm.getDecoratedTop(firstView) - grid.getPaddingTop()
        change.run()
        if (firstView != null) lm.scrollToPositionWithOffset(first, offset)
    }

    /**
     * Once the grid has applied the change, put the glass (and focus, if the move dropped it) on
     * the tile at pos. The grid has a fixed size, so it applies adapter changes on the next
     * animation frame rather than in a layout pass; until then it cannot find the tile by position.
     * Wait frame by frame (at most 10) for that. No focus change fires for a moved tile, so
     * focusTile's already-focused path calls onTileFocused itself.
     */
    private fun refocusAfterLayout(pos: Int) {
        grid.postOnAnimation(
            object : Runnable {
                @JvmField internal var frames: Int = 0

                public override fun run() {
                    if (
                        (grid.hasPendingAdapterUpdates() || grid.isLayoutRequested()) &&
                            ++frames < 10
                    ) {
                        grid.postOnAnimation(this)
                        return
                    }
                    focusTile(pos)
                    dimOthers()
                    // views that came into view or were rebound during the move
                }
            }
        )
    }

    @SuppressWarnings("deprecation")
    public open override fun onBackPressed() {
        // Home screen: Back goes nowhere, unless back_opens_clock is on.
        if (backOpensClock) startActivity(Intent(this, ClockActivity::class.java))
    }

    // ---- glass highlight
    // -------------------------------------------------------------------------

    public open override fun onLibraryRequested() {
        if (appLibrary != null) appLibrary!!.close()
        if (openPopup != null) openPopup!!.dismiss()
        libraryFocusPending = false
        libraryFromTopBar = false
        libraryFromVpnPill = false
        appLibrary =
            AppLibraryDialog(
                this,
                animations,
                reducedMotion,
                appLibrarySelection,
                libraryOkOpens,
                adapter!!::containsPackage,
                { reloadApps(false) },
                {
                    run {
                        appLibrary = null
                        openPopup = null
                        if (libraryFromTopBar) {
                            libraryFromTopBar = false
                            btnLibraryTop.requestFocus()
                            return@run
                        }
                        val fromVpnPill: Boolean = libraryFromVpnPill
                        libraryFromVpnPill = false
                        // The VPN pill can hide while the library is open (its VPN dropped): then
                        // focus goes as from the grid.
                        if (fromVpnPill && btnVpn.getVisibility() == View.VISIBLE) {
                            btnVpn.requestFocus()
                            return@run
                        }
                        libraryFocusPending = true
                        grid.post({
                            run {
                                if (
                                    libraryFocusPending &&
                                        appLibrary == null &&
                                        hasWindowFocus() &&
                                        !isFinishing()
                                )
                                    focusLibrary()
                            }
                        })
                    }
                },
                libraryExcludedApps,
            )
        openPopup = appLibrary!!.popup
        appLibrary!!.show()
    }

    public open override fun onTileFocused(position: Int, card: View) {
        updateDockVisibility(position)
        lastFocused = position
        dashboard!!.setVisibility(if (position < COLUMNS) View.VISIBLE else View.GONE)
        lastFocusedKey = adapter!!.keyAt(position)
        // Focus restored before the first layout (cold start): the tile has no size yet, and the
        // glass
        // would be sized to 2*pad. Run again once the tile is laid out.
        if (card.getWidth() == 0) {
            card.post({
                run { if (card.isFocused() && card.getWidth() > 0) onTileFocused(position, card) }
            })
            return
        }
        // Tile rect in root coordinates, using layout positions (ignores the scale animation).
        val r: Rect = tileRect
        r.set(0, 0, card.getWidth(), card.getHeight())
        root.offsetDescendantRectToMyCoords(card, r)
        val pad: Float = 6f * density
        // matches GlassView's glow inset
        val scale: Float = adapter!!.focusScale()
        val w: Float = card.getWidth() * scale + 2 * pad
        val h: Float = card.getHeight() * scale + 2 * pad
        val x: Float = r.exactCenterX() - w / 2f
        val dockTile: Boolean = DockSlots.inDockRow(dockRow, singleRow, position, COLUMNS)
        val y: Float =
            r.exactCenterY() - h / 2f +
                (if (advancedEffects) Motion.lift(dockTile, density) else 0f)

        val lp: ViewGroup.LayoutParams = glass.getLayoutParams()
        if (lp.width != w.toInt() || lp.height != h.toInt() || card.getWidth() != glassCardW) {
            lp.width = w.toInt()
            lp.height = h.toInt()
            glass.setLayoutParams(lp)
            // GlassView draws its slab inset by pad, i.e. exactly over the zoomed tile: same
            // corners as the tile.
            glass.setRadius(AppAdapter.cornerRadius(card.getWidth(), density) * scale)
        }
        glassCardW = card.getWidth()
        glassCardRect.set(r)
        glassTargetX = x
        glassTargetY = y
        // Cinematic shelf: the highlight glows in the dock app's colour, plain white in the grid
        // (and on the dock with
        // cinematic_white_focus). app_glow: every tile. In a single row every tile is the dock's
        // kind.
        val coloured: Boolean =
            (appGlow || cinematic && !cinematicWhiteFocus && (singleRow || position < COLUMNS)) &&
                !festive
        val accent: Int = if (coloured) adapter!!.ambientColorAt(position) else 0
        if ((cinematic || appGlow) && !festive && accent != glassAccent) {
            glassAccent = accent
            glass.setAccent(accent)
        }
        if (!glassShown) {
            springX.cancel()
            springY.cancel()
            glass.setTranslationX(x)
            glass.setTranslationY(y)
            if (animations && !reducedMotion) glass.animate().alpha(1f).setDuration(80).start()
            else glass.setAlpha(1f)
            glassShown = true
        } else if (!animations) {
            springX.cancel()
            springY.cancel()
            glass.setTranslationX(x)
            glass.setTranslationY(y)
        } else {
            springX.animateToFinalPosition(x - glassScrollShiftX)
            springY.animateToFinalPosition(y - glassScrollShift)
        }
        val item: View = card.getParent() as View
        if (dockRow && (singleRow || position < COLUMNS)) {
            // Dock: park it at the bottom of the screen and show the top shelf for this app. In a
            // single row
            // every tile is in the dock's row, which never scrolls vertically.
            val decoratedTop: Int = item.getTop() - (6 * density).toInt()
            val dy: Int = decoratedTop - grid.getPaddingTop()
            // A 1px mismatch used to start a scroll on every dock move. Only scroll when the row is
            // actually off; reduced motion does it in one jump so it does not fight the highlight.
            val scroll: Boolean = !singleRow && Math.abs(dy) > (8 * density).toInt()
            if (scroll) {
                if (!animations || reducedMotion) grid.scrollBy(0, dy)
                else grid.smoothScrollBy(0, dy, Motion.GLIDE, 160)
            }
            if (hero.getVisibility() != View.GONE || ambientGlow || cinematic)
                showHero(position, (if (scroll) r.top - dy else r.top).toFloat())
        } else {
            // Below the dock (or in a plain grid) the glow follows the tile without the big name;
            // letting it
            // fade out left the grid on plain black.
            if (ambientGlow || cinematic || heroShown) showGlowOnly(position)
            // Scroll just enough so the whole glass (not only the tile) is visible.
            revealRect.set(0, -pad.toInt() * 2, item.getWidth(), item.getHeight() + pad.toInt())
            grid.requestChildRectangleOnScreen(item, revealRect, reducedMotion)
        }
    }

    /** Refits the glass to the focused holder once the grid layout and tile dimensions settle. */
    private fun refitGlass() {
        if (isDestroyed() || adapter!!.appCount() == 0 || libraryFocusPending) return
        val pos: Int = Math.max(0, Math.min(lastFocused, adapter!!.appCount() - 1))
        val vh: RecyclerView.ViewHolder? = grid.findViewHolderForAdapterPosition(pos)
        val card: View? = if (vh == null) null else vh.itemView.findViewById(R.id.card)
        if (card == null || card.getWidth() <= 0 || !card.isFocused()) return
        val pad: Float = 6f * density
        val scale: Float = adapter!!.focusScale()
        val w: Int = (card.getWidth() * scale + 2 * pad).toInt()
        val h: Int = (card.getHeight() * scale + 2 * pad).toInt()
        // The tile's rect, not only its width: the grid's top padding lands after the tile has its
        // width, so a
        // cold start can leave the glass at the right size and the wrong place. Comparing the rect
        // catches that.
        val r: Rect = tileRect
        r.set(0, 0, card.getWidth(), card.getHeight())
        root.offsetDescendantRectToMyCoords(card, r)
        if (
            !glassShown ||
                card.getWidth() != glassCardW ||
                glass.getWidth() != w ||
                glass.getHeight() != h ||
                !glassCardRect.equals(r)
        ) {
            onTileFocused(pos, card)
        }
    }

    // ---- top shelf
    // -------------------------------------------------------------------------------

    private fun showHero(position: Int, dockTopInRoot: Float) {
        val label: String = adapter!!.labelAt(position)
        val color: Int = adapter!!.ambientColorAt(position)
        val y: Float = dockTopInRoot - 14 * density - 26 * density - hero.getHeight()
        val changed: Boolean = !label.contentEquals(heroName.getText())
        if (cinematic && heroArtAlpha > 0f) showHeroArt(position)

        if (!animations || reducedMotion) {
            // Snap the shelf instead of sliding and fading it: each of those frames repaints the
            // full-screen panel, and this switch exists for the GPUs that cannot afford it.
            hero.animate().cancel()
            ambient.animate().cancel()
            fillHero(position, label)
            hero.setY(y)
            hero.setTranslationX(0f)
            hero.setAlpha(1f)
            if (ambientGlow) {
                setAmbient(color)
                ambient.setAlpha(1f)
            }
            heroShown = true
            return
        }

        if (!heroShown) {
            stopAmbientAnimation()
            hero.animate().cancel()
            ambient.animate().cancel()
            fillHero(position, label)
            hero.setY(y)
            hero.setTranslationX(0f)
            hero.animate().alpha(1f).setDuration(260).start()
            if (ambientGlow) {
                setAmbient(color)
                ambient.animate().alpha(1f).setDuration(600).start()
            }
            heroShown = true
        } else if (changed) {
            if (advancedEffects) hero.animate().cancel()
            hero
                .animate()
                .alpha(0f)
                .translationX(-12 * density)
                .setDuration(120)
                .withEndAction({
                    run {
                        fillHero(position, label)
                        hero.setY(y)
                        hero.setTranslationX(12 * density)
                        hero.animate().alpha(1f).translationX(0f).setDuration(200).start()
                    }
                })
                .start()
            if (ambientGlow && advancedEffects) {
                transitionAmbient(color)
            } else if (ambientGlow && color != ambientColor && glowSnap) {
                ambient.animate().cancel()
                setAmbient(color)
                ambient.setAlpha(1f)
            } else if (ambientGlow && color != ambientColor) {
                ambient
                    .animate()
                    .alpha(0.35f)
                    .setDuration(200)
                    .withEndAction({
                        run {
                            setAmbient(color)
                            ambient.animate().alpha(1f).setDuration(500).start()
                        }
                    })
                    .start()
            }
        } else {
            hero.setY(y)
            // onPause cancels the fade-ins, and a second Home during one lands on the same tile,
            // which starts none:
            // finish them, or the shelf and the glow stay dim until focus moves to another app.
            if (hero.getAlpha() < 1f) hero.animate().alpha(1f).setDuration(260).start()
            if (ambientGlow && color == ambientColor && ambient.getAlpha() < 1f) {
                ambient.animate().alpha(1f).setDuration(600).start()
            }
        }
    }

    /**
     * The shelf's text for this dock app: its name and, on the cinematic shelf, "Last opened" and
     * the dots.
     */
    private fun fillHero(position: Int, label: String) {
        heroName.setText(label)
        if (!cinematic) return
        updateHeroMeta(position)
        updateHeroDots(position)
    }

    // ---- cinematic shelf
    // -------------------------------------------------------------------------

    /**
     * The parts that never change: a larger name, the meta line and the dots, the artwork and the
     * scrim, at scrimPercent of its strength (cinematic_scrim). cinematic_art 0 leaves the artwork
     * out, 0 percent the scrim.
     */
    private fun setUpCinematicShelf(scrimPercent: Int) {
        heroName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 68f)
        heroName.setLetterSpacing(-0.025f)
        heroMeta!!.setVisibility(View.INVISIBLE)
        // keeps its height, so the name does not jump when it fills in
        heroDots.setVisibility(if (heroDotsShown) View.VISIBLE else View.GONE)
        heroArt.setVisibility(if (heroArtAlpha > 0f) View.VISIBLE else View.GONE)
        // One stretched bitmap: apply its alpha while drawing instead of through an offscreen
        // buffer.
        heroArt.forceHasOverlappingRendering(false)
        if (scrimPercent <= 0) return
        // cinematic_scrim 0: no scrim at all
        val scrim: View = findViewById(R.id.heroScrim)
        val shade: Drawable = scrimDrawable()
        // On the bitmap's paint, not the view: a view's alpha would draw the full screen through an
        // offscreen buffer.
        shade.setAlpha(scrimPercent * 255 / 100)
        scrim.setBackground(shade)
        scrim.setVisibility(View.VISIBLE)
    }

    /**
     * Darkens the side the shelf's text is on and the lower part of the screen, so the name, the
     * dock and the grid stay readable over the artwork. One small bitmap stretched over the screen,
     * like the glow.
     */
    private fun scrimDrawable(): Drawable {
        val w: Int = 480
        val h: Int = 270
        val bmp: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas: Canvas = Canvas(bmp)
        val rtl: Boolean = getResources().getBoolean(R.bool.rtl_menu_bar)
        val paint: Paint = Paint()
        paint.setShader(
            LinearGradient(
                (if (rtl) w else 0).toFloat(),
                0f,
                (if (rtl) 0 else w).toFloat(),
                0f,
                intArrayOf(0xD1060406.toInt(), 0x59060406, 0x00060406),
                floatArrayOf(0f, 0.42f, 0.7f),
                Shader.TileMode.CLAMP,
            )
        )
        canvas.drawRect(0f, 0f, (w).toFloat(), (h).toFloat(), paint)
        paint.setShader(
            LinearGradient(
                0f,
                0f,
                0f,
                (h).toFloat(),
                intArrayOf(0x00060406, 0x00060406, 0xDB060406.toInt(), 0xFF060406.toInt()),
                floatArrayOf(0f, 0.28f, 0.58f, 0.76f),
                Shader.TileMode.CLAMP,
            )
        )
        canvas.drawRect(0f, 0f, (w).toFloat(), (h).toFloat(), paint)
        val scrim: BitmapDrawable = BitmapDrawable(getResources(), bmp)
        scrim.setGravity(Gravity.FILL)
        return scrim
    }

    /**
     * Swaps the backdrop to this app's artwork: fade out, swap, fade in, the way the shelf's name
     * changes.
     */
    private fun showHeroArt(position: Int) {
        val key: String? = adapter!!.keyAt(position)
        if (key == null) return
        heroArt.animate().cancel()
        if (key.equals(heroArtKey)) {
            fadeHeroArt(420)
            return
        }
        var art: Bitmap? = heroArtCache.get(key)
        if (art == null) {
            art = HeroArt.from(adapter!!.artworkAt(position))
            if (art != null) heroArtCache.put(key, art)
        }
        heroArtKey = key
        val next: Bitmap? = art
        if (!animations || reducedMotion || heroArt.getAlpha() == 0f) {
            heroArt.setImageBitmap(next)
            fadeHeroArt(600)
            return
        }
        heroArt
            .animate()
            .alpha(0f)
            .setDuration(140)
            .withEndAction({
                run {
                    heroArt.setImageBitmap(next)
                    heroArt.animate().alpha(heroArtAlpha).setDuration(420).start()
                }
            })
            .start()
    }

    private fun fadeHeroArt(ms: Int) {
        if (!animations) heroArt.setAlpha(heroArtAlpha)
        else
            heroArt
                .animate()
                .alpha(heroArtAlpha)
                .setDuration((if (reducedMotion) Math.min(ms, Motion.REDUCED_MS) else ms).toLong())
                .start()
    }

    /**
     * "Last opened yesterday, 9:40 PM", the time in white; nothing (but the same height) when it
     * was never seen.
     */
    private fun updateHeroMeta(position: Int) {
        val `when`: Long = LastOpened.get(this, adapter!!.packageAt(position))
        if (`when` <= 0) {
            heroMeta!!.setVisibility(View.INVISIBLE)
            return
        }
        val rel: String = LastOpened.describe(this, `when`)
        val text: String = getString(R.string.last_opened, rel)
        val line: SpannableString = SpannableString(text)
        val at: Int = text.indexOf(rel)
        if (at >= 0)
            line.setSpan(
                ForegroundColorSpan(0xFFFFFFFF.toInt()),
                at,
                at + rel.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        heroMeta!!.setText(line)
        heroMeta!!.setVisibility(View.VISIBLE)
    }

    /**
     * One dot per dock app, the focused one drawn long and white. Hebrew docks start on the right,
     * so do the dots.
     */
    private fun updateHeroDots(position: Int) {
        if (!heroDotsShown) return
        val count: Int = Math.min(adapter!!.dockFilled(), COLUMNS)
        heroDots.setVisibility(if (count > 1) View.VISIBLE else View.INVISIBLE)
        if (heroDots.getChildCount() != count) {
            heroDots.removeAllViews()
            run {
                var i: Int = 0
                while (i < count) {
                    val dot: View = View(this)
                    val bg: GradientDrawable = GradientDrawable()
                    bg.setCornerRadius(3 * density)
                    dot.setBackground(bg)
                    val lp: LinearLayout.LayoutParams =
                        LinearLayout.LayoutParams((6 * density).toInt(), (6 * density).toInt())
                    if (i > 0) lp.leftMargin = (6 * density).toInt()
                    heroDots.addView(dot, lp)
                    i++
                }
            }
        }
        run {
            var i: Int = 0
            while (i < count) {
                val dot: View = heroDots.getChildAt(if (rtlAppGrid) count - 1 - i else i)
                val on: Boolean = i == position
                (dot.getBackground() as GradientDrawable).setColor(
                    if (on) 0xFFFFFFFF.toInt() else 0x4DFFFFFF
                )
                val lp: ViewGroup.LayoutParams = dot.getLayoutParams()
                val w: Int = ((if (on) 20 else 6) * density).toInt()
                if (lp.width != w) {
                    lp.width = w
                    dot.setLayoutParams(lp)
                }
                i++
            }
        }
    }

    /**
     * The glow used to be a full-screen radial GradientDrawable. On Android 10 that drawable is
     * drawn on the CPU, so fading it for half a second redrew 1920×1080 every frame and the
     * highlight looked like it was running at a few frames per second. A small bitmap stretched
     * over the screen is one texture. It is painted once in white and tinted with the app's colour,
     * so changing apps neither repaints it on the CPU (about 11 ms) nor uploads it again.
     */
    private fun setAmbient(color: Int) {
        if (color == ambientColor && ambient.getBackground() != null) return
        ambientColor = color
        var glow: BitmapDrawable? = ambient.getBackground() as? BitmapDrawable
        if (glow == null) {
            val w: Int = 480
            val h: Int = 270
            val bmp: Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas: Canvas = Canvas(bmp)
            val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
            if (cinematic) {
                // Higher and stronger, from the corner away from the shelf's text: the app's colour
                // floods
                // the top of the screen over its artwork, and the scrim keeps the text side dark.
                val rtl: Boolean = getResources().getBoolean(R.bool.rtl_menu_bar)
                paint.setShader(
                    RadialGradient(
                        w * (if (rtl) 0.20f else 0.80f),
                        h * 0.06f,
                        w * 0.78f,
                        intArrayOf(0xA6FFFFFF.toInt(), 0x47FFFFFF, 0x00FFFFFF),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                )
            } else if (Config.GLOW_HORIZON.equals(glowStyle)) {
                // The colour washes down from the top edge and fades out three quarters of the way
                // down,
                // with a brighter band along the top like light over a horizon.
                paint.setShader(
                    LinearGradient(
                        0f,
                        0f,
                        0f,
                        h * 0.75f,
                        intArrayOf(0x66FFFFFF, 0x24FFFFFF, 0x00FFFFFF),
                        floatArrayOf(0f, 0.4f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                )
                canvas.drawRect(0f, 0f, (w).toFloat(), (h).toFloat(), paint)
                paint.setShader(
                    RadialGradient(
                        w * 0.5f,
                        -h * 0.25f,
                        w * 0.55f,
                        intArrayOf(0x40FFFFFF, 0x00FFFFFF),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                )
            } else {
                paint.setShader(
                    RadialGradient(
                        w * 0.32f,
                        h * 0.42f,
                        w * 0.62f,
                        intArrayOf(0x5CFFFFFF, 0x26FFFFFF, 0x00FFFFFF),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                )
            }
            canvas.drawRect(0f, 0f, (w).toFloat(), (h).toFloat(), paint)
            glow = BitmapDrawable(getResources(), bmp)
            glow.setGravity(Gravity.FILL)
            ambient.setBackground(glow)
        }
        // The default tint mode, SRC_IN, keeps the mask's alpha and takes the colour from the tint.
        glow.setTint(0xFF000000.toInt() or color)
    }

    private fun transitionAmbient(color: Int) {
        // A rapid focus change continues from the colour actually displayed on screen.
        stopAmbientAnimation()
        ambient.animate().cancel()
        if (color == ambientColor) {
            ambient.animate().alpha(1f).setDuration(180).start()
            return
        }
        ambient.animate().alpha(1f).setDuration(180).start()
        ambientAnimator = ValueAnimator.ofObject(ArgbEvaluator(), ambientColor, color)
        ambientAnimator!!.setDuration(360)
        ambientAnimator!!.addUpdateListener({ animation ->
            setAmbient(animation.getAnimatedValue() as Int)
        })
        ambientAnimator!!.start()
    }

    private fun stopAmbientAnimation() {
        if (ambientAnimator != null) {
            ambientAnimator!!.cancel()
            ambientAnimator = null
        }
    }

    /**
     * Grid tiles (every tile with dock_row false): the glow behind the grid takes the focused
     * tile's colour; the big name above the dock does not show (every grid tile has its name
     * underneath).
     */
    private fun showGlowOnly(position: Int) {
        val color: Int = adapter!!.ambientColorAt(position)
        stopAmbientAnimation()
        hero.animate().cancel()
        ambient.animate().cancel()
        hero.setAlpha(0f)
        heroArt.animate().cancel()
        heroArt.setAlpha(0f)
        heroShown = false
        if (!ambientGlow) return
        if (!animations || reducedMotion) {
            setAmbient(color)
            ambient.setAlpha(1f)
            return
        }
        if (color == ambientColor && ambient.getBackground() != null) {
            ambient.animate().alpha(1f).setDuration(300).start()
            return
        }
        if (glowSnap) {
            setAmbient(color)
            ambient.setAlpha(1f)
            return
        }
        // The same dip-and-swap as the dock's top shelf.
        ambient
            .animate()
            .alpha(0.35f)
            .setDuration(if (ambient.getAlpha() > 0.35f) 200 else 0)
            .withEndAction({
                run {
                    setAmbient(color)
                    ambient.animate().alpha(1f).setDuration(500).start()
                }
            })
            .start()
    }

    private fun hideHero() {
        if (!heroShown) return
        stopAmbientAnimation()
        hero.animate().cancel()
        ambient.animate().cancel()
        heroArt.animate().cancel()
        heroShown = false
        if (animations && !reducedMotion) {
            hero.animate().alpha(0f).setDuration(160).start()
            if (ambientGlow) ambient.animate().alpha(0f).setDuration(300).start()
            heroArt.animate().alpha(0f).setDuration(300).start()
        } else {
            hero.setAlpha(0f)
            ambient.setAlpha(0f)
            heroArt.setAlpha(0f)
        }
    }

    private fun hideGlass() {
        if (!glassShown) return
        glassShown = false
        glass.animate().cancel()
        if (animations && !reducedMotion) glass.animate().alpha(0f).setDuration(70).start()
        else glass.setAlpha(0f)
    }

    // ---- optional system stats (config.xml show_stats)
    // --------------------------------------------

    /** Background reader. Started only while Home is resumed and show_stats is on. */
    private var statsThread: HandlerThread? = null

    /**
     * The current run's handler; a run whose handler is no longer this one stops (volatile: read
     * off-thread).
     */
    @Volatile private var statsBg: Handler? = null

    private val cpuDisplay: CpuDisplay = CpuDisplay()

    final internal class CpuDisplay {
        private var last: Int = -1

        internal fun update(sample: Int): Int {
            if (sample >= 0) last = sample
            return last
        }
    }

    private fun startStats() {
        if (statsThread != null) return
        stats!!.setVisibility(View.VISIBLE)
        cpuTotalPrev = (-1).toLong()
        idlePrev = (-1).toLong()
        procStatDead = false
        statsThread = HandlerThread("stats")
        statsThread!!.start()
        // Each start gets its own handler, held by its task: stopStats on the main thread can clear
        // the field
        // at any moment without the reader tripping over it.
        val bg: Handler = Handler(statsThread!!.getLooper())
        statsBg = bg
        bg.post(
            object : Runnable {

                public override fun run() {
                    if (statsBg !== bg) return
                    val line: String = readStatsLine()
                    handler.post({
                        run {
                            if (showStats && stats != null && statsBg === bg) stats!!.setText(line)
                        }
                    })
                    if (statsBg === bg) bg.postDelayed(this, STATS_MS)
                }
            }
        )
    }

    private fun stopStats() {
        if (statsThread == null) return
        statsBg!!.removeCallbacksAndMessages(null)
        statsThread!!.quit()
        statsThread = null
        statsBg = null
        // Paused (the quick panel or an app on top): keep the last line on screen. Taking it away
        // moved the grid up
        // under a glass highlight that stayed put.
        if (!showStats) stats!!.setVisibility(View.GONE)
    }

    private fun readStatsLine(): String {
        val cpu: Int = cpuDisplay.update(cpuPercent())
        // The first call after a resume needs another sample to compute a delta, so keep the last
        // completed figure.
        // On the first run there is no previous figure and cpu stays below zero.
        // The 200 ms wait that used to force a second sample here landed in the system draw-burst,
        // producing a falsely high figure (77–99 %) on an idle device (#4545). The first run leaves
        // CPU out until a full STATS_MS window passes; a later resume shows the previous figure
        // until then.
        //
        // Android 8 and later hide /proc/stat from apps on many TVs: then the line leaves CPU out
        // rather than
        // showing a dash that never fills in.
        val line: StringBuilder = StringBuilder()
        if (cpu >= 0) line.append(getString(R.string.stats_cpu, cpu))
        val mem: LongArray? = memUsedOfTotalMb()
        if (mem != null) appendStat(line, getString(R.string.stats_memory, mem[0], mem[1]))
        val free: String = formatGb(getResources(), Environment.getDataDirectory().getFreeSpace())
        if (!free.isEmpty()) appendStat(line, getString(R.string.stats_storage, free))
        return StatsText.forLocale(
            line.toString(),
            getResources().getConfiguration().getLocales().get(0),
        )
    }

    private var cpuTotalPrev: Long = (-1).toLong()
    private var cpuIdlePrev: Long = (-1).toLong()

    private var procStatDead: Boolean = false

    private var idlePrev: Long = (-1).toLong()
    private var wallPrev: Long = (-1).toLong()

    private fun cpuPercent(): Int {
        if (!procStatDead) {
            val fromStat: Int = cpuFromProcStat()
            if (fromStat != CPU_UNREADABLE) return fromStat
            procStatDead = true
            idlePrev = (-1).toLong()
        }
        return cpuFromIdle()
    }

    private fun cpuFromProcStat(): Int {
        val s: String? = readFirstLine("/proc/stat")
        if (s == null || !s.startsWith("cpu")) return CPU_UNREADABLE
        val result: LongArray? = parseProcStatLine(s, cpuTotalPrev, cpuIdlePrev)
        if (result == null) return CPU_UNREADABLE
        cpuTotalPrev = result[0]
        cpuIdlePrev = result[1]
        return result[2].toInt()
    }

    /**
     * Busy percent from cpuidle time (microseconds) across the cores. -1 until the second sample.
     */
    private fun cpuFromIdle(): Int {
        var idle: Long = 0
        var cores: Int = 0
        run {
            var i: Int = 0
            while (i < 8) {
                var any: Boolean = false
                run {
                    var state: Int = 0
                    while (state < 8) {
                        val t: String? =
                            readFirstLine(
                                "/sys/devices/system/cpu/cpu" +
                                    i +
                                    "/cpuidle/state" +
                                    state +
                                    "/time"
                            )
                        if (t == null) break
                        try {
                            idle += java.lang.Long.parseLong(t.trim())
                            any = true
                        } catch (e: NumberFormatException) {
                            break
                        }
                        state++
                    }
                }
                if (!any) break
                cores++
                i++
            }
        }
        if (cores == 0) return -1
        val wall: Long = SystemClock.elapsedRealtime() * 1000L
        if (idlePrev < 0) {
            idlePrev = idle
            wallPrev = wall
            return -1
        }
        val di: Long = idle - idlePrev
        val dw: Long = (wall - wallPrev) * cores
        idlePrev = idle
        wallPrev = wall
        if (dw <= 0) return -1
        val busy: Int = Math.round((dw - di) * 100.0 / dw).toInt()
        return Math.max(0, Math.min(100, busy))
    }

    /**
     * RAM usage as {used, total} in MB (MemInfo.usedOfTotalMb); null when /proc/meminfo cannot be
     * read.
     */
    private fun memUsedOfTotalMb(): LongArray? {
        val lines: MutableList<String> = java.util.ArrayList()
        try {
            java.io.BufferedReader(java.io.FileReader("/proc/meminfo")).use {
                r: java.io.BufferedReader ->
                run {
                    var line: String
                    while ((r.readLine().also { line = it }) != null) lines.add(line)
                }
            }
        } catch (ignored: IOException) {
            return null
        }
        return MemInfo.usedOfTotalMb(lines)
    }

    // ---- navigation
    // ------------------------------------------------------------------------------

    public open override fun onTileVerticalKey(position: Int, keyCode: Int): Boolean {
        val count: Int = adapter!!.appCount()
        var target: Int
        if (singleRow) {
            // One row: Up leaves for the top bar, Down has nowhere to go, and Left/Right walk the
            // whole row,
            // stopping at its two ends (the default focus search scrolls the row to the next tile).
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) return false
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return true
            val forward: Boolean =
                if (rtlAppGrid) keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                else keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            val last: Int = adapter!!.focusablePosition(count - 1)
            if (forward && position >= last) {
                if (adapter!!.isLibraryAt(count)) focusLibrary()
                return true
            }
            return !forward && position == 0
        }
        // Horizontal: swallow the key at a row's ends so focus never wraps to the next row or
        // escapes up into the top bar. Mid-row moves fall through to the default focus search.
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            val forward: Boolean =
                if (rtlAppGrid) keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                else keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            if (
                forward &&
                    position == adapter!!.focusablePosition(count - 1) &&
                    adapter!!.isLibraryAt(count)
            ) {
                focusLibrary()
                return true
            }
            // In the dock, the last app is the row's end: the empty slots after it take no focus.
            val rowCount: Int =
                if (position < COLUMNS) Math.min(count, adapter!!.dockFilled()) else count
            return GridNavigation.atHorizontalEdge(
                position,
                rowCount,
                COLUMNS,
                rtlAppGrid,
                keyCode == KeyEvent.KEYCODE_DPAD_LEFT,
            )
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (position < COLUMNS) {
                dashboard!!.focusPanel(position < Math.max(1, COLUMNS * 2 / 5))
                return true
            }
            target = position - COLUMNS
        } else {
            val lastRowStart: Int = ((count - 1) / COLUMNS) * COLUMNS
            if (position >= lastRowStart) {
                if (adapter!!.isLibraryAt(count)) focusLibrary()
                return true
            }
            target = Math.min(position + COLUMNS, count - 1)
        }
        focusTile(target)
        // The default focus search clicks for Left/Right; Up/Down are handled here, so click for
        // them too.
        grid.playSoundEffect(
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) SoundEffectConstants.NAVIGATION_UP
            else SoundEffectConstants.NAVIGATION_DOWN
        )
        return true
    }

    public open override fun onLibraryFocused() {
        updateDockVisibility(COLUMNS)
        dashboard!!.setVisibility(View.GONE)
        libraryFocusPending = false
        hideGlass()
        hideHero()
    }

    /**
     * date_below_clock: the date column moves to its own line under the clock, in the vertical
     * LinearLayout that holds the clock's row, and the line between them goes. In Hebrew
     * (rtl_menu_bar) the date and the clock's row sit right.
     */
    private fun moveDateBelowClock() {
        val column: View = findViewById<android.view.View>(R.id.date).getParent() as View
        val clockRow: View = findViewById<android.view.View>(R.id.clock).getParent() as View
        val clockColumn: LinearLayout = clockRow.getParent() as LinearLayout
        (column.getParent() as ViewGroup).removeView(column)
        findViewById<android.view.View>(R.id.clockDivider).setVisibility(View.GONE)
        // Its own width, not the column's: in Hebrew the column is only as wide as the clock.
        val lp: LinearLayout.LayoutParams =
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        lp.topMargin = Math.round(4 * density)
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            // Date and clock flush right; the greeting stays left and follows the clock by
            // translation.
            lp.gravity = Gravity.RIGHT
            (clockRow.getLayoutParams() as LinearLayout.LayoutParams).gravity = Gravity.RIGHT
        }
        clockColumn.addView(column, clockColumn.indexOfChild(clockRow) + 1, lp)
        // The column now wraps its texts, so they must wrap too: a match_parent TextView does not
        // ask for a new
        // layout when its text gets longer, and the column kept the width of the day before
        // ("TUESDAY 27 OCTOB…").
        val texts: ViewGroup = column as ViewGroup
        run {
            var i: Int = 0
            while (i < texts.getChildCount()) {
                val text: View = texts.getChildAt(i)
                val textLp: LinearLayout.LayoutParams =
                    text.getLayoutParams() as LinearLayout.LayoutParams
                textLp.width = ViewGroup.LayoutParams.WRAP_CONTENT
                // Keep each line where its own gravity put it (right in Hebrew) now that it no
                // longer fills the column.
                textLp.gravity = (text as TextView).getGravity() and Gravity.HORIZONTAL_GRAVITY_MASK
                text.setLayoutParams(textLp)
                i++
            }
        }
    }

    /** Centre the one-row header when the greeting and extra date lines are absent (#2265). */
    private fun centerCompactHeader() {
        val clockRow: LinearLayout =
            findViewById<android.view.View>(R.id.clock).getParent() as LinearLayout
        clockRow.setGravity(Gravity.CENTER_VERTICAL)
        clockRow.setBaselineAligned(false)
        val columns: Array<View> =
            arrayOf(
                findViewById(R.id.clockDivider),
                findViewById<android.view.View>(R.id.date).getParent() as View,
            )
        for (column: View in columns) {
            val lp: LinearLayout.LayoutParams =
                column.getLayoutParams() as LinearLayout.LayoutParams
            lp.gravity = Gravity.CENTER_VERTICAL
            lp.bottomMargin = 0
            column.setLayoutParams(lp)
        }
        val buttons: LinearLayout = findViewById(R.id.topButtons)
        val lp: RelativeLayout.LayoutParams =
            buttons.getLayoutParams() as RelativeLayout.LayoutParams
        lp.addRule(RelativeLayout.ALIGN_TOP, R.id.leftBlock)
        lp.bottomMargin = 0
        buttons.setLayoutParams(lp)
        buttons.setGravity(Gravity.CENTER_VERTICAL)
    }

    /**
     * With the date below, keep the icons beside the clock rather than beside the last date line.
     */
    private fun alignDateBelowIconsWithClock() {
        val clock: View = findViewById(R.id.clock)
        val clockRow: View = clock.getParent() as View
        val buttons: LinearLayout = findViewById(R.id.topButtons)
        val lp: RelativeLayout.LayoutParams =
            buttons.getLayoutParams() as RelativeLayout.LayoutParams
        lp.addRule(RelativeLayout.ALIGN_TOP, R.id.leftBlock)
        lp.removeRule(RelativeLayout.ALIGN_BOTTOM)
        lp.topMargin = 0
        lp.bottomMargin = 0
        buttons.setLayoutParams(lp)
        // Either side can be laid out first; update after both without requesting another layout
        // mid-pass.
        val align: Runnable = Runnable {
            buttons.setTranslationY(
                clockRow.getTop() + clock.getTop() + (clock.getHeight() - buttons.getHeight()) / 2f
            )
        }
        clockRow.addOnLayoutChangeListener({ v, l, t, r, b, ol, ot, or, ob -> align.run() })
        buttons.addOnLayoutChangeListener({ v, l, t, r, b, ol, ot, or, ob -> align.run() })
    }

    /**
     * The first top-bar button after Inputs that is shown, in bar order (top_bar_apps, the network
     * pill, ...); Settings is always there.
     */
    private fun firstTopButton(): View {
        val bar: ViewGroup = findViewById(R.id.topButtons)
        // The Hebrew layout (layout-iw) lists the bar mirrored, Settings first and Inputs last, so
        // bar order
        // runs from the end there. Walking it forwards returned Settings, and the pill key guard
        // then treated
        // Settings as both ends of the bar: Right from Settings was swallowed and never reached
        // Wi-Fi.
        val rtl: Boolean = getResources().getBoolean(R.bool.rtl_menu_bar)
        val n: Int = bar.getChildCount()
        run {
            var k: Int = 0
            while (k < n) {
                val button: View = bar.getChildAt(if (rtl) n - 1 - k else k)
                if (button !== btnInputs && button.isFocusable && button.visibility == View.VISIBLE) return button
                k++
            }
        }
        return findViewById(R.id.btnSettings)
    }

    /** top_bar_apps buttons, in bar order. */
    private val topAppButtons: MutableList<View> = ArrayList()

    /**
     * Puts each top_bar_apps app in the top bar as a round pill with the app's own logo, left of
     * the network pill. The logo keeps its colours: the pill style's tint, which turns the other
     * icons white, is cleared.
     */
    private fun addTopBarApps(
        packages: MutableList<String>,
        launchActions: MutableMap<String, String>,
    ) {
        val bar: ViewGroup = findViewById(R.id.topButtons)
        val pm: PackageManager = getPackageManager()
        val size: Int = Math.round(22 * density)
        for (pkg: String in packages) {
            var launch: Intent? = pm.getLeanbackLaunchIntentForPackage(pkg)
            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg)
            if (launch == null) continue
            // not installed, or disabled
            // Use the same configured launch_actions as tiles; retain the normal entry if
            // unavailable.
            launch =
                LaunchActions.select(
                    pkg,
                    launchActions,
                    launch,
                    { targetPackage, action ->
                        run {
                            val custom: Intent = LaunchActions.intent(targetPackage, action)
                            return@run if (pm.resolveActivity(custom, 0) != null) custom else null
                        }
                    },
                )
            var logo: Drawable
            var label: CharSequence
            try {
                val info: ApplicationInfo = pm.getApplicationInfo(pkg, 0)
                logo = info.loadIcon(pm)
                label = info.loadLabel(pm)
            } catch (e: PackageManager.NameNotFoundException) {
                continue
            }
            val button: TextView =
                getLayoutInflater().inflate(R.layout.top_app_button, bar, false) as TextView
            // pillKeys finds the bar's ends by id: without one of its own, every app button would
            // be an end.
            button.setId(View.generateViewId())
            logo.setBounds(0, 0, size, size)
            button.setCompoundDrawablesRelative(logo, null, null, null)
            button.setCompoundDrawableTintList(null)
            button.setContentDescription(label)
            val target: Intent? = launch
            // An input: action switches the TV input, as the tile for the same app does.
            val inputId: String? = LaunchActions.inputId(launchActions.get(pkg))
            if (inputId != null) button.setOnClickListener({ v -> openInput(inputId) })
            else button.setOnClickListener({ v -> open(Intent(target)) })
            // After the network pill and the VPN pill; the Hebrew bar runs the other way, so before
            // both there.
            bar.addView(
                button,
                bar.indexOfChild(
                    if (getResources().getBoolean(R.bool.rtl_menu_bar)) btnVpn else btnWifi
                ),
            )
            topAppButtons.add(button)
        }
    }

    public open override fun onLibraryUp() {
        if (adapter!!.appCount() == 0) {
            firstTopButton().requestFocus()
            return
        }
        val lastRow: Int = ((adapter!!.appCount() - 1) / COLUMNS) * COLUMNS
        focusTile(Math.min(lastRow + lastFocused % COLUMNS, adapter!!.appCount() - 1))
    }

    private fun focusLibrary() {
        cancelPendingFocusScroll()
        val position: Int = adapter!!.appCount()
        if (!adapter!!.isLibraryAt(position)) return
        val holder: RecyclerView.ViewHolder? = grid.findViewHolderForAdapterPosition(position)
        if (holder != null) {
            val button: View = holder.itemView.findViewById<View>(R.id.btnLibrary)
            val visible: Rect = Rect()
            if (button.getGlobalVisibleRect(visible) && visible.height() >= button.getHeight()) {
                if (button.requestFocus()) libraryFocusPending = false
                return
            }
        }
        if (!animations) {
            grid.scrollToPosition(position)
            grid.post({
                run {
                    if (appLibrary != null || !hasWindowFocus()) return@run
                    val footer: RecyclerView.ViewHolder? =
                        grid.findViewHolderForAdapterPosition(adapter!!.appCount())
                    if (
                        footer != null &&
                            adapter!!.isLibraryAt(adapter!!.appCount()) &&
                            footer.itemView
                                .findViewById<android.view.View>(R.id.btnLibrary)
                                .requestFocus()
                    )
                        libraryFocusPending = false
                }
            })
            return
        }
        pendingFocusScroll =
            object : RecyclerView.OnScrollListener() {
                public override fun onScrollStateChanged(rv: RecyclerView, state: Int) {
                    if (state != RecyclerView.SCROLL_STATE_IDLE) return
                    rv.removeOnScrollListener(this)
                    if (pendingFocusScroll !== this) return
                    pendingFocusScroll = null
                    val footer: RecyclerView.ViewHolder? =
                        rv.findViewHolderForAdapterPosition(position)
                    if (
                        footer != null &&
                            footer.itemView
                                .findViewById<android.view.View>(R.id.btnLibrary)
                                .requestFocus()
                    )
                        libraryFocusPending = false
                }
            }
        grid.addOnScrollListener(pendingFocusScroll!!)
        grid.smoothScrollToPosition(position)
    }

    private fun cancelPendingFocusScroll() {
        if (pendingFocusScroll != null) {
            grid.removeOnScrollListener(pendingFocusScroll!!)
            pendingFocusScroll = null
            grid.stopScroll()
        }
    }

    private fun focusTile(position: Int) {
        libraryFocusPending = false
        cancelPendingFocusScroll()
        if (adapter!!.appCount() == 0) {
            if (adapter!!.isLibraryAt(0)) focusLibrary() else firstTopButton().requestFocus()

            return
        }
        val pos: Int =
            adapter!!.focusablePosition(Math.max(0, Math.min(position, adapter!!.appCount() - 1)))
        val vh: RecyclerView.ViewHolder? = grid.findViewHolderForAdapterPosition(pos)
        if (vh != null) {
            val card: View = vh.itemView.findViewById(R.id.card)
            // Already focused (e.g. back from an app): no focus change fires, so restore the glass
            // by hand.
            if (card.isFocused()) onTileFocused(pos, card) else card.requestFocus()

            return
        }
        // Not laid out yet: scroll there, then focus once the scroll settles.
        if (!animations) {
            grid.scrollToPosition(pos)
            grid.post({
                run {
                    val h: RecyclerView.ViewHolder? = grid.findViewHolderForAdapterPosition(pos)
                    if (h != null)
                        h.itemView.findViewById<android.view.View>(R.id.card).requestFocus()
                }
            })
            return
        }
        pendingFocusScroll =
            object : RecyclerView.OnScrollListener() {

                public override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) return
                    rv.removeOnScrollListener(this)
                    if (pendingFocusScroll !== this) return
                    pendingFocusScroll = null
                    val h: RecyclerView.ViewHolder? = rv.findViewHolderForAdapterPosition(pos)
                    val target: View? =
                        if (h != null) h.itemView.findViewById(R.id.card) else rv.getChildAt(0)
                    if (target != null) target.requestFocus()
                }
            }
        grid.addOnScrollListener(pendingFocusScroll!!)
        grid.smoothScrollToPosition(pos)
    }

    // ---- top bar
    // ---------------------------------------------------------------------------------

    /**
     * Some TVs (Coocaa OS) set the network time without ACTION_TIME_CHANGED, so keep checking until
     * it is valid.
     */
    private val clockCheck: Runnable = Runnable { updateClockVisibility() }

    private fun updateClockVisibility() {
        val valid: Boolean = System.currentTimeMillis() >= TIME_VALID_AFTER_MS
        clockBlock.setVisibility(if (valid) View.VISIBLE else View.INVISIBLE)
        handler.removeCallbacks(clockCheck)
        if (valid) {
            updateGreeting()
        } else {
            handler.postDelayed(clockCheck, 1_000L)
        }
    }

    private fun updateGreeting() {
        val hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        var res: Int
        // Locale-specific day parts (app language on Android 13+).
        // Indonesian: Pagi 00-10, Siang 10-15, Sore 15-18, Malam 18-24.
        // Spain (es-ES) and Catalan: "Buenas tardes" into the evening; "Buenas noches" from 21.
        // Latin American Spanish (es-MX, es-AR, …) keeps the default hours: evening strings are
        // also
        // «Buenas noches», and there «Buenas noches» from ~17 matches local use better than Spain's
        // 21.
        val locale: Locale = getResources().getConfiguration().getLocales().get(0)
        val lang: String = locale.getLanguage()
        val country: String = locale.getCountry()
        if ("in".equals(lang) || "id".equals(lang)) {
            if (hour < 10) res = R.string.good_morning
            else if (hour < 15) res = R.string.good_afternoon
            else if (hour < 18) res = R.string.good_evening else res = R.string.good_night
        } else if (("es".equals(lang) && "ES".equals(country)) || "ca".equals(lang)) {
            if (hour < 6) res = R.string.good_night
            else if (hour < 12) res = R.string.good_morning
            else if (hour < 21) res = R.string.good_afternoon else res = R.string.good_night
        } else if ("da".equals(lang)) {
            // Danish day parts: "Godmorgen" until 11, then "God formiddag" to noon.
            if (hour < 5) res = R.string.good_night
            else if (hour < 11) res = R.string.good_morning
            else if (hour < 12) res = R.string.good_forenoon
            else if (hour < 18) res = R.string.good_afternoon
            else if (hour < 22) res = R.string.good_evening else res = R.string.good_night
        } else {
            if (hour < 5) res = R.string.good_night
            else if (hour < 12) res = R.string.good_morning
            else if (hour < 17) res = R.string.good_afternoon
            else if (hour < 22) res = R.string.good_evening else res = R.string.good_night
        }
        val festiveGreeting: String = if (festive) festival.greetingText(getResources()) else ""
        if (!festiveGreeting.isEmpty()) {
            greeting.setText(festiveGreeting)
            greeting.setTextColor(liftTowardsWhite(festival.accentColor(), 0.25f))
        } else {
            greeting.setText(
                if (greetingName.isEmpty()) getString(res)
                else getString(R.string.greeting_with_name, getString(res), greetingName)
            )
            greeting.setTextColor(greetingColor)
        }
        if (shamsi) shamsiDate.setText(Shamsi.today(getResources()))
        if (lunar) lunarDate.setText(Lunar.today(getResources(), lunarOffset))
    }

    // ---- race-weekend panel (a theme's race_calendar)
    // -----------------------------------------------

    /**
     * Shows or hides the race-weekend panel for this minute. Text only, set once a minute with the
     * clock: nothing animates, so the panel costs the GPU nothing between ticks.
     */
    /**
     * The race panel's place under the clock. With game_day off it is exactly the F1 panel
     * (updateRace). With it on, each team's next game takes a turn there, and the theme's F1
     * weekend is one more turn drawn as today.
     */
    private fun updatePanel() {
        if (gameDay == null) {
            updateRace()
            return
        }
        handler.removeCallbacks(turnTick)
        val now: Long = System.currentTimeMillis()
        val games: MutableList<GameDay.Turn> = gameDay!!.turns()
        for (g: GameDay.Turn in games) {
            if (g.endMs <= now && now - lastEndedRead > MINUTE_MS) {
                // A game is over: the add-on already has that team's next one.
                lastEndedRead = now
                gameDay!!.read()
                break
            }
        }
        val f1: RaceWeekend.State? =
            if (raceCalendar.isEmpty()) null
            else RaceWeekend.at(raceCalendar, java.time.Instant.ofEpochMilli(now))
        val turns: MutableList<GameDay.Turn> = GameDay.merge(games, f1, now)
        if (turns.isEmpty()) {
            racePanel.setVisibility(View.GONE)
            return
        }
        val seconds: Int = gameDay!!.turnSeconds()
        val since: Long = SystemClock.elapsedRealtime() - rotationStart
        val on: Int = GameDay.current(turns.size, since, seconds)
        val t: GameDay.Turn = turns.get(on)
        if (t.f1) {
            raceBar.setBackgroundResource(R.drawable.race_bar)
            setRaceBarHeight(Math.round(13 * density))
            raceWhen.setVisibility(View.GONE)
            raceSessions.setVisibility(View.VISIBLE)
            updateRace()
        } else {
            val bar: GradientDrawable = GradientDrawable()
            bar.setCornerRadius(1.5f * density)
            bar.setColor(t.colour)
            raceBar.setBackground(bar)
            raceKicker.setText(t.topLine)
            if (GameDay.live(t, now)) {
                val live: SpannableString =
                    SpannableString("\u25CF  " + getString(R.string.game_live))
                live.setSpan(ForegroundColorSpan(RACE_RED), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                raceHeadline.setText(live)
            } else {
                val `in`: String = RaceWeekend.countdown(getResources(), GameDay.until(t, now))
                raceHeadline.setText(
                    if (t.word.isEmpty()) `in` else getString(R.string.race_next, t.word, `in`)
                )
            }
            // The day and time the game starts, under its top line, with the bar beside both.
            raceWhen.setText(
                GameDay.`when`(
                    t.startMs,
                    getString(R.string.date_format),
                    ClockFormat.is24(this, clockFormat),
                    Locale.getDefault(),
                    java.time.ZoneId.systemDefault(),
                )
            )
            raceWhen.setVisibility(View.VISIBLE)
            setRaceBarHeight(ViewGroup.LayoutParams.MATCH_PARENT)
            raceSessions.setVisibility(View.GONE)
            racePanel.setVisibility(View.VISIBLE)
        }
        showPager(turns.size, on)
        if (turns.size > 1 && !stopped)
            handler.postDelayed(turnTick, GameDay.delayToNextTurn(since, seconds))
    }

    /** 13dp beside the F1 kicker; the full height of the top line and start time on a game turn. */
    private fun setRaceBarHeight(height: Int) {
        val lp: ViewGroup.LayoutParams = raceBar.getLayoutParams()
        if (lp.height == height) return
        lp.height = height
        raceBar.setLayoutParams(lp)
    }

    /** One dot per turn, the one on screen bright; none for a single turn. */
    private fun showPager(count: Int, on: Int) {
        if (count < 2) {
            racePager.setVisibility(View.GONE)
            return
        }
        if (racePager.getChildCount() != count) {
            racePager.removeAllViews()
            val size: Int = Math.round(5 * density)
            run {
                var k: Int = 0
                while (k < count) {
                    val dot: View = View(this)
                    val d: GradientDrawable = GradientDrawable()
                    d.setShape(GradientDrawable.OVAL)
                    d.setColor(0xFFFFFFFF.toInt())
                    dot.setBackground(d)
                    val lp: LinearLayout.LayoutParams = LinearLayout.LayoutParams(size, size)
                    lp.setMarginEnd(size)
                    racePager.addView(dot, lp)
                    k++
                }
            }
        }
        run {
            var k: Int = 0
            while (k < count) {
                racePager.getChildAt(k).setAlpha(if (k == on) 0.9f else 0.3f)
                k++
            }
        }
        racePager.setVisibility(View.VISIBLE)
    }

    private fun updateRace() { // an empty calendar (a theme without race_calendar, or a reset)
        // hides a panel the last theme showed
        val s: RaceWeekend.State? =
            if (raceCalendar.isEmpty()) null
            else RaceWeekend.at(raceCalendar, java.time.Instant.now())
        if (s == null) {
            racePanel.setVisibility(View.GONE)
            return
        }
        val race: RaceWeekend.Race = s.race
        raceKicker.setText(
            if (race.place.isEmpty())
                getString(R.string.race_kicker_no_place, race.round, race.shortName())
            else getString(R.string.race_kicker, race.round, race.shortName(), race.place)
        )

        if (s.live != null) {
            val live: SpannableString =
                SpannableString(
                    "\u25CF  " + getString(R.string.race_live, s.live.title(getResources()))
                )
            live.setSpan(
                android.text.style.ForegroundColorSpan(RACE_RED),
                0,
                1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            raceHeadline.setText(live)
        } else if (s.next != null) {
            val `in`: String = RaceWeekend.countdown(getResources(), s.untilNext!!)
            raceHeadline.setText(
                if (s.next.isRace()) getString(R.string.race_lights_out, `in`)
                else getString(R.string.race_next, s.next.title(getResources()), `in`)
            )
        } else {
            raceHeadline.setText(R.string.race_finished)
        }

        // FP1 FRI 11:00 PM   FP2 SAT 2:30 AM ...: done sessions fade, the live one is red, the next
        // one bright.
        val `when`: java.time.format.DateTimeFormatter =
            java.time.format.DateTimeFormatter.ofPattern(
                    if (ClockFormat.is24(this, clockFormat)) "EEE HH:mm" else "EEE h:mm a",
                    Locale.getDefault(),
                )
                .withZone(java.time.ZoneId.systemDefault())
        val row: android.text.SpannableStringBuilder = android.text.SpannableStringBuilder()
        run {
            var i: Int = 0
            while (i < race.sessions.size) {
                val session: RaceWeekend.Session = race.sessions.get(i)
                if (i > 0) row.append("     ")
                val start: Int = row.length
                row.append(session.shortName(getResources()))
                    .append("  ")
                    .append(`when`.format(session.start).toUpperCase(Locale.getDefault()))
                var color: Int
                when (s.statuses.get(i)) {
                    RaceWeekend.Status.DONE -> {
                        color = 0x47FFFFFF
                    }
                    RaceWeekend.Status.LIVE -> {
                        color = RACE_RED
                    }
                    RaceWeekend.Status.NEXT -> {
                        color = 0xFFFFFFFF.toInt()
                    }
                    else -> {
                        color = 0x99FFFFFF.toInt()
                    }
                }
                row.setSpan(
                    android.text.style.ForegroundColorSpan(color),
                    start,
                    row.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                i++
            }
        }
        raceSessions.setText(row)
        racePanel.setVisibility(View.VISIBLE)
    }

    private fun refreshPillsAfterNextDraw() {
        root
            .getViewTreeObserver()
            .addOnPreDrawListener(
                object : ViewTreeObserver.OnPreDrawListener {

                    public override fun onPreDraw(): Boolean {
                        root.getViewTreeObserver().removeOnPreDrawListener(this)
                        // Posted from inside the frame's traversal, so it runs after that frame is
                        // drawn. A post straight
                        // from onResume would run first: the frame is only scheduled after onResume
                        // returns.
                        handler.post({
                            run {
                                if (isDestroyed()) return@run
                                updateWifiLabel()
                                updateInputsButton()
                            }
                        })
                        return true
                    }
                }
            )
        root.invalidate()
        // a resume that changes nothing on screen still draws once, so the refresh runs
    }

    /**
     * Shows the Wi-Fi network name on the button when we can read it, otherwise the connection
     * type.
     */
    @SuppressWarnings("deprecation")
    private fun updateWifiLabel() {
        var text: String = getString(R.string.wifi)
        var vpn: Boolean = false
        var online: Boolean = false
        var validated: Boolean = false
        var icon: Int = R.drawable.ic_wifi
        // The festive light (diya flame or jack-o'-lantern candle): 0 is out (offline), 1 to 4
        // follow the Wi-Fi
        // signal, Ethernet burns steady at 4.
        var flame: Int = 0
        var steady: Boolean = false
        try {
            val cm: ConnectivityManager? =
                getApplicationContext().getSystemService(ConnectivityManager::class.java)
            var wifi: Boolean = false
            var ethernet: Boolean = false
            // All networks, not just the active one: with a VPN up the active network is the VPN
            // itself.
            for (net: Network? in if (cm != null) cm.getAllNetworks() else emptyArray<Network>()) {
                val caps: NetworkCapabilities? = cm?.getNetworkCapabilities(net)
                if (caps == null) continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    vpn = true
                    continue
                }
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
                online = true
                // Android reached the internet through it; a captive portal stays unvalidated until
                // login.
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
                    validated = true
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) ethernet = true
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifi = true
            }
            if (!online) {
                text = getString(R.string.offline)
                vpn = false
            } else if (ethernet) {
                text = getString(R.string.ethernet)
                icon = R.drawable.ic_ethernet
                flame = 4
                steady = true
            } else if (wifi) {
                val wm: WifiManager? =
                    getApplicationContext().getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val info: WifiInfo? = if (wm != null) wm.getConnectionInfo() else null
                var ssid: String? = if (info != null) info.getSSID() else null
                flame =
                    if (info != null)
                        Math.max(
                            1,
                            Math.min(4, WifiManager.calculateSignalLevel(info.getRssi(), 5)),
                        )
                    else 3
                if (ssid != null) {
                    ssid = ssid.replace("\"", "").trim()
                    if (!ssid.isEmpty() && !ssid.contains("unknown") && !ssid.equals("0x"))
                        text = ssid
                }
            }
        } catch (ignored: Exception) {}
        // With a VPN app configured, a VPN that is down matters too: show a red "VPN off" capsule
        // then.
        val vpnDown: Boolean = !vpn && online && !vpnApp.isEmpty()
        if (vpnPill) updateVpnPill(vpn)
        val feedback: TextView? = wifiFeedback.get()
        if (
            feedback != null &&
                feedback.isAttachedToWindow() &&
                pendingWifi != null &&
                pendingWifi.equals(text)
        ) {
            feedback.setText("Connected to " + pendingWifi)
            pendingWifi = null
        }
        val center: ControlCenter? = networkPanel.get()
        if (center != null) {
            var status: String = text
            if (!vpnPill && (vpn || vpnDown))
                status += " · " + getString(if (vpn) R.string.vpn else R.string.vpn_off)
            center.networkStatus(
                status,
                if (!online) 0xffdc5151.toInt()
                else if (!validated) 0xffec922b.toInt() else 0xff208aff.toInt(),
            )
        }
        if ((vpn || vpnDown) && !vpnPill) {
            // Network name, then the green lock-and-VPN (or red "VPN off") capsule drawn in place
            // of the word.
            val badge: String = getString(if (vpn) R.string.vpn else R.string.vpn_off)
            val span: VpnBadge =
                VpnBadge(if (vpn) getDrawable(R.drawable.ic_lock) else null, density)
            // The pill has a maximum width and ellipsizes at the end, which would cut the badge off
            // after
            // a long network name, so shorten the name to whatever room the badge leaves. The Wi-Fi
            // icon and its
            // gap are counted by hand: until the pill has a resolved layout direction (the first
            // call, from
            // onResume, runs before that) getTotalPaddingStart/End leave the compound drawables
            // out, which
            // left the name about 31dp too much room and the badge cut off.
            val paint: TextPaint = btnWifi.getPaint()
            val compound = btnWifi.compoundDrawablesRelative
            val iconRoom: Int =
                if (compound[0] != null)
                    compound[0]!!.getIntrinsicWidth() + btnWifi.getCompoundDrawablePadding()
                else 0
            val room: Float =
                btnWifi.getMaxWidth() -
                    btnWifi.getPaddingStart() -
                    btnWifi.getPaddingEnd() -
                    iconRoom -
                    span.getSize(paint, badge, 0, badge.length, null) -
                    paint.measureText(" ") -
                    2 * density
            val name: String =
                TextUtils.ellipsize(text, paint, Math.max(0f, room), TextUtils.TruncateAt.END)
                    .toString()
            // A long badge ("VPN отключён") can leave room for a stub like "MT…", which says
            // nothing and, after
            // rounding, can push the badge itself out of the pill. Show the badge alone then. On
            // Ethernet the
            // icon already names the link, and "Ethernet" cut to "Ethe…" or not depended on the
            // font size (#961),
            // so Ethernet always shows the icon and the badge alone.
            // The space stays even then: a line holding only the span gets no font metrics and
            // collapses.
            val stub: Boolean = name.length < text.length && name.length < 5
            text = if (stub || icon == R.drawable.ic_ethernet) "" else name
            val label: SpannableString = SpannableString(text + " " + badge)
            label.setSpan(span, text.length + 1, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (!TextUtils.equals(btnWifi.getText(), label)) btnWifi.setText(label)
        } else if (!TextUtils.equals(btnWifi.getText(), text)) {
            btnWifi.setText(text)
        }
        if (wifiIconOnly) {
            btnWifi.setContentDescription(btnWifi.getText())
            btnWifi.setText(null)
        }
        if (festive && lamp != null) {
            if (online && flame == 0) flame = 3
            // online some other way (cellular, USB tethering)
            lamp!!.setSteady(steady)
            lamp!!.setFlame(flame)
        } else {
            if (icon != wifiIcon) {
                wifiIcon = icon
                WidgetIcons.pill(btnWifi, icon, null)
            }
            var tint: ColorStateList? = null
            // wifi_status_warnings: orange while connected but not validated (a captive portal),
            // red while offline.
            if (wifiNoInternetTint != null)
                tint = if (!online) wifiOfflineTint else if (validated) null else wifiNoInternetTint
            if (wifiOnlineTint != null && btnWifi.getCompoundDrawableTintList() !== tint) {
                btnWifi.setCompoundDrawableTintList(tint)
            }
        }
    }

    /** config.xml icon_only_buttons. */
    private var iconOnlyButtons: Boolean = false

    /** config.xml top_menu: Inputs, Wi-Fi and Settings folded into one gear. */
    private var topMenu: Boolean = false

    private var launcherSettingsButton: Boolean = false

    /** icon_only_buttons without wifi_label_width: the Wi-Fi pill shows no network name. */
    private var wifiIconOnly: Boolean = false

    /**
     * config.xml wifi_status_color: the Wi-Fi icon's green while online and its usual pill colours;
     * null while off.
     */
    private var wifiOnlineTint: ColorStateList? = null
    private var wifiPlainTint: ColorStateList? = null

    /**
     * wifi_status_warnings (with wifi_status_color): orange without internet, red offline; null
     * while off.
     */
    private var wifiNoInternetTint: ColorStateList? = null
    private lateinit var wifiOfflineTint: ColorStateList

    /** The app library button in the top bar (library_button). */
    private lateinit var btnLibraryTop: View

    /**
     * The open library came from that button: closing it returns there instead of scrolling to the
     * grid's end.
     */
    private var libraryFromTopBar: Boolean = false

    /**
     * The open library came from the VPN pill (vpn_pill, no VPN app): closing it returns there
     * while the pill still shows.
     */
    private var libraryFromVpnPill: Boolean = false

    /**
     * Turns a labelled top pill into the round TopButtonIcon shape: no text, the icon centred by
     * even padding.
     */
    private fun makeIconOnly(pill: TextView) {
        pill.setContentDescription(pill.getText())
        pill.setText(null)
        pill.setMaxWidth(Integer.MAX_VALUE)
        val pad: Int = Math.round(10 * density)
        pill.setPaddingRelative(pad, 0, pad, 0)
        pill.setCompoundDrawablePadding(0)
        pill.getLayoutParams().width = Math.round(42 * density)
    }

    // ---- festive skin
    // ------------------------------------------------------------------------------

    /**
     * Swaps the pill icons for the festival's: a bell for Inputs that swings when focused, a diya
     * for the network whose flame follows the connection, and a marigold for Settings that turns
     * when focused. Halloween has its own: a bat for Inputs that flaps, a jack-o'-lantern whose
     * face glows while online, and a ghost for Settings that floats up. The winter skins
     * (Christmas, New Year) have fairy lights for the network, the bell for Inputs, and a tree or a
     * star for Settings.
     */
    private fun applyFestiveSkin(inputs: TextView, settings: TextView) {
        if (festival.isWinter()) {
            bell = BellDrawable(density)
            val lights: FairyLightsDrawable = FairyLightsDrawable(density, festival.isNewYear())
            val icon: WinterIconDrawable =
                WinterIconDrawable(
                    density,
                    if (festival.isNewYear()) WinterIconDrawable.STAR else WinterIconDrawable.TREE,
                )
            bell.setReducedMotion(reducedMotion)
            lights.setReducedMotion(reducedMotion)
            icon.setReducedMotion(reducedMotion)
            lamp = lights
            setFestiveIcon(inputs, bell)
            setFestiveIcon(btnWifi, lights)
            setFestiveIcon(settings, icon)
            addFocusAction(inputs, bell::ring)
            addFocusAction(settings, icon::nudge)
            return
        }
        if (festival.isHalloween()) {
            val bat: SpookyIconDrawable =
                SpookyIconDrawable(getResources(), density, SpookyIconDrawable.BAT)
            val ghost: SpookyIconDrawable =
                SpookyIconDrawable(getResources(), density, SpookyIconDrawable.GHOST)
            val pumpkin: JackOLanternDrawable = JackOLanternDrawable(getResources(), density)
            bat.setReducedMotion(reducedMotion)
            ghost.setReducedMotion(reducedMotion)
            pumpkin.setReducedMotion(reducedMotion)
            lamp = pumpkin
            setFestiveIcon(inputs, bat)
            setFestiveIcon(btnWifi, pumpkin)
            setFestiveIcon(settings, ghost)
            addFocusAction(inputs, bat::nudge)
            addFocusAction(settings, ghost::nudge)
            return
        }
        bell = BellDrawable(density)
        marigold = MarigoldDrawable(density)
        val diya: DiyaDrawable = DiyaDrawable(density)
        bell.setReducedMotion(reducedMotion)
        marigold.setReducedMotion(reducedMotion)
        diya.setReducedMotion(reducedMotion)
        lamp = diya
        setFestiveIcon(inputs, bell)
        setFestiveIcon(btnWifi, diya)
        setFestiveIcon(settings, marigold)
        addFocusAction(inputs, bell::ring)
        addFocusAction(settings, marigold::turn)
    }

    private fun playPetalShower() {
        if (isFinishing() || isDestroyed()) return
        if (festival.isHalloween()) {
            val bats: BatFlightView = BatFlightView(this)
            root.addView(
                bats,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            bats.play(16, 2800, { root.removeView(bats) })
            return
        }
        if (festival.isWinter()) {
            val newYear: Boolean = festival.isNewYear()
            if (!newYear) return
            val snow: SnowfallView = SnowfallView(this, newYear)
            root.addView(
                snow,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            snow.play(
                if (newYear) 80 else 70,
                if (newYear) 2600 else 4200,
                { root.removeView(snow) },
            )
            return
        }
        val shower: PetalShowerView = PetalShowerView(this)
        root.addView(
            shower,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        shower.play(60, 2200, { root.removeView(shower) })
    }

    /**
     * The network pill opens the VPN app when one is configured and installed, otherwise Wi-Fi
     * settings. With vpn_pill the VPN app has its own pill, so this one always opens Wi-Fi
     * settings.
     */
    private fun wifiSettings() {
        open(systemIntent(Settings.ACTION_WIFI_SETTINGS))
    }

    private var pendingWifi: String? = null

    private var wifiFeedback: java.lang.ref.WeakReference<TextView> =
        java.lang.ref.WeakReference(null)

    private fun showWifiMenu(center: ControlCenter, popup: PopupWindow) {
        val rows: LinearLayout = center.networkPage(false)
        val wm: WifiManager? =
            getApplicationContext().getSystemService(WIFI_SERVICE) as? WifiManager
        var current: String? = null
        val scans: MutableList<android.net.wifi.ScanResult> = java.util.ArrayList()
        val enabled: Boolean = wm != null && wm.isWifiEnabled()
        var denied: Boolean = false
        if (enabled)
            try {
                val info: WifiInfo? = wm.getConnectionInfo()
                if (info != null && info.getNetworkId() != -1) {
                    current = info.getSSID()
                    if (WifiManager.UNKNOWN_SSID.equals(current)) current = null
                    else if (
                        current != null &&
                            current.startsWith("\"") &&
                            current.endsWith("\"") &&
                            current.length > 1
                    )
                        current = current.substring(1, current.length - 1)
                }
                scans.addAll(wm.getScanResults())
            } catch (e: SecurityException) {
                denied = true
            }
        if (current != null)
            addInputRow(
                rows,
                null,
                R.drawable.ic_wifi,
                current,
                TvInputManager.INPUT_STATE_CONNECTED,
                {
                    run {
                        center.leaveDetail()
                        wifiSettings()
                    }
                },
            )
        // Android owns the saved profiles. Let the system select one even if scan results are
        // unavailable.
        if (enabled)
            addInputRow(
                rows,
                null,
                R.drawable.ic_wifi,
                "Saved networks",
                -1,
                {
                    run {
                        center.leaveDetail()
                        wifiSettings()
                    }
                },
            )
        scans.sortWith({ a, b -> Integer.compare(b.level, a.level) })
        val seen: MutableSet<String> = java.util.HashSet()
        for (ap: android.net.wifi.ScanResult in scans) {
            if (TextUtils.isEmpty(ap.SSID) || ap.SSID.equals(current) || !seen.add(ap.SSID))
                continue
            val caps: String = ap.capabilities
            val secure: Boolean =
                caps.contains("WPA") ||
                    caps.contains("WEP") ||
                    caps.contains("SAE") ||
                    caps.contains("EAP") ||
                    caps.contains("RSN") ||
                    caps.contains("WAPI") ||
                    caps.contains("OWE")
            val row: View = addInputRow(rows, null, R.drawable.ic_wifi, ap.SSID, -1, { run {} })
            row.setOnClickListener({ v -> joinWifi(ap, secure, center, popup) })
            val detail: TextView = row.findViewById(R.id.status)
            detail.setVisibility(View.VISIBLE)
            detail.setText(
                (if (secure) "Secured" else "Open") +
                    "  ·  " +
                    (if (ap.level >= -60) "Strong" else if (ap.level >= -75) "Fair" else "Weak")
            )
            if (seen.size == 5) break
        }
        if (seen.isEmpty())
            addInputRow(
                rows,
                null,
                R.drawable.ic_wifi,
                if (!enabled) "Turn on Wi-Fi"
                else if (denied) "Location access needed" else "Search for networks",
                -1,
                {
                    run {
                        center.leaveDetail()
                        wifiSettings()
                    }
                },
            )
        addInputRow(
            rows,
            null,
            R.drawable.ic_settings,
            "All networks & settings",
            -1,
            {
                run {
                    center.leaveDetail()
                    wifiSettings()
                }
            },
        )
        if (!vpnPill && vpnAppIntent() != null)
            addInputRow(
                rows,
                null,
                R.drawable.ic_settings,
                "VPN",
                -1,
                {
                    run {
                        center.leaveDetail()
                        openNetworkPill()
                    }
                },
            )
        rows.getChildAt(1).requestFocus()
    }

    private fun joinWifi(
        ap: android.net.wifi.ScanResult,
        secure: Boolean,
        center: ControlCenter,
        popup: PopupWindow,
    ) {
        val caps: String = ap.capabilities
        if (
            android.os.Build.VERSION.SDK_INT < 30 ||
                (secure && !caps.contains("PSK") && !caps.contains("SAE"))
        ) {
            center.leaveDetail()
            wifiSettings()
            return
        }
        val rows: LinearLayout = center.networkPage(true)
        val title: TextView = TextView(this)
        title.setText(ap.SSID)
        title.setSingleLine(true)
        title.setTextColor(Color.WHITE)
        title.setTextSize(17f)
        title.setPadding((12 * density).toInt(), (8 * density).toInt(), 0, (8 * density).toInt())
        rows.addView(title)
        val feedback: TextView =
            center.text("Android chooses when to join. Approval may be needed.", 13)
        feedback.setSingleLine(false)
        feedback.setMaxLines(3)
        feedback.setPadding((12 * density).toInt(), 0, (8 * density).toInt(), (6 * density).toInt())
        rows.addView(feedback)
        val saved: View =
            addInputRow(
                rows,
                null,
                R.drawable.ic_wifi,
                "Use saved network",
                -1,
                {
                    run {
                        center.leaveDetail()
                        wifiSettings()
                        Toast.makeText(
                                this,
                                "Select " + ap.SSID + " in Network & Internet",
                                Toast.LENGTH_LONG,
                            )
                            .show()
                    }
                },
            )
        val password: android.widget.EditText = android.widget.EditText(this)
        if (secure) {
            password.setHint("Wi-Fi password")
            password.setTextColor(Color.WHITE)
            password.setHintTextColor(0xbbffffff.toInt())
            password.setSingleLine(true)
            password.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            )
            password.setSaveEnabled(false)
            password.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE)
            rows.addView(password)
            popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED)
        }
        val connect: View =
            addInputRow(
                rows,
                null,
                R.drawable.ic_wifi,
                if (secure) "Request auto-join" else "Request auto-join · Open network",
                -1,
                { run {} },
            )
        connect.setOnClickListener({ v ->
            run {
                try {
                    val builder: android.net.wifi.WifiNetworkSuggestion.Builder =
                        android.net.wifi.WifiNetworkSuggestion.Builder().setSsid(ap.SSID)
                    if (secure) {
                        val key: String = password.getText().toString()
                        if (caps.contains("PSK")) {
                            if (key.length < 8 || key.length > 63) throw IllegalArgumentException()
                            builder.setWpa2Passphrase(key)
                        } else builder.setWpa3Passphrase(key)
                    }
                    val manager: WifiManager =
                        getApplicationContext().getSystemService(WifiManager::class.java)
                    val result: Int =
                        manager.addNetworkSuggestions(Collections.singletonList(builder.build()))
                    if (
                        result == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS ||
                            result == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE
                    ) {
                        pendingWifi = ap.SSID
                        wifiFeedback = java.lang.ref.WeakReference(feedback)
                        password.getText().clear()
                        feedback.setText(
                            "Auto-join requested. Approve if asked. Android may keep the current network."
                        )
                        updateWifiLabel()
                    } else {
                        feedback.setText(
                            "Auto-join unavailable. Select Android Wi-Fi settings below."
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    if (secure) {
                        password.setError("Check the Wi-Fi password")
                        password.requestFocus()
                    } else feedback.setText("Network unsupported. Use Android Wi-Fi settings.")
                } catch (e: RuntimeException) {
                    feedback.setText("Auto-join unavailable. Use Android Wi-Fi settings.")
                }
            }
        })
        addInputRow(
            rows,
            null,
            R.drawable.ic_settings,
            "Android Wi-Fi settings",
            -1,
            {
                run {
                    center.leaveDetail()
                    wifiSettings()
                }
            },
        )
        password.setOnEditorActionListener({ v, action, event ->
            run {
                if (action != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return@run false
                connect.requestFocus()
                return@run false
            }
        })
        (if (secure) saved else connect).requestFocus()
    }

    private fun openNetworkPill() {
        val i: Intent? = if (vpnPill) null else vpnAppIntent()
        open(if (i != null) i else systemIntent(Settings.ACTION_WIFI_SETTINGS))
    }

    /** vpn_app's launch intent, or null when none is set or it is not installed. */
    private fun vpnAppIntent(): Intent? {
        if (vpnApp.isEmpty()) return null
        val i: Intent? = getPackageManager().getLeanbackLaunchIntentForPackage(vpnApp)
        return if (i != null) i else getPackageManager().getLaunchIntentForPackage(vpnApp)
    }

    /**
     * vpn_pill: the VPN app, where it is switched on and off. Without one installed, the App
     * library to pick from, or Android's VPN settings when the theme turned the library off.
     */
    private fun openVpnPill() {
        val i: Intent? = vpnAppIntent()
        if (i != null || !appLibraryEnabled) {
            open(if (i != null) i else systemIntent(Settings.ACTION_VPN_SETTINGS))
            return
        }
        onLibraryRequested()
        libraryFromVpnPill = true
    }

    /**
     * vpn_pill: the pill outlined in green with a lock while a VPN is up, outlined in red "VPN off"
     * while it is not; solid with a white ring only while focused.
     */
    private fun updateVpnPill(vpn: Boolean) {
        val state: Int = VpnBadge.pillState(vpn, vpnAppIntent() != null)
        if (state == VpnBadge.PILL_HIDDEN) {
            if (btnVpn.getVisibility() == View.GONE) return
            val focused: Boolean = btnVpn.hasFocus()
            btnVpn.setVisibility(View.GONE)
            if (focused)
                (if (btnWifi.getVisibility() == View.VISIBLE) btnWifi else firstTopButton())
                    .requestFocus()
            return
        }
        if (state != vpnPillState) {
            vpnPillState = state
            val up: Boolean = state == VpnBadge.PILL_UP
            // The state colour at rest (the pill is an outline then), the contrasting ink on the
            // solid focused fill.
            val ink: ColorStateList =
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_focused), IntArray(0)),
                    intArrayOf(VpnBadge.pillInkColor(up, true), VpnBadge.pillInkColor(up, false)),
                )
            if (iconOnlyVpn) {
                // An open lock on the plain glass button, or the closed lock outlined in green like
                // the pill (solid
                // while focused); the words go to talkback.
                btnVpn.setContentDescription(getString(if (up) R.string.vpn else R.string.vpn_off))
                btnVpn.setBackground(
                    if (up) VpnBadge.pillBackground(true, density)
                    else vpnPlainBackground?.newDrawable()
                )
                btnVpn.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    VpnBadge.iconOnlyLock(up),
                    0,
                    0,
                    0,
                )
                btnVpn.setCompoundDrawableTintList(if (up) ink else vpnPlainInk)
                btnVpn.setVisibility(View.VISIBLE)
                return
            }
            btnVpn.setText(if (up) R.string.vpn else R.string.vpn_off)
            btnVpn.setTextColor(ink)
            btnVpn.setBackground(VpnBadge.pillBackground(up, density))
            btnVpn.setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (up) R.drawable.ic_lock else 0,
                0,
                0,
                0,
            )
            btnVpn.setCompoundDrawableTintList(ink)
        }
        btnVpn.setVisibility(View.VISIBLE)
    }

    /** Every settings entry shares the standard intent and the vendor fallback (SystemSettings). */
    private fun systemIntent(standardAction: String): Intent {
        return SystemSettings.intent(this, standardAction)
    }

    /**
     * Hides the Inputs pill when it would have nothing to list: streaming boxes have no HDMI-in, AV
     * or tuner.
     */
    private fun updateInputsButton() {
        btnInputs.setVisibility(
            if (showInputsPill && hasInputSources()) View.VISIBLE else View.GONE
        )
    }

    private fun hasInputSources(): Boolean {
        try {
            return detectInputSources()
        } catch (unavailable: RuntimeException) {
            return false
        }
    }

    private fun detectInputSources(): Boolean {
        var any: Boolean =
            liveTvIntent() != null ||
                !sourcePanelService.isEmpty() ||
                (coocaaSources && !CoocaaSources.list(this).isEmpty())
        val tim: TvInputManager? = getSystemService(TV_INPUT_SERVICE) as? TvInputManager
        if (!any && tim != null) {
            for (info: TvInputInfo in tim.getTvInputList()) {
                // Inputs hidden in Settings > Inputs are left out of the menu, so they don't count
                // here either.
                if (info.isPassthroughInput() && !info.isHidden(this)) {
                    any = true
                    break
                }
            }
        }
        return any
    }

    /**
     * boot_to_live_tv, or the Open on start app: the first time Home comes up after the TV starts,
     * open that app instead. Once per boot, keyed on Settings.Global.BOOT_COUNT and committed to
     * disk before the app starts: on a low-memory TV the app can push the launcher out of memory,
     * and an apply() still in flight was lost then, so every Home press opened the app again.
     */
    private fun openLiveTvAfterBoot(): Boolean {
        val app: String? =
            if (openOnStartChoice)
                getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
                    .getString(OpenOnStart.KEY, "")
            else ""
        if (!bootToLiveTv && app!!.isEmpty()) return false
        val boot: Int = OpenOnStart.boot(this)
        val prefs: SharedPreferences = getSharedPreferences(OpenOnStart.BOOT_PREFS, MODE_PRIVATE)
        val target: String? = if (bootToLiveTv) liveTvPkg else app
        if (
            !OpenOnStart.due(boot, prefs.getInt(OpenOnStart.BOOT_KEY, -1), target, getPackageName())
        )
            return false
        if (!prefs.edit().putInt(OpenOnStart.BOOT_KEY, boot).commit()) return false
        if (bootToLiveTv && bootInputId != null) {
            openInput(bootInputId!!)
            return true
        }
        val i: Intent? =
            if (bootToLiveTv) liveTvIntent()
            else OpenOnStart.intent(getPackageManager(), app.orEmpty())
        if (i == null) return false
        return openWhenReady(i)
    }

    /**
     * open_on_start_on_wake: the remote's power button is a light sleep on some sets, with no boot
     * for openLiveTvAfterBoot to catch.
     */
    private fun openStartAppOnWake() {
        val app: String? =
            getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE).getString(OpenOnStart.KEY, "")
        if (app!!.isEmpty() || app.equals(getPackageName())) return
        val i: Intent? = OpenOnStart.intent(getPackageManager(), app.orEmpty())
        if (i != null) openWhenReady(i)
    }

    private fun openWhenReady(i: Intent): Boolean {
        // open_on_start_network_wait: Home stays on screen until the network is back or the wait is
        // over.
        if (openOnStartWaitMs > 0 && !OpenOnStart.online(this)) {
            startPending = i
            startDeadline = SystemClock.elapsedRealtime() + openOnStartWaitMs
            handler.postDelayed(openWhenOnline, openOnStartWaitMs)
            // Validated between the check above and startPending: networkCallback may have skipped
            // it.
            if (OpenOnStart.online(this)) handler.post(openWhenOnline)
            return false
        }
        open(i)
        return true
    }

    /**
     * The Live TV app's launch intent: its leanback entry point, or the configured action if it has
     * none.
     */
    private fun liveTvIntent(): Intent? {
        if (liveTvPkg.isEmpty()) return null
        val i: Intent? = getPackageManager().getLeanbackLaunchIntentForPackage(liveTvPkg)
        if (i != null || liveTvAction.isEmpty()) return i
        val byAction: Intent = Intent(liveTvAction).setPackage(liveTvPkg)
        return if (getPackageManager().resolveActivity(byAction, 0) != null) byAction else null
    }

    /**
     * The TV's own source-selection panel, for TVs that have no TvInputManager (TCL Android TV 9):
     * a service, or an activity on sets whose panel is a dialog (BYINTEK U4's QuickSourceActivity).
     */
    private fun openSourcePanel() {
        openSourcePanel(this, sourcePanelService, sourcePanelAction, sourcePanelExtra)
    }

    private fun open(i: Intent?) {
        if (i == null) return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(i)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * `input_sources` in config.xml or a theme: "HW5=23" maps the framework input whose id ends in
     * /HW5 to a vendor source number; "HW8=-" leaves that input out of the Inputs menu (a port the
     * board reports but the set does not have). Returns the number, -1 for a left-out input, or
     * null when the input is not listed.
     */
    private fun mappedSource(inputId: String): Int? {
        return InputSources.mapped(inputSources, inputId)
    }

    /**
     * Switches to a passthrough input (HDMI, AV). An input mapped in `input_sources` is opened by
     * sending `input_action` with its source number as the int extra "input" (Xiaomi China
     * firmware, whose tvplayer answers com.xiaomi.mitv.tvplayer.EXTSRC_PLAY and nothing else).
     * Otherwise the standard way is ACTION_VIEW on its channel URI, which the Live TV app handles;
     * where nothing takes that, the configured `input_action` is sent with the same URI instead
     * (XGIMI's HDMI player only answers com.xgimi.action.hdmiPlayer). An `input_action` written as
     * "package/.Activity" starts that activity itself, ahead of the standard way, for firmware that
     * answers the channel URI with "unsupported" (Redmi X65, MiTV-NSOP0:
     * com.xiaomi.mitv.tvplayer/.ExternalSourceActivity). With `input_uri_scheme` set (YaOS:
     * live-tv) the same URI goes out with that scheme and no MIME type. A player guarded by a
     * permission this build does not declare throws SecurityException, which used to take Home down
     * with it (YaOS before the manifest asked for ACCESS_TV_SOURCE).
     */
    private fun openInput(inputId: String) {
        // A CEC device is a child input of its HDMI port; the vendor source number belongs to the
        // port
        // (MiTV-MFFU0). Only that lookup uses the parent: the generic path below still opens the
        // child.
        var sourceId: String = inputId
        val tim: TvInputManager? = getSystemService(TV_INPUT_SERVICE) as? TvInputManager
        if (tim != null) {
            try {
                val info: TvInputInfo? = tim.getTvInputInfo(inputId)
                if (info != null && info.getParentId() != null) sourceId = info.getParentId()
            } catch (ignored: RuntimeException) {}
        }
        val source: Int? = mappedSource(sourceId)
        if (source != null && source >= 0 && !inputAction.isEmpty()) {
            try {
                startActivity(
                    inputActionIntent()
                        .putExtra("input", source.toInt())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            } catch (e: ActivityNotFoundException) {
                // fall through to the standard way
            } catch (e: SecurityException) {
                // fall through to the standard way
            }
        } else if (source == null && InputSources.isComponent(inputAction)) {
            // An activity named in input_action is the vendor's own source picker (Xiaomi:
            // tvplayer's
            // ExternalSourceActivity). Its firmware answers the standard channel URI with
            // "unsupported", so the
            // row goes straight there; the picker is the overlay the remote's Source button opens.
            try {
                startActivity(inputActionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: ActivityNotFoundException) {
                // fall through to the standard way
            } catch (e: SecurityException) {
                // fall through to the standard way
            }
        }
        val uri: Uri = TvContract.buildChannelUriForPassthroughInput(inputId)
        val view: Intent =
            (if (inputUriScheme.isEmpty())
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "vnd.android.cursor.item/channel")
                else Intent(Intent.ACTION_VIEW, uri.buildUpon().scheme(inputUriScheme).build()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Aim it at the TV app first: apps installed later (a streaming app, a file manager) can
        // claim the same
        // channel URI too, and with two or more handlers Android shows a chooser instead of the
        // input (WhaleOS).
        if (!liveTvPkg.isEmpty()) {
            try {
                startActivity(Intent(view).setPackage(liveTvPkg))
                return
            } catch (ignored: ActivityNotFoundException) {} catch (ignored: SecurityException) {}
        }
        try {
            startActivity(view)
            return
        } catch (e: ActivityNotFoundException) {
            if (inputAction.isEmpty()) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
                return
            }
        } catch (e: SecurityException) {
            if (inputAction.isEmpty()) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
                return
            }
        }
        open(inputActionIntent().setDataAndType(uri, "vnd.android.cursor.item/channel"))
    }

    /**
     * `input_action` as an intent: an explicit component when it reads "package/.Activity", else an
     * action.
     */
    private fun inputActionIntent(): Intent {
        val component: ComponentName? =
            if (InputSources.isComponent(inputAction))
                ComponentName.unflattenFromString(inputAction)
            else null
        return if (component != null) Intent().setComponent(component) else Intent(inputAction)
    }

    /** Dropdown menu under the Inputs pill: HDMI ports (with connection state), AV and Live TV. */
    private fun showInputs() {
        showInputs(false)
    }

    private fun showInputs(fromControlCenter: Boolean) {
        // A configured source panel and no Live TV row to offer next to it: the panel is the whole
        // menu.
        // The BYINTEK U4 needs this, as its TvInputManager lists three HDMI ports and an AV input
        // it doesn't have.
        val coocaa: MutableList<CoocaaSources.Source> =
            if (coocaaSources) CoocaaSources.list(this) else Collections.emptyList()
        if (coocaa.isEmpty() && !sourcePanelService.isEmpty() && liveTvIntent() == null) {
            openSourcePanel()
            return
        }
        val underGear: Boolean = fromControlCenter || topMenu || !btnInputs.isShown()
        val anchor: View = findViewById(if (underGear) R.id.btnSettings else R.id.btnInputs)
        val panel: View = getLayoutInflater().inflate(R.layout.popup_inputs, root, false)
        val rows: LinearLayout = panel.findViewById(R.id.rows)

        // Compact: as wide as the Inputs pill (a touch wider so "HDMI 1" fits), hanging right below
        // it.
        val width: Int = Math.max(anchor.getWidth(), (150 * density).toInt())
        val popup: PopupWindow = glassPopup(panel, width)

        val tim: TvInputManager? = getSystemService(TV_INPUT_SERVICE) as? TvInputManager
        // inputs_connected_only: ports without a connected device and the AV jacks fold behind a
        // "More inputs" row.
        val connectedOnly: Boolean = inputsConnectedOnly
        val folded: MutableList<View> = ArrayList()
        var sawNonHdmi: Boolean = false
        // An explicit root URI asks the Live TV app to leave any HDMI source selected by its own
        // UI.
        val rootChannel: Boolean = TvContract.Channels.CONTENT_URI.toString().equals(liveTvInputId)
        var tunerId: String? = null
        var tunerIsHw: Boolean = false
        var tunerIsAnalog: Boolean = false
        if (tim != null) {
            val inputs: MutableList<TvInputInfo> = ArrayList(tim.getTvInputList())
            // HDMI ports first in port order, then AV and the rest.
            Collections.sort(
                inputs,
                { a, b ->
                    run {
                        val ha: Boolean = a.getType() == TvInputInfo.TYPE_HDMI
                        val hb: Boolean = b.getType() == TvInputInfo.TYPE_HDMI
                        if (ha != hb) return@run if (ha) -1 else 1
                        return@run a.loadLabel(this)
                            .toString()
                            .compareTo(b.loadLabel(this).toString(), true)
                    }
                },
            )
            // An HDMI-CEC device (an Apple TV, a soundbar) gets an input of its own whose parent is
            // the
            // port it sits on, so the port and the device would each get a row (Vestel MT7332:
            // "HDMI 1"
            // and "HDMI Apple TV"). The device takes its port's row instead, and a bare port is
            // listed
            // only when nothing on it speaks CEC.
            val inputIds: MutableSet<String> = HashSet()
            for (info: TvInputInfo in inputs) inputIds.add(info.getId())
            val cecDevices: MutableMap<String, MutableList<TvInputInfo>> = HashMap()
            for (info: TvInputInfo in inputs) {
                val parent: String? = info.getParentId()
                if (parent == null || !inputIds.contains(parent)) continue
                if (!info.isPassthroughInput() || info.isHidden(this)) continue
                var onPort: MutableList<TvInputInfo>? = cecDevices.get(parent)
                if (onPort == null) {
                    onPort = ArrayList()
                    cecDevices[parent] = onPort
                }
                onPort!!.add(info)
            }
            // Some TVs (Sony) report every HDMI port as connected whether or not anything is
            // plugged in,
            // so drop the HDMI status then. A TV with every port really in use loses it too.
            var hdmiPorts: Int = 0
            var hdmiConnected: Int = 0
            for (info: TvInputInfo in inputs) {
                if (!info.isPassthroughInput() || info.getType() != TvInputInfo.TYPE_HDMI) continue
                if (info.getParentId() != null && inputIds.contains(info.getParentId())) continue
                hdmiPorts++
                if (tim.getInputState(info.getId()) == TvInputManager.INPUT_STATE_CONNECTED)
                    hdmiConnected++
            }
            // inputs_cec_state_only: the TV puts port states on the wrong port (TCL UnionTV,
            // Android 9), so
            // ports show none, and a CEC device row shows its own state, which the CEC bus keeps
            // right.
            val hdmiStateBogus: Boolean =
                inputsCecStateOnly || (hdmiPorts > 1 && hdmiConnected == hdmiPorts)
            for (info: TvInputInfo in inputs) {
                if (
                    info.getType() == TvInputInfo.TYPE_TUNER &&
                        (info.getServiceInfo().applicationInfo.flags and
                            ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (liveTvInputId.isEmpty() ||
                            rootChannel ||
                            liveTvInputId.equals(info.getId()))
                ) {
                    // Prefer a hardware tuner: the framework names those ".../HW<n>". System apps
                    // such as
                    // AirPlay also register software inputs of type TUNER and may sort first (seen
                    // on TCL G05).
                    // Among tuners of the same kind, skip an analog input when another is present.
                    // MediaTek names them AnalogInputService and TunerInputService; alphabetical
                    // order
                    // would pick the analog one, and Live TV then opens a dead ATV source.
                    val hw: Boolean = info.getId().matches(Regex(".*/HW\\d+$"))
                    val analog: Boolean = info.getId().toLowerCase(Locale.ROOT).contains("analog")
                    val better: Boolean =
                        tunerId == null ||
                            (hw && !tunerIsHw) ||
                            (hw == tunerIsHw && tunerIsAnalog && !analog) ||
                            (hw == tunerIsHw &&
                                analog == tunerIsAnalog &&
                                info.getId().compareTo(tunerId) < 0)
                    if (better) {
                        tunerId = info.getId()
                        tunerIsHw = hw
                        tunerIsAnalog = analog
                    }
                }
                // Inputs hidden in the TV's Settings > Inputs stay out of the menu too.
                if (!info.isPassthroughInput() || info.isHidden(this)) continue
                // input_sources can leave out ports the board reports but the set does not have
                // ("HW8=-").
                if (Integer.valueOf(-1).equals(mappedSource(info.getId()))) continue
                // A CEC device's row is added with its port, below.
                if (info.getParentId() != null && inputIds.contains(info.getParentId())) continue
                val l: CharSequence? = info.loadLabel(this)
                var label: String = if (l == null) info.getId() else l.toString()
                val hdmi: Boolean = info.getType() == TvInputInfo.TYPE_HDMI
                if (hdmi && !label.toUpperCase(Locale.ROOT).contains("HDMI"))
                    label = "HDMI " + label
                val custom: CharSequence? = InputNames.tidy(info.loadCustomLabel(this))
                val named: Boolean =
                    custom != null && custom.length > 0 && !custom.toString().equals(label)
                if (!hdmi && rows.getChildCount() > 0 && !sawNonHdmi) {
                    val line: View = addSeparator(rows)
                    if (connectedOnly) fold(line, folded)
                }
                if (!hdmi) sawNonHdmi = true
                val devices: MutableList<TvInputInfo>? = cecDevices.get(info.getId())
                if (devices != null) {
                    // "Apple TV · HDMI 1": the device's own name (or the one given to it or to its
                    // port in
                    // Settings > Inputs), then the port. Opening the device's input also makes it
                    // the CEC
                    // active source, which wakes it.
                    for (device: TvInputInfo in devices) {
                        var name: CharSequence? = InputNames.tidy(device.loadCustomLabel(this))
                        if (name == null || name.length == 0)
                            name = if (named) custom else device.loadLabel(this)
                        val deviceLabel: String =
                            if (name == null || name.length == 0) label
                            else name.toString() + " \u00B7 " + label
                        val deviceId: String = device.getId()
                        val state: Int =
                            if (hdmiStateBogus && !inputsCecStateOnly) -1
                            else tim.getInputState(deviceId)
                        val row: View =
                            addInputRow(
                                rows,
                                popup,
                                R.drawable.ic_input,
                                deviceLabel,
                                state,
                                { openInput(deviceId) },
                            )
                        if (connectedOnly && InputFold.folds(true, state)) fold(row, folded)
                    }
                    continue
                }
                // The name given in Settings > Inputs (e.g. "MacBook Pro") goes first, the port
                // after it.
                if (named) label = custom.toString() + " \u00B7 " + label
                val id: String = info.getId()
                // Analog AV jacks have no hotplug detection, and some TVs report them as always
                // connected
                // (TCL Smart TV Pro G03 says "Connected" with nothing plugged in), so AV rows show
                // no state.
                val state: Int = if (!hdmi || hdmiStateBogus) -1 else tim.getInputState(id)
                val row: View =
                    addInputRow(
                        rows,
                        popup,
                        if (hdmi) R.drawable.ic_input else R.drawable.ic_av,
                        label,
                        state,
                        { openInput(id) },
                    )
                if (connectedOnly && InputFold.folds(hdmi, state)) fold(row, folded)
            }
        }
        if (!folded.isEmpty()) {
            val more: View = getLayoutInflater().inflate(R.layout.item_input, rows, false)
            (more.findViewById(R.id.icon) as ImageView).setImageResource(R.drawable.ic_input)
            (more.findViewById(R.id.title) as TextView).setText(R.string.more_inputs)
            more.findViewById<android.view.View>(R.id.status).setVisibility(View.GONE)
            more.findViewById<android.view.View>(R.id.dot).setVisibility(View.GONE)
            more.setOnClickListener({ v ->
                run {
                    for (f: View in folded) f.setVisibility(View.VISIBLE)
                    rows.removeView(more)
                    for (f: View in folded) {
                        if (f.isFocusable()) {
                            f.requestFocus()
                            break
                        }
                    }
                }
            })
            rows.addView(more)
        }
        // Coocaa OS registers nothing with TvInputManager; com.skyworth.tv lists its sources
        // instead.
        if (rows.getChildCount() == 0) {
            for (s: CoocaaSources.Source in coocaa) {
                val icon: Int =
                    if ("HDMI".equals(s.name)) R.drawable.ic_input
                    else if ("VOD".equals(s.name)) R.drawable.ic_livetv else R.drawable.ic_av
                addInputRow(
                    rows,
                    popup,
                    icon,
                    s.label,
                    -1,
                    {
                        run {
                            if (!CoocaaSources.open(this, s)) {
                                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    },
                )
            }
        }
        // Nothing to list where there is no TvInputManager: the TV's own source panel switches
        // inputs.
        if (rows.getChildCount() == 0 && !sourcePanelService.isEmpty()) {
            addInputRow(
                rows,
                popup,
                R.drawable.ic_input,
                getString(R.string.inputs),
                -1,
                this::openSourcePanel,
            )
        }
        var liveTv: Intent? = liveTvIntent()
        if (liveTv != null && tunerId != null) {
            // Tune that input only when the Live TV package itself handles the URI.
            // The unrestricted input player also resolves it (that is how HDMI opens), but on the
            // AIWA AI PONT SA that player stays black, and the Live TV package does not handle the
            // URI at all, which used to toast "Not available on this TV". Keep the leanback
            // activity
            // then: it is the same path as the Live TV tile. Do not drop the package restriction.
            // An explicit tuner uses its channel collection (e.g. DVB-S rather than DVB-T/C).
            // Keep the legacy passthrough route for automatic selection: some OEM players need it.
            // If the configured input is absent, tunerId stays null and the app opens normally.
            val configured: Boolean = !liveTvInputId.isEmpty() && !rootChannel
            val tuned: Intent =
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        if (configured) TvContract.buildChannelsUriForInput(tunerId)
                        else TvContract.buildChannelUriForPassthroughInput(tunerId),
                        if (configured) TvContract.Channels.CONTENT_TYPE
                        else TvContract.Channels.CONTENT_ITEM_TYPE,
                    )
                    .setPackage(liveTvPkg)
            val handler: ComponentName? = tuned.resolveActivity(getPackageManager())
            if (handler != null) {
                // On some MediaTek sets the tuner passthrough URI leaves the app's HDMI source
                // selected.
                // The stock launcher addresses the same activity with the root channel URI instead
                // (#1941).
                liveTv =
                    if (rootChannel)
                        Intent(Intent.ACTION_VIEW)
                            .setData(TvContract.Channels.CONTENT_URI)
                            .setComponent(handler)
                    else tuned
            }
        }
        if (liveTv != null) {
            if (rows.getChildCount() > 0) addSeparator(rows)
            val liveTvIntent: Intent = liveTv
            addInputRow(
                rows,
                popup,
                R.drawable.ic_livetv,
                getString(R.string.live_tv),
                -1,
                { open(liveTvIntent) },
            )
        }
        if (rows.getChildCount() == 0) {
            Toast.makeText(this, R.string.no_inputs, Toast.LENGTH_SHORT).show()
            return
        }

        // Fit the widest row: TVs that report a status on every port (Sony) would otherwise squeeze
        // the names out.
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        popup.setWidth(Math.max(width, Math.min(panel.getMeasuredWidth(), (360 * density).toInt())))

        val alignment: Int =
            if (getResources().getBoolean(R.bool.rtl_menu_bar) != underGear) Gravity.END
            else Gravity.START
        dropIn(popup, panel, anchor, alignment)
        run {
            var i: Int = 0
            while (i < rows.getChildCount()) {
                val child: View = rows.getChildAt(i)
                if (child.getVisibility() == View.VISIBLE && child.isFocusable()) {
                    child.requestFocus()
                    break
                }
                i++
            }
        }
    }

    private fun glassPopup(panel: View, width: Int): PopupWindow {
        val popup: PopupWindow =
            PopupWindow(panel, width, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        // needed for Back to dismiss
        popup.setOutsideTouchable(true)
        popup.setAnimationStyle(0)
        popup.setElevation(0f)
        popup.setOnDismissListener({ run { if (openPopup === popup) openPopup = null } })

        openPopup = popup
        return popup
    }

    /** Drop in: fade and unfold from the top edge, hanging under the anchor pill. */
    private fun dropIn(popup: PopupWindow, panel: View, anchor: View, gravity: Int) {
        popup.showAsDropDown(anchor, 0, (10 * density).toInt(), gravity)
        revealMenu(panel, popup.isAboveAnchor(), gravity)
    }

    private fun revealMenu(panel: View, above: Boolean, gravity: Int) {
        if (!animations) return
        panel.setAlpha(0f)
        if (!reducedMotion) {
            val right: Boolean =
                (gravity == Gravity.END) !=
                    (panel.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL)
            panel.setPivotX((if (right) panel.getMeasuredWidth() else 0).toFloat())
            panel.setPivotY((if (above) panel.getMeasuredHeight() else 0).toFloat())
            panel.setScaleX(.95f)
            panel.setScaleY(.95f)
            panel.setTranslationY((if (above) 7 else -7) * density)
        }
        panel
            .animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration((if (reducedMotion) Motion.REDUCED_MS else 165).toLong())
            .setInterpolator(Motion.GLIDE)
            .start()
    }

    private fun addSeparator(rows: LinearLayout): View {
        val line: View = View(this)
        line.setBackgroundColor(0x1FFFFFFF)
        val lp: LinearLayout.LayoutParams =
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, density.toInt())
        val m: Int = (6 * density).toInt()
        val h: Int = (12 * density).toInt()
        lp.setMargins(h, m, h, m)
        rows.addView(line, lp)
        return line
    }

    private fun addInputRow(
        rows: LinearLayout,
        popup: PopupWindow?,
        iconRes: Int,
        title: String,
        state: Int,
        action: Runnable,
    ): View {
        val row: View = getLayoutInflater().inflate(R.layout.item_input, rows, false)
        (row.findViewById(R.id.icon) as ImageView).setImageResource(iconRes)
        (row.findViewById(R.id.title) as TextView).setText(title)
        val status: TextView = row.findViewById(R.id.status)
        val dot: View = row.findViewById(R.id.dot)
        // This TV reports "standby" for every port whether or not something is plugged in, so only
        // definite states are shown.
        if (state == TvInputManager.INPUT_STATE_CONNECTED) {
            status.setText(R.string.connected)
            dot.setVisibility(View.VISIBLE)
        } else if (state == TvInputManager.INPUT_STATE_DISCONNECTED) {
            status.setText(R.string.not_connected)
            dot.setVisibility(View.GONE)
        } else {
            status.setVisibility(View.GONE)
            dot.setVisibility(View.GONE)
        }
        row.setOnClickListener({ v ->
            run {
                if (popup != null) popup.dismiss()
                action.run()
            }
        })
        rows.addView(row)
        return row
    }

    // ---- launcher settings and module cards
    // -------------------------------------------------------

    private val updates: HomeUpdates = HomeUpdates(this)

    private fun showSettingsMenu() {
        showSettingsMenu(false)
    }

    public open override fun onRequestPermissionsResult(
        code: Int,
        permissions: Array<String>,
        results: IntArray,
    ) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == BluetoothPane.ACCESS)
            root.postDelayed(
                {
                    run {
                        if (resumed && openPopup == null && !isFinishing() && !isDestroyed())
                            showSettingsMenu(true)
                    }
                },
                250,
            )
    }

    private fun audioRoutes(): MutableList<android.media.MediaRouter.RouteInfo> {
        val routes: MutableList<android.media.MediaRouter.RouteInfo> = ArrayList()
        val router: android.media.MediaRouter? =
            getSystemService(android.media.MediaRouter::class.java)
        if (router != null)
            run {
                var i: Int = 0
                while (i < router.getRouteCount()) {
                    val route: android.media.MediaRouter.RouteInfo = router.getRouteAt(i)
                    if (
                        route.isEnabled() &&
                            (route.getSupportedTypes() and
                                android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO) != 0
                    )
                        routes.add(route)
                    i++
                }
            }
        return routes
    }

    private fun chooseOutput(panel: ControlCenter, settings: Intent?) {
        val routes: MutableList<android.media.MediaRouter.RouteInfo> = audioRoutes()
        if (routes.size < 2) {
            panel.leaveDetail()
            if (settings != null) open(settings)
            else Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show()
            return
        }
        val rows: LinearLayout = panel.outputPage()
        val selected: android.media.MediaRouter.RouteInfo =
            getSystemService(android.media.MediaRouter::class.java)
                .getSelectedRoute(android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
        for (route: android.media.MediaRouter.RouteInfo in routes) {
            val row: View =
                addInputRow(
                    rows,
                    null,
                    android.R.drawable.ic_lock_silent_mode_off,
                    route.getName().toString(),
                    if (route === selected) TvInputManager.INPUT_STATE_CONNECTED else -1,
                    {
                        run {
                            try {
                                if (!audioRoutes().contains(route)) throw IllegalStateException()
                                getSystemService(android.media.MediaRouter::class.java)
                                    .selectRoute(
                                        android.media.MediaRouter.ROUTE_TYPE_LIVE_AUDIO,
                                        route,
                                    )
                                panel.detailBack()
                            } catch (unavailable: RuntimeException) {
                                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    },
                )
            if (route === selected) row.requestFocus()
        }
        if (settings != null)
            addInputRow(
                rows,
                null,
                R.drawable.ic_settings,
                "Sound settings",
                -1,
                {
                    run {
                        panel.leaveDetail()
                        open(settings)
                    }
                },
            )
        if (!rows.hasFocus()) rows.getChildAt(1).requestFocus()
    }

    private fun showSettingsMenu(reopenBluetooth: Boolean) {
        val panel: ControlCenter =
            ControlCenter(this, dashboard!!.media, advancedEffects && !reducedMotion)
        val shade: FrameLayout = FrameLayout(this)
        shade.setBackgroundColor(0x55010915)
        val popup: PopupWindow = glassPopup(shade, ViewGroup.LayoutParams.MATCH_PARENT)
        popup.setHeight(ViewGroup.LayoutParams.MATCH_PARENT)
        shade.setOnClickListener({ v -> popup.dismiss() })
        shade.setFocusable(false)
        panel.setClickable(true)
        val edge: Int =
            if (getResources().getBoolean(R.bool.rtl_menu_bar)) Gravity.LEFT else Gravity.RIGHT
        val lp: FrameLayout.LayoutParams =
            FrameLayout.LayoutParams(
                Math.min(Math.round(326 * density), root.getWidth() - Math.round(60 * density)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or edge,
            )
        lp.setMargins(
            Math.round(30 * density),
            Math.round(28 * density),
            Math.round(30 * density),
            0,
        )
        shade.addView(panel, lp)
        panel.attach(popup)
        popup.setOnDismissListener({
            run {
                if (openPopup === popup) openPopup = null
                if (resumed && panel.inDetail())
                    root.post({
                        run {
                            if (resumed && openPopup == null && !isFinishing()) {
                                showSettingsMenu()
                                val restored: ControlCenter? = networkPanel.get()
                                if (restored != null) {
                                    if (panel.inAudio()) restored.focusOutput()
                                    else restored.focusWifi()
                                }
                            }
                        }
                    })
                if (resumed && panel.inBluetooth())
                    root.post({
                        run {
                            if (resumed && openPopup == null && !isFinishing()) showSettingsMenu()
                        }
                    })
            }
        })
        if (updates.available != null)
            panel.full(
                "Update to v" + updates.available,
                ControlCenter.HOME,
                0xff427dfa.toInt(),
                {
                    startActivityForResult(
                        Intent(this, LauncherSettingsActivity::class.java)
                            .putExtra(HomeUpdates.REVIEW, true),
                        LAUNCHER_SETTINGS_REQUEST,
                    )
                },
            )
        panel.startGroups()
        panel.wifi({ showWifiMenu(panel, popup) }, this::wifiSettings)
        networkPanel = java.lang.ref.WeakReference(panel)
        updateWifiLabel()
        panel.bluetooth()
        panel.settings {
            startActivityForResult(
                Intent(this, LauncherSettingsActivity::class.java),
                LAUNCHER_SETTINGS_REQUEST,
            )
        }
        panel.player()
        // A generic Settings fallback does not imply audio routing support.
        val audio: Intent = Intent(Settings.ACTION_SOUND_SETTINGS)
        val soundSettings: Boolean = audio.resolveActivity(getPackageManager()) != null
        val output: Boolean = soundSettings || audioRoutes().size > 1
        val pickOutput: Runnable = Runnable {
            chooseOutput(panel, if (soundSettings) audio else null)
        }
        val inputs: Boolean = hasInputSources()
        val pickInput: Runnable = Runnable { root.post({ showInputs(true) }) }
        if (inputs && output) {
            panel.tile(
                getString(R.string.inputs),
                ControlCenter.INPUT,
                0xff5682cc.toInt(),
                pickInput,
            )
            panel.tile("Audio output", ControlCenter.OUTPUT, 0xff3976df.toInt(), pickOutput)
        } else if (inputs) {
            panel.full(
                getString(R.string.inputs),
                ControlCenter.INPUT,
                0xff5682cc.toInt(),
                pickInput,
            )
        } else if (output) {
            panel.full("Audio output", ControlCenter.OUTPUT, 0xff3976df.toInt(), pickOutput)
        }
        panel.tile(
            getString(R.string.system_settings),
            ControlCenter.SLIDERS,
            0xff8591a9.toInt(),
            { open(systemIntent(Settings.ACTION_SETTINGS)) },
        )
        if (HomeKeyService.canOpenPowerMenu()) {
            panel.tile(
                getString(R.string.power_menu),
                ControlCenter.POWER,
                0xfffa535c.toInt(),
                HomeKeyService::openPowerMenu,
            )
        }
        panel.tile("Screensaver", ControlCenter.MOON, 0xff946bfa.toInt(), showIdleClock)
        panel.tile(
            "Apps",
            ControlCenter.APPS,
            0xff22b196.toInt(),
            { open(systemIntent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)) },
        )
        if (dockRow)
            panel.tile(
                getString(R.string.dock_edit),
                ControlCenter.DOCK,
                0xfffc8b3d.toInt(),
                this::startDockEdit,
            )
        panel.tile(
            getString(R.string.reorder),
            ControlCenter.ORDER,
            0xffea598c.toInt(),
            this::toggleReorder,
        )
        val vendor: Intent? = SystemSettings.vendorIntent(this)
        if (vendor != null)
            panel.tile(
                getString(R.string.native_settings),
                ControlCenter.SLIDERS,
                0xff7488aa.toInt(),
                { open(vendor) },
            )
        panel.show(root, getResources().getBoolean(R.bool.rtl_menu_bar), animations, reducedMotion)
        if (reopenBluetooth) panel.openBluetooth()
    }

    /**
     * A tile configured with launch_actions "input:<id>" (config.xml): switch to that TV input
     * directly, the same path the Inputs menu's own rows use, instead of opening the input's owning
     * app normally.
     */
    public open override fun onOpenInput(inputId: String) {
        openInput(inputId)
    }

    private var holdOkDown: Long = (-1).toLong()

    private var holdOkPosition: Int = -1

    private var holdOkKey: String? = null
    // the app under OK when it went down; a tile rebuild can move another app to that slot
    private var holdOkFired: Boolean = false

    private val holdOkTimer: Runnable = Runnable { fireHoldOk() }

    /**
     * True when the event belongs to a hold that opened the tile menu and must not reach the tile.
     */
    private fun holdOk(event: KeyEvent): Boolean {
        if (!tileMenuEnabled || !isOkKey(event.getKeyCode())) return false
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0) {
                holdOkFired = false
                handler.removeCallbacks(holdOkTimer)
                holdOkPosition =
                    if (reordering || openPopup != null || cardPrompt != null) -1
                    else focusedTilePosition()
                holdOkKey =
                    if (holdOkPosition < 0 || holdOkPosition >= adapter!!.appCount()) null
                    else adapter!!.keyAt(holdOkPosition)
                if (holdOkKey == null) {
                    holdOkDown = (-1).toLong()
                    return false
                }
                holdOkDown = event.getDownTime()
                handler.postDelayed(holdOkTimer, HOLD_OK_MS)
                return false
            }
            if (holdOkFired) return true
            if (holdOkDown >= 0 && event.getEventTime() - holdOkDown >= HOLD_OK_MS) {
                fireHoldOk()
                return true
            }
            return false
        }
        // ACTION_UP
        handler.removeCallbacks(holdOkTimer)
        holdOkDown = (-1).toLong()
        holdOkKey = null
        if (holdOkFired) {
            holdOkFired = false
            val f: View? = getCurrentFocus()
            if (f != null) f.setPressed(false)
            return true
        }
        return false
    }

    /**
     * Stops timing a held OK when the launcher is paused, loses its window or goes away, so the
     * menu can't open behind another screen. An interrupted press still counts as handled: its UP,
     * if it comes back here, is eaten rather than opening the tile.
     */
    private fun cancelHoldOk() {
        handler.removeCallbacks(holdOkTimer)
        if (holdOkDown >= 0) holdOkFired = true
        holdOkDown = (-1).toLong()
        holdOkPosition = -1
        holdOkKey = null
    }

    private fun fireHoldOk() {
        handler.removeCallbacks(holdOkTimer)
        if (holdOkDown < 0 || holdOkFired) return
        holdOkFired = true
        if (openPopup != null || reordering) return
        // View's own long click got there first
        val position: Int = holdOkPosition
        if (position < 0 || position >= adapter!!.appCount() || position != focusedTilePosition())
            return
        // Same slot is not enough: tiles may have been rebuilt during the hold, so the app must
        // match too.
        if (!holdOkKey.equals(adapter!!.keyAt(position))) return
        val card: View? = getCurrentFocus()
        if (card != null) card.setPressed(false)
        onTileLongPress(position, card)
    }

    public open override fun onTileLongPress(position: Int, card: View?) {
        if (card == null || reordering || openPopup != null) return
        val key: String? = adapter!!.keyAt(position)
        val pkg: String? = adapter!!.packageAt(position)
        // Empty dock slots and the Default-home tile carry the launcher's own package: no menu for
        // them.
        if (key == null || pkg == null || pkg.equals(getPackageName())) return
        val panel: View = getLayoutInflater().inflate(R.layout.popup_inputs, root, false)
        val rows: LinearLayout = panel.findViewById(R.id.rows)
        val popup: PopupWindow = glassPopup(panel, (200 * density).toInt())
        if (dockRow && position < adapter!!.movableCount()) {
            val inDock: Boolean = position < COLUMNS
            addSettingsMenuRow(
                rows,
                popup,
                if (inDock) R.string.tile_replace_in_dock else R.string.tile_add_to_dock,
                { startDockEditFor(key, inDock) },
            )
        }
        if (position < adapter!!.movableCount())
            addSettingsMenuRow(
                rows,
                popup,
                R.string.tile_move,
                {
                    run {
                        if (!beginReorder()) return@run
                        val at: Int = adapter!!.positionOf(key)
                        // beginReorder can rebuild the tiles
                        if (at < 0) return@run
                        focusTile(at)
                        pickUp(at)
                        Toast.makeText(this, R.string.reorder_hint, Toast.LENGTH_LONG).show()
                    }
                },
            )
        if (appLibraryEnabled)
            addSettingsMenuRow(
                rows,
                popup,
                R.string.library_remove_shortcut,
                {
                    run {
                        if (LibraryApps.save(this, pkg, false)) reloadApps(false)
                        else
                            Toast.makeText(this, R.string.library_save_failed, Toast.LENGTH_LONG)
                                .show()
                    }
                },
            )
        // Some firmware has no App info page at all; a row that only toasts "can't open" helps
        // nobody.
        val info: Intent? = SystemSettings.appInfo(this, pkg)
        if (info != null) {
            addSettingsMenuRow(rows, popup, R.string.library_app_info, { open(info) })
            addSettingsMenuRow(rows, popup, R.string.tile_force_stop, { appControl(info, false) })
            addSettingsMenuRow(rows, popup, R.string.tile_cache, { appControl(info, true) })
        }
        // Keep removal separate from hiding a shortcut. Android owns the confirmation.
        try {
            val app: android.content.pm.ApplicationInfo =
                getPackageManager().getApplicationInfo(pkg, 0)
            if ((app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0) {
                val uninstall: Intent =
                    Intent(Intent.ACTION_DELETE, android.net.Uri.fromParts("package", pkg, null))
                if (uninstall.resolveActivity(getPackageManager()) != null)
                    addSettingsMenuRow(rows, popup, R.string.tile_uninstall, { open(uninstall) })
            }
        } catch (ignored: android.content.pm.PackageManager.NameNotFoundException) {
            // The package disappeared while the menu was opening.
        }
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        popup.setWidth(Math.max((200 * density).toInt(), panel.getMeasuredWidth()))
        // Dock tiles sit near the bottom of the screen: open the menu above the tile when it would
        // not fit below.
        val at: IntArray = IntArray(2)
        card.getLocationInWindow(at)
        val gap: Int = (10 * density).toInt()
        val height: Int = panel.getMeasuredHeight()
        if (at[1] + card.getHeight() + gap + height <= root.getHeight()) {
            dropIn(popup, panel, card, Gravity.START)
        } else {
            popup.showAtLocation(root, Gravity.NO_GRAVITY, at[0], Math.max(0, at[1] - gap - height))
            revealMenu(panel, true, Gravity.START)
        }
        rows.getChildAt(0).requestFocus()
    }

    private fun appControl(info: Intent, cache: Boolean) {
        open(info)
        if (
            AppControlFocus.request(
                getString(if (cache) R.string.tile_cache else R.string.tile_force_stop)
            )
        )
            return
        Toast.makeText(
                this,
                if (cache) R.string.tile_cache_hint else R.string.tile_stop_hint,
                Toast.LENGTH_LONG,
            )
            .show()
    }

    private fun addSettingsMenuRow(
        rows: LinearLayout,
        popup: PopupWindow,
        title: Int,
        action: Runnable,
    ) {
        val row: View = getLayoutInflater().inflate(R.layout.item_input, rows, false)
        row.findViewById<android.view.View>(R.id.icon).setVisibility(View.GONE)
        row.findViewById<android.view.View>(R.id.dot).setVisibility(View.GONE)
        row.findViewById<android.view.View>(R.id.status).setVisibility(View.GONE)
        (row.findViewById(R.id.title) as TextView).setText(title)
        row.setOnClickListener({ v ->
            run {
                popup.dismiss()
                action.run()
            }
        })
        // The OK-up after opening the menu must not activate its first row.
        val pressed: BooleanArray = booleanArrayOf(false)
        row.setOnKeyListener({ v, code, event ->
            run {
                if (code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_ENTER)
                    return@run false
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) pressed[0] = true
                    return@run true
                }
                val activate: Boolean = pressed[0]
                pressed[0] = false
                if (activate) {
                    popup.dismiss()
                    action.run()
                }
                return@run true
            }
        })
        rows.addView(row)
    }

    /**
     * Asks about the next card that has no decision for its current signing key. One prompt at a
     * time, only over a laid out grid with window focus (not under a popup or another app), and the
     * next one follows as soon as this one is answered. Nothing is shown until the owner says Show.
     */
    private fun showCardPrompt() {
        if (
            !moduleCards ||
                !tilesReady ||
                promptsPaused ||
                cardPrompt != null ||
                !hasWindowFocus() ||
                isFinishing() ||
                reordering
        )
            return
        if (cards.isEmpty() || !CardFeature.working()) return
        CardFeature.run(
            {
                run {
                    showCardPromptNow()
                    return@run null
                }
            },
            null,
        )
    }

    private fun showCardPromptNow() {
        val card: Cards.Card? = Cards.firstPending(cards)
        if (card == null) return

        val panel: View = getLayoutInflater().inflate(R.layout.dialog_card_prompt, root, false)
        val rtl: Boolean = getResources().getBoolean(R.bool.rtl_menu_bar)
        if (rtl) panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL)
        (panel.findViewById(R.id.title) as TextView).setText(
            getString(R.string.card_prompt_title, card.appLabel)
        )
        (panel.findViewById(R.id.body) as TextView).setText(
            if (card.state === Cards.State.RESIGNED)
                getString(R.string.card_prompt_resigned, card.appLabel)
            else if (card.state === Cards.State.RELABELLED)
                getString(R.string.card_prompt_relabelled, card.appLabel)
            else getString(R.string.card_prompt_body, card.appLabel)
        )
        val names: TextView = panel.findViewById(R.id.names)
        if (Cards.fold(card.label).equals(Cards.fold(card.appLabel))) names.setVisibility(View.GONE)
        else names.setText(getString(R.string.card_prompt_names, card.label, card.appLabel))
        (panel.findViewById(R.id.identity) as TextView).setText(
            getString(R.string.card_prompt_identity, card.pkg, Cards.shortDigest(card.digest))
        )
        val keep: TextView = panel.findViewById(R.id.btnKeep)
        val show: TextView = panel.findViewById(R.id.btnShow)
        if (rtl) {
            val buttons: LinearLayout = keep.getParent() as LinearLayout
            buttons.removeAllViews()
            buttons.addView(show)
            buttons.addView(keep)
            keep.setNextFocusLeftId(R.id.btnShow)
            keep.setNextFocusRightId(R.id.btnKeep)
            show.setNextFocusLeftId(R.id.btnShow)
            show.setNextFocusRightId(R.id.btnKeep)
        }

        val dialog: Dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(panel)
        dialog.setCanceledOnTouchOutside(false)
        val w: Window? = dialog.getWindow()
        if (w != null) {
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setLayout((440 * density).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setDimAmount(0.6f)
        }
        // One decision per prompt: the buttons and Back (cancel) all end here.
        val decided: BooleanArray = booleanArrayOf(false)
        val choose: View.OnClickListener =
            View.OnClickListener { v ->
                run {
                    if (decided[0]) return@run
                    decided[0] = true
                    cardPrompt = null
                    dialog.dismiss()
                    decideCard(card, v.getId() == R.id.btnShow)
                    // guards its own card calls; the tile reload stays outside
                    restoreFocus()
                    // the tiles changed under the prompt; this also chains the next prompt
                }
            }
        keep.setOnClickListener(choose)
        show.setOnClickListener(choose)
        dialog.setOnCancelListener({ d -> choose.onClick(keep) })
        dialog.setOnDismissListener({ d -> run { if (cardPrompt === dialog) cardPrompt = null } })

        // Left and Right move between the two buttons; Up and Down stay put; the ends don't wrap.
        val keys: View.OnKeyListener =
            View.OnKeyListener { v, keyCode, event ->
                run {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return@run false
                    if (
                        keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    )
                        return@run true
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT)
                        return@run v.getId() == (if (rtl) R.id.btnShow else R.id.btnKeep)
                    return@run keyCode == KeyEvent.KEYCODE_DPAD_RIGHT &&
                        v.getId() == (if (rtl) R.id.btnKeep else R.id.btnShow)
                }
            }
        keep.setOnKeyListener(keys)
        show.setOnKeyListener(keys)
        cardPrompt = dialog
        dialog.show()
        keep.requestFocus()
    }

    /** Writes the owner's decision and rebuilds the tiles; focus is left where it is. */
    private fun decideCard(card: Cards.Card, show: Boolean) {
        val saved: Boolean =
            CardFeature.run({ Cards.decide(Cards.storeFile(this), card, show) }, false)
        if (!saved) {
            Toast.makeText(this, R.string.card_not_saved, Toast.LENGTH_SHORT).show()
            promptsPaused = true
        }
        reloadTiles()
    }

    /**
     * Dropdown under the Settings pill (hold OK): every discovered card, its package and key; OK
     * toggles Shown and Hidden.
     */
    private fun showModuleCards() {
        if (cards.isEmpty() || !CardFeature.working()) {
            Toast.makeText(this, R.string.no_module_cards, Toast.LENGTH_SHORT).show()
            return
        }
        CardFeature.run(
            {
                run {
                    showModuleCardsNow()
                    return@run null
                }
            },
            null,
        )
    }

    private fun showModuleCardsNow() {
        val anchor: View = findViewById(R.id.btnSettings)
        val panel: View = getLayoutInflater().inflate(R.layout.popup_cards, root, false)
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL)
        val rows: LinearLayout = panel.findViewById(R.id.rows)
        val popup: PopupWindow = glassPopup(panel, (400 * density).toInt())
        val listed: MutableList<Cards.Card> = ArrayList(cards)
        Collections.sort(listed, Cards::byLabel)
        for (card: Cards.Card in listed) {
            val row: View = getLayoutInflater().inflate(R.layout.item_card_row, rows, false)
            row.setTag(card.pkg)
            (row.findViewById(R.id.title) as TextView).setText(card.label)
            if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
                val heading: LinearLayout =
                    row.findViewById<android.view.View>(R.id.title).getParent() as LinearLayout
                val status: View = row.findViewById(R.id.state)
                heading.removeView(status)
                heading.addView(status, 0)
            }
            val app: TextView = row.findViewById(R.id.app)
            if (Cards.fold(card.label).equals(Cards.fold(card.appLabel)))
                app.setVisibility(View.GONE)
            else app.setText(getString(R.string.card_app_name, card.appLabel))
            (row.findViewById(R.id.pkg) as TextView).setText(card.pkg)
            (row.findViewById(R.id.digest) as TextView).setText(Cards.longDigest(card.digest))
            val pkg: String = card.pkg
            row.setOnClickListener({ v ->
                CardFeature.run(
                    {
                        run {
                            // The list stays open; the decision is for the card as it is now, not
                            // as it was listed.
                            val now: Cards.Card? = cardFor(pkg)
                            if (now == null) return@run null
                            decideCard(now, now.state !== Cards.State.SHOWN)
                            // Every row, not only this one: a toggle can move another card across
                            // the limit of 8.
                            updateCardStates(rows)
                            return@run null
                        }
                    },
                    null,
                )
            })
            rows.addView(row)
        }
        updateCardStates(rows)
        // Scroll inside the panel instead of running off the bottom of a 720p screen.
        panel.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val at: IntArray = IntArray(2)
        anchor.getLocationInWindow(at)
        val room: Int = root.getHeight() - (at[1] + anchor.getHeight()) - (34 * density).toInt()
        popup.setHeight(
            Math.min(panel.getMeasuredHeight(), Math.max(room, (120 * density).toInt()))
        )
        // Hebrew places Settings on the left: align the outer panel inward, like its parent menu.
        dropIn(
            popup,
            panel,
            anchor,
            if (getResources().getBoolean(R.bool.rtl_menu_bar)) Gravity.START else Gravity.END,
        )
        rows.getChildAt(0).requestFocus()
    }

    private fun cardFor(pkg: String): Cards.Card? {
        for (c: Cards.Card in cards) if (c.pkg.equals(pkg)) return c
        return null
    }

    /** Writes the state of every row in the Module cards list from the current card list. */
    private fun updateCardStates(rows: LinearLayout) {
        val drawn: MutableList<Cards.Card> = Cards.shown(cards)
        run {
            var i: Int = 0
            while (i < rows.getChildCount()) {
                val row: View = rows.getChildAt(i)
                val card: Cards.Card? =
                    if (row.getTag() is String) cardFor(row.getTag() as String) else null
                (row.findViewById(R.id.state) as TextView).setText(
                    if (card != null) stateText(card, drawn.contains(card)) else ""
                )
                i++
            }
        }
    }

    /**
     * The row's state: a card the owner set to Shown but which is beyond the eight drawn says so.
     */
    private fun stateText(card: Cards.Card, drawn: Boolean): String {
        when (card.state) {
            Cards.State.SHOWN -> {
                return getString(
                    if (drawn) R.string.card_state_shown else R.string.card_state_over_limit
                )
            }
            Cards.State.HIDDEN -> {
                return getString(R.string.card_state_hidden)
            }
            Cards.State.RESIGNED -> {
                return getString(R.string.card_state_new_key)
            }
            Cards.State.RELABELLED -> {
                return getString(R.string.card_state_new_label)
            }
            else -> {
                return getString(R.string.card_state_new)
            }
        }
    }

    companion object {
        private val LAUNCHER_SETTINGS_REQUEST: Int = 42

        /**
         * Sent by QuickSettingsActivity: open Launcher settings from here so Home rebuilds when
         * they close.
         */
        @JvmField
        internal val ACTION_LAUNCHER_SETTINGS: String = "com.gathin.tvhome.action.LAUNCHER_SETTINGS"

        /**
         * Sent by the "library" action word of app_keys: open the App library over Home (needs
         * app_library).
         */
        @JvmField internal val ACTION_APP_LIBRARY: String = "com.gathin.tvhome.action.APP_LIBRARY"

        /**
         * The system input switcher, forwarded here by InputsRequestActivity while
         * handle_view_inputs is on.
         */
        @JvmField internal val ACTION_VIEW_INPUTS: String = "com.android.tv.action.VIEW_INPUTS"

        /** Tiles per row and dock slots (res/values/config.xml, columns). Set in onCreate. */
        @JvmField internal var COLUMNS: Int = 4

        private val MINUTE_MS: Long = 60_000L

        private val STATS_MS: Long = 10_000L

        /**
         * 2025-01-01. TVs without a clock battery boot at the epoch (08:00 in China) and keep it
         * until network time arrives; the clock, date and greeting stay hidden before then.
         */
        private val TIME_VALID_AFTER_MS: Long = 1_735_689_600_000L

        // Static so they survive the activity being destroyed while another app is open (low-memory
        // TVs,
        // or Developer options → "Don't keep activities"); they only reset when the process dies.
        private var lastFocused: Int = 0

        /** App of the last focused tile, so focus follows it when the app list changes. */
        private var lastFocusedKey: String? = null

        /** The day the petal shower last played, so it greets the first Home of each day only. */
        private var lastPetalShower: LocalDate? = null

        /**
         * Some Home between onResume and onPause, for HomeKeyService's second look after a
         * stock_home_redirect.
         */
        @Volatile @JvmField internal var inFront: Boolean = false

        /** Blue the glass turns while reorder mode is on. */
        private val REORDER_ACCENT: Int = 0xFF6EC1FF.toInt()

        /**
         * One quiet line, e.g. "CPU 8% · Memory 430 MB free · Storage 3.1 GB free". Runs off the
         * main thread.
         */
        @JvmStatic
        private fun appendStat(line: StringBuilder, part: String) {
            if (line.length > 0) line.append("  ·  ")
            line.append(part)
        }

        // -1: need another sample. -2: this source cannot be read (Android 9 hides /proc/stat from
        // apps).
        private val CPU_UNREADABLE: Int = -2

        /**
         * Pure parser for a /proc/stat "cpu ..." line. prev[0]=totalPrev, prev[1]=idlePrev (both -1
         * on first call). Returns {newTotal, newIdle, busyPercent} or null on parse error;
         * busyPercent is -1 when only the first sample has been taken (delta not yet available).
         * Package-visible for unit tests.
         */
        @JvmStatic
        internal fun parseProcStatLine(s: String, totalPrev: Long, idlePrev: Long): LongArray? {
            val t: Array<String> = s.trim().split(Regex("\\s+")).toTypedArray()
            if (t.size < 5) return null
            try {
                val user: Long = java.lang.Long.parseLong(t[1])
                val nice: Long = java.lang.Long.parseLong(t[2])
                val sys: Long = java.lang.Long.parseLong(t[3])
                val idle: Long = java.lang.Long.parseLong(t[4])
                val iowait: Long = if (t.size > 5) java.lang.Long.parseLong(t[5]) else 0
                val irq: Long = if (t.size > 6) java.lang.Long.parseLong(t[6]) else 0
                val soft: Long = if (t.size > 7) java.lang.Long.parseLong(t[7]) else 0
                val total: Long = user + nice + sys + idle + iowait + irq + soft
                val idleAll: Long = idle + iowait
                if (totalPrev < 0) return longArrayOf(total, idleAll, -1)
                val dt: Long = total - totalPrev
                val di: Long = idleAll - idlePrev
                if (dt <= 0) return longArrayOf(total, idleAll, -1)
                val busy: Int = Math.round((dt - di) * 100.0 / dt).toInt()
                return longArrayOf(total, idleAll, (Math.max(0, Math.min(100, busy))).toLong())
            } catch (e: NumberFormatException) {
                return null
            }
        }

        @JvmStatic
        private fun readFirstLine(path: String): String? {
            try {
                java.io.BufferedReader(java.io.FileReader(path)).use { r: java.io.BufferedReader ->
                    return r.readLine()
                }
            } catch (e: IOException) {
                return null
            }
        }

        @JvmStatic
        private fun formatGb(res: Resources, bytes: Long): String {
            if (bytes <= 0) return ""
            val gb: Double = bytes / (1024.0 * 1024 * 1024)
            return if (gb >= 10) res.getString(R.string.storage_gb_whole, gb)
            else res.getString(R.string.storage_gb_decimal, gb)
        }

        private val RACE_RED: Int = 0xFFFF3B2F.toInt()

        @JvmStatic
        private fun setFestiveIcon(pill: TextView, icon: Drawable) {
            // The pills tint their icons to follow focus; the festive ones keep their own colours.
            pill.setCompoundDrawableTintList(null)
            pill.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
        }

        /**
         * Runs {@code action} when the view gains focus, keeping any focus listener it already had.
         */
        @JvmStatic
        private fun addFocusAction(view: View, action: Runnable) {
            val previous: View.OnFocusChangeListener? = view.getOnFocusChangeListener()
            view.setOnFocusChangeListener({ v, focused ->
                run {
                    if (previous != null) previous.onFocusChange(v, focused)
                    if (focused) action.run()
                }
            })
        }

        @JvmStatic
        private fun liftTowardsWhite(argb: Int, amount: Float): Int {
            var r: Int = (argb shr 16) and 0xFF
            var g: Int = (argb shr 8) and 0xFF
            var b: Int = argb and 0xFF
            r += ((255 - r) * amount).toInt()
            g += ((255 - g) * amount).toInt()
            b += ((255 - b) * amount).toInt()
            return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
        }

        /** Open the configured vendor source panel from either Home or the remote key service. */
        @JvmStatic
        internal fun openSourcePanel(
            context: Context,
            service: String,
            action: String,
            extra: String,
        ): Boolean {
            val i: Intent = Intent(action)
            val c: ComponentName? = ComponentName.unflattenFromString(service)
            if (c != null) i.setComponent(c)
            val eq: Int = extra.indexOf('=')
            if (eq > 0) {
                try {
                    i.putExtra(
                        extra.substring(0, eq).trim(),
                        Integer.parseInt(extra.substring(eq + 1).trim()),
                    )
                } catch (ignored: NumberFormatException) {}
            }
            try {
                if (context.getPackageManager().resolveActivity(i, 0) != null) {
                    context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return true
                }
                return context.startService(i) != null
            } catch (e: Exception) {
                Toast.makeText(context, R.string.not_available, Toast.LENGTH_SHORT).show()
                return false
            }
        }

        @JvmStatic
        private fun fold(view: View, folded: MutableList<View>) {
            view.setVisibility(View.GONE)
            folded.add(view)
        }

        /**
         * Hold OK on a tile: a glass menu next to it. Move starts reorder mode with this tile
         * already picked up; Remove from Home takes the shortcut off (only with the app library on,
         * where one press adds it back); App info opens the TV's page for the app, which is what
         * holding OK used to do.
         */
        // ---- hold OK
        // ---------------------------------------------------------------------------------
        // View's own long click misses on some remotes: an IR remote that sends its repeat frames
        // as separate
        // presses, or a Bluetooth one whose repeats land after a tile rebind, never holds one DOWN
        // long enough.
        // So the launcher times the hold itself: OK down on a tile, still down (or still repeating)
        // after
        // HOLD_OK_MS opens the tile menu, and the UP that follows is eaten so it doesn't also open
        // the app.

        private val HOLD_OK_MS: Long = 550

        @JvmStatic
        private fun isOkKey(code: Int): Boolean {
            return code == KeyEvent.KEYCODE_DPAD_CENTER ||
                code == KeyEvent.KEYCODE_ENTER ||
                code == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                code == KeyEvent.KEYCODE_BUTTON_A
        }
    }
}
