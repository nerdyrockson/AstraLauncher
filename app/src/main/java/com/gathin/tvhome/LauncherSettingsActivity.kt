package com.gathin.tvhome

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.ArrayList
import java.util.Collections

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity : Activity() {

    protected override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(LauncherLocale.wrap(base))
        // locale
    }

    private lateinit var choices: SharedPreferences

    private lateinit var wallpaperChoice: TextView

    private lateinit var animationsChoice: TextView

    private lateinit var advancedChoice: TextView

    private lateinit var followThemeChoice: TextView

    private lateinit var openOnStartChoice: TextView

    private var columns: Int = 0

    private var rowsBelowDock: Int = 0

    private var dockOpacity: Int = 0

    private lateinit var clockFormat: String

    private var animations: Boolean = false

    private var advancedEffects: Boolean = false

    protected override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Liquid.theme(this)
        wizard = getIntent().getBooleanExtra(SETUP, false)
        setContentView(if (wizard) R.layout.astra_setup else R.layout.activity_launcher_settings)
        val backdrop: android.graphics.drawable.LayerDrawable =
            android.graphics.drawable.LayerDrawable(
                arrayOf<android.graphics.drawable.Drawable>(
                    BlueWaves(this),
                    android.graphics.drawable.ColorDrawable(
                        Liquid.tone(if (BlueWaves.white(this)) 0xbf122039.toInt() else 0x53030E29)
                    ),
                    Liquid.Panel(),
                )
            )
        val gap: Int = Math.round(16 * getResources().getDisplayMetrics().density)
        backdrop.setLayerInset(2, 2 * gap, gap, 2 * gap, gap)
        backdrop.getDrawable(2).setAlpha(if (Liquid.active(this)) 144 else 181)
        val sheet: android.widget.FrameLayout = findViewById(R.id.settingsGlassRoot)
        sheet.setBackground(backdrop)
        sheet.setPadding(0, 0, 0, 0)
        sheet.setClipToPadding(true)
        getWindow().setBackgroundDrawable(null)
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
        if (wizard) {
            step = if (state == null) 0 else state.getInt("step", 0)
            findViewById<android.view.View>(R.id.stepBack)
                .setOnClickListener({ v -> previousStep() })
            findViewById<android.view.View>(R.id.stepNext)
                .setOnClickListener({ v ->
                    run {
                        if (step == LAST_STEP) finishSetup()
                        else {
                            step++
                            showStep(true)
                        }
                    }
                })
            setupRail =
                SetupRail(
                    this,
                    { index ->
                        run {
                            step = index
                            showStep(false)
                        }
                    },
                )
            showStep(true)
            return
        }
        val updater: LauncherUpdater = LauncherUpdater(this)
        updater.bind(findViewById(R.id.updateChoice))
        HomeUpdates.bind(this, findViewById(R.id.autoUpdateChoice))
        findViewById<android.view.View>(R.id.snowChoice)
            .setOnClickListener({ v ->
                run {
                    choices
                        .edit()
                        .putBoolean(DockSnow.KEY, !choices.getBoolean(DockSnow.KEY, true))
                        .apply()
                    changed()
                    refresh()
                }
            })
        findViewById<android.view.View>(R.id.lightsChoice)
            .setOnClickListener({ v ->
                run {
                    choices
                        .edit()
                        .putBoolean(
                            ChristmasLights.KEY,
                            !choices.getBoolean(ChristmasLights.KEY, true),
                        )
                        .apply()
                    changed()
                    refresh()
                }
            })
        findViewById<android.view.View>(R.id.setupChoice)
            .setOnClickListener({ v ->
                startActivityForResult(
                    Intent(this, LauncherSettingsActivity::class.java).putExtra(SETUP, true),
                    5900,
                )
            })
        val config: Config = Config.load(this)
        val reorderChoice: View = findViewById(R.id.reorderChoice)
        reorderChoice.setVisibility(if (config.launcherSettingsButton) View.VISIBLE else View.GONE)
        reorderChoice.setOnClickListener({ v ->
            run {
                setResult(RESULT_OK, Intent().putExtra(EXTRA_REORDER, true))
                finish()
            }
        })
        columns = config.columns
        rowsBelowDock = config.rowsBelowDock
        dockOpacity = config.dockOpacity
        clockFormat = config.clockFormat
        animations = config.animations
        advancedEffects = config.animations && config.advancedEffects

        bindSelectors()

        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById<android.view.View>(android.R.id.content)
                .setLayoutDirection(View.LAYOUT_DIRECTION_RTL)

        wallpaperChoice = findViewById(R.id.wallpaperChoice)
        wallpaperChoice.setOnClickListener({ v -> showWallpaperPicker() })
        animationsChoice = findViewById(R.id.animationsChoice)
        animationsChoice.setOnClickListener({ v ->
            run {
                animations = !animations
                if (!animations) advancedEffects = false
                choices
                    .edit()
                    .putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects)
                    .apply()
                changed()
                refresh()
            }
        })
        advancedChoice = findViewById(R.id.advancedChoice)
        advancedChoice.setOnClickListener({ v ->
            run {
                if (advancedEffects) {
                    setAdvanced(false)
                } else {
                    showGlass(
                        AlertDialog.Builder(this, R.style.GlassDialog)
                            .setTitle(R.string.advanced_effects)
                            .setMessage(R.string.advanced_effects_warning)
                            .setPositiveButton(
                                R.string.enable,
                                { dialog, which -> setAdvanced(true) },
                            )
                            .setNegativeButton(android.R.string.cancel, null)
                            .create()
                    )
                }
            }
        })
        openOnStartChoice = findViewById(R.id.openOnStartChoice)
        if (config.openOnStartChoice) {
            openOnStartChoice.setVisibility(View.VISIBLE)
            openOnStartChoice.setOnClickListener({ v -> showOpenOnStartPicker() })
        }
        followThemeChoice = findViewById(R.id.followThemeChoice)
        followThemeChoice.setOnClickListener({ v ->
            run {
                if (!hasOnTvChoices()) return@run
                showGlass(
                    AlertDialog.Builder(this, R.style.GlassDialog)
                        .setTitle("Restore theme defaults?")
                        .setMessage(
                            "This resets your wallpaper, name, city, widgets, clock, motion, seasonal effects and dock settings. Glass style and icon pack stay selected."
                        )
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton(
                            "Restore",
                            { dialog, which ->
                                run {
                                    choices
                                        .edit()
                                        .remove("columns")
                                        .remove(Config.ROWS_BELOW_DOCK_KEY)
                                        .remove("animations")
                                        .remove("advanced_effects")
                                        .remove(Config.WALLPAPER_CHOICE_KEY)
                                        .remove(Config.DOCK_OPACITY_KEY)
                                        .remove(NowPlaying.SPOTLIGHT)
                                        .remove(NowPlaying.SPOTLIGHT + "_style")
                                        .remove(Dashboard.SOURCE)
                                        .remove(Dashboard.SPOTLIGHT)
                                        .remove(Dashboard.SPOTLIGHT + "_style")
                                        .remove("custom_greeting")
                                        .remove("weather_city")
                                        .remove("weather_region")
                                        .remove("weather_coords")
                                        .remove(DockSnow.KEY)
                                        .remove(ChristmasLights.KEY)
                                        .remove(AstraSplash.KEY)
                                        .remove(ClockScene.DIM_KEY)
                                        .remove(Config.CLOCK_FORMAT_KEY)
                                        .remove(OpenOnStart.KEY)
                                        .commit()
                                    val current: Config = Config.load(this)
                                    columns = current.columns
                                    rowsBelowDock = current.rowsBelowDock
                                    dockOpacity = current.dockOpacity
                                    clockFormat = current.clockFormat
                                    animations = current.animations
                                    advancedEffects = current.animations && current.advancedEffects
                                    changed()
                                    recreate()
                                }
                            },
                        )
                        .create()
                )
            }
        })
        findViewById<android.view.View>(R.id.defaultHomeChoice)
            .setOnClickListener({ v -> open(Intent(this, HomeSettingsActivity::class.java)) })
        findViewById<android.view.View>(R.id.tvSettingsChoice)
            .setOnClickListener({ v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS))
            })
        refresh()

        findViewById<android.view.View>(R.id.accessChoice)
            .setOnClickListener({ v -> showAccess(0) })

        findViewById<android.view.View>(R.id.greetingChoice)
            .setOnClickListener({ v -> editPersonal(false) })
        findViewById<android.view.View>(R.id.cityChoice)
            .setOnClickListener({ v -> editPersonal(true) })
        findViewById<android.view.View>(R.id.splashChoice)
            .setOnClickListener({ v ->
                run {
                    choices
                        .edit()
                        .putBoolean(AstraSplash.KEY, !choices.getBoolean(AstraSplash.KEY, true))
                        .apply()
                    refresh()
                }
            })
        findViewById<android.view.View>(R.id.continueSource)
            .setOnClickListener({ v -> chooseSource() })

        val review: Boolean =
            state == null && getIntent().getBooleanExtra(HomeUpdates.REVIEW, false)
        sidebar =
            SettingsSidebar(
                this,
                if (state == null) (if (review) 5 else 0) else state.getInt("pane", 0),
            )
        if (review) updater.check()
    }

    private val menus = SettingsMenu(this)

    override fun onStop() {
        menus.dismiss()
        super.onStop()
    }

    private fun bindSelectors() {
        fun bind(id: Int, options: List<String>, current: () -> Int, save: (Int) -> Unit) {
            findViewById<View>(id).setOnClickListener { anchor ->
                menus.show(anchor, options, current(), choose = save)
            }
        }
        bind(R.id.glassChoice, STYLES.toList(), { Liquid.style(this) }, ::chooseStyle)
        bind(R.id.packChoice, PACKS.toList(), { IconPack.read(this).ordinal }) {
            choosePack(IconPack.entries[it])
        }
        bind(R.id.columnsChoice, (4..7).map { it.toString() }, { columns - 4 }) {
            columns = it + 4
            saveNumber("columns", columns)
        }
        bind(R.id.rowsChoice, (0..3).map { it.toString() }, { rowsBelowDock }) {
            rowsBelowDock = it
            saveNumber(Config.ROWS_BELOW_DOCK_KEY, it)
        }
        bind(
            R.id.opacityChoice,
            DOCK_OPACITIES.map { "$it%" },
            { DOCK_OPACITIES.indexOf(dockOpacity) },
        ) {
            dockOpacity = DOCK_OPACITIES[it]
            saveNumber(Config.DOCK_OPACITY_KEY, dockOpacity)
        }
        bind(R.id.saverBrightness, ClockScene.LEVELS.toList(), { ClockScene.dimLevel(choices) }) {
            saveNumber(ClockScene.DIM_KEY, it)
        }
        bind(R.id.formatChoice, clockLabels(), { CLOCK_FORMATS.indexOf(clockFormat) }) {
            clockFormat = CLOCK_FORMATS[it]
            choices.edit().putString(Config.CLOCK_FORMAT_KEY, clockFormat).apply()
            changed()
            refresh()
        }
        fun widget(id: Int, key: String) {
            val styles =
                WidgetStyle.entries.filter { it != WidgetStyle.SPLIT || key == Dashboard.SPOTLIGHT }
            bind(id, styles.map { it.label }, { styles.indexOf(WidgetStyle.read(choices, key)) }) {
                choices.edit().remove(key).putString(key + "_style", styles[it].name).apply()
                changed()
                refresh()
            }
        }
        widget(R.id.nowLayout, NowPlaying.SPOTLIGHT)
        widget(R.id.continueLayout, Dashboard.SPOTLIGHT)
    }

    private fun saveNumber(key: String, value: Int) {
        choices.edit().putInt(key, value).apply()
        changed()
        refresh()
    }

    private fun clockLabels() =
        listOf(
            getString(R.string.clock_format_system),
            getString(R.string.clock_format_12),
            getString(R.string.clock_format_24),
        )

    private fun refreshSelectors() {
        fun row(id: Int, label: String, value: String) {
            findViewById<TextView>(id).text = "$label  ·  $value"
        }
        row(R.id.glassChoice, "Glass style", STYLES[Liquid.style(this)])
        row(R.id.packChoice, "Icon pack", PACKS[IconPack.read(this).ordinal])
        row(R.id.columnsChoice, getString(R.string.columns_label), columns.toString())
        row(R.id.rowsChoice, getString(R.string.rows_below_dock_label), rowsBelowDock.toString())
        row(R.id.opacityChoice, getString(R.string.dock_opacity_label), "$dockOpacity%")
        row(
            R.id.formatChoice,
            "Clock format",
            clockLabels()[CLOCK_FORMATS.indexOf(clockFormat).coerceAtLeast(0)],
        )
    }

    private fun showWallpaperPicker() {
        val dir: File = Config.dir(this)
        val images: MutableList<File> =
            java.util.ArrayList(
                WallpaperRotation.images(if (dir == null) null else File(dir, "wallpapers"))
            )
        // A theme with a single wallpaper.jpg offers that picture too (Config maps the choice back
        // to it).
        val single: File? = if (dir == null) null else File(dir, Config.WALLPAPER_NAME)
        if (single != null && single.isFile()) images.add(0, single)
        val labels: Array<String> =
            arrayOfNulls<String>(images.size + BlueWaves.NAMES.size) as Array<String>
        run {
            var i: Int = 0
            while (i < images.size) {
                labels[i] = images.get(i).getName()
                i++
            }
        }
        System.arraycopy(BlueWaves.NAMES, 0, labels, images.size, BlueWaves.NAMES.size)
        val current: String? = choices.getString(Config.WALLPAPER_CHOICE_KEY, null)
        val builtIn: Int = BlueWaves.index(current)
        val checked: Int = if (builtIn < 0) indexOf(images, current) else images.size + builtIn
        if (!wizard) {
            val options = listOf(getString(R.string.wallpaper_theme_default)) + labels
            val index = if (current == null) 0 else checked + 1
            menus.show(
                wallpaperChoice,
                options,
                index,
                preview = { position ->
                    val wave = position - 1 - images.size
                    if (wave < 0) null
                    else
                        android.graphics.drawable
                            .BitmapDrawable(resources, BlueWaves(wave).preview())
                            .apply {
                                val density = resources.displayMetrics.density
                                setBounds(0, 0, (42 * density).toInt(), (24 * density).toInt())
                            }
                },
            ) { position ->
                val edit = choices.edit()
                val choice = position - 1
                when {
                    choice < 0 -> edit.remove(Config.WALLPAPER_CHOICE_KEY)
                    choice < images.size ->
                        edit.putString(Config.WALLPAPER_CHOICE_KEY, images[choice].name)
                    else ->
                        edit.putString(
                            Config.WALLPAPER_CHOICE_KEY,
                            BlueWaves.KEYS[choice - images.size],
                        )
                }
                edit.apply()
                changed()
                recreate()
            }
            return
        }
        val options: android.widget.ArrayAdapter<String> =
            object :
                android.widget.ArrayAdapter<String>(
                    this,
                    android.R.layout.select_dialog_singlechoice,
                    android.R.id.text1,
                    labels,
                ) {
                @JvmField
                internal val previews: Array<android.graphics.drawable.Drawable?> =
                    arrayOfNulls<android.graphics.drawable.Drawable>(BlueWaves.NAMES.size)

                public override fun getView(
                    position: Int,
                    convert: View?,
                    parent: android.view.ViewGroup,
                ): View {
                    val text: TextView = super.getView(position, convert, parent) as TextView
                    val i: Int = position - images.size
                    val d: Float = getResources().getDisplayMetrics().density
                    if (i >= 0 && previews[i] == null) {
                        previews[i] =
                            android.graphics.drawable.BitmapDrawable(
                                getResources(),
                                BlueWaves(i).preview(),
                            )
                        previews[i]!!.setBounds(0, 0, (48 * d).toInt(), (27 * d).toInt())
                    }
                    text.setTypeface(getResources().getFont(R.font.outfit_medium))
                    text.setTextColor(android.graphics.Color.WHITE)
                    text.setTextSize(15f)
                    text.setCompoundDrawablePadding((10 * d).toInt())
                    text.setCompoundDrawablesRelative(
                        null,
                        null,
                        if (i < 0) null else previews[i],
                        null,
                    )
                    return text
                }
            }
        showGlass(
            AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle(R.string.wallpaper_label)
                .setSingleChoiceItems(
                    options,
                    checked,
                    { dialog, which ->
                        run {
                            dialog.dismiss()
                            if (which >= images.size) {
                                choices
                                    .edit()
                                    .putString(
                                        Config.WALLPAPER_CHOICE_KEY,
                                        BlueWaves.KEYS[which - images.size],
                                    )
                                    .apply()
                            } else {
                                choices
                                    .edit()
                                    .putString(
                                        Config.WALLPAPER_CHOICE_KEY,
                                        images.get(which).getName(),
                                    )
                                    .apply()
                            }
                            changed()
                            if (wizard || sidebar != null) {
                                recreate()
                                return@run
                            }
                            Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT)
                                .show()
                            refresh()
                        }
                    },
                )
                .setNeutralButton(
                    R.string.wallpaper_theme_default,
                    { dialog, which ->
                        run {
                            choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply()
                            changed()
                            if (wizard || sidebar != null) {
                                recreate()
                                return@run
                            }
                            refresh()
                        }
                    },
                )
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        )
    }

    /**
     * Off, then every app with a TV entry point by name. Saved at once; it is read on the next
     * boot.
     */
    private fun showOpenOnStartPicker() {
        val pm: PackageManager = getPackageManager()
        val apps: MutableList<Array<String>> = ArrayList()
        val tv: Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        for (r: ResolveInfo in pm.queryIntentActivities(tv, 0)) {
            val pkg: String = r.activityInfo.packageName
            if (pkg.equals(getPackageName())) continue
            var seen: Boolean = false
            for (a: Array<String> in apps) seen = seen or a[1].equals(pkg)
            if (!seen) apps.add(arrayOf<String>(r.loadLabel(pm).toString(), pkg))
        }
        Collections.sort(apps, { a, b -> a[0].compareTo(b[0], true) })
        val labels: Array<String> = arrayOfNulls<String>(apps.size + 1) as Array<String>
        labels[0] = getString(R.string.off)
        val current: String? = choices.getString(OpenOnStart.KEY, "")
        var checked: Int = 0
        run {
            var i: Int = 0
            while (i < apps.size) {
                labels[i + 1] = apps.get(i)[0]
                if (apps.get(i)[1].equals(current)) checked = i + 1
                i++
            }
        }
        menus.show(openOnStartChoice, labels.toList(), checked) { which ->
            if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply()
            else {
                OpenOnStart.skipThisBoot(this)
                choices.edit().putString(OpenOnStart.KEY, apps[which - 1][1]).apply()
            }
            refresh()
        }
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private fun openOnStartLabel(): String {
        val pkg: String? = choices.getString(OpenOnStart.KEY, "")
        if (pkg!!.isEmpty()) return getString(R.string.off)
        try {
            val pm: PackageManager = getPackageManager()
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            return pkg
        }
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved,
     * whether these settings are left with Back or with the remote's Home button (which cancels the
     * activity result).
     */
    internal fun showGlass(dialog: AlertDialog) {
        dialog.show()

        val pad: Int = Math.round(16 * getResources().getDisplayMetrics().density)
        for (id: Int in
            intArrayOf(
                AlertDialog.BUTTON_POSITIVE,
                AlertDialog.BUTTON_NEGATIVE,
                AlertDialog.BUTTON_NEUTRAL,
            )) {
            val button: android.widget.Button? = dialog.getButton(id)
            if (button == null || button.getVisibility() != View.VISIBLE) continue
            button.setBackground(Liquid.Pill())
            button.setTextColor(getColorStateList(R.drawable.pill_text))
            button.setTypeface(getResources().getFont(R.font.outfit_medium))
            button.setPadding(pad, 0, pad, 0)
        }
        if (dialog.getListView() != null) {
            dialog.getListView().setSelector(Liquid.Choice())
            dialog.getListView().setDrawSelectorOnTop(false)
        }
    }

    private fun choosePack(next: IconPack) {
        if (IconPack.read(this) === next) return
        next.save(this)
        changed()
        if (wizard) showStep(false) else refreshSelectors()
    }

    private fun chooseStyle(next: Int) {
        if (next == Liquid.style(this)) return
        getSharedPreferences("appearance", 0).edit().putInt("glass_variant", next).apply()
        changed()
        recreate()
    }

    private fun changed() {
        setResult(RESULT_OK)
        choices
            .edit()
            .putLong(
                Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1,
            )
            .apply()
    }

    private fun setAdvanced(enabled: Boolean) {
        advancedEffects = enabled
        choices.edit().putBoolean("advanced_effects", enabled).apply()
        changed()
        refresh()
    }

    private var sidebar: SettingsSidebar? = null

    private var setupRail: SetupRail? = null

    private var wizard: Boolean = false

    public override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (setupRail != null && setupRail!!.key(event)) return true
        if (sidebar != null && sidebar!!.key(event)) return true
        return super.dispatchKeyEvent(event)
    }

    private var step: Int = 0

    protected override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        if (sidebar != null) out.putInt("pane", sidebar!!.page)
        out.putInt("step", step)
    }

    @JvmField internal var pendingUpdate: Runnable? = null

    protected override fun onResume() {
        super.onResume()
        if (pendingUpdate != null) {
            val resume: Runnable? = pendingUpdate
            pendingUpdate = null
            resume!!.run()
        }
        if (wizard) showStep(false)
    }

    public override fun onBackPressed() {
        if (wizard) previousStep()
        else if (sidebar != null && !sidebar!!.rail.hasFocus())
            sidebar!!.tabs[sidebar!!.page].requestFocus()
        else super.onBackPressed()
    }

    private fun previousStep() {
        if (step == 0) finishSetup()
        else {
            step--
            showStep(true)
        }
    }

    private fun finishSetup() {
        choices.edit().putBoolean(SETUP, true).apply()
        setResult(RESULT_OK)
        finish()
    }

    private fun isHome(): Boolean {
        val r: ResolveInfo? =
            getPackageManager()
                .resolveActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY,
                )
        return r != null &&
            r.activityInfo != null &&
            getPackageName().equals(r.activityInfo.packageName)
    }

    private fun homePicker(role: Boolean) {
        if (role && android.os.Build.VERSION.SDK_INT >= 29) {
            val rm: android.app.role.RoleManager? =
                getSystemService(android.app.role.RoleManager::class.java)
            if (
                rm != null &&
                    rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME) &&
                    !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)
            ) {
                try {
                    startActivityForResult(
                        rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME),
                        HOME_PICK,
                    )
                    return
                } catch (ignored: ActivityNotFoundException) {} catch (
                    ignored: SecurityException) {}
            }
        }
        try {
            startActivityForResult(Intent(Settings.ACTION_HOME_SETTINGS), HOME_PICK)
        } catch (e: ActivityNotFoundException) {
            showGlass(
                AlertDialog.Builder(this, R.style.GlassDialog)
                    .setTitle("Home selection unavailable")
                    .setMessage(
                        "This TV may restrict changing Home. Check Apps in system settings, or finish setup and open Astra from your apps."
                    )
                    .setPositiveButton(
                        "System settings",
                        { d, w -> open(Intent(Settings.ACTION_SETTINGS)) },
                    )
                    .setNegativeButton("Close", null)
                    .create()
            )
        } catch (e: SecurityException) {
            showGlass(
                AlertDialog.Builder(this, R.style.GlassDialog)
                    .setTitle("Home selection unavailable")
                    .setMessage(
                        "This TV may restrict changing Home. Check Apps in system settings, or finish setup and open Astra from your apps."
                    )
                    .setPositiveButton(
                        "System settings",
                        { d, w -> open(Intent(Settings.ACTION_SETTINGS)) },
                    )
                    .setNegativeButton("Close", null)
                    .create()
            )
        }
    }

    private fun appearancePicker(glass: Boolean) {
        val names: Array<String> = if (glass) STYLES else PACKS
        val selected: Int = if (glass) Liquid.style(this) else IconPack.read(this).ordinal
        val picker: AlertDialog =
            AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle(if (glass) "Glass style" else "Icon pack")
                .setSingleChoiceItems(
                    names,
                    selected,
                    { dialog, index ->
                        run {
                            dialog.dismiss()
                            if (glass) chooseStyle(index) else choosePack(IconPack.values()[index])
                        }
                    },
                )
                .create()
        showGlass(picker)
        picker.getListView().requestFocus()
        picker.getListView().setSelection(selected)
    }

    private fun previewPack(tile: android.widget.ImageView) {
        val pack: IconPack = IconPack.read(this)
        if (tile.getTag() === pack) return
        tile.setTag(pack)
        var art: android.graphics.drawable.Drawable? = getDrawable(R.drawable.astra_banner)
        if (pack !== IconPack.ORIGINAL) {
            val color: Int = Liquid.tone(0xff34499e.toInt())
            try {
                art =
                    com.gathin.tvhome.aurora.Aurora.render(
                        getResources(),
                        getPackageName(),
                        "Astra Launcher",
                        art,
                        getDrawable(R.mipmap.astra_icon),
                        color,
                        pack === IconPack.CLEAR ||
                            pack === IconPack.GLASS ||
                            pack === IconPack.SMOKED ||
                            pack === IconPack.FLUX,
                        pack === IconPack.LABELED,
                    )
                if (pack === IconPack.FLUX)
                    art = AuroraFlux.render(getResources(), getPackageName(), color, art)
                if (pack === IconPack.CLEAR) art = ClearGlass.render(getResources(), art)
                if (pack === IconPack.SMOKED)
                    art = SmokedGlass.render(getResources(), "Astra Launcher", art)
            } catch (ignored: RuntimeException) {
                art = getDrawable(R.drawable.astra_banner)
            }
        }
        tile.setBackground(if (pack === IconPack.GLASS) Liquid.Tile() else null)
        tile.setImageDrawable(art)
    }

    private fun showStep(focus: Boolean) {
        var title: String
        var help: String
        var button: String
        setupRail!!.update(step)
        val action: PreferenceRow = findViewById(R.id.stepAction)
        action.wallpaper(
            if (step == 2) BlueWaves.index(choices.getString(Config.WALLPAPER_CHOICE_KEY, null))
            else -1
        )
        val tile: android.widget.ImageView = findViewById(R.id.packPreview)
        findViewById<android.view.View>(R.id.stepLogo)
            .setVisibility(if (step == 4) View.GONE else View.VISIBLE)
        tile.setVisibility(if (step == 4) View.VISIBLE else View.GONE)
        when (step) {
            0 -> {
                title = "Welcome to Astra"
                help =
                    "How should Astra greet you on Home and the clock screensaver? You can leave your name blank."
                val name: String = Config.load(this).greetingName
                button = if (name.isEmpty()) "Add your name" else "Greeting name  \u00b7  " + name
                action.setOnClickListener({ v -> editPersonal(false) })
            }
            1 -> {
                title = "Local weather"
                help =
                    "Choose a city for the weather on Home and the screensaver. Forecasts come from Open-Meteo."
                val city: String = WeatherPill.city(this)
                val region: String = WeatherPill.region(this)
                button =
                    if (city.isEmpty()) "Choose a city"
                    else "Location  ·  " + city + (if (region.isEmpty()) "" else ", " + region)
                action.setOnClickListener({ v -> editPersonal(true) })
            }
            2 -> {
                title = "Wallpaper"
                help = "Choose a background for Home. Your selection appears behind this window."
                button =
                    "Wallpaper  \u00b7  " +
                        BlueWaves.label(choices.getString(Config.WALLPAPER_CHOICE_KEY, null))
                action.setOnClickListener({ v -> showWallpaperPicker() })
            }
            3 -> {
                title = "Glass style"
                help =
                    "Choose the finish for your panels, menus and dock. The window previews your selection."
                button = "Glass style  \u00b7  " + STYLES[Liquid.style(this)]
                action.setOnClickListener({ v -> appearancePicker(true) })
            }
            4 -> {
                title = "Icon pack"
                help =
                    "Choose how your apps look on Home. The Astra tile above previews the selected pack."
                previewPack(tile)
                button = "Icon pack  \u00b7  " + PACKS[IconPack.read(this).ordinal]
                action.setOnClickListener({ v -> appearancePicker(false) })
            }
            5 -> {
                title = "Permissions and access"
                help =
                    "Enable Wi-Fi details, Continue Watching and Now Playing. You can review each permission or leave it for later."
                val count: Int =
                    (if (granted(LOCATION)) 1 else 0) +
                        (if (granted(LISTINGS)) 1 else 0) +
                        (if (playbackAllowed()) 1 else 0)
                button = "Review permissions  \u00b7  " + count + " of 3 granted"
                action.setOnClickListener({ v -> showAccess(0) })
            }
            else -> {
                val home: Boolean = isHome()
                title = if (home) "You’re all set" else "Make Astra your Home"
                help =
                    if (home) "Astra Launcher is already your default Home app."
                    else
                        "Choose Astra Launcher in the Android prompt. If your TV limits Home selection, you can still finish setup."
                button = if (home) "Manage default Home" else "Set Astra as default Home"
                action.setOnClickListener({ v -> homePicker(!home) })
            }
        }
        (findViewById(R.id.stepLabel) as TextView).setText(
            "STEP  " + (step + 1) + " OF " + (LAST_STEP + 1)
        )
        (findViewById(R.id.stepTitle) as TextView).setText(title)
        (findViewById(R.id.stepHelp) as TextView).setText(help)
        action.setText(button)
        (findViewById(R.id.stepBack) as TextView).setText(if (step == 0) "Skip setup" else "Back")
        (findViewById(R.id.stepNext) as TextView).setText(
            if (step == LAST_STEP) "Finish" else "Continue"
        )
        if (focus) {
            if (step == LAST_STEP && isHome())
                findViewById<android.view.View>(R.id.stepNext).requestFocus()
            else action.requestFocus()
        }
    }

    private fun editPersonal(city: Boolean) {
        val field: android.widget.EditText = android.widget.EditText(this)
        field.setSingleLine(true)
        field.setTextColor(android.graphics.Color.WHITE)
        field.setFilters(
            arrayOf<android.text.InputFilter>(
                android.text.InputFilter.LengthFilter(if (city) 80 else 24)
            )
        )
        field.setText(if (city) WeatherPill.city(this) else Config.load(this).greetingName)
        field.setSelectAllOnFocus(true)
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE)
        val dialog: AlertDialog =
            AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle(if (city) "Weather location" else "Greeting name")
                .setMessage(
                    if (city) "Enter a city to search Open-Meteo."
                    else "Leave blank to hide your name."
                )
                .setView(field)
                .setPositiveButton(if (city) "Search" else "Save", null)
                .setNegativeButton("Cancel", null)
                .setNeutralButton(
                    "Reset",
                    { d, i ->
                        run {
                            val e: SharedPreferences.Editor = choices.edit()
                            if (city)
                                e.remove("weather_city")
                                    .remove("weather_region")
                                    .remove("weather_coords")
                            else e.remove("custom_greeting")
                            e.apply()
                            changed()
                            refresh()
                        }
                    },
                )
                .create()
        showGlass(dialog)
        val ok: android.widget.Button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        ok.setOnClickListener({ v ->
            run {
                val value: String = field.getText().toString().trim()
                if (!city) {
                    choices.edit().putString("custom_greeting", value).apply()
                    dialog.dismiss()
                    changed()
                    refresh()
                    return@run
                }
                if (value.length < 2) {
                    field.setError("Enter at least two characters")
                    return@run
                }
                ok.setEnabled(false)
                field.setEnabled(false)
                dialog.setMessage("Searching...")
                Thread(
                        {
                            run {
                                var conn: java.net.HttpURLConnection? = null
                                var hits: org.json.JSONArray? = null
                                try {
                                    val url: String =
                                        "https://geocoding-api.open-meteo.com/v1/search?count=10&language=en&name=" +
                                            android.net.Uri.encode(value)
                                    conn =
                                        java.net.URL(url).openConnection()
                                            as java.net.HttpURLConnection
                                    conn.setConnectTimeout(6000)
                                    conn.setReadTimeout(7000)
                                    java.util.Scanner(conn.getInputStream(), "UTF-8").use {
                                        sc: java.util.Scanner ->
                                        hits =
                                            org.json
                                                .JSONObject(sc.useDelimiter("\\A").next())
                                                .optJSONArray("results")
                                        if (hits == null) hits = org.json.JSONArray()
                                    }
                                } catch (ignored: Exception) {} finally {
                                    if (conn != null) conn.disconnect()
                                }
                                val results: org.json.JSONArray? = hits
                                runOnUiThread({
                                    run {
                                        if (isDestroyed() || isFinishing() || !dialog.isShowing())
                                            return@run
                                        if (results == null || results.length() == 0) {
                                            dialog.setMessage(
                                                if (results == null)
                                                    "Search unavailable. Try again."
                                                else "No matches. Try the city name alone."
                                            )
                                            ok.setEnabled(true)
                                            field.setEnabled(true)
                                            field.requestFocus()
                                            return@run
                                        }
                                        dialog.dismiss()
                                        val labels: Array<String> =
                                            arrayOfNulls<String>(results.length()) as Array<String>
                                        val regions: Array<String> =
                                            arrayOfNulls<String>(results.length()) as Array<String>
                                        run {
                                            var i: Int = 0
                                            while (i < labels.size) {
                                                val place: org.json.JSONObject =
                                                    results.optJSONObject(i)
                                                val area: String = place.optString("admin1", "")
                                                regions[i] =
                                                    (if (area.isEmpty()) "" else area + ", ") +
                                                        place.optString("country", "")
                                                labels[i] =
                                                    place.optString("name") + ", " + regions[i]
                                                i++
                                            }
                                        }
                                        showGlass(
                                            AlertDialog.Builder(this, R.style.GlassDialog)
                                                .setTitle("Choose location")
                                                .setItems(
                                                    labels,
                                                    { d, i ->
                                                        run {
                                                            val place: org.json.JSONObject =
                                                                results.optJSONObject(i)
                                                            choices
                                                                .edit()
                                                                .putString(
                                                                    "weather_city",
                                                                    place.optString("name"),
                                                                )
                                                                .putString(
                                                                    "weather_region",
                                                                    regions[i],
                                                                )
                                                                .putString(
                                                                    "weather_coords",
                                                                    place
                                                                        .optDouble("latitude")
                                                                        .toString() +
                                                                        "&longitude=" +
                                                                        place.optDouble("longitude"),
                                                                )
                                                                .apply()
                                                            changed()
                                                            refresh()
                                                        }
                                                    },
                                                )
                                                .create()
                                        )
                                    }
                                })
                            }
                        },
                        "CitySearch",
                    )
                    .start()
            }
        })
        field.setOnEditorActionListener({ v, id, event ->
            run {
                if (id != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return@run false
                if (ok.isEnabled()) ok.performClick()
                return@run true
            }
        })
        field.requestFocus()
    }

    private fun granted(key: String): Boolean {
        return checkSelfPermission(key) == PackageManager.PERMISSION_GRANTED
    }

    private fun enabledService(type: Class<*>): Boolean {
        val target: android.content.ComponentName = android.content.ComponentName(this, type)
        val services: String? =
            Settings.Secure.getString(
                getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        if (services != null)
            for (entry: String in services.split(":")) if (
                target.equals(android.content.ComponentName.unflattenFromString(entry))
            )
                return true
        return false
    }

    private fun playbackAllowed(): Boolean {
        val target: android.content.ComponentName =
            android.content.ComponentName(this, PlaybackAccess::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 27)
            return getSystemService(android.app.NotificationManager::class.java)
                .isNotificationListenerAccessGranted(target)
        val listeners: String? =
            Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners")
        if (listeners != null)
            for (entry: String in listeners.split(":")) if (
                target.equals(android.content.ComponentName.unflattenFromString(entry))
            )
                return true
        return false
    }

    private fun status(granted: Boolean): String {
        return if (granted) "Granted" else "Off"
    }

    private fun showAccess(selected: Int) {
        if (isFinishing() || isDestroyed()) return
        val rows: Array<String> =
            arrayOf(
                "Wi-Fi name and nearby networks   \u00b7   " + status(granted(LOCATION)),
                "Continue Watching   \u00b7   " + status(granted(LISTINGS)),
                "Now Playing   \u00b7   " + status(playbackAllowed()),
                "Home button   \u00b7   " + status(enabledService(HomeKeyService::class.java)),
                "App controls   \u00b7   " + status(enabledService(AppControlFocus::class.java)),
                "Input button   \u00b7   " + status(enabledService(InputKeyService::class.java)),
                "Default Home app",
                "Android app info",
            )
        val d: AlertDialog =
            AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle("Permissions and access")
                .setItems(rows, { dialog, i -> accessDetails(i) })
                .create()
        showGlass(d)
        d.getListView().requestFocus()
        d.getListView().setSelection(selected)
    }

    private fun appInfo(): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", getPackageName(), null),
        )
    }

    private fun accessSettings(intent: Intent, index: Int) {
        try {
            startActivityForResult(intent, ACCESS_REQUEST + index)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(
                    this,
                    "This TV does not expose that page. Check system settings.",
                    Toast.LENGTH_LONG,
                )
                .show()
            try {
                startActivityForResult(Intent(Settings.ACTION_SETTINGS), ACCESS_REQUEST + index)
            } catch (unavailable: ActivityNotFoundException) {
                showAccess(index)
            } catch (unavailable: SecurityException) {
                showAccess(index)
            }
        } catch (e: SecurityException) {
            Toast.makeText(
                    this,
                    "This TV does not expose that page. Check system settings.",
                    Toast.LENGTH_LONG,
                )
                .show()
            try {
                startActivityForResult(Intent(Settings.ACTION_SETTINGS), ACCESS_REQUEST + index)
            } catch (unavailable: ActivityNotFoundException) {
                showAccess(index)
            } catch (unavailable: SecurityException) {
                showAccess(index)
            }
        }
    }

    private fun accessDetails(i: Int) {
        if (i == 7) {
            accessSettings(appInfo(), i)
            return
        }
        if (i == 6) {
            accessSettings(Intent(Settings.ACTION_HOME_SETTINGS), i)
            return
        }
        val titles: Array<String> =
            arrayOf(
                "Location",
                "TV listings",
                "Notification access",
                "Home button",
                "App controls",
                "Input button",
            )
        val help: Array<String> =
            arrayOf(
                "Precise location lets Android share the Wi-Fi network name and nearby networks. Weather uses the city you choose. Device location must also be on.",
                "Allow Astra to read TV listings for Continue Watching. Apps must also publish their viewing history to Android TV.",
                "Select Astra Launcher Now Playing. Android grants broad notification access. Astra uses this listener for media sessions, track details and playback controls.",
                "Enable Home button only if you need remote redirection. This accessibility service can observe app changes and handle remote keys.",
                "Enable Astra Launcher app controls to focus Force stop or Clear cache in TV Settings. This accessibility service can inspect the settings screen. You confirm each action.",
                "Enable the Astra Launcher input service only for remotes that need input switching. This accessibility service can intercept remote keys.",
            )
        val permission: String = if (i == 0) LOCATION else LISTINGS
        val ask: Boolean = i < 2 && !granted(permission)
        val b: AlertDialog.Builder =
            AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle(titles[i])
                .setMessage(help[i])
                .setNegativeButton("Back", { d, w -> showAccess(i) })
                .setOnCancelListener({ d -> showAccess(i) })
                .setPositiveButton(
                    if (ask) "Request" else "Manage",
                    { d, w ->
                        run {
                            if (ask) {
                                val keys: Array<String> =
                                    if (i == 0)
                                        arrayOf<String>(
                                            android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                            LOCATION,
                                        )
                                    else arrayOf<String>(LISTINGS)
                                requestPermissions(keys, ACCESS_REQUEST + i)
                            } else if (i < 2) accessSettings(appInfo(), i)
                            else if (i == 2)
                                accessSettings(
                                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                                    i,
                                )
                            else accessSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), i)
                        }
                    },
                )
        if (i == 0)
            b.setNeutralButton(
                "Device location",
                { d, w -> accessSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), i) },
            )
        showGlass(b.create())
    }

    public override fun onRequestPermissionsResult(
        code: Int,
        permissions: Array<String>,
        results: IntArray,
    ) {
        super.onRequestPermissionsResult(code, permissions, results)
        val i: Int = code - ACCESS_REQUEST
        if (i != 0 && i != 1) return
        if (wizard) showStep(false)
        if (granted(if (i == 0) LOCATION else LISTINGS)) {
            changed()
            showAccess(i)
            return
        }
        showGlass(
            AlertDialog.Builder(this, R.style.GlassDialog)
                .setTitle("Access still off")
                .setMessage(
                    "You can keep using Astra. To review this permission, open App info and choose Permissions if available."
                )
                .setPositiveButton("App info", { d, w -> accessSettings(appInfo(), i) })
                .setNegativeButton("Back", { d, w -> showAccess(i) })
                .setOnCancelListener({ d -> showAccess(i) })
                .create()
        )
    }

    protected override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        if (code == 5900) {
            recreate()
            return
        }
        if (code == HOME_PICK) {
            showStep(false)
            return
        }
        val i: Int = code - ACCESS_REQUEST
        if (i >= 0 && i < 8) showAccess(i)
    }

    private fun chooseSource() {
        Dashboard.pool.execute({
            run {
                val feeds: MutableList<Dashboard.Feed> = Dashboard.feeds(this)
                val auto: Dashboard.Feed? = Dashboard.choose(feeds, "")
                val labels: Array<String> = arrayOfNulls<String>(feeds.size + 1) as Array<String>
                labels[0] =
                    "Automatic  \u00b7  " + (if (auto == null) "No Nuvio detected" else auto.name)
                val current: String? = choices.getString(Dashboard.SOURCE, "")
                var selected: Int = if (current!!.isEmpty()) 0 else -1
                run {
                    var i: Int = 0
                    while (i < feeds.size) {
                        val f: Dashboard.Feed = feeds.get(i)
                        labels[i + 1] = f.name + "  (" + f.rows().size + ")\n" + f.pkg
                        if (current.equals(f.pkg)) selected = i + 1
                        i++
                    }
                }
                val checked: Int = selected
                runOnUiThread({
                    run {
                        if (isFinishing() || isDestroyed() || !hasWindowFocus()) return@run
                        menus.show(findViewById(R.id.continueSource), labels.toList(), checked) { i
                            ->
                            val edit = choices.edit()
                            if (i == 0) edit.remove(Dashboard.SOURCE)
                            else edit.putString(Dashboard.SOURCE, feeds[i - 1].pkg)
                            edit.apply()
                            changed()
                            refresh()
                        }
                    }
                })
            }
        })
    }

    private fun refresh() {
        if (wizard) {
            showStep(false)
            return
        }
        (findViewById(R.id.snowChoice) as TextView).setText(
            "Falling snow  \u00b7  " + (if (choices.getBoolean(DockSnow.KEY, true)) "On" else "Off")
        )
        (findViewById(R.id.lightsChoice) as TextView).setText(
            "Christmas lights  \u00b7  " +
                (if (choices.getBoolean(ChristmasLights.KEY, true)) "On" else "Off")
        )
        val source: String? = choices.getString(Dashboard.SOURCE, "")
        (findViewById(R.id.continueSource) as TextView).setText(
            "Continue Watching source  \u00b7  " + (if (source!!.isEmpty()) "Automatic" else source)
        )
        val name: String = Config.load(this).greetingName
        (findViewById(R.id.greetingChoice) as TextView).setText(
            "Greeting name  \u00b7  " + (if (name.isEmpty()) "Hidden" else name)
        )
        (findViewById(R.id.cityChoice) as TextView).setText(
            "Weather location  \u00b7  " + WeatherPill.city(this)
        )
        (findViewById(R.id.splashChoice) as TextView).setText(
            "Splash animation  \u00b7  " +
                (if (choices.getBoolean(AstraSplash.KEY, true)) "On" else "Off")
        )
        (findViewById(R.id.nowLayout) as TextView).setText(
            "Now Playing  ·  " + WidgetStyle.read(choices, NowPlaying.SPOTLIGHT).label
        )
        (findViewById(R.id.continueLayout) as TextView).setText(
            "Continue Watching  ·  " + WidgetStyle.read(choices, Dashboard.SPOTLIGHT).label
        )
        refreshSelectors()

        (findViewById(R.id.saverBrightness) as TextView).setText(
            "Screensaver brightness   ·   " + ClockScene.LEVELS[ClockScene.dimLevel(choices)]
        )
        animationsChoice.setText(
            getString(
                R.string.animations_state,
                getString(if (animations) R.string.on else R.string.off),
            )
        )
        advancedChoice.setText(
            getString(
                R.string.advanced_effects_state,
                getString(if (advancedEffects) R.string.on else R.string.off),
            )
        )
        advancedChoice.setEnabled(animations)
        advancedChoice.setAlpha(if (animations) 1f else 0.5f)
        val wallpaperCurrent: String? = choices.getString(Config.WALLPAPER_CHOICE_KEY, null)
        (wallpaperChoice as PreferenceRow).wallpaper(BlueWaves.index(wallpaperCurrent))
        wallpaperChoice.setText(
            getString(R.string.wallpaper_state, BlueWaves.label(wallpaperCurrent))
        )
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()))
        followThemeChoice.setSelected(!hasOnTvChoices())
    }

    private fun hasOnTvChoices(): Boolean {
        return choices.contains("columns") ||
            choices.contains(Config.ROWS_BELOW_DOCK_KEY) ||
            choices.contains("animations") ||
            choices.contains("advanced_effects") ||
            choices.contains(Config.WALLPAPER_CHOICE_KEY) ||
            choices.contains(Config.DOCK_OPACITY_KEY) ||
            choices.contains(NowPlaying.SPOTLIGHT) ||
            choices.contains(NowPlaying.SPOTLIGHT + "_style") ||
            choices.contains(Dashboard.SOURCE) ||
            choices.contains(Dashboard.SPOTLIGHT) ||
            choices.contains(Dashboard.SPOTLIGHT + "_style") ||
            choices.contains("custom_greeting") ||
            choices.contains("weather_city") ||
            choices.contains(DockSnow.KEY) ||
            choices.contains(ChristmasLights.KEY) ||
            choices.contains(AstraSplash.KEY) ||
            choices.contains(ClockScene.DIM_KEY) ||
            choices.contains(Config.CLOCK_FORMAT_KEY) ||
            choices.contains(OpenOnStart.KEY)
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        @JvmField
        internal val EXTRA_REORDER: String = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS"

        private val DOCK_OPACITIES: IntArray = intArrayOf(100, 70, 50, 30)

        private val CLOCK_FORMATS: Array<String> = arrayOf("system", "12", "24")

        @JvmStatic
        private fun indexOf(images: MutableList<File>, name: String?): Int {
            if (name == null) return -1
            run {
                var i: Int = 0
                while (i < images.size) {
                    if (images.get(i).getName().equals(name)) return i
                    i++
                }
            }
            return -1
        }

        @JvmField internal val SETUP: String = "astra_setup"

        private val LAST_STEP: Int = 6

        private val STYLES: Array<String> =
            arrayOf("Liquid Glass", "Frosted Glass", "Soft Glass", "Clear Reflective")

        private val PACKS: Array<String> =
            arrayOf(
                "Original",
                "Aurora",
                "Glass",
                "Smoked Glass",
                "Aurora Flux",
                "Aurora Labels",
                "Clear Liquid Glass",
            )

        private val HOME_PICK: Int = 5901

        private val LOCATION: String = android.Manifest.permission.ACCESS_FINE_LOCATION

        private val LISTINGS: String = "android.permission.READ_TV_LISTINGS"

        private val ACCESS_REQUEST: Int = 5810
    }
}
