package com.gathin.tvhome

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/** Draws the tvOS style lighter band behind the first (dock) row and adds a gap below it. */
public open class DockDecoration : RecyclerView.ItemDecoration {

    private val dockSize: Int

    private var shelf: android.graphics.RenderNode? = null

    private val shelfBounds: RectF = RectF()

    private val lens: Liquid = Liquid(Liquid.SHELF)

    private var cachedLiquid: Boolean? = null

    private val density: Float

    private val band: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val edge: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    @JvmField internal val snowBounds: RectF = RectF()

    private val rect: RectF = RectF()

    /** Extra band below the tiles for their names (always_show_names), in px. */
    private val namesRoom: Float

    /**
     * Light glass like the top bar's pills (config.xml dock_glass): a white tint that fades
     * downwards.
     */
    private val lightGlass: Boolean

    /** Padding all round the tiles equal to the gap between them (config.xml dock_even_padding). */
    private val evenPadding: Boolean

    /** The band's top and bottom the glass gradient was made for; it is remade when they move. */
    private var shaderTop: Float = Float.NaN
    private var shaderBottom: Float = Float.NaN

    /**
     * Draw the band and its edge (config.xml dock_band); false leaves the tiles floating on the
     * wallpaper.
     */
    private val bandVisible: Boolean

    /**
     * single_row: the tiles after the dock share its row, so they take the same offsets to stay
     * level with it.
     */
    private val singleRow: Boolean

    /**
     * dock_band_all: in a single row, the band runs behind every app instead of the dock apps only.
     */
    private val bandAll: Boolean

    /**
     * @param translucent the cinematic shelf's band: the artwork and the glow show through it.
     * @param names the dock tiles show their names, so the band reaches down over them.
     * @param opacity the plain band's opacity in percent (dock_opacity), so a wallpaper can show
     *   through it.
     * @param lightGlass a light frosted band like the pills, for a sky or wallpaper behind it.
     * @param evenPadding the band's padding is the gap between the tiles on all four sides
     *   (dock_even_padding).
     * @param bandVisible false skips the band and its edge, so the tiles float on the wallpaper
     *   (dock_band).
     * @param singleRow every app sits in the dock's row (single_row); the band covers the dock apps
     *   only, unless bandAll.
     * @param bandAll with singleRow, the band runs behind every app in the row (dock_band_all).
     */
    internal constructor(
        dockSize: Int,
        density: Float,
        translucent: Boolean,
        names: Boolean,
        opacity: Int,
        lightGlass: Boolean,
        evenPadding: Boolean,
        bandVisible: Boolean,
        singleRow: Boolean,
        bandAll: Boolean,
    ) {
        this.dockSize = dockSize
        this.singleRow = singleRow
        this.bandAll = singleRow && bandAll
        this.density = density
        this.namesRoom = if (names) 22 * density else 0f
        this.lightGlass = lightGlass
        this.evenPadding = evenPadding
        this.bandVisible = bandVisible
        band.setColor(
            if (translucent) 0x8C121014.toInt()
            else (Math.round(opacity * 2.55f) shl 24) or 0x141416
        )
        edge.setStyle(Paint.Style.STROKE)
        edge.setStrokeWidth(density)
        edge.setColor(if (lightGlass) 0x38FFFFFF else if (translucent) 0x26FFFFFF else 0x1FFFFFFF)
    }

