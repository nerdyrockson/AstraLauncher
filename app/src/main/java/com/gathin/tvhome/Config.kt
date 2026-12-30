package com.gathin.tvhome

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Resources
import android.graphics.Color
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Arrays
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.function.Supplier
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The launcher's settings: the values in res/values/config.xml, with an optional overlay read from
 * {@code config.json} in the app's external files directory ({@code
 * /sdcard/Android/data/com.gathin.tvhome/files/}). Every key in the JSON is optional and an unknown
 * or badly typed key is ignored, so a theme can change the dock and the look without a rebuild:
 * {@code tools/theme.sh themes/<name>} pushes a theme folder there and restarts Home.
 *
 * Read once in {@link MainActivity#onCreate}; nothing here touches the network.
 */
final internal class Config {

    @JvmField internal val dockApps: MutableList<String>

    /**
     * Grid apps fill the dock slots dock_apps leaves free (config.xml, fill_dock); on by default,
     * false leaves the slots empty.
     */
    @JvmField internal val fillDock: Boolean

    @JvmField internal val hiddenApps: MutableList<String>

    /**
     * Packages pre-seeded into the App library's "added" set (config.xml, library_apps); empty by
     * default.
     */
    @JvmField internal val libraryApps: MutableList<String>

    /**
     * Packages the App library catalogue never offers, even with app_library on (config.xml,
     * library_excluded_apps).
     */
    @JvmField internal val libraryExcludedApps: MutableList<String>

    @JvmField internal val liveTvPackage: String

    @JvmField internal val liveTvAction: String

    @JvmField internal val liveTvInputId: String

    /**
     * Package to the action its tile sends instead of opening the start screen (config.xml,
     * launch_actions).
     */
    @JvmField internal val launchActions: MutableMap<String, String>

    /** Package to the name its tile shows instead of the app's label (config.xml, app_labels). */
    @JvmField internal val appLabels: MutableMap<String, String>

    /**
     * Package to a bundled banner_* drawable its tile shows instead of the app's art (config.xml,
     * app_banners).
     */
    @JvmField internal val appBanners: MutableMap<String, String>

    @JvmField internal val sourcePanelService: String

    @JvmField internal val sourcePanelAction: String

    /**
     * One int extra for the source panel, "name=value" (config.xml source_panel_extra); empty for
     * none.
     */
    @JvmField internal val sourcePanelExtra: String

    /**
     * List Coocaa OS sources from com.skyworth.tv in the Inputs menu (config.xml coocaa_sources).
     */
    @JvmField internal val coocaaSources: Boolean

    @JvmField internal val inputAction: String

    /** Vendor source numbers for passthrough inputs (config.xml or theme input_sources). */
    @JvmField internal val inputSources: MutableList<String>

    /**
     * Scheme an Inputs row's passthrough URI is sent with instead of content:// (config.xml or
     * theme input_uri_scheme).
     */
    @JvmField internal val inputUriScheme: String

    @JvmField internal val columns: Int

    @JvmField internal val animations: Boolean

    @JvmField internal val advancedEffects: Boolean

    @JvmField internal val rowsBelowDock: Int

    @JvmField internal val shamsiDate: Boolean

    /**
     * Lunisolar date under the date (config.json lunar_date), computed for lunarUtcOffset hours
     * east of UTC (-1: by locale).
     */
    @JvmField internal val lunarDate: Boolean

    @JvmField internal val lunarUtcOffset: Int

    /**
     * The date on its own line under the clock instead of beside it (config.xml, date_below_clock).
     */
    @JvmField internal val dateBelowClock: Boolean

    /**
     * The VPN state as its own pill after the network pill, instead of a badge inside it
     * (config.xml, vpn_pill).
     */
    @JvmField internal val vpnPill: Boolean

    /**
     * Language tag the launcher shows itself in instead of the TV's, or "" for the TV's
     * (config.xml, locale).
     */
    @JvmField internal val locale: String

    /** Name after the greeting ("Good morning, Mr. Trịnh"); empty for the greeting alone. */
    @JvmField internal val greetingName: String

    @JvmField internal val moduleCards: Boolean

    /**
     * Calmer motion for weak GPUs (config.xml, reduced_motion): stiff spring, short fades, no
     * replay.
     */
    @JvmField internal val reducedMotion: Boolean

    /** Open the Live TV app on the first Home after the TV starts (config.xml, boot_to_live_tv). */
    @JvmField internal val bootToLiveTv: Boolean

    /** Show the Open on start row in Launcher settings (config.xml, open_on_start_choice). */
    @JvmField internal val openOnStartChoice: Boolean

    /**
     * Seconds the boot's app waits for a validated network; 0 opens it at once
     * (open_on_start_network_wait).
     */
    @JvmField internal val openOnStartNetworkWait: Int

    /**
     * The Open on start app also opens when the screen comes back on (config.xml,
     * open_on_start_on_wake).
     */
    @JvmField internal val openOnStartOnWake: Boolean

    /** The focused dock app's name in large type above the dock (config.xml, dock_title). */
    @JvmField internal val dockTitle: Boolean

    /**
     * The dock as its own row: band, no names, parked low (config.xml dock_row). false: one plain
     * grid.
     */
    @JvmField internal val dockRow: Boolean

    /**
     * Inputs, Wi-Fi and Settings folded into one gear button with a dropdown, like Google TV
     * (config.xml top_menu).
     */
    @JvmField internal val topMenu: Boolean

    /** Direct launcher-settings header action; off by default (launcher_settings_button). */
    @JvmField internal val launcherSettingsButton: Boolean

    /**
     * Names under every tile, dimmed until focused (config.xml always_show_names); the dock band
     * grows for them.
     */
    @JvmField internal val alwaysShowNames: Boolean

    /**
     * Reorder button in the top bar (config.xml reorder_button); the Settings long-press menu
     * offers it either way.
     */
    @JvmField internal val reorderButton: Boolean

    /** Show the Wi-Fi/Ethernet pill in the top bar (config.xml, show_network_pill). */
    @JvmField internal val showNetworkPill: Boolean

    /** Show the Inputs pill when the TV has inputs to list (config.xml, show_inputs_pill). */
    @JvmField internal val showInputsPill: Boolean

    /**
     * Wi-Fi and Settings pills as round icon buttons, Inputs keeps its label (config.xml
     * icon_only_buttons).
     */
    @JvmField internal val iconOnlyButtons: Boolean

    /** The Inputs pill as a round icon button too (config.xml icon_only_inputs). */
    @JvmField internal val iconOnlyInputs: Boolean

    /** With vpn_pill, the VPN pill as a round lock button (config.xml / theme icon_only_vpn). */
    @JvmField internal val iconOnlyVpn: Boolean

    /**
     * Back on the Home screen opens the clock screensaver instead of doing nothing (config.xml /
     * theme back_opens_clock).
     */
    @JvmField internal val backOpensClock: Boolean

    /**
     * The ambient glow takes a new app's colour in one frame instead of dipping and fading
     * (config.xml / theme glow_snap).
     */
    @JvmField internal val glowSnap: Boolean

    /**
     * The remote's Settings button clears the TV Settings task before opening it (config.xml /
     * theme settings_key_clear_task).
     */
    @JvmField internal val settingsKeyClearTask: Boolean

    /**
     * Restart row opens TV Settings About page instead of GLOBAL_ACTION_POWER_DIALOG
     * (power_menu_via_settings).
     */
    @JvmField internal val powerMenuViaSettings: Boolean

    /**
     * App library as a round button in the top bar (config.xml library_button); needs app_library.
     */
    @JvmField internal val libraryButton: Boolean

    /**
     * The App library pill after the last Home row; false hides it while libraryButton is on
     * (show_library_pill).
     */
    @JvmField internal val showLibraryPill: Boolean

    /**
     * With icon_only_buttons, the Wi-Fi pill keeps the network name up to this width in dp (0: icon
     * only).
     */
    @JvmField internal val wifiLabelWidth: Int

    /** Decode wallpapers in 32-bit colour instead of RGB_565 (config.xml wallpaper_true_color). */
    @JvmField internal val wallpaperTrueColor: Boolean

    /**
     * The focused tile and the glass highlight swing past their target before settling (config.xml,
     * focus_overshoot).
     */
    @JvmField internal val focusOvershoot: Boolean

    @JvmField internal val vpnApp: String

    @JvmField internal val showHomeSettingsShortcut: Boolean

    /**
     * One line under the clock: CPU, free memory, free storage. Off unless config or a theme turns
     * it on.
     */
    @JvmField internal val showStats: Boolean

    /**
     * game_day: the package of an add-on that publishes each team's next game (GameDay); empty =
     * off.
     */
    @JvmField internal val gameDay: String

    /** App library pill after the last Home row (config.xml app_library). */
    @JvmField internal val appLibrary: Boolean

    /** OK directly toggles Home membership in the library (app_library_selection). */
    @JvmField internal val appLibrarySelection: Boolean

    /** OK opens every app in the library; Add to Home stays in the hold menu (library_ok_opens). */
    @JvmField internal val libraryOkOpens: Boolean

    /**
     * Icon on a card tinted from that icon, instead of the app's banner (config.xml uniform_tiles).
     */
    @JvmField internal val uniformTiles: Boolean

    /** Background colour behind everything, #RRGGBB; black unless a theme says otherwise. */
    @JvmField internal val backgroundColor: Int

    /** Time-of-day backdrop, 0 to 100 (config.xml, sky_intensity); 0 keeps the plain background. */
    @JvmField internal val skyIntensity: Int

    /**
     * Remote keycodes that open Settings through HomeKeyService (config.xml,
     * settings_key_keycodes).
     */
    @JvmField internal val settingsKeycodes: IntArray

    /**
     * Extra keycodes that open the input switcher in InputKeyService (config.xml
     * input_key_keycodes).
     */
    @JvmField internal val inputKeycodes: IntArray

    /**
     * Remote buttons that open an app, "keycode:package" or "KEYCODE_NAME:package" (config.xml
     * app_keys).
     */
    @JvmField internal val appKeys: MutableList<String>

    /**
     * Whether the key services request key filtering (config.xml or theme key_filter); false keeps
     * key auto-repeat working on firmware whose AccessibilityInputFilter drops repeats (TCL Android
     * 12).
     */
    @JvmField internal val keyFilter: Boolean

    /**
     * With keyFilter on, the key services stop filtering while a game controller is connected
     * (gamepad_passthrough).
     */
    @JvmField internal val gamepadPassthrough: Boolean

    /**
     * With keyFilter on, the key services swallow Volume Up/Down and repeat a held one themselves
     * (consume_volume_keys).
     */
    @JvmField internal val consumeVolumeKeys: Boolean

    /**
     * With keyFilter on, a volume change stops the key services filtering for a few seconds
     * (volume_pauses_filter).
     */
    @JvmField internal val volumePausesFilter: Boolean

    /**
     * Channel Up/Down do nothing while Home is in front, instead of opening the TV's Live TV app.
     */
    @JvmField internal val homeIgnoreChannelKeys: Boolean

    /**
     * Stock launcher whose home screen is sent back here if the firmware revives it (config.xml
     * stock_home_redirect).
     */
    @JvmField internal val stockHomeRedirect: String

    /**
     * A Live TV window the firmware opens by itself at power-on is sent back to Home
     * (power_on_home).
     */
    @JvmField internal val powerOnHome: Boolean

    /**
     * Wait for external/adopted USB storage to mount before the first tile build (wait_storage).
     */
    @JvmField internal val waitStorage: Boolean

    /**
     * Every Home press opens this launcher, a held one too, instead of Android's long-press action
     * (home_long_press_home).
     */
    @JvmField internal val homeLongPressHome: Boolean

    /**
     * Home at every power-on, whatever the firmware put in front: an input, Live TV or an app
     * (power_on_home_always).
     */
    @JvmField internal val powerOnHomeAlways: Boolean

    /**
     * The Inputs menu lists only inputs reporting connected; the rest fold behind a More inputs row
     * (config.xml / theme inputs_connected_only).
     */
    @JvmField internal val inputsConnectedOnly: Boolean

    /**
     * Only CEC device rows in the Inputs menu show a connection state, never a bare HDMI port
     * (config.xml / theme inputs_cec_state_only).
     */
    @JvmField internal val inputsCecStateOnly: Boolean

    /**
     * "12", "24" or "system" (theme clock_format, or Launcher settings' Clock row); see
     * ClockFormat.
     */
    @JvmField internal val clockFormat: String

    /**
     * The Settings button opens the quick settings panel instead of the TV's Settings
     * (settings_key_panel).
     */
    @JvmField internal val settingsKeyPanel: Boolean

    /** The on-screen Settings button opens the quick settings panel too (settings_button_panel). */
    @JvmField internal val settingsButtonPanel: Boolean

    /**
     * Home puts the remote's accessibility helpers back after a force stop (restore_key_services;
     * ServiceRepair).
     */
    @JvmField internal val restoreKeyServices: Boolean

    /** Whether themes may show a wallpaper (config.json, wallpaper). */
    @JvmField internal val wallpaperEnabled: Boolean

    /** Full-screen picture behind the launcher, or null for the plain colour. */
    @JvmField internal val wallpaper: File?

    /** Rotating theme images, or the single wallpaper when no collection is configured. */
    @JvmField internal val wallpapers: MutableList<File>

    @JvmField internal val wallpaperRotationMinutes: Int

    @JvmField internal val wallpaperDim: Int

    /**
     * The dock band's opacity in percent (config.json dock_opacity, 30-100): below 100 the
     * wallpaper shows through.
     */
    @JvmField internal val dockOpacity: Int

    /**
     * Playback order for a wallpaper collection: {@code sequential} or {@code shuffle}. Missing or
     * invalid values keep the historical shuffle so existing themes rotate exactly as before.
     */
    @JvmField internal val wallpaperOrder: String

    /** Whether the overlay file was present and parsed. */
    @JvmField internal val overlayApplied: Boolean

    /**
     * Festive skin from a theme (festival, festival_until, greeting, accent_color); {@link
     * Festival#NONE} if none.
     */
    @JvmField internal val festival: Festival

    /**
     * F1 weekends from a theme's race_calendar (see RaceWeekend); empty when the theme has none.
     */
    @JvmField internal val raceCalendar: MutableList<RaceWeekend.Race>

    /**
     * Cinematic top shelf (config.xml, cinematic_home): the focused dock app's artwork behind a
     * larger shelf.
     */
    @JvmField internal val cinematicHome: Boolean

    /**
     * The glow in the focused app's colour behind the dock (config.xml, ambient_glow); false keeps
     * the background plain.
     */
    @JvmField internal val ambientGlow: Boolean

    /**
     * The focus highlight in the focused app's colour on every tile (config.xml, app_glow), as
     * cinematic_home does for the dock.
     */
    @JvmField internal val appGlow: Boolean

    /**
     * The rows fade out under the clock instead of being cut off (config.xml, fade_rows); TopFade.
     */
    @JvmField internal val fadeRows: Boolean

    /**
     * Minutes Home may sit untouched before the clock screensaver (config.xml,
     * home_idle_clock_minutes); 0 is off.
     */
    @JvmField internal val homeIdleClockMinutes: Int

    /**
     * The dock band as light frosted glass like the pills (config.xml, dock_glass); false keeps the
     * solid band.
     */
    @JvmField internal val dockGlass: Boolean

    /**
     * The dock band's padding equals the gap between its tiles (config.xml, dock_even_padding);
     * false keeps the fixed padding.
     */
    @JvmField internal val dockEvenPadding: Boolean

    /**
     * The dock band and its edge draw (dock_band); false leaves the tiles floating on the
     * wallpaper.
     */
    @JvmField internal val dockBand: Boolean

    /**
     * The dock position dots under the cinematic shelf's name (config.xml, cinematic_dots); false
     * leaves them out.
     */
    @JvmField internal val cinematicDots: Boolean

    /**
     * The cinematic shelf keeps the white focus highlight instead of the app's colour (config.xml,
     * cinematic_white_focus).
     */
    @JvmField internal val cinematicWhiteFocus: Boolean

    /**
     * The Wi-Fi pill's icon green while the TV is online (config.xml, wifi_status_color); false
     * keeps it white.
     */
    @JvmField internal val wifiStatusColor: Boolean

    /**
     * Opacity of the app's artwork behind the cinematic shelf, 0 to 100 (config.xml,
     * cinematic_art); 50 as before.
     */
    @JvmField internal val cinematicArt: Int

    /**
     * Strength of the cinematic shelf's dark scrim, 0 to 100 percent (config.xml, cinematic_scrim);
     * 100 as before.
     */
    @JvmField internal val cinematicScrim: Int

    /**
     * A rotating collection's groups by time of day, as file names (config.xml, wallpaper_moods);
     * empty rotates through all of it.
     */
    @JvmField internal val wallpaperMoods: MutableMap<String, MutableSet<String>>

    /**
     * Shape of the glow behind the focused app (config.xml, glow_style): {@link #GLOW_RADIAL} or
     * {@link #GLOW_HORIZON}.
     */
    @JvmField internal val glowStyle: String

    /**
     * The focus highlight's look (config.xml, glass_style): {@link #GLASS_DEFAULT},
     * {@link #GLASS_RIM} or {@link #GLASS_HALO}.
     */
    @JvmField internal val glassStyle: String

    /**
     * Show each rotating wallpaper's name from wallpapers/captions.txt (config.xml / theme
     * wallpaper_captions).
     */
    @JvmField internal val wallpaperCaptions: Boolean

    /** Answer VIEW_INPUTS with the Inputs menu (handle_view_inputs); see InputsRequestActivity. */
    @JvmField internal val handleViewInputs: Boolean

    /**
     * Hold OK on a tile opens a menu (Move, Remove from Home, App info) instead of App info
     * (config.xml / theme tile_menu).
     */
    @JvmField internal val tileMenu: Boolean

    /**
     * With wifi_status_color, the icon orange while connected without internet (a captive portal)
     * and red while offline (config.xml, wifi_status_warnings).
     */
    @JvmField internal val wifiStatusWarnings: Boolean

    /**
     * Apps shown as round logo buttons in the top bar, left of the network pill, and no longer as
     * tiles (config.xml, top_bar_apps).
     */
    @JvmField internal val topBarApps: MutableList<String>

    /** The greeting above the clock (Good evening); false hides it (config.xml, show_greeting). */
    @JvmField internal val showGreeting: Boolean

    /**
     * The date and the line between it and the clock in the clock's full white instead of dimmed
     * (config.xml, header_white).
     */
    @JvmField internal val headerWhite: Boolean

    /**
     * The clock screensaver over Home's wallpaper instead of the black glow (config.xml,
     * clock_wallpaper).
     */
    @JvmField internal val clockWallpaper: Boolean

    /**
     * How dark the clock screensaver's wallpaper is, 0 to 90 % (config.xml, clock_wallpaper_dim).
     */
    @JvmField internal val clockWallpaperDim: Int

    /**
     * The clock screensaver's coloured glow; false leaves the clock on plain black, e.g. for an
     * OLED (config.xml, clock_glow).
     */
    @JvmField internal val clockGlow: Boolean

    /**
     * Every app in the dock's row, which scrolls sideways, and no grid below it (config.xml,
     * single_row); needs dock_row.
     */
    @JvmField internal val singleRow: Boolean

    /**
     * With single_row, the band runs behind every app in the row, not only the dock apps
     * (config.xml, dock_band_all).
     */
    @JvmField internal val dockBandAll: Boolean

    private constructor(
        dockApps: MutableList<String>,
        fillDock: Boolean,
        hiddenApps: MutableList<String>,
        libraryApps: MutableList<String>,
        libraryExcludedApps: MutableList<String>,
        liveTvPackage: String,
        liveTvAction: String,
        liveTvInputId: String,
        launchActions: MutableMap<String, String>,
        appLabels: MutableMap<String, String>,
        appBanners: MutableMap<String, String>,
        sourcePanelService: String,
        sourcePanelAction: String,
        sourcePanelExtra: String,
        coocaaSources: Boolean,
        inputAction: String,
        inputSources: MutableList<String>,
        inputUriScheme: String,
        columns: Int,
        rowsBelowDock: Int,
        animations: Boolean,
        advancedEffects: Boolean,
        shamsiDate: Boolean,
        greetingName: String,
        moduleCards: Boolean,
        reducedMotion: Boolean,
        bootToLiveTv: Boolean,
        openOnStartChoice: Boolean,
        dockTitle: Boolean,
        dockRow: Boolean,
        topMenu: Boolean,
        launcherSettingsButton: Boolean,
        reorderButton: Boolean,
        showNetworkPill: Boolean,
        showInputsPill: Boolean,
        iconOnlyButtons: Boolean,
        iconOnlyInputs: Boolean,
        libraryButton: Boolean,
        showLibraryPill: Boolean,
        wifiLabelWidth: Int,
        alwaysShowNames: Boolean,
        wallpaperTrueColor: Boolean,
        focusOvershoot: Boolean,
        vpnApp: String,
        showHomeSettingsShortcut: Boolean,
        showStats: Boolean,
        gameDay: String,
        appLibrary: Boolean,
        appLibrarySelection: Boolean,
        libraryOkOpens: Boolean,
        uniformTiles: Boolean,
        backgroundColor: Int,
        skyIntensity: Int,
        settingsKeycodes: IntArray,
        settingsKeyPanel: Boolean,
        restoreKeyServices: Boolean,
        wallpaperEnabled: Boolean,
        wallpaper: File?,
        wallpapers: MutableList<File>,
        wallpaperRotationMinutes: Int,
        wallpaperDim: Int,
        dockOpacity: Int,
        wallpaperOrder: String,
        overlayApplied: Boolean,
        festival: Festival,
        inputKeycodes: IntArray,
        appKeys: MutableList<String>,
        stockHomeRedirect: String,
        raceCalendar: MutableList<RaceWeekend.Race>,
        cinematicHome: Boolean,
        ambientGlow: Boolean,
        appGlow: Boolean,
        fadeRows: Boolean,
        homeIdleClockMinutes: Int,
        keyFilter: Boolean,
        dockGlass: Boolean,
        glowStyle: String,
        wallpaperCaptions: Boolean,
        handleViewInputs: Boolean,
        tileMenu: Boolean,
        dockEvenPadding: Boolean,
        dockBand: Boolean,
        cinematicDots: Boolean,
        cinematicWhiteFocus: Boolean,
        wifiStatusColor: Boolean,
        cinematicScrim: Int,
        cinematicArt: Int,
        wallpaperMoods: MutableMap<String, MutableSet<String>>,
        gamepadPassthrough: Boolean,
        consumeVolumeKeys: Boolean,
        volumePausesFilter: Boolean,
        homeIgnoreChannelKeys: Boolean,
        powerOnHome: Boolean,
        waitStorage: Boolean,
        homeLongPressHome: Boolean,
        wifiStatusWarnings: Boolean,
        topBarApps: MutableList<String>,
        showGreeting: Boolean,
        headerWhite: Boolean,
        clockWallpaper: Boolean,
        clockWallpaperDim: Int,
        clockGlow: Boolean,
        glassStyle: String,
        singleRow: Boolean,
        dockBandAll: Boolean,
        lunarDate: Boolean,
        lunarUtcOffset: Int,
        dateBelowClock: Boolean,
        vpnPill: Boolean,
        locale: String,
        powerOnHomeAlways: Boolean,
        inputsConnectedOnly: Boolean,
        inputsCecStateOnly: Boolean,
        openOnStartNetworkWait: Int,
        openOnStartOnWake: Boolean,
        iconOnlyVpn: Boolean,
        clockFormat: String,
        backOpensClock: Boolean,
        glowSnap: Boolean,
        settingsKeyClearTask: Boolean,
        powerMenuViaSettings: Boolean,
        settingsButtonPanel: Boolean,
    ) {
        this.handleViewInputs = handleViewInputs
        this.tileMenu = tileMenu
        this.inputKeycodes = inputKeycodes
        this.appKeys = Collections.unmodifiableList(appKeys)
        this.keyFilter = keyFilter
        this.stockHomeRedirect = stockHomeRedirect
        this.dockApps = Collections.unmodifiableList(dockApps)
        this.fillDock = fillDock
        this.hiddenApps = Collections.unmodifiableList(hiddenApps)
        this.libraryApps = Collections.unmodifiableList(libraryApps)
        this.libraryExcludedApps = Collections.unmodifiableList(libraryExcludedApps)
        this.liveTvPackage = liveTvPackage
        this.liveTvAction = liveTvAction
        this.liveTvInputId = liveTvInputId
        this.launchActions = Collections.unmodifiableMap(launchActions)
        this.appLabels = Collections.unmodifiableMap(appLabels)
        this.appBanners = Collections.unmodifiableMap(appBanners)
        this.sourcePanelService = sourcePanelService
        this.sourcePanelAction = sourcePanelAction
        this.sourcePanelExtra = sourcePanelExtra
        this.coocaaSources = coocaaSources
        this.inputAction = inputAction
        this.inputSources = Collections.unmodifiableList(inputSources)
        this.inputUriScheme = inputUriScheme
        this.columns = columns
        this.rowsBelowDock = rowsBelowDock
        this.animations = animations
        this.advancedEffects = advancedEffects
        this.shamsiDate = shamsiDate
        this.lunarDate = lunarDate
        this.lunarUtcOffset = lunarUtcOffset
        this.dateBelowClock = dateBelowClock
        this.vpnPill = vpnPill
        this.locale = locale
        this.greetingName = greetingName
        this.moduleCards = moduleCards
        this.reducedMotion = reducedMotion
        this.bootToLiveTv = bootToLiveTv
        this.openOnStartChoice = openOnStartChoice
        this.dockTitle = dockTitle
        this.dockRow = dockRow
        this.topMenu = topMenu
        this.launcherSettingsButton = launcherSettingsButton
        this.reorderButton = reorderButton
        this.showNetworkPill = showNetworkPill
        this.showInputsPill = showInputsPill
        this.iconOnlyButtons = iconOnlyButtons
        this.iconOnlyInputs = iconOnlyInputs
        this.iconOnlyVpn = iconOnlyVpn
        this.backOpensClock = backOpensClock
        this.glowSnap = glowSnap
        this.settingsKeyClearTask = settingsKeyClearTask
        this.powerMenuViaSettings = powerMenuViaSettings
        this.libraryButton = libraryButton
        this.showLibraryPill = showLibraryPill
        this.wifiLabelWidth = wifiLabelWidth
        this.alwaysShowNames = alwaysShowNames
        this.wallpaperTrueColor = wallpaperTrueColor
        this.focusOvershoot = focusOvershoot
        this.vpnApp = vpnApp
        this.showHomeSettingsShortcut = showHomeSettingsShortcut
        this.showStats = showStats
        this.gameDay = gameDay
        this.appLibrary = appLibrary
        this.appLibrarySelection = appLibrarySelection
        this.libraryOkOpens = libraryOkOpens
        this.uniformTiles = uniformTiles
        this.backgroundColor = backgroundColor
        this.skyIntensity = skyIntensity
        this.settingsKeycodes = settingsKeycodes
        this.settingsKeyPanel = settingsKeyPanel
        this.settingsButtonPanel = settingsButtonPanel
        this.restoreKeyServices = restoreKeyServices
        this.wallpaperEnabled = wallpaperEnabled
        this.wallpaper = wallpaper
        this.wallpapers = Collections.unmodifiableList(wallpapers)
        this.wallpaperRotationMinutes = wallpaperRotationMinutes
        this.wallpaperDim = wallpaperDim
        this.dockOpacity = dockOpacity
        this.wallpaperOrder = wallpaperOrder
        this.overlayApplied = overlayApplied
        this.festival = festival
        this.raceCalendar = Collections.unmodifiableList(raceCalendar)
        this.cinematicHome = cinematicHome
        this.ambientGlow = ambientGlow
        this.appGlow = appGlow
        this.fadeRows = fadeRows
        this.homeIdleClockMinutes = homeIdleClockMinutes
        this.dockGlass = dockGlass
        this.dockEvenPadding = dockEvenPadding
        this.dockBand = dockBand
        this.cinematicDots = cinematicDots
        this.cinematicWhiteFocus = cinematicWhiteFocus
        this.wifiStatusColor = wifiStatusColor
        this.cinematicArt = cinematicArt
        this.cinematicScrim = cinematicScrim
        this.wallpaperMoods = wallpaperMoods
        this.gamepadPassthrough = gamepadPassthrough
        this.consumeVolumeKeys = consumeVolumeKeys
        this.volumePausesFilter = volumePausesFilter
        this.homeIgnoreChannelKeys = homeIgnoreChannelKeys
        this.powerOnHome = powerOnHome
        this.waitStorage = waitStorage
        this.homeLongPressHome = homeLongPressHome
        this.powerOnHomeAlways = powerOnHomeAlways
        this.inputsConnectedOnly = inputsConnectedOnly
        this.inputsCecStateOnly = inputsCecStateOnly
        this.openOnStartNetworkWait = openOnStartNetworkWait
        this.openOnStartOnWake = openOnStartOnWake
        this.clockFormat = clockFormat
        this.wifiStatusWarnings = wifiStatusWarnings
        this.topBarApps = Collections.unmodifiableList(topBarApps)
        this.showGreeting = showGreeting
        this.headerWhite = headerWhite
        this.clockWallpaper = clockWallpaper
        this.clockWallpaperDim = clockWallpaperDim
        this.clockGlow = clockGlow
        this.singleRow = singleRow
        this.dockBandAll = dockBandAll
        this.glowStyle = glowStyle(glowStyle)
        this.wallpaperCaptions = wallpaperCaptions
        this.glassStyle = glassStyle(glassStyle)
    }

    /**
     * Reads and parses the overlay; any problem means "no overlay", never a crash on the home
     * screen.
     */
    companion object {
        private val TAG: String = "TvHome.Config"

        @JvmField internal val FILE_NAME: String = "config.json"

        @JvmField internal val WALLPAPER_NAME: String = "wallpaper.jpg"

        @JvmField internal val SETTINGS_NAME: String = "launcher_settings"

        @JvmField internal val ROWS_BELOW_DOCK_KEY: String = "rows_below_dock"

        @JvmField internal val WALLPAPER_CHOICE_KEY: String = "wallpaper_choice"

        @JvmField internal val DOCK_OPACITY_KEY: String = "dock_opacity"

        @JvmField internal val CLOCK_FORMAT_KEY: String = "clock_format"

        /**
         * Counts the changes made in Launcher settings. Home remembers the count it was built with
         * and rebuilds on resume when it differs, however the settings were left (see
         * MainActivity#onResume).
         */
        @JvmField internal val SETTINGS_REVISION_KEY: String = "settings_revision"

        /**
         * True when Launcher settings changed something since Home was built at revision {@code
         * seen}.
         */
        @JvmStatic
        internal fun settingsChanged(seen: Long, current: Long): Boolean {
            return seen != current
        }

        private val THEME_REVISION_NAME: String = "theme_revision"

        private val THEME_SIGNATURE_KEY: String = "theme_signature"

        @JvmField internal val GLOW_RADIAL: String = "radial"
        @JvmField internal val GLOW_HORIZON: String = "horizon"

        @JvmField internal val GLASS_DEFAULT: String = "glass"
        @JvmField internal val GLASS_RIM: String = "rim"
        @JvmField internal val GLASS_HALO: String = "halo"

        /** A known glow_style, or radial (the default) for anything else. */
        @JvmStatic
        internal fun glowStyle(value: String?): String {
            return if (value != null && GLOW_HORIZON.equals(value.trim(), true)) GLOW_HORIZON
            else GLOW_RADIAL
        }

        /** A known glass_style, or glass (the default) for anything else. */
        @JvmStatic
        internal fun glassStyle(value: String?): String {
            if (value == null) return GLASS_DEFAULT
            val v: String = value.trim()
            if (GLASS_RIM.equals(v, ignoreCase = true)) return GLASS_RIM
            return if (GLASS_HALO.equals(v, ignoreCase = true)) GLASS_HALO else GLASS_DEFAULT
        }

        /** The folder the theme tools push into; null when external storage is unavailable. */
        @JvmStatic
        internal fun dir(ctx: Context): File {
            return dir(
                File(
                    Environment.getExternalStorageDirectory(),
                    "Android/data/" + ctx.getPackageName() + "/files",
                ),
                { ctx.getExternalFilesDir(null) },
            ) ?: ctx.filesDir
        }

        /**
         * The primary folder once it exists, else the framework's answer. getExternalFilesDir()
         * also creates the folder on every mounted volume, and a read-only NTFS USB drive stalled
         * that for about 48 s at every cold start (TCL G10, #4868); it still runs on the first
         * start after an install, and while storage is not mounted yet.
         */
        @JvmStatic
        internal fun dir(primary: File, fallback: Supplier<File?>): File? {
            return if (primary.isDirectory()) primary else fallback.get()
        }

        @JvmStatic
        internal fun load(ctx: Context): Config {
            val res: Resources = ctx.getResources()
            var dock: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.dock_apps)))
            var fillDock: Boolean = res.getBoolean(R.bool.fill_dock)
            var hidden: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.hidden_apps)))
            var libraryApps: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.library_apps)))
            var libraryExcludedApps: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.library_excluded_apps)))
            var liveTv: String = res.getString(R.string.live_tv_package).trim()
            var liveTvAction: String = res.getString(R.string.live_tv_action).trim()
            var liveTvInputId: String = res.getString(R.string.live_tv_input_id).trim()
            var launchActions: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.launch_actions)))
            var appLabels: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.app_labels)))
            var appBanners: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.app_banners)))
            var panelService: String = res.getString(R.string.source_panel_service).trim()
            var panelAction: String = res.getString(R.string.source_panel_action).trim()
            var panelExtra: String = res.getString(R.string.source_panel_extra).trim()
            var coocaaSources: Boolean = res.getBoolean(R.bool.coocaa_sources)
            var inputAction: String = res.getString(R.string.input_action).trim()
            var inputSources: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.input_sources)))
            var inputUriScheme: String = res.getString(R.string.input_uri_scheme).trim()
            var columns: Int = res.getInteger(R.integer.columns)
            var rowsBelow: Int = res.getInteger(R.integer.rows_below_dock)
            var animations: Boolean = res.getBoolean(R.bool.animations)
            var advancedEffects: Boolean = res.getBoolean(R.bool.advanced_effects)
            var shamsi: Boolean = res.getBoolean(R.bool.shamsi_date)
            var lunar: Boolean = res.getBoolean(R.bool.lunar_date)
            var lunarOffset: Int = -1
            var greetingName: String = res.getString(R.string.greeting_name).trim()
            var moduleCards: Boolean = res.getBoolean(R.bool.module_cards)
            var reducedMotion: Boolean = res.getBoolean(R.bool.reduced_motion)
            var bootToLiveTv: Boolean = res.getBoolean(R.bool.boot_to_live_tv)
            var openOnStartChoice: Boolean = res.getBoolean(R.bool.open_on_start_choice)
            var openOnStartNetworkWait: Int = res.getInteger(R.integer.open_on_start_network_wait)
            var openOnStartOnWake: Boolean = res.getBoolean(R.bool.open_on_start_on_wake)
            var dockTitle: Boolean = res.getBoolean(R.bool.dock_title)
            var dockRow: Boolean = res.getBoolean(R.bool.dock_row)
            var topMenu: Boolean = res.getBoolean(R.bool.top_menu)
            var launcherSettingsButton: Boolean = res.getBoolean(R.bool.launcher_settings_button)
            var reorderButton: Boolean = res.getBoolean(R.bool.reorder_button)
            var showNetworkPill: Boolean = res.getBoolean(R.bool.show_network_pill)
            var showInputsPill: Boolean = res.getBoolean(R.bool.show_inputs_pill)
            var iconOnlyButtons: Boolean = res.getBoolean(R.bool.icon_only_buttons)
            var iconOnlyInputs: Boolean = res.getBoolean(R.bool.icon_only_inputs)
            var iconOnlyVpn: Boolean = res.getBoolean(R.bool.icon_only_vpn)
            var backOpensClock: Boolean = res.getBoolean(R.bool.back_opens_clock)
            var glowSnap: Boolean = res.getBoolean(R.bool.glow_snap)
            var settingsKeyClearTask: Boolean = res.getBoolean(R.bool.settings_key_clear_task)
            var powerMenuViaSettings: Boolean = res.getBoolean(R.bool.power_menu_via_settings)
            var libraryButton: Boolean = res.getBoolean(R.bool.library_button)
            var showLibraryPill: Boolean = res.getBoolean(R.bool.show_library_pill)
            var wifiLabelWidth: Int = res.getInteger(R.integer.wifi_label_width)
            var alwaysShowNames: Boolean = res.getBoolean(R.bool.always_show_names)
            var wallpaperTrueColor: Boolean = res.getBoolean(R.bool.wallpaper_true_color)
            var focusOvershoot: Boolean = res.getBoolean(R.bool.focus_overshoot)
            var wallpaperCaptions: Boolean = res.getBoolean(R.bool.wallpaper_captions)
            var tileMenu: Boolean = res.getBoolean(R.bool.tile_menu)
            var vpn: String = res.getString(R.string.vpn_app).trim()
            var homeSettings: Boolean = res.getBoolean(R.bool.show_home_settings_shortcut)
            var showStats: Boolean = res.getBoolean(R.bool.show_stats)
            var gameDay: String = res.getString(R.string.game_day).trim()
            var library: Boolean = res.getBoolean(R.bool.app_library)
            var librarySelection: Boolean = res.getBoolean(R.bool.app_library_selection)
            var libraryOkOpens: Boolean = res.getBoolean(R.bool.library_ok_opens)
            var uniformTiles: Boolean = res.getBoolean(R.bool.uniform_tiles)
            var background: Int = 0xFF000000.toInt()
            var skyIntensity: Int = res.getInteger(R.integer.sky_intensity)
            var settingsKeycodes: IntArray = res.getIntArray(R.array.settings_key_keycodes)
            var settingsKeyPanel: Boolean = res.getBoolean(R.bool.settings_key_panel)
            var settingsButtonPanel: Boolean = res.getBoolean(R.bool.settings_button_panel)
            var restoreKeyServices: Boolean = res.getBoolean(R.bool.restore_key_services)
            var inputKeycodes: IntArray = res.getIntArray(R.array.input_key_keycodes)
            var handleViewInputs: Boolean = res.getBoolean(R.bool.handle_view_inputs)
            var appKeys: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.app_keys)))
            var stockHomeRedirect: String = res.getString(R.string.stock_home_redirect).trim()
            var cinematic: Boolean = res.getBoolean(R.bool.cinematic_home)
            var ambientGlow: Boolean = res.getBoolean(R.bool.ambient_glow)
            var appGlow: Boolean = res.getBoolean(R.bool.app_glow)
            var fadeRows: Boolean = res.getBoolean(R.bool.fade_rows)
            var idleClockMinutes: Int = res.getInteger(R.integer.home_idle_clock_minutes)
            var keyFilter: Boolean = res.getBoolean(R.bool.key_filter)
            var gamepadPassthrough: Boolean = res.getBoolean(R.bool.gamepad_passthrough)
            var consumeVolumeKeys: Boolean = res.getBoolean(R.bool.consume_volume_keys)
            var volumePausesFilter: Boolean = res.getBoolean(R.bool.volume_pauses_filter)
            var homeIgnoreChannelKeys: Boolean = res.getBoolean(R.bool.home_ignore_channel_keys)
            var powerOnHome: Boolean = res.getBoolean(R.bool.power_on_home)
            var waitStorage: Boolean = res.getBoolean(R.bool.wait_storage)
            var homeLongPressHome: Boolean = res.getBoolean(R.bool.home_long_press_home)
            var powerOnHomeAlways: Boolean = res.getBoolean(R.bool.power_on_home_always)
            var inputsConnectedOnly: Boolean = res.getBoolean(R.bool.inputs_connected_only)
            var inputsCecStateOnly: Boolean = res.getBoolean(R.bool.inputs_cec_state_only)
            var clockFormat: String = res.getString(R.string.clock_format)
            var dockGlass: Boolean = res.getBoolean(R.bool.dock_glass)
            var dockEvenPadding: Boolean = res.getBoolean(R.bool.dock_even_padding)
            var dockBand: Boolean = res.getBoolean(R.bool.dock_band)
            var cinematicDots: Boolean = res.getBoolean(R.bool.cinematic_dots)
            var cinematicWhiteFocus: Boolean = res.getBoolean(R.bool.cinematic_white_focus)
            var wifiStatusColor: Boolean = res.getBoolean(R.bool.wifi_status_color)
            var cinematicArt: Int = res.getInteger(R.integer.cinematic_art)
            var cinematicScrim: Int = res.getInteger(R.integer.cinematic_scrim)
            var wallpaperMoods: MutableMap<String, MutableSet<String>> =
                moods(res.getString(R.string.wallpaper_moods))
            var glowStyle: String = res.getString(R.string.glow_style)
            var wifiStatusWarnings: Boolean = res.getBoolean(R.bool.wifi_status_warnings)
            var dateBelowClock: Boolean = res.getBoolean(R.bool.date_below_clock)
            var vpnPill: Boolean = res.getBoolean(R.bool.vpn_pill)
            var locale: String = res.getString(R.string.locale).trim()
            var topBarApps: MutableList<String> =
                ArrayList(Arrays.asList(*res.getStringArray(R.array.top_bar_apps)))
            var showGreeting: Boolean = res.getBoolean(R.bool.show_greeting)
            var headerWhite: Boolean = res.getBoolean(R.bool.header_white)
            var clockWallpaper: Boolean = res.getBoolean(R.bool.clock_wallpaper)
            var clockWallpaperDim: Int = res.getInteger(R.integer.clock_wallpaper_dim)
            var clockGlow: Boolean = res.getBoolean(R.bool.clock_glow)
            var glassStyle: String = res.getString(R.string.glass_style)
            var singleRow: Boolean = res.getBoolean(R.bool.single_row)
            var dockBandAll: Boolean = res.getBoolean(R.bool.dock_band_all)
            var applied: Boolean = false

            val dir: File = dir(ctx)
            val file: File? = if (dir != null) File(dir, FILE_NAME) else null
            val mounted: Boolean =
                Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())
            val json: JSONObject? = readOverlay(ctx, file, mounted)
            if (json != null) {
                applied = true
                dock = stringList(json, "dock_apps", dock)
                fillDock = bool(json, "fill_dock", fillDock)
                hidden = stringList(json, "hidden_apps", hidden)
                libraryApps = stringList(json, "library_apps", libraryApps)
                libraryExcludedApps = stringList(json, "library_excluded_apps", libraryExcludedApps)
                liveTv = string(json, "live_tv_package", liveTv)
                liveTvAction = string(json, "live_tv_action", liveTvAction)
                liveTvInputId = string(json, "live_tv_input_id", liveTvInputId)
                launchActions = stringList(json, "launch_actions", launchActions)
                appLabels = stringList(json, "app_labels", appLabels)
                appBanners = stringList(json, "app_banners", appBanners)
                panelService = string(json, "source_panel_service", panelService)
                panelAction = string(json, "source_panel_action", panelAction)
                panelExtra = string(json, "source_panel_extra", panelExtra).trim()
                coocaaSources = bool(json, "coocaa_sources", coocaaSources)
                inputAction = string(json, "input_action", inputAction)
                inputSources = stringList(json, "input_sources", inputSources)
                inputUriScheme = string(json, "input_uri_scheme", inputUriScheme).trim()
                columns = integer(json, "columns", columns, 1, 8)
                rowsBelow = integer(json, "rows_below_dock", rowsBelow, 0, 3)
                animations = bool(json, "animations", animations)
                advancedEffects = bool(json, "advanced_effects", advancedEffects)
                shamsi = bool(json, "shamsi_date", shamsi)
                lunar = bool(json, "lunar_date", lunar)
                lunarOffset = integer(json, "lunar_utc_offset", lunarOffset, -1, 14)
                greetingName = string(json, "greeting_name", greetingName).trim()
                moduleCards = bool(json, "module_cards", moduleCards)
                reducedMotion = bool(json, "reduced_motion", reducedMotion)
                bootToLiveTv = bool(json, "boot_to_live_tv", bootToLiveTv)
                openOnStartChoice = bool(json, "open_on_start_choice", openOnStartChoice)
                openOnStartNetworkWait =
                    integer(json, "open_on_start_network_wait", openOnStartNetworkWait, 0, 600)
                openOnStartOnWake = bool(json, "open_on_start_on_wake", openOnStartOnWake)
                dockTitle = bool(json, "dock_title", dockTitle)
                dockRow = bool(json, "dock_row", dockRow)
                topMenu = bool(json, "top_menu", topMenu)
                launcherSettingsButton =
                    bool(json, "launcher_settings_button", launcherSettingsButton)
                reorderButton = bool(json, "reorder_button", reorderButton)
                showNetworkPill = bool(json, "show_network_pill", showNetworkPill)
                showInputsPill = bool(json, "show_inputs_pill", showInputsPill)
                iconOnlyButtons = bool(json, "icon_only_buttons", iconOnlyButtons)
                iconOnlyInputs = bool(json, "icon_only_inputs", iconOnlyInputs)
                iconOnlyVpn = bool(json, "icon_only_vpn", iconOnlyVpn)
                backOpensClock = bool(json, "back_opens_clock", backOpensClock)
                glowSnap = bool(json, "glow_snap", glowSnap)
                settingsKeyClearTask = bool(json, "settings_key_clear_task", settingsKeyClearTask)
                powerMenuViaSettings = bool(json, "power_menu_via_settings", powerMenuViaSettings)
                libraryButton = bool(json, "library_button", libraryButton)
                showLibraryPill = bool(json, "show_library_pill", showLibraryPill)
                wifiLabelWidth = integer(json, "wifi_label_width", wifiLabelWidth, 0, 300)
                alwaysShowNames = bool(json, "always_show_names", alwaysShowNames)
                wallpaperTrueColor = bool(json, "wallpaper_true_color", wallpaperTrueColor)
                focusOvershoot = bool(json, "focus_overshoot", focusOvershoot)
                wallpaperCaptions = bool(json, "wallpaper_captions", wallpaperCaptions)
                tileMenu = bool(json, "tile_menu", tileMenu)
                vpn = string(json, "vpn_app", vpn)
                homeSettings = bool(json, "show_home_settings_shortcut", homeSettings)
                showStats = bool(json, "show_stats", showStats)
                gameDay = string(json, "game_day", gameDay)
                library = bool(json, "app_library", library)
                librarySelection = bool(json, "app_library_selection", librarySelection)
                libraryOkOpens = bool(json, "library_ok_opens", libraryOkOpens)
                uniformTiles = bool(json, "uniform_tiles", uniformTiles)
                background = color(json, "background_color", background)
                skyIntensity = integer(json, "sky_intensity", skyIntensity, 0, 100)
                settingsKeycodes = intArray(json, "settings_key_keycodes", settingsKeycodes)
                settingsKeyPanel = bool(json, "settings_key_panel", settingsKeyPanel)
                settingsButtonPanel = bool(json, "settings_button_panel", settingsButtonPanel)
                restoreKeyServices = bool(json, "restore_key_services", restoreKeyServices)
                inputKeycodes = intArray(json, "input_key_keycodes", inputKeycodes)
                handleViewInputs = bool(json, "handle_view_inputs", handleViewInputs)
                appKeys = stringList(json, "app_keys", appKeys)
                stockHomeRedirect = string(json, "stock_home_redirect", stockHomeRedirect)
                cinematic = bool(json, "cinematic_home", cinematic)
                ambientGlow = bool(json, "ambient_glow", ambientGlow)
                appGlow = bool(json, "app_glow", appGlow)
                fadeRows = bool(json, "fade_rows", fadeRows)
                idleClockMinutes =
                    integer(json, "home_idle_clock_minutes", idleClockMinutes, 0, 1440)
                keyFilter = bool(json, "key_filter", keyFilter)
                gamepadPassthrough = bool(json, "gamepad_passthrough", gamepadPassthrough)
                consumeVolumeKeys = bool(json, "consume_volume_keys", consumeVolumeKeys)
                volumePausesFilter = bool(json, "volume_pauses_filter", volumePausesFilter)
                homeIgnoreChannelKeys =
                    bool(json, "home_ignore_channel_keys", homeIgnoreChannelKeys)
                powerOnHome = bool(json, "power_on_home", powerOnHome)
                waitStorage = bool(json, "wait_storage", waitStorage)
                homeLongPressHome = bool(json, "home_long_press_home", homeLongPressHome)
                powerOnHomeAlways = bool(json, "power_on_home_always", powerOnHomeAlways)
                inputsConnectedOnly = bool(json, "inputs_connected_only", inputsConnectedOnly)
                inputsCecStateOnly = bool(json, "inputs_cec_state_only", inputsCecStateOnly)
                clockFormat = string(json, CLOCK_FORMAT_KEY, clockFormat)
                dockGlass = bool(json, "dock_glass", dockGlass)
                dockEvenPadding = bool(json, "dock_even_padding", dockEvenPadding)
                dockBand = bool(json, "dock_band", dockBand)
                cinematicDots = bool(json, "cinematic_dots", cinematicDots)
                cinematicWhiteFocus = bool(json, "cinematic_white_focus", cinematicWhiteFocus)
                wifiStatusColor = bool(json, "wifi_status_color", wifiStatusColor)
                cinematicArt = integer(json, "cinematic_art", cinematicArt, 0, 100)
                cinematicScrim = integer(json, "cinematic_scrim", cinematicScrim, 0, 100)
                val moods: JSONObject? = json.optJSONObject("wallpaper_moods")
                if (moods != null) wallpaperMoods = moods(moods)
                wifiStatusWarnings = bool(json, "wifi_status_warnings", wifiStatusWarnings)
                dateBelowClock = bool(json, "date_below_clock", dateBelowClock)
                vpnPill = bool(json, "vpn_pill", vpnPill)
                locale = string(json, "locale", locale).trim()
                topBarApps = stringList(json, "top_bar_apps", topBarApps)
                showGreeting = bool(json, "show_greeting", showGreeting)
                headerWhite = bool(json, "header_white", headerWhite)
                clockWallpaper = bool(json, "clock_wallpaper", clockWallpaper)
                clockWallpaperDim = integer(json, "clock_wallpaper_dim", clockWallpaperDim, 0, 90)
                clockGlow = bool(json, "clock_glow", clockGlow)
                singleRow = bool(json, "single_row", singleRow)
                dockBandAll = bool(json, "dock_band_all", dockBandAll)
                glowStyle = string(json, "glow_style", glowStyle)
                glassStyle = string(json, "glass_style", glassStyle)
            }
            // A top-bar app is moved there, not copied: it leaves the grid.
            for (pkg: String in topBarApps) if (!hidden.contains(pkg)) hidden.add(pkg)
            // A theme push or reset invalidates choices made on the TV. On first use, remember the
            // current theme without clearing choices from an older launcher version.
            val choices: SharedPreferences =
                ctx.getSharedPreferences(SETTINGS_NAME, Context.MODE_PRIVATE)
            // Unmounted storage looks like a theme reset; compare only once the file is readable.
            if (mounted) syncThemeChoices(choices, dir, file)
            greetingName = choices.getString("custom_greeting", greetingName) ?: greetingName
            val chosenColumns: Int = choices.getInt("columns", columns)
            if (chosenColumns >= 4 && chosenColumns <= 7) columns = chosenColumns
            val chosenRows: Int = choices.getInt(ROWS_BELOW_DOCK_KEY, rowsBelow)
            if (chosenRows >= 0 && chosenRows <= 3) rowsBelow = chosenRows
            animations = choices.getBoolean("animations", animations)
            advancedEffects = choices.getBoolean("advanced_effects", advancedEffects)
            var wallpaper: File? = if (dir != null) File(dir, WALLPAPER_NAME) else null
            if (wallpaper != null && !(wallpaper.isFile() && wallpaper.length() > 0))
                wallpaper = null
            // A theme can also switch the wallpaper off while the file is still there.
            var wallpaperEnabled: Boolean = json == null || bool(json, "wallpaper", true)
            if (!wallpaperEnabled) wallpaper = null
            val rotationMinutes: Int =
                if (json == null) 0 else integer(json, "wallpaper_rotation_minutes", 0, 0, 1440)
            val wallpaperDim: Int =
                if (json == null) 0 else integer(json, "wallpaper_dim", 0, 0, 90)
            var dockOpacity: Int =
                if (json == null) 100 else integer(json, "dock_opacity", 100, 30, 100)
            dockOpacity = chosenDockOpacity(choices.getInt(DOCK_OPACITY_KEY, -1), dockOpacity)
            clockFormat = choices.getString(CLOCK_FORMAT_KEY, clockFormat) ?: clockFormat
            var wallpaperOrder: String =
                if (json == null) WallpaperRotation.ORDER_SHUFFLE
                else string(json, "wallpaper_order", WallpaperRotation.ORDER_SHUFFLE)
            // An unknown order must not silently change how an existing collection rotates.
            if (!WallpaperRotation.validOrder(wallpaperOrder))
                wallpaperOrder = WallpaperRotation.ORDER_SHUFFLE
            val wallpapers: MutableList<File> = ArrayList()
            if (rotationMinutes > 0 && dir != null && wallpaperEnabled) {
                wallpapers.addAll(WallpaperRotation.images(File(dir, "wallpapers")))
            }
            if (wallpapers.isEmpty() && wallpaper != null) wallpapers.add(wallpaper)
            // An on-TV wallpaper pick overrides the theme: a filename from the wallpapers/
            // collection, or "none". Unset means the theme decides (off by default).
            val wallpaperChoice: String? = choices.getString(WALLPAPER_CHOICE_KEY, null)
            val chosen: List<File>? =
                WallpaperRotation.chosen(
                    if (dir == null) Collections.emptyList()
                    else WallpaperRotation.images(File(dir, "wallpapers")),
                    wallpaper,
                    if (wallpaperChoice != null && BlueWaves.index(wallpaperChoice) >= 0) "none"
                    else wallpaperChoice,
                )
            if (chosen != null) {
                wallpapers.clear()
                wallpapers.addAll(chosen)
                wallpaper = if (chosen.isEmpty()) null else chosen.get(0)
                wallpaperEnabled = !chosen.isEmpty()
            }
            // A festive skin comes only from a theme; config.xml has no festival. seasonal_skin
            // names one the same way
            // but launchers before it ignore the key, so a theme can carry it without older ones
            // showing the diya skin.
            val festival: Festival =
                if (json == null) Festival.NONE
                else
                    Festival.parse(
                        festivalName(json),
                        string(json, "festival_until", ""),
                        string(json, "greeting", ""),
                        string(json, "accent_color", ""),
                    )

            return Config(
                dock,
                fillDock,
                hidden,
                libraryApps,
                libraryExcludedApps,
                liveTv,
                liveTvAction,
                liveTvInputId,
                packageMap(launchActions),
                packageMap(appLabels),
                packageMap(appBanners),
                panelService,
                panelAction,
                panelExtra,
                coocaaSources,
                inputAction,
                inputSources,
                inputUriScheme,
                Math.max(1, columns),
                Math.max(0, rowsBelow),
                animations,
                advancedEffects,
                shamsi,
                greetingName,
                moduleCards,
                reducedMotion,
                bootToLiveTv,
                openOnStartChoice,
                dockTitle,
                dockRow,
                topMenu,
                launcherSettingsButton,
                reorderButton,
                showNetworkPill,
                showInputsPill,
                iconOnlyButtons,
                iconOnlyInputs,
                libraryButton,
                showLibraryPill,
                wifiLabelWidth,
                alwaysShowNames,
                wallpaperTrueColor,
                focusOvershoot,
                vpn,
                homeSettings,
                showStats,
                gameDay,
                library,
                librarySelection,
                libraryOkOpens,
                uniformTiles,
                background,
                Math.max(0, Math.min(100, skyIntensity)),
                settingsKeycodes,
                settingsKeyPanel,
                restoreKeyServices,
                wallpaperEnabled,
                wallpaper,
                wallpapers,
                rotationMinutes,
                wallpaperDim,
                dockOpacity,
                wallpaperOrder,
                applied,
                festival,
                inputKeycodes,
                appKeys,
                stockHomeRedirect,
                if (json == null) Collections.emptyList() else raceCalendar(json),
                cinematic,
                ambientGlow,
                appGlow,
                fadeRows,
                Math.max(0, idleClockMinutes),
                keyFilter,
                dockGlass,
                glowStyle,
                wallpaperCaptions,
                handleViewInputs,
                tileMenu,
                dockEvenPadding,
                dockBand,
                cinematicDots,
                cinematicWhiteFocus,
                wifiStatusColor,
                cinematicScrim,
                cinematicArt,
                wallpaperMoods,
                gamepadPassthrough,
                consumeVolumeKeys,
                volumePausesFilter,
                homeIgnoreChannelKeys,
                powerOnHome,
                waitStorage,
                homeLongPressHome,
                wifiStatusWarnings,
                topBarApps,
                showGreeting,
                headerWhite,
                clockWallpaper,
                Math.max(0, Math.min(90, clockWallpaperDim)),
                clockGlow,
                glassStyle,
                singleRow && dockRow,
                dockBandAll,
                lunar,
                lunarOffset,
                dateBelowClock,
                vpnPill,
                locale,
                powerOnHomeAlways,
                inputsConnectedOnly,
                inputsCecStateOnly,
                Math.max(0, Math.min(600, openOnStartNetworkWait)),
                openOnStartOnWake,
                iconOnlyVpn,
                clockFormat,
                backOpensClock,
                glowSnap,
                settingsKeyClearTask,
                powerMenuViaSettings,
                settingsButtonPanel,
            )
        }

        /**
         * {@code "race_calendar":
         * [{"round": 18, "name": "United States Grand Prix", "place": "Austin", "sessions": [{"name": "FP1", "start": "2026-10-23T17:30:00Z"}, ...]},
         * ...]}. A race or session that does not parse is left out on its own; the rest of the
         * calendar still counts.
         */
        @JvmStatic
        private fun raceCalendar(json: JSONObject): MutableList<RaceWeekend.Race> {
            val races: MutableList<RaceWeekend.Race> = ArrayList()
            val list: JSONArray? = json.optJSONArray("race_calendar")
            if (list == null) return races
            run {
                for (i in (0) until (list.length())) {
                    val r: JSONObject? = list.optJSONObject(i)
                    val sessions: JSONArray? = r?.optJSONArray("sessions")
                    if (r == null || sessions == null) continue
                    val parsed: MutableList<RaceWeekend.Session> = ArrayList()
                    run {
                        for (j in (0) until (sessions.length())) {
                            val s: JSONObject? = sessions.optJSONObject(j)
                            if (s == null) continue
                            val name: String = s.optString("name", "").trim()
                            try {
                                if (!name.isEmpty())
                                    parsed.add(
                                        RaceWeekend.Session(
                                            name,
                                            java.time.Instant.parse(s.optString("start", "")),
                                        )
                                    )
                            } catch (ignored: java.time.format.DateTimeParseException) {
                                // a session without a readable start time cannot be counted down
                            }
                        }
                    }
                    if (!parsed.isEmpty())
                        races.add(
                            RaceWeekend.Race(
                                r.optInt("round", 0),
                                r.optString("name", "Grand Prix").trim(),
                                r.optString("place", "").trim(),
                                parsed,
                            )
                        )
                }
            }
            return races
        }

        @JvmStatic
        private fun syncThemeChoices(choices: SharedPreferences, dir: File?, config: File?) {
            val revision: File? = if (dir == null) null else File(dir, THEME_REVISION_NAME)
            val token: String = revisionToken(revision)
            val signature: String = fileStamp(config) + ":" + token
            val seen: String? = choices.getString(THEME_SIGNATURE_KEY, null)
            if (seen == null) {
                // Existing preferences survive an app upgrade, unless the first launch follows an
                // explicit theme push or reset by the updated tools.
                val editor: SharedPreferences.Editor = choices.edit()
                if (!"absent".equals(token))
                    editor
                        .remove("columns")
                        .remove("animations")
                        .remove("advanced_effects")
                        .remove(ROWS_BELOW_DOCK_KEY)
                        .remove(WALLPAPER_CHOICE_KEY)
                        .remove(DOCK_OPACITY_KEY)
                        .remove(CLOCK_FORMAT_KEY)
                editor.putString(THEME_SIGNATURE_KEY, signature).commit()
            } else if (!seen.equals(signature)) {
                choices
                    .edit()
                    .remove("columns")
                    .remove("animations")
                    .remove("advanced_effects")
                    .remove(ROWS_BELOW_DOCK_KEY)
                    .remove(WALLPAPER_CHOICE_KEY)
                    .remove(DOCK_OPACITY_KEY)
                    .remove(CLOCK_FORMAT_KEY)
                    .putString(THEME_SIGNATURE_KEY, signature)
                    .commit()
            }
        }

        /**
         * The dock band opacity chosen in Launcher settings, or the theme's when none (or an
         * out-of-range one) is saved.
         */
        @JvmStatic
        internal fun chosenDockOpacity(chosen: Int, theme: Int): Int {
            return if (chosen >= 30 && chosen <= 100) chosen else theme
        }

        @JvmStatic
        private fun fileStamp(file: File?): String {
            return if (file != null && file.isFile())
                file.length().toString() + "@" + file.lastModified()
            else "absent"
        }

        @JvmStatic
        private fun revisionToken(file: File?): String {
            if (file == null || !file.isFile() || file.length() > 64) return "absent"
            try {
                FileInputStream(file).use { `in`: InputStream ->
                    val bytes: ByteArray = ByteArray(file.length().toInt())
                    val n: Int = `in`.read(bytes)
                    return if (n > 0) String(bytes, 0, n, StandardCharsets.US_ASCII) else "absent"
                }
            } catch (ignored: Exception) {
                return "absent"
            }
        }

        /**
         * The overlay, or before external storage is mounted, the copy kept from the last time it
         * was read. Home can start before the card is mounted (seen at every boot on a Xiaomi
         * MiTV-MTEQ0), and without the copy it comes up with the built-in dock order. A missing
         * file on mounted storage still means no overlay.
         */
        @JvmStatic
        private fun readOverlay(ctx: Context, file: File?, mounted: Boolean): JSONObject? {
            val copy: File = File(ctx.getFilesDir(), FILE_NAME)
            if (!mounted) return read(copy)
            val json: JSONObject? = read(file)
            if (json == null) {
                copy.delete()
            } else {
                try {
                    FileOutputStream(copy).use { out: FileOutputStream ->
                        out.write(json.toString().toByteArray(StandardCharsets.UTF_8))
                    }
                } catch (e: IOException) {
                    Log.w(TAG, "could not keep a copy of " + file + ": " + e.message)
                }
            }
            return json
        }

        @JvmStatic
        private fun read(file: File?): JSONObject? {
            if (file == null || !file.isFile()) return null
            if (file.length() > 64 * 1024) {
                Log.w(TAG, "ignoring " + file + ": larger than 64 KB")
                return null
            }
            try {
                FileInputStream(file).use { `in`: InputStream ->
                    val buf: ByteArray = ByteArray(file.length().toInt())
                    var n: Int = 0
                    var r: Int = 0
                    while (
                        n < buf.size && (`in`.read(buf, n, buf.size - n).also { r = it }) > 0
                    ) n += r
                    var text: String = String(buf, 0, n, StandardCharsets.UTF_8)
                    if (text.startsWith("\uFEFF")) text = text.substring(1)
                    // Windows editors add a BOM
                    return JSONObject(text)
                }
            } catch (e: Exception) {
                Log.w(TAG, "ignoring " + file + ": " + e.message)
                return null
            }
        }

        /** wallpaper_moods as JSON text (config.xml); empty or unreadable is no groups. */
        @JvmStatic
        private fun moods(text: String): MutableMap<String, MutableSet<String>> {
            if (text.trim().isEmpty()) return Collections.emptyMap()
            try {
                return moods(JSONObject(text))
            } catch (e: JSONException) {
                return Collections.emptyMap()
            }
        }

        /**
         * {"night": ["03-moon-lake.jpg", ...], ...}: each mood's picture names; other keys and
         * names are left out.
         */
        @JvmStatic
        private fun moods(o: JSONObject): MutableMap<String, MutableSet<String>> {
            val groups: MutableMap<String, MutableSet<String>> = HashMap()
            for (mood: String in WallpaperMood.ALL) {
                val names: JSONArray? = o.optJSONArray(mood)
                if (names == null) continue
                val group: MutableSet<String> = HashSet()
                run {
                    var i: Int = 0
                    while (i < names.length()) {
                        val name: String = names.optString(i, "").trim()
                        if (ThemeFiles.collectionImage(name)) group.add(name)
                        i++
                    }
                }
                if (!group.isEmpty()) groups.put(mood, Collections.unmodifiableSet(group))
            }
            return Collections.unmodifiableMap(groups)
        }

        @JvmStatic
        private fun string(o: JSONObject, key: String, fallback: String): String {
            val v = o.opt(key)
            return if (v is String) (v as String).trim() else fallback
        }

        /**
         * The theme's festival: {@code festival}, or {@code seasonal_skin} when that is empty or
         * missing.
         */
        @JvmStatic
        internal fun festivalName(o: JSONObject): String {
            val name: String = string(o, "festival", "")
            return if (name.isEmpty()) string(o, "seasonal_skin", "") else name
        }

        @JvmStatic
        private fun bool(o: JSONObject, key: String, fallback: Boolean): Boolean {
            val v = o.opt(key)
            return if (v is Boolean) v as Boolean else fallback
        }

        @JvmStatic
        private fun integer(o: JSONObject, key: String, fallback: Int, min: Int, max: Int): Int {
            val v = o.opt(key)
            if (!(v is Number)) return fallback
            val i: Int = (v as Number).toInt()
            return if (i < min || i > max) fallback else i
        }

        @JvmStatic
        private fun color(o: JSONObject, key: String, fallback: Int): Int {
            val v = o.opt(key)
            if (!(v is String)) return fallback
            try {
                val c: Int = Color.parseColor((v as String).trim())
                return c or 0xFF000000.toInt()
                // always opaque: the window behind is black anyway
            } catch (e: IllegalArgumentException) {
                return fallback
            }
        }

        /**
         * Positive keycodes only (vendor remotes use codes in the thousands); a list with anything
         * else in it is ignored as a whole.
         */
        @JvmStatic
        private fun intArray(o: JSONObject, key: String, fallback: IntArray): IntArray {
            val v = o.opt(key)
            if (!(v is JSONArray)) return fallback
            val a: JSONArray = v as JSONArray
            val out: IntArray = IntArray(a.length())
            run {
                var i: Int = 0
                while (i < a.length()) {
                    val item = a.opt(i)
                    if (!(item is Number)) return fallback
                    out[i] = (item as Number).toInt()
                    if (out[i] < 1) return fallback
                    i++
                }
            }
            return out
        }

        /**
         * "package=value" entries; an entry without both halves is skipped, and a later entry for a
         * package wins.
         */
        @JvmStatic
        internal fun packageMap(entries: MutableList<String>): MutableMap<String, String> {
            val out: MutableMap<String, String> = HashMap()
            for (entry: String in entries) {
                val eq: Int = entry.indexOf('=')
                if (eq <= 0) continue
                val pkg: String = entry.substring(0, eq).trim()
                val value: String = entry.substring(eq + 1).trim()
                if (!pkg.isEmpty() && !value.isEmpty()) out.put(pkg, value)
            }
            return out
        }

        @JvmStatic
        private fun stringList(
            o: JSONObject,
            key: String,
            fallback: MutableList<String>,
        ): MutableList<String> {
            val v = o.opt(key)
            if (!(v is JSONArray)) return fallback
            val a: JSONArray = v as JSONArray
            val out: MutableList<String> = ArrayList()
            run {
                var i: Int = 0
                while (i < a.length()) {
                    val item = a.opt(i)
                    if (item is String && !(item as String).trim().isEmpty())
                        out.add((item as String).trim())
                    i++
                }
            }
            return out
        }
    }
}
