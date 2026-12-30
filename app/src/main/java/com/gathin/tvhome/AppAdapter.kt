package com.gathin.tvhome

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import java.util.ArrayList
import java.util.Arrays
import java.util.Collections
import java.util.HashMap
import java.util.HashSet

/**
 * App tiles. The first {@link MainActivity#COLUMNS} positions are the pinned dock (favourites,
 * fixed order, then empty slots up to a full row, see {@link DockSlots}), then the module cards the
 * owner chose to show (by label), the rest is alphabetical.
 */
public open class AppAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder> {

    internal interface TileListener {
        fun onTileFocused(position: Int, card: View)

        /**
         * Called for a D-pad direction key on a tile. Return true when handled (focus stays put).
         */
        fun onTileVerticalKey(position: Int, keyCode: Int): Boolean

        fun onLibraryRequested()

        fun onLibraryFocused()

        /**
         * Hold OK on a tile: the activity shows the tile menu (move, remove from Home, app info).
         */
        fun onTileLongPress(position: Int, card: View?)

        fun onLibraryUp()

        /**
         * A tile whose launch_actions entry is "input:<id>": switch to that TV input instead of
         * opening an app.
         */
        fun onOpenInput(inputId: String)
    }

    final internal class Entry {

        @JvmField internal val kind: Int

        @JvmField internal val label: String

        @JvmField internal val component: ComponentName

        @JvmField internal val pkg: String

        @JvmField internal val banner: Drawable?

        @JvmField internal var packedIcon: Drawable? = null

        @JvmField internal val icon: Drawable?

        /**
         * Text under the tile when it is focused in the grid: the label, plus the caption for a
         * card.
         */
        @JvmField internal val name: String

        /**
         * Ambient glow colour; 0 until sampled from the banner, or the card's accent from the
         * start.
         */
        @JvmField internal var ambient: Int = 0

        /** uniform_tiles card fill, top and bottom colour; null until sampled from the icon. */
        @JvmField internal var backdrop: IntArray? = null

        internal constructor(
            label: String,
            component: ComponentName,
            banner: Drawable?,
            icon: Drawable?,
        ) : this(APP, label, component, banner, icon, null, 0) {}

        internal constructor(
            kind: Int,
            label: String,
            component: ComponentName,
            banner: Drawable?,
            icon: Drawable?,
            caption: String?,
            accent: Int,
        ) {
            this.kind = kind
            this.label = label
            this.component = component
            this.pkg = component.getPackageName()
            this.banner = banner
            this.icon = icon
            this.name = if (caption == null) label else label + " \u00B7 " + caption
            this.ambient = accent
        }

        companion object {
            @JvmField internal val APP: Int = 0
            @JvmField internal val HOME_SETTINGS: Int = 1
            @JvmField internal val CARD: Int = 2
            @JvmField internal val EMPTY: Int = 3
        }
    }

    private val ctx: Context

    private val pack: IconPack

    private val rowsBelowDock: Int

    private val dockTitle: Boolean

    /**
     * The owner's saved order (reorder button, Order): key -> rank. Empty when there is none or it
     * no longer applies.
     */
    private var savedRanks: MutableMap<String, Int> = Collections.emptyMap()

    /**
     * Dock size recorded with the saved order (Order.docked), or -1: then dock_apps says which
     * tiles are docked.
     */
    private var savedDocked: Int = -1

    /** Reorder mode: no empty dock slots, so every position holds a tile that can move. */
    private var reordering: Boolean = false

    private val listener: TileListener

    private val dockSize: Int

    /**
     * config dock_row: false makes the dock apps the first tiles of one plain grid (names shown, no
     * empty slots).
     */
    private val dockRow: Boolean

    /** config single_row: tiles sit in one sideways row, each as wide as a grid column would be. */
    private val singleRow: Boolean

    /** config always_show_names: the alpha of an unfocused tile's name (0 hides it). */
    private val restNameAlpha: Float

    /** cinematic_home: only then does a launch record the last-opened app the shelf uses. */
    private val cinematic: Boolean

    /** Dock order (config.xml dock_apps, or a theme's config.json). */
    private val favourites: MutableList<String>

    /** Grid apps fill the dock slots dock_apps leaves free (config.xml, fill_dock). */
    private val fillDock: Boolean

    /** Dock apps found at the last reload, and the empty slots after them. */
    private var docked: Int = 0
    private var emptySlots: Int = 0

    /** Never shown as tiles (res/values/config.xml, hidden_apps). */
    private val hidden: MutableSet<String>

    /**
     * Apps pre-seeded into the App library's "added" set (config.xml library_apps); empty by
     * default.
     */
    private val libraryPreload: MutableSet<String>

    private val animations: Boolean

    private val advancedEffects: Boolean

    private val showLibrary: Boolean

    /**
     * Packages with a leanback entry at the last reload(): their tiles launch with the leanback
     * category.
     */
    private var leanbackPackages: MutableSet<String> = HashSet()

    private val showHomeSettings: Boolean

    /** Calmer motion for weak GPUs (config.xml, reduced_motion): no overshoot, shorter fades. */
    private val reducedMotion: Boolean

    /** The focus zoom may overshoot (config.xml, focus_overshoot). */
    private val focusOvershoot: Boolean

    /**
     * Package to the action its tile sends instead of the start screen (config.xml,
     * launch_actions).
     */
    private val launchActions: MutableMap<String, String>

    /**
     * Hold OK opens the activity's tile menu (config.xml, tile_menu); false opens App info, as
     * before.
     */
    private val tileMenu: Boolean

    /**
     * Tile names and bundled banners that replace the app's own (config.xml, app_labels and
     * app_banners).
     */
    private val appLabels: MutableMap<String, String>
    private val appBanners: MutableMap<String, String>

    /**
     * Every app tile is its icon on a card tinted from that icon, never its banner (config.xml,
     * uniform_tiles).
     */
    private val uniformTiles: Boolean

    /**
     * Packages drawn from their icon and name even when they have a banner (config.xml icon_tiles).
     */
    private val iconTiles: MutableSet<String>

    private val items: MutableList<Entry> = ArrayList()

    internal constructor(ctx: Context, listener: TileListener, dockSize: Int, cfg: Config) {
        this.ctx = ctx
        pack = IconPack.read(ctx)
        this.listener = listener
        this.dockSize = dockSize
        this.favourites = cfg.dockApps
        this.fillDock = cfg.fillDock
        this.hidden = HashSet(cfg.hiddenApps)
        this.libraryPreload = HashSet(cfg.libraryApps)
        this.animations = cfg.animations
        this.advancedEffects = cfg.animations && cfg.advancedEffects
        this.showHomeSettings = cfg.showHomeSettingsShortcut
        this.showLibrary =
            LibraryApps.showPill(cfg.appLibrary, cfg.libraryButton, cfg.showLibraryPill)
        this.reducedMotion = cfg.reducedMotion
        this.focusOvershoot = cfg.focusOvershoot
        this.rowsBelowDock = cfg.rowsBelowDock
        this.dockTitle = cfg.dockTitle
        this.dockRow = cfg.dockRow
        this.singleRow = cfg.singleRow
        this.restNameAlpha = if (cfg.alwaysShowNames) 0.75f else 0f
        this.cinematic = cfg.cinematicHome
        this.launchActions = cfg.launchActions
        this.iconTiles =
            HashSet(Arrays.asList(*ctx.getResources().getStringArray(R.array.icon_tiles)))
        this.tileMenu = cfg.tileMenu
        this.appLabels = cfg.appLabels
        this.appBanners = cfg.appBanners
        this.uniformTiles = cfg.uniformTiles
        // Tiles keep their identity across reload(), so a focused tile stays on its app instead of
        // its view being rebound to whatever app now sits in that slot.
        setHasStableIds(true)
    }

