package com.gathin.tvhome

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Collator
import java.util.ArrayList
import java.util.HashMap
import java.util.HashSet
import java.util.LinkedHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.function.Predicate

/**
 * On-demand installed-app picker. Uses the launcher's glass resources; no backdrop capture or blur.
 */
final internal class AppLibraryDialog {

    private final class Known {
        @JvmField internal val updated: Long

        @JvmField internal val label: String

        internal constructor(updated: Long, label: String) {
            this.updated = updated
            this.label = label
        }
    }

    private val main: Handler = Handler(Looper.getMainLooper())

    /** Icons loaded for this opening, dropped with it. */
    private val icons: MutableMap<String, Drawable> = HashMap()

    private val iconsLoading: MutableSet<String> = HashSet()

    private val dismissed: Runnable

    private var closed: Boolean = false

    /**
     * Only the latest load fills the catalogue, and it shows the popup if an opening is waiting.
     */
    private val loads: LibraryLoads = LibraryLoads()

    private val activity: Activity

    private val onHome: Predicate<String>

    private val changed: Runnable

    private val panel: LinearLayout

    private val reducedMotion: Boolean

    private val selectionMode: Boolean

    /**
     * library_ok_opens without app_library_selection: OK opens every app, Add to Home is in the
     * hold menu.
     */
    private val okOpens: Boolean

    private val animations: Boolean

    private val rtl: Boolean

    private lateinit var instructions: TextView

    private var totalApps: Int = 0

    @JvmField internal val popup: PopupWindow

    private val density: Float

    private var apps: MutableList<ResolveInfo> = ArrayList()

    private var selectedPackage: String = ""

    private var selectedPosition: Int = 0

    private var selectedOffset: Int = 0

    private val installTimes: MutableMap<String, Long> = HashMap()

    private val labels: MutableMap<String, String> = HashMap()

    private var catalogTime: Long = 0L

    private var actionPopup: PopupWindow? = null

    private var catalog: RecyclerView? = null

    private lateinit var shelf: FrameLayout

    private var highlight: GlassView? = null

    private var spring: SpringAnimation? = null

    private var scrollOffset: Float = 0.0f

    private var highlightShown: Boolean = false

    private val catalogWidth: Int

    private fun stopHighlight() {
        if (spring != null) spring!!.cancel()
        if (catalog != null) catalog!!.stopScroll()
        catalog = null
        highlightShown = false
    }

    private fun highlight(card: View, animate: Boolean) {
        if (highlight == null || card.getParent() == null) return
        val rect: Rect = Rect(0, 0, card.getWidth(), card.getHeight())
        shelf.offsetDescendantRectToMyCoords(card, rect)
        val lp: ViewGroup.LayoutParams = highlight!!.getLayoutParams()
        lp.width = rect.width() + dp(12)
        lp.height = rect.height() + dp(12)
        highlight!!.setLayoutParams(lp)
        highlight!!.setTranslationY((rect.top - dp(6)).toFloat())
        val x: Float = rect.left - dp(6) + scrollOffset
        if (!highlightShown || !animate || !animations) {
            spring!!.cancel()
            highlight!!.setTranslationX(x - scrollOffset)
        } else spring!!.animateToFinalPosition(x)
        highlightShown = true
        highlight!!.setAlpha(1f)
    }

    private fun surface(color: Int, radius: Int): GradientDrawable {
        val bg: GradientDrawable = GradientDrawable()
        bg.setColor(color)
        bg.setCornerRadius((dp(radius)).toFloat())
        bg.setStroke(dp(1), 0x59D4EAFF)
        return bg
    }

    private fun resize(width: Int, height: Int) {
        popup.setWidth(width)
        popup.setHeight(height)
        if (popup.isShowing()) popup.update(width, height)
    }

    /**
     * library_excluded_apps (config.xml), never offered in the catalogue; empty by default, so
     * existing setups are unaffected. See LibraryApps.excludedFromCatalog().
     */
    private val excludedApps: MutableSet<String>