    public open override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State,
    ) {
        val pos: Int = parent.getChildAdapterPosition(view)
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (6 * density).toInt()
            outRect.bottom = (12 * density).toInt()
        }
    }

    public open override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        snowBounds.setEmpty()
        if (!bandVisible) return
        var any: Boolean = false
        var cardWidth: Int = 0
        run {
            for (i in (0) until (parent.getChildCount())) {
                val child: View = parent.getChildAt(i)
                val pos: Int = parent.getChildAdapterPosition(child)
                if (pos < 0 || (!bandAll && pos >= dockSize)) continue
                val vh: RecyclerView.ViewHolder = parent.getChildViewHolder(child)
                val card: View? =
                    if (vh is AppAdapter.Holder) (vh as AppAdapter.Holder).card
                    else child.findViewById(R.id.card)
                if (card == null) continue
                val l: Float = (child.getLeft() + card.getLeft()).toFloat()
                val t: Float = child.getTop() + card.getTop() + child.getTranslationY()
                val r: Float = l + card.getWidth()
                val b: Float = t + card.getHeight()
                cardWidth = card.getWidth()
                if (!any) {
                    rect.set(l, t, r, b)
                    any = true
                } else {
                    rect.union(l, t, r, b)
                }
            }
        }
        if (!any) return
        val pad: Float = 14 * density
        // The band can only draw inside the grid, and the first and last dock tiles sit 12dp in
        // from its
        // edges: a full 14dp at the sides sliced the rounded ends flat (#454). Keep the sides, with
        // the
        // 1dp edge line, inside the grid; the top and bottom have room.
        // 22dp at the sides (the grid's 10dp padding makes room): a focused first or last tile
        // grows about 7dp
        // outwards and still keeps about the band's top margin from its rounded end.
        val sidePad: Float = 22 * density
        val side: Float =
            Math.max(
                0f,
                Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density),
            )
        var radius: Float = AppAdapter.cornerRadius(cardWidth, density)
        if (evenPadding) {
            // The same padding on all four sides, so the band's corners are concentric with the
            // tiles' everywhere.
            val inner: Int = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight()
            // A single row's tiles can run off the screen, so only its top limits the padding; its
            // ends are clamped below.
            val room: Float =
                (if (singleRow) rect.top
                else Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) -
                    density
            val even: Float = evenPaddingPx(inner, dockSize, cardWidth, room)
            rect.inset(-even, -even)
            radius = radiusPx(radius, even)
        } else {
            // dock_even_padding off: the band as before, with its fixed 26 dp corners.
            rect.inset(if (singleRow) -sidePad else -side, -pad)
            radius = 26 * density
        }
        if (singleRow) {
            // Tiles past the screen's edge: the band stops at the grid's edge with its rounded end
            // instead of being
            // sliced square there.
            rect.left = Math.max(rect.left, density)
            rect.right = Math.min(rect.right, parent.getWidth() - density)
        }
        rect.bottom += namesRoom
        snowBounds.set(rect)
        val liquid = cachedLiquid ?: Liquid.active(parent.context).also { cachedLiquid = it }
        if (lightGlass || liquid) {
            // Cache the stationary shelf. Scrolling changes the wallpaper sample.
            if (
                android.os.Build.VERSION.SDK_INT >= 29 &&
                    c.isHardwareAccelerated() &&
                    parent.getScrollState() == RecyclerView.SCROLL_STATE_IDLE
            ) {
                if (shelf == null) {
                    shelf = android.graphics.RenderNode("Dock glass")
                    shelf!!.setUseCompositingLayer(true, null)
                    shelf!!.setAlpha(.76f)
                }
                if (!shelf!!.hasDisplayList() || !rect.equals(shelfBounds)) {
                    shelfBounds.set(rect)
                    val left: Int = rect.left.toInt() - 6
                    val top: Int = rect.top.toInt() - 6
                    shelf!!.setPosition(
                        left,
                        top,
                        Math.ceil((rect.right).toDouble()).toInt() + 6,
                        Math.ceil((rect.bottom).toDouble()).toInt() + 6,
                    )
                    val layer: Canvas = shelf!!.beginRecording()
                    try {
                        layer.translate((-left).toFloat(), (-top).toFloat())
                        layer.scale(density, density)
                        lens.panel(
                            layer,
                            parent,
                            rect.left / density,
                            rect.top / density,
                            rect.width() / density,
                            rect.height() / density,
                            density,
                            liquid,
                        )
                    } finally {
                        shelf!!.endRecording()
                    }
                }
                c.drawRenderNode(shelf!!)
                return
            }
            c.save()
            c.scale(density, density)
            lens.panel(
                c,
                parent,
                rect.left / density,
                rect.top / density,
                rect.width() / density,
                rect.height() / density,
                density,
                liquid,
            )
            c.restore()
            return
        }
        c.drawRoundRect(rect, radius, radius, band)
        c.drawRoundRect(rect, radius, radius, edge)
    }

    companion object {
        /**
         * Concentric corners: the band's radius is the tiles' radius plus the band's padding around
         * them.
         */
        @JvmStatic
        internal fun radiusPx(tileRadiusPx: Float, paddingPx: Float): Float {
            return tileRadiusPx + paddingPx
        }

        /**
         * The band's padding on every side for dock_even_padding: the gap between two dock tiles (a
         * cell minus its tile, as AppAdapter.tileWidthPx lays them out), capped by the room the
         * grid leaves at its edges.
         */
        @JvmStatic
        internal fun evenPaddingPx(
            innerWidthPx: Int,
            columns: Int,
            tileWidthPx: Int,
            roomPx: Float,
        ): Float {
            val gap: Float = if (columns > 0) innerWidthPx / columns.toFloat() - tileWidthPx else 0f
            return Math.max(0f, Math.min(gap, roomPx))
        }
    }
}