    /**
     * Rebuilds the tiles. A shown module card stands in for every tile of its package (same
     * component, so focus follows it); hidden_apps wins over a card, and a card's package in
     * dock_apps takes that slot.
     */
    internal open fun reload(cards: MutableList<Cards.Card>, leanback: MutableList<ResolveInfo>) {
        val pm: PackageManager = ctx.getPackageManager()
        // The LEANBACK query is shared with the module-card check (MainActivity); copy it before
        // adding
        // library apps so the caller's list stays as it was.
        val found: MutableList<ResolveInfo> = ArrayList(leanback)
        val store: ResolveInfo? =
            pm.resolveActivity(Intent(AMAZON_STORE_ACTION).setPackage(AMAZON_STORE), 0)
        if (store != null) found.add(store)
        val tvPackages: MutableSet<String> = HashSet()
        for (ri: ResolveInfo in found) if (ri.activityInfo != null)
            tvPackages.add(ri.activityInfo.packageName)
        leanbackPackages = tvPackages
        // Copy before merging: LibraryApps.load() may return an immutable empty set (#419).
        val added: MutableSet<String> = HashSet(LibraryApps.load(ctx))
        added.addAll(libraryPreload)
        val removed: MutableSet<String> = LibraryApps.loadRemoved(ctx)
        if (!added.isEmpty()) {
            val seen: MutableSet<String> = HashSet(tvPackages)
            for (ri: ResolveInfo in
                pm.queryIntentActivities(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                    0,
                )) {
                if (
                    ri.activityInfo != null &&
                        added.contains(ri.activityInfo.packageName) &&
                        seen.add(ri.activityInfo.packageName)
                )
                    found.add(ri)
            }
        }
        val cardByPkg: MutableMap<String, Cards.Card> = HashMap()
        for (c: Cards.Card in cards) cardByPkg.put(c.pkg, c)
        val fresh: MutableList<Entry> = ArrayList()
        // Some system apps declare two leanback entry points under one name (Sony's Timers & Clock
        // on the
        // BRAVIA VU31), which would show as two identical tiles: keep the first per package and
        // label.
        val seen: MutableSet<String> = HashSet()
        for (ri: ResolveInfo in found) {
            if (ri.activityInfo == null) continue
            val pkg: String = ri.activityInfo.packageName
            if (
                pkg.equals(ctx.getPackageName()) ||
                    !ri.activityInfo.exported ||
                    !LibraryApps.visible(
                        tvPackages.contains(pkg),
                        hidden.contains(pkg),
                        added.contains(pkg),
                        removed.contains(pkg),
                    )
            )
                continue
            val component: ComponentName = ComponentName(pkg, ri.activityInfo.name)
            val card: Cards.Card? = cardByPkg.get(pkg)
            if (card != null && !card.component!!.equals(component)) continue
            // the card stands in for this tile
            // Same cleaner as the card prompt: an app label with a bidi override or line separator
            // must not
            // redraw the tile name as something else (#117).
            val label: String =
                if (card != null) card.label
                else
                    Cards.cleanLabel(
                        if (appLabels.containsKey(pkg)) appLabels.get(pkg)
                        else ri.loadLabel(pm).toString(),
                        pkg,
                    )
            if (!seen.add(pkg + '\n' + label)) continue
            var banner: Drawable? = null
            // uniform_tiles draws the icon, so an app's banner is never loaded. A module card keeps
            // its banner.
            if (!(uniformTiles && card == null)) {
                banner = bundledBanner(appBanners.get(pkg))
                if (banner == null)
                    banner =
                        if (iconTiles.contains(pkg)) iconBanner(ri.loadIcon(pm))
                        else loadBanner(pm, ri)
            }
            // The icon is only drawn (and sampled for the glow) when there is no banner, so a tile
            // with a
            // banner skips loading and decoding it.
            val icon: Drawable? = if (banner == null) ri.loadIcon(pm) else null
            if (card != null) {
                fresh.add(
                    Entry(Entry.CARD, label, component, banner, icon, card.caption, card.accent)
                )
            } else {
                fresh.add(Entry(label, component, banner, icon))
            }
        }
        Collections.sort(
            fresh,
            { a, b ->
                run {
                    // The owner's own order first; tiles it does not know (new installs) follow by
                    // the rule below.
                    val saved: Int =
                        Order.compare(
                            savedRanks,
                            a.component.flattenToShortString(),
                            b.component.flattenToShortString(),
                        )
                    if (saved != 0) return@run saved
                    val fa: Int = favourites.indexOf(a.pkg)
                    val fb: Int = favourites.indexOf(b.pkg)
                    if (fa >= 0 || fb >= 0) {
                        if (fa < 0) return@run 1
                        if (fb < 0) return@run -1
                        return@run Integer.compare(fa, fb)
                    }
                    // Cards come right after the configured dock apps, before the alphabetical
                    // grid.
                    val ca: Boolean = a.kind == Entry.CARD
                    val cb: Boolean = b.kind == Entry.CARD
                    if (ca != cb) return@run if (ca) -1 else 1
                    return@run a.label.compareTo(b.label, ignoreCase = true)
                }
            },
        )
        // Retain the optional Default-home tile until dependent tile-ordering work is merged.
        if (
            showHomeSettings && pm.resolveActivity(Intent(Settings.ACTION_HOME_SETTINGS), 0) != null
        ) {
            fresh.add(
                Entry(
                    Entry.HOME_SETTINGS,
                    ctx.getString(R.string.home_settings),
                    ComponentName(ctx, HomeSettingsActivity::class.java),
                    null,
                    ctx.getDrawable(R.drawable.ic_home_settings),
                    null,
                    0,
                )
            )
        }
        docked = 0
        while (docked < fresh.size && isDocked(fresh.get(docked))) docked++
        emptySlots =
            if (dockRow && !reordering) DockSlots.empty(docked, dockSize, fresh.size, fillDock)
            else 0
        run {
            var i: Int = 0
            while (i < emptySlots) {
                fresh.add(
                    docked + i,
                    Entry(
                        Entry.EMPTY,
                        "",
                        ComponentName(ctx, "empty-dock-slot-" + i),
                        null,
                        null,
                        null,
                        0,
                    ),
                )
                i++
            }
        }
        items.clear()
        items.addAll(fresh)
        notifyDataSetChanged()
    }