    internal constructor(
        activity: Activity,
        animations: Boolean,
        reducedMotion: Boolean,
        selectionMode: Boolean,
        okOpens: Boolean,
        onHome: Predicate<String>,
        changed: Runnable,
        dismissed: Runnable,
        excludedApps: MutableSet<String>,
    ) {
        this.activity = activity
        this.animations = animations
        this.rtl = activity.getResources().getBoolean(R.bool.rtl_app_grid)
        this.reducedMotion = reducedMotion
        this.selectionMode = selectionMode
        this.okOpens = okOpens && !selectionMode
        this.onHome = onHome
        this.changed = changed
        this.dismissed = dismissed
        this.excludedApps = excludedApps
        density = activity.getResources().getDisplayMetrics().density
        panel = LinearLayout(activity)
        panel.setLayoutDirection(if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
        panel.setOrientation(LinearLayout.VERTICAL)
        panel.setPadding(dp(12), dp(8), dp(12), dp(12))
        if (Liquid.active(activity)) panel.setBackground(Liquid.Panel())
        else panel.setBackgroundResource(R.drawable.glass_panel)
        val decor: View = activity.getWindow().getDecorView()
        catalogWidth = Math.min(dp(800), Math.max(dp(200), decor.getWidth() - dp(64)))
        val width: Int = catalogWidth
        val height: Int = dp(280)
        popup = PopupWindow(panel, width, height, true)
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.setOutsideTouchable(true)
        popup.setAnimationStyle(0)
        popup.setOnDismissListener({
            run {
                closed = true
                dismissActions()
                stopHighlight()
                icons.clear()
                dismissed.run()
            }
        })
    }

    internal fun close() {
        dismissActions()
        if (popup.isShowing()) {
            popup.dismiss()
        } else if (!closed) {
            closed = true
            // still loading: it never shows
            dismissed.run()
        }
    }

    internal fun show() {
        load(true)
    }

    private fun reveal() {
        popup.showAtLocation(activity.getWindow().getDecorView(), Gravity.CENTER, 0, 0)
        val container: View = panel.getRootView()
        if (container.getLayoutParams() is WindowManager.LayoutParams) {
            val params: WindowManager.LayoutParams =
                container.getLayoutParams() as WindowManager.LayoutParams
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            params.dimAmount = 0.55f
            activity.getWindowManager().updateViewLayout(container, params)
        }
        panel.setAlpha(0f)
        panel
            .animate()
            .alpha(1f)
            .setDuration((if (reducedMotion) Motion.REDUCED_MS else 180).toLong())
            .start()
    }

    /**
     * Called by the activity's existing package receiver; an uninstall cannot leave a stale action.
     */
    /** Packages with a leanback entry, from the last refresh. */
    private val tvPackages: MutableSet<String> = java.util.HashSet()

    internal fun refresh() {
        load(false)
    }

    /**
     * Reads the catalogue on LOADER, then fills it on the UI thread. reveal: from opening the
     * library; the popup appears once the latest load has filled it, even when a refresh replaced
     * the opening's own load.
     */
    private fun load(reveal: Boolean) {
        dismissActions()
        val load: Int = loads.start(reveal)
        val pm: PackageManager = activity.getPackageManager()
        val self: String = activity.getPackageName()
        LOADER.execute({
            run {
                val unique: MutableMap<String, ResolveInfo> = LinkedHashMap()
                val tv: MutableSet<String> = HashSet()
                // Prefer the TV entry when an app declares both categories.
                for (category: String in
                    arrayOf<String>(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
                    for (info: ResolveInfo in
                        pm.queryIntentActivities(
                            Intent(Intent.ACTION_MAIN).addCategory(category),
                            0,
                        )) {
                        if (info.activityInfo == null || !info.activityInfo.exported) continue
                        val pkg: String = info.activityInfo.packageName
                        if (Intent.CATEGORY_LEANBACK_LAUNCHER.equals(category)) tv.add(pkg)
                        if (
                            !pkg.equals(self) &&
                                !LibraryApps.excludedFromCatalog(excludedApps, pkg) &&
                                !unique.containsKey(pkg)
                        )
                            unique.put(pkg, info)
                    }
                }
                val names: MutableMap<String, String> = HashMap()
                val installed: MutableMap<String, Long> = HashMap()
                for (entry: MutableMap.MutableEntry<String, ResolveInfo> in unique.entries) {
                    val pkg: String = entry.key
                    var updated: Long = 0
                    try {
                        val info: PackageInfo = pm.getPackageInfo(pkg, 0)
                        installed.put(pkg, info.firstInstallTime)
                        updated = info.lastUpdateTime
                    } catch (unavailable: PackageManager.NameNotFoundException) {
                        installed.put(pkg, 0L)
                    } catch (unavailable: RuntimeException) {
                        installed.put(pkg, 0L)
                    }
                    var known: Known? = KNOWN.get(pkg)
                    if (known == null || known.updated != updated) {
                        known = Known(updated, loadLabel(pm, entry.value))
                        KNOWN.put(pkg, known)
                    }
                    names.put(pkg, known.label)
                }
                KNOWN.keys.retainAll(unique.keys)
                main.post({
                    run {
                        if (closed || !loads.isLatest(load)) return@run
                        tvPackages.clear()
                        tvPackages.addAll(tv)
                        installTimes.clear()
                        installTimes.putAll(installed)
                        labels.clear()
                        labels.putAll(names)
                        fill(ArrayList(unique.values))
                        if (loads.takeReveal()) reveal()
                    }
                })
            }
        })
    }

    private fun fill(catalogue: MutableList<ResolveInfo>) {
        totalApps = catalogue.size
        apps = catalogue
        val home: MutableMap<String, Boolean> = HashMap()
        for (app: ResolveInfo in apps) {
            val pkg: String = app.activityInfo.packageName
            home.put(pkg, onHome.test(pkg))
        }
        catalogTime = System.currentTimeMillis()
        val collator: Collator = Collator.getInstance()
        apps.sortWith({ a, b ->
            run {
                val pa: String = a.activityInfo.packageName
                val pb: String = b.activityInfo.packageName
                if (selectionMode)
                    return@run LibraryApps.compareCatalog(
                        home.getValue(pa),
                        label(a),
                        pa,
                        home.getValue(pb),
                        label(b),
                        pb,
                        collator,
                    )
                val priority: Int =
                    LibraryApps.comparePriority(
                        home.getValue(pa),
                        installTimes.getValue(pa),
                        home.getValue(pb),
                        installTimes.getValue(pb),
                        catalogTime,
                    )
                if (priority != 0) return@run priority
                val byLabel: Int = collator.compare(label(a), label(b))
                return@run if (byLabel != 0) byLabel else pa.compareTo(pb)
            }
        })
        showCatalog()
    }

    private fun label(app: ResolveInfo): String {
        val pkg: String = app.activityInfo.packageName
        val cached: String? = labels.get(pkg)
        if (cached != null) return cached
        val value: String = loadLabel(activity.getPackageManager(), app)
        labels.put(pkg, value)
        return value
    }

    /** The app's icon from this opening's cache, or loaded on LOADER and set once it arrives. */
    private fun bindIcon(icon: ImageView, app: ResolveInfo) {
        val pkg: String = app.activityInfo.packageName
        icon.setTag(pkg)
        val cached: Drawable? = icons.get(pkg)
        icon.setImageDrawable(cached)
        if (cached != null || !iconsLoading.add(pkg)) return
        val pm: PackageManager = activity.getPackageManager()
        LOADER.execute({
            run {
                var loaded: Drawable?
                try {
                    loaded = app.loadIcon(pm)
                } catch (unavailable: RuntimeException) {
                    loaded = null
                }
                val result: Drawable? = loaded
                main.post({
                    run {
                        iconsLoading.remove(pkg)
                        if (closed) return@run
                        val shown: Drawable? =
                            if (result != null) result else activity.getDrawable(R.drawable.ic_apps)
                        if (shown != null) icons.put(pkg, shown)
                        // The view may show another app by now; a view bound to it later takes it
                        // from the cache.
                        if (pkg.equals(icon.getTag())) icon.setImageDrawable(shown)
                    }
                })
            }
        })
    }

    private fun heading(text: String) {
        val title: TextView = text(text, 18, 0xFFFFFFFF.toInt())
        title.setMaxLines(1)
        title.setEllipsize(TextUtils.TruncateAt.END)
        title.setPadding(dp(12), dp(10), dp(12), dp(8))
        panel.addView(title, LinearLayout.LayoutParams(-1, -2))
    }

    /** Reuse translated actions instead of shipping another hint in every locale. */
    private fun hint(home: Boolean): String {
        if (selectionMode)
            return activity.getString(android.R.string.ok) +
                ": " +
                activity.getString(
                    if (home) R.string.library_remove_shortcut else R.string.library_add_home
                )
        return activity.getString(
            if (home || okOpens) R.string.library_hint_open else R.string.library_hint_add
        )
    }

    private fun showCatalog() {
        stopHighlight()
        resize(catalogWidth, dp(280))
        panel.removeAllViews()
        val header: LinearLayout = LinearLayout(activity)
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR)
        header.setGravity(Gravity.CENTER_VERTICAL)
        header.setPadding(dp(12), dp(4), dp(8), dp(4))
        val title: TextView = text(activity.getString(R.string.app_library), 22, Color.WHITE)
        header.addView(title, LinearLayout.LayoutParams(0, dp(36), 1f))
        title.setGravity(Gravity.CENTER_VERTICAL or (if (rtl) Gravity.RIGHT else Gravity.LEFT))
        title.setSingleLine(true)
        title.setEllipsize(TextUtils.TruncateAt.END)
        val count: TextView =
            text(
                activity
                    .getResources()
                    .getQuantityString(R.plurals.library_app_count, totalApps, totalApps),
                13,
                0xA6FFFFFF.toInt(),
            )
        count.setSingleLine(true)
        header.addView(count, LinearLayout.LayoutParams(-2, -2))
        // The launcher has no global supportsRtl: explicitly mirror this horizontal row.
        if (rtl) {
            header.removeView(count)
            header.addView(count, 0)
            count.setPadding(0, 0, dp(12), 0)
        }
        panel.addView(header, LinearLayout.LayoutParams(-1, dp(44)))
        instructions = text(hint(false), 13, 0xBBFFFFFF.toInt())
        instructions.setSingleLine(true)
        instructions.setEllipsize(TextUtils.TruncateAt.END)
        instructions.setPadding(dp(12), 0, dp(12), dp(6))
        panel.addView(instructions, LinearLayout.LayoutParams(-1, dp(26)))
        panel.setFocusableInTouchMode(apps.isEmpty())
        if (apps.isEmpty()) {
            instructions.setVisibility(View.GONE)
            heading(activity.getString(R.string.library_empty))
            panel.setFocusableInTouchMode(true)
            panel.requestFocus()
            return
        }
        shelf = FrameLayout(activity)
        // The glass uses physical x coordinates; only the catalogue mirrors its item order.
        shelf.setLayoutDirection(View.LAYOUT_DIRECTION_LTR)
        shelf.setClipChildren(false)
        val list: RecyclerView = RecyclerView(activity)
        list.setLayoutDirection(if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
        catalog = list
        list.setLayoutManager(
            object : LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false) {
                protected override fun isLayoutRTL(): Boolean {
                    return rtl
                }
            }
        )
        list.setItemAnimator(null)
        list.setOverScrollMode(View.OVER_SCROLL_NEVER)
        list.setClipToPadding(false)
        list.setPadding(dp(10), dp(8), dp(10), dp(8))
        list.setAdapter(Catalog())
        shelf.addView(list, FrameLayout.LayoutParams(-1, -1))
        highlight = GlassView(activity, null)
        highlight!!.setRadius((dp(20)).toFloat())
        highlight!!.setAlpha(0f)
        highlight!!.setFocusable(false)
        highlight!!.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
        shelf.addView(highlight, FrameLayout.LayoutParams(dp(144), dp(180)))
        scrollOffset = 0.toFloat()
        spring =
            SpringAnimation(
                highlight,
                object : FloatPropertyCompat<View>("libraryScrollX") {
                    public override fun getValue(view: View): Float {
                        return view.getTranslationX() + scrollOffset
                    }

                    public override fun setValue(view: View, value: Float) {
                        view.setTranslationX(value - scrollOffset)
                    }
                },
            )
        if (reducedMotion) Motion.reduce(spring!!)
        else spring!!.setSpring(SpringForce().setStiffness(260f).setDampingRatio(0.58f))
        list.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                public override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    scrollOffset += dx
                    highlight!!.setTranslationX(highlight!!.getTranslationX() - dx)
                }
            }
        )
        panel.addView(shelf, LinearLayout.LayoutParams(-1, 0, 1f))
        var position: Int = Math.min(selectedPosition, apps.size - 1)
        run {
            var i: Int = 0
            while (i < apps.size) {
                if (apps.get(i).activityInfo.packageName.equals(selectedPackage)) {
                    position = i
                    break
                }
                i++
            }
        }
        (list.getLayoutManager() as LinearLayoutManager).scrollToPositionWithOffset(
            position,
            selectedOffset,
        )
        val target: Int = position
        list.post({
            run {
                if (catalog !== list || !popup.isShowing()) return@run
                val holder: RecyclerView.ViewHolder? = list.findViewHolderForAdapterPosition(target)
                if (holder != null) holder.itemView.requestFocus()
            }
        })
    }

    private fun dismissActions() {
        val menu: PopupWindow? = actionPopup
        actionPopup = null
        if (menu != null) menu.dismiss()
    }

    private fun restoreCardFocus() {
        if (catalog == null || !popup.isShowing()) return
        catalog!!.post({
            run {
                if (catalog == null || !popup.isShowing() || actionPopup != null) return@run
                val holder: RecyclerView.ViewHolder? =
                    catalog!!.findViewHolderForAdapterPosition(selectedPosition)
                if (holder != null) holder.itemView.requestFocus()
            }
        })
    }

    private fun changeHome(app: ResolveInfo, add: Boolean) {
        if (!LibraryApps.save(activity, app.activityInfo.packageName, add)) {
            Toast.makeText(activity, R.string.library_save_failed, Toast.LENGTH_LONG).show()
            return
        }
        if (selectionMode) {
            updateSelectionFocus(app, add)
            changed.run()
            fill(ArrayList(apps))
            return
        }
        selectedOffset = 0
        if (add && catalog != null) {
            val holder: RecyclerView.ViewHolder? =
                catalog!!.findViewHolderForAdapterPosition(selectedPosition)
            if (holder != null) {
                val card: View = holder.itemView
                val params: RecyclerView.LayoutParams =
                    card.getLayoutParams() as RecyclerView.LayoutParams
                selectedOffset =
                    if (rtl)
                        catalog!!.getWidth() -
                            catalog!!.getPaddingRight() -
                            catalog!!.getLayoutManager()!!.getDecoratedRight(card) -
                            params.rightMargin
                    else
                        catalog!!.getLayoutManager()!!.getDecoratedLeft(card) -
                            params.leftMargin -
                            catalog!!.getPaddingLeft()
            }
            // Advance through missing shortcuts instead of following the newly checked app
            // into the Home group. Preserve its screen slot when the catalogue is rebuilt.
            val next: Int =
                LibraryApps.nextFocus(
                    selectedPosition,
                    apps.size,
                    { index -> !onHome.test(apps.get(index).activityInfo.packageName) },
                )
            if (next >= 0) {
                selectedPackage = apps.get(next).activityInfo.packageName
                selectedPosition = next
            }
        }
        dismissActions()
        changed.run()
        refresh()
    }

    private fun updateSelectionFocus(app: ResolveInfo, add: Boolean) {
        val position: Int = apps.indexOf(app)
        val next: Int = if (add) -1 else LibraryApps.nextAfterRemoval(position, apps.size)
        selectedOffset = 0
        if (!add && catalog != null) {
            val holder: RecyclerView.ViewHolder? =
                catalog!!.findViewHolderForAdapterPosition(position)
            if (holder != null) {
                val card: View = holder.itemView
                val params: RecyclerView.LayoutParams =
                    card.getLayoutParams() as RecyclerView.LayoutParams
                selectedOffset =
                    if (rtl)
                        catalog!!.getWidth() -
                            catalog!!.getPaddingRight() -
                            catalog!!.getLayoutManager()!!.getDecoratedRight(card) -
                            params.rightMargin
                    else
                        catalog!!.getLayoutManager()!!.getDecoratedLeft(card) -
                            params.leftMargin -
                            catalog!!.getPaddingLeft()
            }
        }
        selectedPackage =
            if (next >= 0) apps.get(next).activityInfo.packageName else app.activityInfo.packageName
    }

    private fun open(app: ResolveInfo) {
        close()
        val intent: Intent =
            Intent(Intent.ACTION_MAIN)
                .setComponent(ComponentName(app.activityInfo.packageName, app.activityInfo.name))
        // TV apps keep the leanback launch intent, so an app already running resumes instead of
        // restarting.
        if (tvPackages.contains(app.activityInfo.packageName))
            intent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(
                    activity,
                    activity.getString(R.string.cant_open, label(app)),
                    Toast.LENGTH_SHORT,
                )
                .show()
        } catch (e: SecurityException) {
            Toast.makeText(
                    activity,
                    activity.getString(R.string.cant_open, label(app)),
                    Toast.LENGTH_SHORT,
                )
                .show()
        }
    }

    private fun showActions(app: ResolveInfo, anchor: View) {
        dismissActions()
        selectedPackage = app.activityInfo.packageName
        val pkg: String = selectedPackage
        if (spring != null) spring!!.cancel()
        val menuPanel: View =
            activity.getLayoutInflater().inflate(R.layout.popup_inputs, panel, false)
        val rows: LinearLayout = menuPanel.findViewById(R.id.rows)
        val menu: PopupWindow =
            PopupWindow(menuPanel, dp(220), ViewGroup.LayoutParams.WRAP_CONTENT, true)
        actionPopup = menu
        menu.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        menu.setOutsideTouchable(true)
        menu.setAnimationStyle(0)
        menu.setElevation(0f)
        menu.setOnDismissListener({
            run {
                if (actionPopup === menu) actionPopup = null
                restoreCardFocus()
            }
        })
        addAction(rows, R.string.library_open, { open(app) })
        val home: Boolean = onHome.test(pkg)
        addAction(
            rows,
            if (home) R.string.library_remove_shortcut else R.string.library_add_home,
            { changeHome(app, !home) },
        )
        val info: Intent? = SystemSettings.appInfo(activity, pkg)
        if (info != null)
            addAction(
                rows,
                R.string.library_app_info,
                {
                    run {
                        close()
                        try {
                            activity.startActivity(info)
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(
                                    activity,
                                    activity.getString(R.string.cant_open, label(app)),
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                        } catch (e: SecurityException) {
                            Toast.makeText(
                                    activity,
                                    activity.getString(R.string.cant_open, label(app)),
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                        }
                    }
                },
            )
        var menuWidth: Int = dp(220)
        run {
            var i: Int = 0
            while (i < rows.getChildCount()) {
                val title: TextView = rows.getChildAt(i).findViewById(R.id.title)
                menuWidth =
                    Math.max(
                        menuWidth,
                        Math.ceil(
                                (title.getPaint().measureText(title.getText().toString()))
                                    .toDouble()
                            )
                            .toInt() + dp(58),
                    )
                title.setEllipsize(TextUtils.TruncateAt.END)
                i++
            }
        }
        menuWidth = Math.min(menuWidth, panel.getWidth() - dp(24))
        menu.setWidth(menuWidth)
        menuPanel.measure(
            View.MeasureSpec.makeMeasureSpec(menuWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.UNSPECIFIED,
        )
        val location: IntArray = IntArray(2)
        anchor.getLocationOnScreen(location)
        val panelLocation: IntArray = IntArray(2)
        panel.getLocationOnScreen(panelLocation)
        val screen: Rect =
            Rect(
                panelLocation[0],
                panelLocation[1],
                panelLocation[0] + panel.getWidth(),
                panelLocation[1] + panel.getHeight(),
            )
        val x: Int =
            Math.max(
                screen.left + dp(12),
                Math.min(
                    location[0] + anchor.getWidth() - dp(12),
                    screen.right - menuWidth - dp(12),
                ),
            )
        val y: Int =
            Math.max(
                screen.top + dp(12),
                Math.min(
                    location[1] + dp(8),
                    screen.bottom - menuPanel.getMeasuredHeight() - dp(12),
                ),
            )
        menuPanel.setAlpha(0f)
        menuPanel.setPivotY(0f)
        menuPanel.setScaleY(0.92f)
        menuPanel.setTranslationY((-dp(8)).toFloat())
        menu.showAtLocation(activity.getWindow().getDecorView(), Gravity.TOP or Gravity.START, x, y)
        menuPanel
            .animate()
            .alpha(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration((if (reducedMotion) Motion.REDUCED_MS else 220).toLong())
            .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f))
            .start()
        rows.getChildAt(0).requestFocus()
    }

    private fun addAction(rows: LinearLayout, label: Int, action: Runnable) {
        val row: View = activity.getLayoutInflater().inflate(R.layout.item_input, rows, false)
        (row.findViewById(R.id.title) as TextView).setText(label)
        row.setFocusableInTouchMode(true)
        row.findViewById<android.view.View>(R.id.icon).setVisibility(View.GONE)
        row.findViewById<android.view.View>(R.id.dot).setVisibility(View.GONE)
        row.findViewById<android.view.View>(R.id.status).setVisibility(View.GONE)
        row.setOnClickListener({ v -> action.run() })
        rows.addView(row)
        row.setOnKeyListener({ v, key, event ->
            run {
                val index: Int = rows.indexOfChild(v)
                return@run event.getAction() == KeyEvent.ACTION_DOWN &&
                    (key == KeyEvent.KEYCODE_DPAD_LEFT ||
                        key == KeyEvent.KEYCODE_DPAD_RIGHT ||
                        key == KeyEvent.KEYCODE_DPAD_UP && index == 0 ||
                        key == KeyEvent.KEYCODE_DPAD_DOWN && index == rows.getChildCount() - 1)
            }
        })
    }

    private fun text(value: String, size: Int, color: Int): TextView {
        val view: TextView = TextView(activity)
        view.setText(value)
        view.setTextDirection(
            if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_FIRST_STRONG
        )
        view.setGravity(if (rtl) Gravity.RIGHT else Gravity.LEFT)
        view.setTextSize((size).toFloat())
        view.setTextColor(color)
        view.setTypeface(UiFont.get(activity, R.string.font_medium))
        view.setLetterSpacing(0.01f)
        view.setIncludeFontPadding(false)
        return view
    }

    private fun dp(value: Int): Int {
        return Math.round(value * density)
    }

    private final inner class Catalog : RecyclerView.Adapter<Row>() {
        public override fun onCreateViewHolder(parent: ViewGroup, type: Int): Row {
            val row: FrameLayout = FrameLayout(activity)
            val params: RecyclerView.LayoutParams = RecyclerView.LayoutParams(dp(132), dp(170))
            params.setMargins(dp(6), dp(2), dp(6), dp(2))
            row.setLayoutParams(params)
            row.setPadding(dp(10), dp(12), dp(10), dp(10))
            row.setFocusableInTouchMode(true)
            row.setClickable(true)
            val content: LinearLayout = LinearLayout(activity)
            content.setOrientation(LinearLayout.VERTICAL)
            content.setGravity(Gravity.CENTER_HORIZONTAL)
            row.addView(content, FrameLayout.LayoutParams(-1, -1))
            val icon: ImageView = ImageView(activity)
            icon.setId(R.id.icon)
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER)
            content.addView(icon, LinearLayout.LayoutParams(dp(60), dp(60)))
            val name: TextView = text("", 15, Color.WHITE)
            name.setId(R.id.title)
            name.setGravity(Gravity.CENTER)
            name.setMaxLines(2)
            val nameParams: LinearLayout.LayoutParams = LinearLayout.LayoutParams(-1, dp(44))
            nameParams.topMargin = dp(10)
            content.addView(name, nameParams)
            val status: TextView = text("", 11, 0xBBFFFFFF.toInt())
            status.setId(R.id.status)
            status.setGravity(Gravity.CENTER)
            status.setMaxLines(2)
            content.addView(status, LinearLayout.LayoutParams(-1, -2))
            val check: View = View(activity)
            check.setId(R.id.dot)
            val badge: FrameLayout.LayoutParams =
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END)
            badge.setMargins(0, dp(2), dp(2), 0)
            row.addView(check, badge)
            return Row(row)
        }

        public override fun onBindViewHolder(holder: Row, position: Int) {
            val app: ResolveInfo = apps.get(position)
            val pkg: String = app.activityInfo.packageName
            bindIcon(holder.itemView.findViewById(R.id.icon), app)
            val name: TextView = holder.itemView.findViewById(R.id.title)
            name.setText(label(app))
            name.setEllipsize(TextUtils.TruncateAt.END)
            val status: TextView = holder.itemView.findViewById(R.id.status)
            val home: Boolean = onHome.test(pkg)
            val recent: Boolean =
                !selectionMode &&
                    LibraryApps.recent(installTimes.getOrDefault(pkg, 0L), catalogTime)
            status.setText(
                if (home) R.string.library_on_home
                else if (recent) R.string.library_recent else R.string.library_add_home
            )
            status.setVisibility(if (home || !okOpens) View.VISIBLE else View.INVISIBLE)
            holder.itemView.setBackground(
                if (Liquid.active(activity)) Liquid.Tile()
                else surface(if (home) 0x3650C6C9 else 0x18C1DEFF, 18)
            )
            val check: View = holder.itemView.findViewById(R.id.dot)
            check.getLayoutParams().width = dp(if (home) 18 else 8)
            check.getLayoutParams().height = dp(if (home) 18 else 8)
            if (home) check.setBackgroundResource(R.drawable.library_check)
            else check.setBackground(surface(0xFF70D9A0.toInt(), 8))
            check.setVisibility(if (home || recent) View.VISIBLE else View.GONE)
            holder.itemView.setOnClickListener({ v ->
                run {
                    val onHomeNow: Boolean = onHome.test(pkg)
                    if (LibraryApps.okOpens(selectionMode, okOpens, onHomeNow)) open(app)
                    else changeHome(app, !onHomeNow)
                }
            })
            holder.itemView.setOnLongClickListener(
                if (selectionMode) null
                else
                    { v ->
                        run {
                            showActions(app, v)
                            return@run true
                        }
                    }
            )
            holder.itemView.setOnFocusChangeListener({ v, focused ->
                run {
                    if (focused) {
                        selectedPackage = pkg
                        instructions.setText(hint(onHome.test(pkg)))
                        v.post({ run { if (v.hasFocus() && catalog != null) highlight(v, true) } })
                        val index: Int = holder.getBindingAdapterPosition()
                        if (index != RecyclerView.NO_POSITION) selectedPosition = index
                    }
                }
            })
            holder.itemView.setOnKeyListener({ v, key, event ->
                run {
                    val index: Int = holder.getBindingAdapterPosition()
                    return@run event.getAction() == KeyEvent.ACTION_DOWN &&
                        (key == KeyEvent.KEYCODE_DPAD_UP ||
                            key == KeyEvent.KEYCODE_DPAD_DOWN ||
                            (if (rtl) key == KeyEvent.KEYCODE_DPAD_RIGHT
                            else key == KeyEvent.KEYCODE_DPAD_LEFT) && index == 0 ||
                            (if (rtl) key == KeyEvent.KEYCODE_DPAD_LEFT
                            else key == KeyEvent.KEYCODE_DPAD_RIGHT) && index == apps.size - 1)
                }
            })
        }

        public override fun getItemCount(): Int {
            return apps.size
        }
    }

    private final class Row : RecyclerView.ViewHolder {
        internal constructor(view: View) : super(view) {}
    }

    companion object {
        /**
         * The catalogue, the labels and the icons load here, off the UI thread: each label and icon
         * opens the app's resources, and on a TCL G09 that froze Home for 60-140 ms (2 to 4 janky
         * frames) every time the library opened.
         */
        private val LOADER: ExecutorService = Executors.newSingleThreadExecutor()

        /** Labels kept between openings (LOADER thread only), until the app is updated. */
        private val KNOWN: MutableMap<String, Known> = HashMap()

        @JvmStatic
        private fun loadLabel(pm: PackageManager, app: ResolveInfo): String {
            val pkg: String = app.activityInfo.packageName
            try {
                return Cards.cleanLabel(app.loadLabel(pm).toString(), pkg)
            } catch (unavailable: RuntimeException) {
                return pkg
            }
        }
    }
}