    /**
     * icon_tiles: the app's icon centred on a dark banner-shaped tile, for apps whose own banner
     * crops badly.
     */
    private fun iconBanner(icon: Drawable): Drawable {
        val w: Int = 320
        val h: Int = 180
        val side: Int = 104
        val bmp: android.graphics.Bitmap =
            android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas: android.graphics.Canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(0xFF15202B.toInt())
        icon.setBounds((w - side) / 2, (h - side) / 2, (w + side) / 2, (h + side) / 2)
        icon.draw(canvas)
        return android.graphics.drawable.BitmapDrawable(ctx.getResources(), bmp)
    }

    /**
     * A banner_* drawable bundled with the launcher, or null for none or a name that is not one.
     */
    private fun bundledBanner(name: String?): Drawable? {
        if (name == null || !name.startsWith("banner_")) return null
        val id: Int = ctx.getResources().getIdentifier(name, "drawable", ctx.getPackageName())
        return if (id != 0) ctx.getDrawable(id) else null
    }

    private fun loadBanner(pm: PackageManager, ri: ResolveInfo): Drawable? {
        var id: Int = ri.activityInfo.banner
        if (id == 0) id = ri.activityInfo.applicationInfo.banner
        var banner: Drawable? = null
        if (id != 0) {
            try {
                val resources: Resources =
                    pm.getResourcesForApplication(ri.activityInfo.applicationInfo)
                // Keep at least xhdpi detail rather than downsampling artwork before the focus
                // zoom.
                val density: Int =
                    Math.max(
                        DisplayMetrics.DENSITY_XHIGH,
                        ctx.getResources().getDisplayMetrics().densityDpi,
                    )
                banner = resources.getDrawableForDensity(id, density, null)
            } catch (ignored: PackageManager.NameNotFoundException) {} catch (
                ignored: Resources.NotFoundException) {}
        }
        if (banner == null) banner = ri.activityInfo.loadBanner(pm)
        // A square "banner" counts as none: the tile shows the app's icon and name instead of a
        // blur.
        return if (
            banner != null &&
                isBannerShaped(banner.getIntrinsicWidth(), banner.getIntrinsicHeight())
        )
            banner
        else null
    }

    /** Lets go of every tile and its artwork (Home is in the background and memory is short). */
    internal open fun clear() {
        items.clear()
        notifyDataSetChanged()
    }

    public open override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): RecyclerView.ViewHolder {
        if (viewType == 1) {
            val row: View =
                LayoutInflater.from(ctx).inflate(R.layout.row_app_library, parent, false)
            val button: View = row.findViewById(R.id.btnLibrary)
            button.setOnClickListener({ v -> listener.onLibraryRequested() })
            button.setOnFocusChangeListener({ v, focused ->
                run { if (focused) listener.onLibraryFocused() }
            })
            button.setOnKeyListener({ v, key, event ->
                run {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return@run false
                    if (key == KeyEvent.KEYCODE_DPAD_UP) listener.onLibraryUp()
                    return@run key == KeyEvent.KEYCODE_DPAD_UP ||
                        key == KeyEvent.KEYCODE_DPAD_DOWN ||
                        key == KeyEvent.KEYCODE_DPAD_LEFT ||
                        key == KeyEvent.KEYCODE_DPAD_RIGHT
                }
            })
            return object : RecyclerView.ViewHolder(row) {}
        }
        val v: View =
            LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false)
        val density: Float = parent.getResources().getDisplayMetrics().density
        val width: Int = if (parent.getWidth() > 0) parent.getWidth() else parent.getMeasuredWidth()
        val inner: Int = width - parent.getPaddingLeft() - parent.getPaddingRight()
        val w: Int =
            tileWidthPx(
                inner,
                parent.getHeight(),
                dockSize,
                rowsBelowDock,
                dockTitle,
                dockRow,
                density,
            )
        val h: Int = tileHeightPx(w)
        val card: View = v.findViewById(R.id.card)
        val cardLp: ViewGroup.LayoutParams = card.getLayoutParams()
        cardLp.width = w
        cardLp.height = h
        card.setLayoutParams(cardLp)
        val name: View = v.findViewById(R.id.name)
        val nameLp: ViewGroup.MarginLayoutParams =
            name.getLayoutParams() as ViewGroup.MarginLayoutParams
        nameLp.width = w
        (name as android.widget.TextView).setShadowLayer(
            4 * density,
            0f,
            density,
            0xef000000.toInt(),
        )
        (name as android.widget.TextView).setTypeface(
            ctx.getResources().getFont(R.font.outfit_medium)
        )
        nameLp.topMargin = h + Math.round((if (dockRow) 7 else 4) * density)
        if (!dockRow) {
            // Compact spacing (COMPACT_ITEM_EXTRA_DP): 4dp item padding and a 20dp name instead of
            // 8dp and 22dp.
            nameLp.height = Math.round(20 * density)
            val pad: Int = Math.round(4 * density)
            v.setPadding(v.getPaddingLeft(), pad, v.getPaddingRight(), pad)
        }
        name.setLayoutParams(nameLp)
        // A sideways row would stretch a match_parent item across the whole screen: give it a grid
        // column's width.
        if (singleRow) v.getLayoutParams().width = inner / dockSize
        if (uniformTiles) {
            // tvOS-style tile: a large centred mark, no caption inside the card.
            val icon: View = v.findViewById(R.id.icon)
            val iconLp: FrameLayout.LayoutParams =
                icon.getLayoutParams() as FrameLayout.LayoutParams
            iconLp.width = Math.round(h * ICON_SHARE).also { iconLp.height = it }
            iconLp.bottomMargin = 0
            icon.setLayoutParams(iconLp)
        } else if (h < Math.round(DESIGN_H_DP * density)) {
            // Shrunk tiles (e.g. 5 or 6 columns): scale icon and bottom margin proportionally with
            // tile height so the label does not overlap the icon.
            val icon: View = v.findViewById(R.id.icon)
            val iconLp: FrameLayout.LayoutParams =
                icon.getLayoutParams() as FrameLayout.LayoutParams
            val scale: Float = h.toFloat() / (DESIGN_H_DP * density)
            iconLp.width = Math.round(48f * density * scale).also { iconLp.height = it }
            iconLp.bottomMargin = Math.round(14f * density * scale)
            icon.setLayoutParams(iconLp)
            val label: View = v.findViewById(R.id.label)
            label.setPadding(
                label.getPaddingLeft(),
                label.getPaddingTop(),
                label.getPaddingRight(),
                Math.round(4f * density),
            )
        }
        return Holder(
            v,
            listener,
            animations,
            advancedEffects,
            reducedMotion,
            restNameAlpha,
            focusOvershoot,
        )
    }

    @SuppressWarnings("deprecation")
    public open override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (isLibraryAt(position)) return
        val h: Holder = holder as Holder
        val e: Entry = items.get(position)
        if (e.kind == Entry.EMPTY) {
            // A free dock slot keeps its place in the row and the band, but shows nothing and takes
            // no focus.
            h.card.setVisibility(View.INVISIBLE)
            h.card.setFocusable(false)
            h.name.setVisibility(View.INVISIBLE)
            h.banner.setImageDrawable(null)
            h.icon.setImageDrawable(null)
            h.card.setOnClickListener(null)
            h.card.setOnLongClickListener(null)
            return
        }
        h.card.setVisibility(View.VISIBLE)
        h.card.setFocusable(true)
        h.name.setText(e.name)
        // A focused dock tile uses the glass outline alone unless a theme explicitly pins labels.
        val dockKind: Boolean = DockSlots.inDockRow(dockRow, singleRow, position, dockSize)
        h.name.setVisibility(if (dockKind && restNameAlpha == 0f) View.INVISIBLE else View.VISIBLE)
        h.inDock = dockKind
        val focused: Boolean = h.card.isFocused()
        // a rebind after reload() can hit the focused tile
        h.name.setAlpha(if (focused) 1f else restNameAlpha)
        h.card.setScaleX(if (focused && animations) focusScale() else 1f)
        h.card.setScaleY(if (focused && animations) focusScale() else 1f)
        h.card.setTranslationY(
            if (focused && advancedEffects)
                Motion.lift(dockKind, ctx.getResources().getDisplayMetrics().density)
            else 0f
        )
        h.card.setTranslationZ(
            if (focused && advancedEffects) 12f * ctx.getResources().getDisplayMetrics().density
            else 0f
        )
        h.banner.setScaleX(if (focused && advancedEffects && !pack.includesName()) 1.035f else 1f)
        h.banner.setScaleY(if (focused && advancedEffects && !pack.includesName()) 1.035f else 1f)
        if (pack !== IconPack.ORIGINAL && (e.kind == Entry.APP || e.kind == Entry.HOME_SETTINGS)) {
            if (e.packedIcon == null) {
                try {
                    var badge: Drawable? = e.icon
                    if (badge == null)
                        try {
                            badge = ctx.getPackageManager().getApplicationIcon(e.pkg)
                        } catch (ignored: Exception) {}
                    e.packedIcon =
                        com.gathin.tvhome.aurora.Aurora.render(
                            ctx.getResources(),
                            e.pkg,
                            e.label,
                            e.banner,
                            badge,
                            ambientColorAt(position),
                            pack === IconPack.CLEAR ||
                                pack === IconPack.GLASS ||
                                pack === IconPack.SMOKED ||
                                pack === IconPack.FLUX,
                            pack === IconPack.LABELED,
                        )
                    if (pack === IconPack.FLUX)
                        e.packedIcon =
                            AuroraFlux.render(
                                ctx.getResources(),
                                e.pkg,
                                ambientColorAt(position),
                                e.packedIcon!!,
                            )
                    if (pack === IconPack.CLEAR)
                        e.packedIcon = ClearGlass.render(ctx.getResources(), e.packedIcon!!)
                    if (pack === IconPack.SMOKED)
                        e.packedIcon =
                            SmokedGlass.render(ctx.getResources(), e.label, e.packedIcon!!)
                } catch (ex: RuntimeException) {
                    android.util.Log.w("Aurora", "Original artwork for " + e.pkg, ex)
                }
            }
        }
        // A fully opaque banner covers the whole card (centerCrop), so the card's own fill under it
        // is drawn for
        // nothing on every frame; keep it under banners with transparent parts and under icon
        // tiles.
        h.card.setBackground(
            if (e.banner != null && e.banner.getOpacity() == PixelFormat.OPAQUE) null
            else h.cardBackground
        )
        if ((pack.includesName() || pack === IconPack.CLEAR) && e.packedIcon != null) {
            h.card.setBackground(null)
            h.name.setVisibility(View.INVISIBLE)
        } else if (pack === IconPack.GLASS && e.packedIcon != null) {
            h.card.setBackground(h.cardBackground)
        } else if (uniformTiles && e.banner == null) {
            if (e.backdrop == null) e.backdrop = backdrop(e.icon, ambientColorAt(position))
            h.card.setBackground(
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, e.backdrop)
            )
        }
        if (e.packedIcon != null || e.banner != null) {
            h.icon.setImageDrawable(null)
            h.banner.setImageDrawable(if (e.packedIcon != null) e.packedIcon else e.banner)
            h.banner.setVisibility(View.VISIBLE)
            h.icon.setVisibility(View.GONE)
            h.label.setVisibility(View.GONE)
        } else {
            h.banner.setImageDrawable(null)
            h.banner.setVisibility(View.GONE)
            h.icon.setImageDrawable(e.icon)
            h.icon.setVisibility(View.VISIBLE)
            h.label.setText(e.label)
            h.label.setVisibility(if (uniformTiles) View.GONE else View.VISIBLE)
        }
        h.card.setOnClickListener({ v -> launch(e) })
        h.card.setOnLongClickListener({ v ->
            run {
                if (tileMenu) {
                    val pos: Int = h.getBindingAdapterPosition()
                    if (pos != RecyclerView.NO_POSITION) listener.onTileLongPress(pos, v)
                    return@run true
                }
                val i: Intent =
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + e.pkg),
                    )
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    ctx.startActivity(i)
                } catch (ignored: ActivityNotFoundException) {}
                return@run true
            }
        })
    }

    /**
     * Opens the tile's activity by explicit component, with no extras: a card can name nothing
     * else.
     */
    @SuppressWarnings("deprecation")
    private fun launch(e: Entry) {
        if (e.kind == Entry.HOME_SETTINGS) {
            ctx.startActivity(
                Intent(ctx, HomeSettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        var i: Intent =
            Intent(Intent.ACTION_MAIN)
                .setComponent(e.component)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                )
        // TV apps launch with the same leanback intent as from the stock launcher or the remote, so
        // an app
        // already running resumes instead of restarting; only phone apps added from the library use
        // plain MAIN.
        if (leanbackPackages.contains(e.pkg)) i.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        var action: String? = launchActions.get(e.pkg)
        if (action == null && AMAZON_STORE.equals(e.pkg)) action = AMAZON_STORE_ACTION
        val inputId: String? = LaunchActions.inputId(action)
        if (inputId != null) {
            listener.onOpenInput(inputId)
            return
        }
        if (action != null) {
            // NEW_TASK only: with RESET_TASK_IF_NEEDED, Android just brings a running task of the
            // app to the front
            // ("Activity not started"), so the screen never opens while the app is up, e.g.
            // MagentaTV's boot-time task.
            val byAction: Intent =
                LaunchActions.intent(e.pkg, action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (ctx.getPackageManager().resolveActivity(byAction, 0) != null) i = byAction
        }
        try {
            ctx.startActivity(i)
            if (cinematic) LastOpened.record(ctx, e.pkg)
            if (advancedEffects && !reducedMotion && ctx is Activity) {
                (ctx as Activity).overridePendingTransition(
                    R.anim.app_open_enter,
                    R.anim.app_open_exit,
                )
            }
        } catch (ex: Exception) {
            Toast.makeText(ctx, ctx.getString(R.string.cant_open, e.label), Toast.LENGTH_SHORT)
                .show()
        }
    }

    public open override fun getItemCount(): Int {
        return items.size + (if (showLibrary) 1 else 0)
    }

    internal open fun appCount(): Int {
        return items.size
    }

    internal open fun isLibraryAt(position: Int): Boolean {
        return showLibrary && position == items.size
    }

    public open override fun getItemViewType(position: Int): Int {
        return if (isLibraryAt(position)) 1 else 0
    }

    internal open fun containsPackage(pkg: String): Boolean {
        for (entry: Entry in items) if (entry.pkg.equals(pkg)) return true
        return false
    }

    public open override fun getItemId(position: Int): Long {
        return if (isLibraryAt(position)) Long.MIN_VALUE
        else items.get(position).component.flattenToShortString().hashCode().toLong()
    }

    /** Uses this saved order and dock size from the next reload() (Order.ranks, Order.docked). */
    internal open fun setSavedOrder(ranks: MutableMap<String, Int>, docked: Int) {
        savedRanks = ranks
        savedDocked = docked
    }

    /**
     * A tile in the dock: one of the first savedDocked tiles of the saved order when one was
     * recorded, so an app the owner moved into the dock stays there (#499); else a dock_apps entry.
     */
    private fun isDocked(e: Entry): Boolean {
        if (savedDocked < 0) return favourites.contains(e.pkg)
        val rank: Int? = savedRanks.get(e.component.flattenToShortString())
        return rank != null && rank < savedDocked
    }

    /**
     * Reorder mode on or off; takes effect at the next reload() (empty dock slots are left out
     * while on).
     */
    internal open fun setReordering(on: Boolean) {
        reordering = on
    }

    internal open fun hasEmptySlots(): Boolean {
        return emptySlots > 0
    }

    /** Tiles that can be moved: everything but the "Default home" tile, which always stays last. */
    internal open fun movableCount(): Int {
        val n: Int = items.size
        return if (n > 0 && items.get(n - 1).kind == Entry.HOME_SETTINGS) n - 1 else n
    }

    /**
     * Keys of the movable tiles in their current order, for Order (empty dock slots are not tiles).
     */
    internal open fun movableKeys(): MutableList<String> {
        val keys: MutableList<String> = ArrayList()
        run {
            var i: Int = 0
            while (i < movableCount()) {
                val e: Entry = items.get(i)
                if (e.kind != Entry.EMPTY) keys.add(e.component.flattenToShortString())
                i++
            }
        }
        return keys
    }

    /**
     * Moves one tile; the others shift by one. Stable ids keep the moved tile's view (and its
     * focus).
     */
    internal open fun move(from: Int, to: Int) {
        if (from == to || from < 0 || to < 0 || from >= movableCount() || to >= movableCount())
            return
        items.add(to, items.removeAt(from))
        notifyItemMoved(from, to)
        // The dock row hides names by position: rebind the tiles whose side of the dock edge
        // changed.
        if (from < dockSize || to < dockSize) {
            val lo: Int = Math.min(from, to)
            val hi: Int = Math.max(from, to)
            notifyItemRangeChanged(lo, hi - lo + 1)
        }
    }

    /** Stable key for the app at a position (its component), or null. */
    internal open fun keyAt(position: Int): String? {
        return if (position >= 0 && position < items.size)
            items.get(position).component.flattenToShortString()
        else null
    }

    /** Position of the app with this key, or -1 when it is gone. */
    internal open fun positionOf(key: String?): Int {
        if (key == null) return -1
        run {
            var i: Int = 0
            while (i < items.size) {
                if (items.get(i).component.flattenToShortString().equals(key)) return i
                i++
            }
        }
        return -1
    }

    /** Dock slots that hold an app: the whole dock unless some slots are empty. */
    internal open fun dockFilled(): Int {
        return if (emptySlots > 0) docked else dockSize
    }

    /** A position focus can land on: an empty dock slot gives the last dock app. */
    internal open fun focusablePosition(position: Int): Int {
        return DockSlots.focusable(position, docked, emptySlots)
    }

    internal open fun labelAt(position: Int): String {
        return if (position >= 0 && position < items.size) items.get(position).label else ""
    }

    internal open fun packageAt(position: Int): String? {
        return if (position >= 0 && position < items.size) items.get(position).pkg else null
    }

    /**
     * The tile's artwork, its banner or else its icon, for the cinematic shelf's backdrop
     * (HeroArt).
     */
    internal open fun artworkAt(position: Int): Drawable? {
        if (position < 0 || position >= items.size) return null
        val e: Entry = items.get(position)
        return if (e.banner != null) e.banner else e.icon
    }

    internal open fun focusScale(): Float {
        return if (!animations) 1f else if (advancedEffects) 1.12f else 1.10f
    }

    /**
     * A vivid colour sampled from the app's banner (or icon), cached per entry; a card's accent
     * when it set one.
     */
    internal open fun ambientColorAt(position: Int): Int {
        if (position < 0 || position >= items.size) return 0xFF444444.toInt()
        val e: Entry = items.get(position)
        if (e.ambient == 0) {
            e.ambient =
                if (uniformTiles && e.banner == null) dominantColor(e.icon)
                else vividColor(if (e.banner != null) e.banner else e.icon)
        }
        return e.ambient
    }

    final internal class Holder : RecyclerView.ViewHolder {
        @JvmField internal val card: View

        /**
         * item_app.xml's tile_bg: the dark card behind an icon tile, or behind a banner that has
         * transparent parts.
         */
        @JvmField internal val cardBackground: Drawable

        @JvmField internal val banner: ImageView

        @JvmField internal val icon: ImageView

        @JvmField internal val label: TextView

        @JvmField internal val name: TextView

        @JvmField internal val animations: Boolean

        @JvmField internal val advancedEffects: Boolean

        @JvmField internal val reducedMotion: Boolean

        /** Alpha of the name while the tile is not focused (always_show_names). */
        @JvmField internal val restNameAlpha: Float

        @JvmField internal val overshoot: Boolean

        // Match the glass selector's vertical offset.
        @JvmField internal var inDock: Boolean = false

        internal constructor(
            v: View,
            listener: TileListener,
            animations: Boolean,
            advancedEffects: Boolean,
            reducedMotion: Boolean,
            restNameAlpha: Float,
            overshoot: Boolean,
        ) : super(v) {

            card = v.findViewById(R.id.card)
            cardBackground = card.getBackground()
            banner = v.findViewById(R.id.banner)
            icon = v.findViewById(R.id.icon)
            label = v.findViewById(R.id.label)
            name = v.findViewById(R.id.name)
            this.animations = animations
            this.advancedEffects = advancedEffects
            this.reducedMotion = reducedMotion
            this.restNameAlpha = restNameAlpha
            this.overshoot = overshoot

            val density: Float = v.getResources().getDisplayMetrics().density
            val includesName: Boolean = IconPack.read(v.getContext()).includesName()
            card.setOutlineProvider(
                object : ViewOutlineProvider() {

                    public override fun getOutline(view: View, outline: Outline) {
                        // 16dp at the design width, scaled down with the tile so small tiles keep
                        // the same shape.
                        outline.setRoundRect(
                            0,
                            0,
                            view.getWidth(),
                            view.getHeight(),
                            cornerRadius(view.getWidth(), density),
                        )
                        outline.setAlpha(0f)
                        // GlassView draws the shared focus shadow.
                    }
                }
            )
            card.setClipToOutline(true)

            card.setOnKeyListener({ view, keyCode, event ->
                run {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return@run false
                    if (
                        keyCode != KeyEvent.KEYCODE_DPAD_UP &&
                            keyCode != KeyEvent.KEYCODE_DPAD_DOWN &&
                            keyCode != KeyEvent.KEYCODE_DPAD_LEFT &&
                            keyCode != KeyEvent.KEYCODE_DPAD_RIGHT
                    )
                        return@run false
                    val pos: Int = getBindingAdapterPosition()
                    return@run listener != null &&
                        pos != RecyclerView.NO_POSITION &&
                        listener.onTileVerticalKey(pos, keyCode)
                }
            })

            card.setOnFocusChangeListener({ view, focused ->
                run {
                    view.animate().cancel()
                    banner.animate().cancel()
                    name.animate().cancel()
                    val scale: Float =
                        if (!animations) 1f else if (advancedEffects) 1.12f else 1.10f
                    val s: Float = if (focused) scale else 1f
                    if (!animations) {
                        view.setScaleX(1f)
                        view.setScaleY(1f)
                        view.setTranslationY(0f)
                        view.setTranslationZ(0f)
                        banner.setScaleX(1f)
                        banner.setScaleY(1f)
                        name.setAlpha(if (focused) 1f else restNameAlpha)
                        name.setTranslationY(0f)
                    } else if (reducedMotion) {
                        // A short zoom with no hardware layer: building a layer for so short an
                        // animation costs more
                        // frames than it saves. The name just appears instead of fading.
                        view
                            .animate()
                            .scaleX(s)
                            .scaleY(s)
                            .translationY(
                                if (focused && advancedEffects) Motion.lift(inDock, density) else 0f
                            )
                            .translationZ(if (focused && advancedEffects) 12f * density else 0f)
                            .setDuration((if (focused) Motion.REDUCED_MS else 60).toLong())
                            .setInterpolator(DecelerateInterpolator())
                            .start()
                        name.setAlpha(if (focused) 1f else restNameAlpha)
                        // Same place as the full motion's slide ends: the layout's -6dp is only its
                        // starting point, and
                        // left there the name overlaps the zoomed tile.
                        // Only on focus: snapping it back to -6dp while it fades out would jump it
                        // up over the tile.
                        if (focused) name.setTranslationY(density * 4f)
                    } else {
                        view
                            .animate()
                            .scaleX(s)
                            .scaleY(s)
                            .translationY(
                                if (focused && advancedEffects) Motion.lift(inDock, density) else 0f
                            )
                            .translationZ(if (focused && advancedEffects) 12f * density else 0f)
                            .setDuration(if (focused) 155 else 105)
                            .setInterpolator(
                                if (!focused) Motion.RELEASE
                                else if (overshoot) Motion.LIFT else Motion.GLIDE
                            )
                            .start()
                        if (advancedEffects) {
                            banner
                                .animate()
                                .scaleX(if (focused && !includesName) 1.035f else 1f)
                                .scaleY(if (focused && !includesName) 1.035f else 1f)
                                .setInterpolator(Motion.GLIDE)
                                .setDuration(if (focused) 185 else 100)
                                .start()
                        }
                        name
                            .animate()
                            .alpha(if (focused) 1f else restNameAlpha)
                            .translationY(if (focused) density * 4f else -density * 6f)
                            .setInterpolator(Motion.GLIDE)
                            .setDuration(if (focused) 145 else 80)
                            .start()
                    }
                    val pos: Int = getBindingAdapterPosition()
                    if (focused && listener != null && pos != RecyclerView.NO_POSITION) {
                        listener.onTileFocused(pos, view)
                    }
                }
            })
        }
    }

    companion object {
        private val AMAZON_STORE: String = "com.amazon.venezia"

        private val AMAZON_STORE_ACTION: String = "com.amazon.venezia.ade.FIND_LAUNCH"

        @JvmField internal val FOCUS_SCALE: Float = 1.10f

        /**
         * Design size of a tile (dp); tiles shrink from here when the columns don't fit, see
         * tileWidthPx.
         */
        @JvmField internal val DESIGN_W_DP: Float = 180f
        @JvmField internal val DESIGN_H_DP: Float = 101f

        /**
         * Tile width for a grid of this inner width: the cell minus room for the focus zoom and the
         * glass highlight, capped at the design size so 4 columns on a 1080p TV look exactly as
         * before.
         */
        @JvmStatic
        internal fun tileWidthPx(innerWidthPx: Int, columns: Int, density: Float): Int {
            val design: Int = Math.round(DESIGN_W_DP * density)
            if (innerWidthPx <= 0 || columns <= 0) return design
            val cell: Int = innerWidthPx / columns
            val fit: Int = ((cell - 12 * density) / FOCUS_SCALE).toInt()
            return Math.max(Math.round(80 * density), Math.min(design, fit))
        }

        @JvmStatic
        internal fun tileHeightPx(tileWidthPx: Int): Int {
            return Math.round(tileWidthPx * DESIGN_H_DP / DESIGN_W_DP)
        }

        /**
         * Height of one grid item: the tile, the name label under it and the item's own padding.
         */
        @JvmStatic
        internal fun itemHeightPx(tileHeightPx: Int, density: Float): Int {
            return itemHeightPx(tileHeightPx, true, density)
        }

        /** The same for either layout: the plain grid (dock_row false) uses the compact spacing. */
        @JvmStatic
        internal fun itemHeightPx(tileHeightPx: Int, dockRow: Boolean, density: Float): Int {
            return tileHeightPx +
                Math.round((if (dockRow) ITEM_EXTRA_DP else COMPACT_ITEM_EXTRA_DP) * density)
        }

        /**
         * dock_row false: 4dp padding above and below, a 4dp gap and a 20dp name label, and 16dp
         * kept under the last row. The plain grid fits more rows on the screen, and with
         * item_app.xml's roomier spacing the tiles came out small with wide gaps between them.
         */
        @JvmField internal val COMPACT_ITEM_EXTRA_DP: Float = (4 + 4 + 4 + 20).toFloat()

        @JvmField internal val COMPACT_BOTTOM_ROOM_DP: Float = 16.toFloat()

        /**
         * item_app.xml: 8dp padding above and below, a 7dp gap and the 22dp name label under the
         * tile.
         */
        @JvmField internal val ITEM_EXTRA_DP: Float = 45.toFloat()

        /** DockDecoration's offsets above and below the dock row. */
        @JvmField internal val DOCK_EXTRA_DP: Float = (6 + 12).toFloat()

        /**
         * Room kept under the last row rows_below_dock asks for (MainActivity places the dock with
         * the same).
         */
        @JvmField internal val BOTTOM_ROOM_DP: Float = 30.toFloat()

        /**
         * Room kept above the dock for the dock title (48sp hero name plus its 40dp gap) when
         * dock_title is on.
         */
        @JvmField internal val TITLE_ROOM_DP: Float = 104.toFloat()

        /**
         * dock_row false: room above the first row for its zoom and glass (MainActivity places the
         * grid with it).
         */
        @JvmField internal val TOP_ROOM_DP: Float = 12.toFloat()

        /**
         * Tile width that fits the columns across and, with rows_below_dock > 0, the dock (with its
         * title above it, if shown) plus that many rows down the grid's height; the smaller wins.
         * With rows_below_dock = 0, or before the grid has a height, only the width counts, as
         * before. Without this, 2 or 3 rows below the dock did not fit: the dock was pushed to the
         * top and its title drew over the clock. With dock_row false there is no band or title to
         * make room for: the first row plus rows_below_dock rows fit under a small top margin.
         */
        @JvmStatic
        internal fun tileWidthPx(
            innerWidthPx: Int,
            gridHeightPx: Int,
            columns: Int,
            rowsBelowDock: Int,
            dockTitle: Boolean,
            dockRow: Boolean,
            density: Float,
        ): Int {
            val w: Int = tileWidthPx(innerWidthPx, columns, density)
            if (gridHeightPx <= 0 || rowsBelowDock <= 0) return w
            val reserved: Float =
                (if (dockRow)
                    DOCK_EXTRA_DP + BOTTOM_ROOM_DP + (if (dockTitle) TITLE_ROOM_DP else 0f)
                else TOP_ROOM_DP + COMPACT_BOTTOM_ROOM_DP) * density
            val perItem: Float = (gridHeightPx - reserved) / (rowsBelowDock + 1)
            val tileH: Float =
                perItem - (if (dockRow) ITEM_EXTRA_DP else COMPACT_ITEM_EXTRA_DP) * density
            val byHeight: Int = Math.round(tileH * DESIGN_W_DP / DESIGN_H_DP)
            // Shrink at most to MIN_HEIGHT_FIT of the width-only size. Below that the tiles look
            // lost in their wide
            // columns (2 rows under a titled dock came out at 80dp); the rows that still don't fit
            // run off the bottom
            // and scroll, and MainActivity keeps the title's room above the dock.
            return Math.max(
                Math.max(Math.round(80 * density), Math.round(w * MIN_HEIGHT_FIT)),
                Math.min(w, byHeight),
            )
        }

        /**
         * The smallest share of the width-only tile size that fitting rows_below_dock into the
         * height may go to.
         */
        @JvmField internal val MIN_HEIGHT_FIT: Float = 0.85f

        /**
         * Some apps declare a small square image as their banner (Rockchip's Media Center ships a
         * 64 px one). Cropped over a 16:9 tile it is a blur. A drawable with no intrinsic size (a
         * colour, a shape) still fills the tile.
         */
        @JvmStatic
        internal fun isBannerShaped(width: Int, height: Int): Boolean {
            return width <= 0 || height <= 0 || width >= height * 1.4f
        }

        /** Share of the tile height the icon takes in uniform_tiles mode (onCreateViewHolder). */
        private val ICON_SHARE: Float = 0.62f

        /**
         * The colour covering most of an icon, for a card that should read as that app: a small
         * saturated badge (a red "new" corner on a blue icon) must not win, as it can with
         * {@link #vividColor}. Grey if none.
         */
        @JvmStatic
        private fun dominantColor(live: Drawable?): Int {
            if (live == null) return 0xFF6E6E73.toInt()
            val d: Drawable =
                if (live.getConstantState() != null)
                    live.getConstantState()!!.newDrawable().mutate()
                else live
            val saved: Rect = Rect(d.getBounds())
            val n: Int = 24
            val bmp: Bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, n, n)
            d.draw(Canvas(bmp))
            d.setBounds(saved)
            val weight: FloatArray = FloatArray(12)
            val sum: Array<FloatArray> = Array(12) { FloatArray(3) }
            val hsv: FloatArray = FloatArray(3)
            var totalWeight: Float = 0.toFloat()
            run {
                for (y in (0) until (n)) {
                    run {
                        for (x in (0) until (n)) {
                            val p: Int = bmp.getPixel(x, y)
                            if (Color.alpha(p) < 128) continue
                            Color.colorToHSV(p, hsv)
                            if (hsv[1] < 0.3f || hsv[2] < 0.25f) continue
                            // white, grey and black carry no hue
                            val bin: Int = (hsv[0] / 30f).toInt() % 12
                            val w: Float = hsv[1] * hsv[2]
                            weight[bin] += w
                            totalWeight += w
                            sum[bin][0] += Color.red(p) * w
                            sum[bin][1] += Color.green(p) * w
                            sum[bin][2] += Color.blue(p) * w
                        }
                    }
                }
            }
            bmp.recycle()
            if (totalWeight < n * n * 0.03f) return 0xFF6E6E73.toInt()
            // a monochrome icon, like a grey gear
            var best: Int = 0
            run {
                var i: Int = 1
                while (i < 12) {
                    if (weight[i] > weight[best]) best = i
                    i++
                }
            }
            if (weight[best] < n * n * 0.03f) {
                // Multicolored icon without a single dominant hue: pick its most vivid colour
                return vividColor(live)
            }
            val w: Float = weight[best]
            return Color.rgb(
                (sum[best][0] / w).toInt(),
                (sum[best][1] / w).toInt(),
                (sum[best][2] / w).toInt(),
            )
        }

        /**
         * The uniform tile's fill. Where the icon sits on a flat colour of its own (a white or
         * coloured rounded square), the card takes that colour, so the mark reads as filling the
         * tile as on tvOS. Otherwise a gradient of the icon's main colour, deepened so the mark
         * stands out. The card clips the corners.
         */
        @JvmStatic
        private fun backdrop(live: Drawable?, fallback: Int): IntArray {
            val plate: IntArray? = iconPlate(live)
            if (plate != null) return plate
            val hsv: FloatArray = FloatArray(3)
            Color.colorToHSV(fallback, hsv)
            // Yellow darkened turns olive: lean it to amber instead.
            if (hsv[0] > 42f && hsv[0] < 70f && hsv[1] > 0.3f) hsv[0] = 36f
            hsv[2] = Math.min(hsv[2], 0.62f)
            val top: Int = Color.HSVToColor(hsv)
            hsv[2] *= 0.6f
            return intArrayOf(top, Color.HSVToColor(hsv))
        }

        /**
         * The plate an icon's artwork sits on (a flat or vertically graded rounded square), carried
         * out to the card's top and bottom edges so the mark reads as filling the tile; null when
         * the icon has no opaque plate (a bare mark on transparency).
         */
        @JvmStatic
        private fun iconPlate(live: Drawable?): IntArray? {
            if (live == null) return null
            val d: Drawable =
                if (live.getConstantState() != null)
                    live.getConstantState()!!.newDrawable().mutate()
                else live
            val saved: Rect = Rect(d.getBounds())
            val n: Int = 48
            val bmp: Bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, n, n)
            d.draw(Canvas(bmp))
            d.setBounds(saved)
            // Just inside a rounded square's corners; one side may go a step further in, past a
            // corner badge.
            // An icon padded on both sides is a small plate in the middle, which no fill would
            // meet.
            var topRow: Int = 7
            var bottomRow: Int = n - 8
            var a: Int = plateColor(bmp, topRow, n)
            var b: Int = plateColor(bmp, bottomRow, n)
            if (a == 0) {
                for (r: Int in intArrayOf(5, 6, 4, 10)) {
                    val c: Int = plateColor(bmp, r, n)
                    if (c != 0) {
                        a = c
                        topRow = r
                        break
                    }
                }
            }
            if (b == 0) {
                for (r: Int in intArrayOf(n - 6, n - 7, n - 5, n - 11)) {
                    val c: Int = plateColor(bmp, r, n)
                    if (c != 0) {
                        b = c
                        bottomRow = r
                        break
                    }
                }
            }
            bmp.recycle()
            if (a == 0 || b == 0) return null
            // The sampled rows sit at these heights of the tile; extend the line through them to
            // its edges. A row
            // taken further in sits on artwork-side plate, so its slope is less certain: cap how
            // far it reaches.
            val margin: Float = (1f - ICON_SHARE) / 2f
            val yA: Float = margin + ICON_SHARE * topRow / n
            val yB: Float = margin + ICON_SHARE * bottomRow / n
            var t0: Float = -yA / (yB - yA)
            var t1: Float = (1f - yA) / (yB - yA)
            if (topRow != 7 || bottomRow != n - 8) {
                t0 = Math.max(-0.35f, t0)
                t1 = Math.min(1.35f, t1)
            }
            return intArrayOf(mix(a, b, t0), mix(a, b, t1))
        }

        /**
         * {@link #plateColor(IntArray)} of row y, between the same insets as the row's distance
         * from the edge.
         */
        @JvmStatic
        private fun plateColor(bmp: Bitmap, y: Int, n: Int): Int {
            val inset: Int = Math.min(y, n - 1 - y)
            val row: IntArray = IntArray(n - 2 * inset)
            bmp.getPixels(row, 0, row.size, inset, y, row.size, 1)
            return plateColor(row)
        }

        /**
         * The colour most of a row shares, ignoring artwork that crosses it; 0 if the row is not
         * mostly plate.
         */
        @JvmStatic
        private fun plateColor(row: IntArray): Int {
            val r: IntArray = IntArray(row.size)
            val g: IntArray = IntArray(row.size)
            val b: IntArray = IntArray(row.size)
            var opaque: Int = 0
            for (p: Int in row) {
                if (Color.alpha(p) < 240) continue
                r[opaque] = Color.red(p)
                g[opaque] = Color.green(p)
                b[opaque] = Color.blue(p)
                opaque++
            }
            if (opaque < row.size * 0.9f) return 0
            val mr: Int = median(r, opaque)
            val mg: Int = median(g, opaque)
            val mb: Int = median(b, opaque)
            var sr: Long = 0
            var sg: Long = 0
            var sb: Long = 0
            var close: Int = 0
            run {
                for (i in (0) until (opaque)) {
                    if (Math.abs(r[i] - mr) + Math.abs(g[i] - mg) + Math.abs(b[i] - mb) >= 48)
                        continue
                    sr += r[i]
                    sg += g[i]
                    sb += b[i]
                    close++
                }
            }
            if (close < row.size * 0.7f) return 0
            return Color.rgb((sr / close).toInt(), (sg / close).toInt(), (sb / close).toInt())
        }

        @JvmStatic
        private fun median(values: IntArray, count: Int): Int {
            val sorted: IntArray = Arrays.copyOf(values, count)
            Arrays.sort(sorted)
            return sorted[count / 2]
        }

        /** a + (b - a) * t per channel, clamped; t outside 0..1 extrapolates. */
        @JvmStatic
        private fun mix(a: Int, b: Int, t: Float): Int {
            return Color.rgb(
                clamp(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                clamp(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                clamp(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t),
            )
        }

        @JvmStatic
        private fun clamp(v: Float): Int {
            return Math.max(0, Math.min(255, Math.round(v)))
        }

        /**
         * Vividness score for one pixel: saturation × brightness, in [0, 1]. Package-private for
         * tests.
         */
        @JvmStatic
        internal fun vividScore(argb: Int): Float {
            val pr: Int = (argb shr 16) and 0xFF
            val pg: Int = (argb shr 8) and 0xFF
            val pb: Int = argb and 0xFF
            val max: Int = Math.max(pr, Math.max(pg, pb))
            val min: Int = Math.min(pr, Math.min(pg, pb))
            val sat: Float = if (max == 0) 0f else (max - min) / max.toFloat()
            val `val`: Float = max / 255f
            return sat * Math.min(1f, `val` * 1.4f)
        }

        @JvmStatic
        private fun vividColor(live: Drawable?): Int {
            if (live == null) return 0xFF444444.toInt()
            // Draw a private copy: changing the bounds of the drawable an ImageView shows would
            // blank the tile.
            val d: Drawable =
                if (live.getConstantState() != null)
                    live.getConstantState()!!.newDrawable().mutate()
                else live
            val saved: Rect = Rect(d.getBounds())
            val n: Int = 32
            val bmp: Bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val c: Canvas = Canvas(bmp)
            d.setBounds(0, 0, n, n)
            d.draw(c)
            d.setBounds(saved)
            val px: IntArray = IntArray(n * n)
            bmp.getPixels(px, 0, n, 0, 0, n, n)
            bmp.recycle()
            val hsv: FloatArray = FloatArray(3)
            var best: Int = 0xFF444444.toInt()
            var bestScore: Float = -1f
            var r: Long = 0
            var g: Long = 0
            var b: Long = 0
            for (p: Int in px) {
                val pr: Int = (p shr 16) and 0xFF
                val pg: Int = (p shr 8) and 0xFF
                val pb: Int = p and 0xFF
                r += pr
                g += pg
                b += pb
                val score: Float = vividScore(p)
                if (score > bestScore) {
                    bestScore = score
                    best = p
                }
            }
            if (
                bestScore < 0.25f
            ) { // nearly monochrome banner (e.g. white): use its average, lifted
                val avg: Int =
                    Color.rgb((r / (n * n)).toInt(), (g / (n * n)).toInt(), (b / (n * n)).toInt())
                Color.colorToHSV(avg, hsv)
                hsv[2] = Math.max(hsv[2], 0.55f)
                return Color.HSVToColor(hsv)
            }
            Color.colorToHSV(best, hsv)
            hsv[1] = Math.min(1f, hsv[1] * 1.1f)
            hsv[2] = Math.max(0.5f, hsv[2])
            return Color.HSVToColor(hsv)
        }

        /**
         * Corner radius for a tile of this width: 16dp at the design width, proportionally less
         * when smaller.
         */
        @JvmStatic
        internal fun cornerRadius(tileWidthPx: Int, density: Float): Float {
            return 16f * density * Math.min(1f, tileWidthPx / (DESIGN_W_DP * density))
        }
    }
}
