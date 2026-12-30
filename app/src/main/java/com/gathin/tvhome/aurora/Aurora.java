// Adapted from cookedzera/aura-tv 88f414b. Copyright (c) 2026 iravi. MIT, see assets/Aura-MIT-LICENSE.txt.
package com.gathin.tvhome.aurora;

import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.Resources;
import android.os.Build;
import java.util.*;

public final class Aurora {
    public static Drawable render(Resources res,String pkg,String label,Drawable banner,Drawable icon,int color,boolean glass,boolean labeled){
        Bitmap tile=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);
        AppRepo.App app=new AppRepo.App(pkg,label,banner,icon,color);
        // Same small-span choice as Aura TV Tiles.forStyle. The launcher supplies the glass surface.
        Tiles.Painter painter=glass?new AppLogo(app,HomeGrid.SMALL,false,true):AuroraTiles.forApp(app,HomeGrid.SMALL,labeled);
        Canvas canvas=new Canvas(tile);
        painter.paint(canvas,320,180);
        if(labeled){
            android.text.TextPaint ink=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
            ink.setTypeface(res.getFont(com.gathin.tvhome.R.font.outfit_regular));
            ink.setColor(0xfffafaff);
            ink.setTextAlign(Paint.Align.CENTER);
            ink.setTextSize(25);
            float width=ink.measureText(label);
            if(width>274)ink.setTextSize(Math.max(19,25*274/width));
            String caption=android.text.TextUtils.ellipsize(label,ink,274,android.text.TextUtils.TruncateAt.END).toString();
            canvas.drawText(caption,160,151,ink);
        }
        return new BitmapDrawable(res,tile);
    }
}
final class AppRepo {
    static final class App {
        final String pkg,label;
        final Drawable art,badge;
        final int color,iconAt=-1;
        App(String p,String l,Drawable b,Drawable i,int c){pkg=p;label=l;art=b;badge=i;color=c;}
        boolean hasBanner(){return art!=null;}
        Drawable banner(){return art;}
        Drawable icon(){return badge;}
        Drawable originalIcon(){return badge;}
    }
}
final class HomeGrid {static final int SMALL=1,WIDE=2,LARGE=3;}
final class Ui {
    static final boolean highContrast=false;
    static final Typeface bold=Typeface.DEFAULT_BOLD;
    static float dpf(float n){return n*Resources.getSystem().getDisplayMetrics().density;}
    static float clamp(float x,float low,float high){return Math.max(low,Math.min(x,high));}
    static int mix(int a, int b, float t) {
        return Color.argb(
                Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
final class Tiles {
    interface Painter {void paint(Canvas c,int w,int h);}
    private static final int MARK=0xFCFBF8;
    static boolean mark(Canvas c,AppRepo.App a,int w,int h,boolean adaptive){
        int lw=w,lh=h;
        float k=1;
        Bitmap logo=lifted(a,w,h,adaptive,false);
        if (logo != null) {
            c.save();
            c.scale(k, k);
            if (logo.getWidth() == lw && logo.getHeight() == lh) {
                // a banner's mark: a little breathing room, so no mark touches the pane's rounded edge
                c.scale(0.8f, 0.8f, lw / 2f, lh / 2f);
                c.drawBitmap(logo, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
            } else {
                c.drawBitmap(logo, (lw - logo.getWidth()) / 2f, (lh - logo.getHeight()) / 2f, new Paint(Paint.FILTER_BITMAP_FLAG));
            }
            c.restore();
            return true;
        }
        Drawable ic = a.icon();
        if (ic != null) {
            // nothing clean to lift (a photograph, a pale badge with dark detail): the icon as it is
            Drawable icon = ic.getConstantState() != null ? ic.getConstantState().newDrawable().mutate() : ic;
            int s = Math.round(h * 0.60f);
            Bitmap ib = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, s, s);
            icon.draw(new Canvas(ib));
            float x = (w - s) / 2f, y = (h - s) / 2f;
            BitmapShader sh = new BitmapShader(ib, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setTranslate(x, y);
            sh.setLocalMatrix(m);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setShader(sh);
            c.drawRoundRect(x, y, x + s, y + s, s * 0.24f, s * 0.24f, p);
            p.setShader(null);
            ib.recycle();
            return true;
        }
        return false;
    }

    private static Bitmap lifted(AppRepo.App a, int w, int h, boolean adaptive, boolean mayReload) {
        if (adaptive) {
            try {
                Bitmap mark = Api33.monochrome(a, Math.min(w, h), mayReload);
                if (mark != null) return withShadow(mark);
            } catch (RuntimeException e) {
                // A broken package drawable can still have a usable banner.
            }
        }
        // A square slot accompanies a typeset name. Prefer its icon rather than cropping a TV banner.
        if (w == h) {
            Drawable icon = a.icon();
            if (icon != null) {
                Bitmap glyph = liftIcon(icon, h);
                return glyph != null ? withShadow(glyph) : null;
            }
        }
        Drawable banner = a.banner();
        Bitmap lifted = banner != null ? lift(banner, w, w == h ? Math.round(w * 9 / 16f) : h) : null;
        if (lifted == null) {
            Drawable icon = a.icon();
            if (icon != null) lifted = liftIcon(icon, h);
        }
        return lifted != null ? withShadow(lifted) : null;
    }

    private static final class Api33 {
        private static Bitmap monochrome(AppRepo.App app, int side, boolean mayReload) {
            int size = Math.round(side * 0.86f);
            if (size < 16) return null;
            Drawable icon = app.icon();
            Drawable layer = monochromeLayer(icon);
            if (layer == null && mayReload && icon instanceof BitmapDrawable && app.iconAt >= 0) {
                layer = monochromeLayer(app.originalIcon());
            }
            if (layer == null) return null;

            Drawable.ConstantState state = layer.getConstantState();
            Drawable copy = state != null ? state.newDrawable().mutate() : layer;
            Bitmap mark = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(mark);
            synchronized (copy) {
                Rect bounds = copy.copyBounds();
                try {
                    copy.setBounds(0, 0, size, size);
                    copy.draw(canvas);
                    // some apps draw theirs tiny in a wide margin: bring it up to the size of the rest
                    Rect ink = ink(mark);
                    if (ink != null) {
                        float grow = Math.min(2.6f, size * 0.66f / Math.max(ink.width(), ink.height()));
                        if (grow > 1.08f) {
                            mark.eraseColor(0);
                            // magnified, not given larger bounds: layers with fixed insets don't grow with theirs
                            canvas.save();
                            canvas.translate(size / 2f - ink.exactCenterX() * grow, size / 2f - ink.exactCenterY() * grow);
                            canvas.scale(grow, grow);
                            copy.draw(canvas);
                            canvas.restore();
                        }
                    }
                } finally {
                    copy.setBounds(bounds);
                }
            }
            canvas.drawColor(0xFF000000 | MARK, PorterDuff.Mode.SRC_IN);
            return mark;
        }

        /** Where the mark has been drawn, or null if nowhere. */
        private static Rect ink(Bitmap mark) {
            int w = mark.getWidth(), h = mark.getHeight();
            int[] px = new int[w * h];
            mark.getPixels(px, 0, w, 0, 0, w, h);
            int l = w, t = h, r = -1, b = -1;
            for (int i = 0; i < px.length; i++) {
                if (px[i] >>> 24 < 24) continue;
                int x = i % w, y = i / w;
                l = Math.min(l, x);
                r = Math.max(r, x);
                t = Math.min(t, y);
                b = y;
            }
            return r < 0 ? null : new Rect(l, t, r + 1, b + 1);
        }

        private static Drawable monochromeLayer(Drawable icon) {
            // The package manager can wrap an icon or put a badge over its first layer.
            for (int depth = 0; icon != null && depth < 8; depth++) {
                if (android.os.Build.VERSION.SDK_INT >= 33 && icon instanceof AdaptiveIconDrawable) return ((AdaptiveIconDrawable) icon).getMonochrome();
                if (icon instanceof DrawableWrapper) icon = ((DrawableWrapper) icon).getDrawable();
                else if (icon instanceof LayerDrawable && ((LayerDrawable) icon).getNumberOfLayers() > 0) {
                    icon = ((LayerDrawable) icon).getDrawable(0);
                } else {
                    Drawable current = icon.getCurrent();
                    if (current == icon) break;
                    icon = current;
                }
            }
            return null;
        }
    }

    /**
     * The mark over a faint, soft shadow of itself, baked in once: it keeps the white legible where
     * the glass is pale (a bright sky, or a pane lit by focus) and costs nothing to draw.
     */
    private static Bitmap withShadow(Bitmap mark) {
        Paint blur = new Paint(Paint.ANTI_ALIAS_FLAG);
        blur.setMaskFilter(new BlurMaskFilter(Ui.dpf(2.5f), BlurMaskFilter.Blur.NORMAL));
        int[] off = new int[2];
        Bitmap shadow = mark.extractAlpha(blur, off);
        Bitmap out = Bitmap.createBitmap(mark.getWidth(), mark.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setColor(0x30000000);
        c.drawBitmap(shadow, off[0], off[1] + Ui.dpf(1), p);
        c.drawBitmap(mark, 0, 0, null);
        shadow.recycle();
        mark.recycle();
        return out;
    }

    /**
     * A banner's mark: its ground keyed out (see {@link #key}). Null when the banner is a photograph
     * (a busy edge) or nothing on it makes a clean mark.
     */
    private static Bitmap lift(Drawable d, int w, int h) {
        if (w < 16 || h < 16) return null;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        banner(new Canvas(b), d, w, h, false);
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        // a flat or graded ground changes slowly from one border pixel to the next; a photograph doesn't
        long step = 0;
        int steps = 0;
        for (int x = 1; x < w; x++) {
            step += colorStep(px[x], px[x - 1]) + colorStep(px[(h - 1) * w + x], px[(h - 1) * w + x - 1]);
            steps += 2;
        }
        for (int y = 1; y < h; y++) {
            step += colorStep(px[y * w], px[(y - 1) * w]) + colorStep(px[y * w + w - 1], px[(y - 1) * w + w - 1]);
            steps += 2;
        }
        if (step / (double) steps > 14.0) {
            b.recycle();
            return null;
        }
        int[] out = key(px, w, 1, 1, w - 2, h - 2);
        if (out == null) {
            b.recycle();
            return null;
        }
        b.setPixels(out, 0, w, 0, 0, w, h);
        return b;
    }

    /**
     * An icon's mark, for an app whose banner gave none: a glyph standing on transparency (Kodi) as
     * its silhouette; a badge's symbol keyed off its ground, flat or graded (JioHotstar's star); a dark
     * badge with light lettering as a white badge with the lettering cut out of it (Sony LIV). Null
     * for the rest, which keep their colours. Square; the caller centres it.
     */
    private static Bitmap liftIcon(Drawable d, int h) {
        int s = Math.round(h * 0.86f);
        if (s < 16) return null;
        Drawable copy = d.getConstantState() != null ? d.getConstantState().newDrawable().mutate() : d;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        copy.setBounds(0, 0, s, s);
        copy.draw(new Canvas(b));
        int[] px = new int[s * s];
        b.getPixels(px, 0, s, 0, 0, s, s);
        // the opaque shape's bounds, and how much of them it fills: a badge (square, squircle or disc,
        // padded or not) fills most of them; a glyph standing on transparency, much less
        int l = s, t = s, rt = -1, bm = -1, opaque = 0;
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                if ((px[y * s + x] >>> 24) <= 128) continue;
                opaque++;
                l = Math.min(l, x);
                rt = Math.max(rt, x);
                t = Math.min(t, y);
                bm = Math.max(bm, y);
            }
        }
        if (opaque == 0) {
            b.recycle();
            return null;
        }
        float fill = opaque / (float) ((rt - l + 1) * (bm - t + 1)), size;
        if (fill < 0.7f) {
            // a glyph: its silhouette, with any near-black detail cut out of it
            for (int i = 0; i < px.length; i++) {
                int p = px[i];
                float a = (p >>> 24) / 255f * smooth((Math.max(r(p), Math.max(g(p), bl(p))) / 255f - 0.08f) / 0.27f);
                px[i] = a <= 0f ? 0 : (Math.round(a * 248) << 24) | MARK;
            }
            size = 0.6f;
        } else {
            // a badge: its ground sampled on a frame well inside the shape, clear of rounded corners
            int ix = Math.max(2, Math.round((rt - l) * 0.16f)), iy = Math.max(2, Math.round((bm - t) * 0.16f));
            int x0 = l + ix, y0 = t + iy, x1 = rt - ix, y1 = bm - iy;
            if (x1 - x0 < 8 || y1 - y0 < 8) {
                b.recycle();
                return null;
            }
            int[] keyed = key(px, s, x0, y0, x1, y1);
            if (keyed != null) {
                px = keyed;
                size = 0.86f;
            } else {
                float ground = 0f;
                for (int x = x0; x <= x1; x++) ground += luma(px[y0 * s + x]) + luma(px[y1 * s + x]);
                if (ground / (2 * (x1 - x0 + 1)) >= 0.22f) {
                    b.recycle();
                    return null;
                }
                // a dark badge with light lettering: the badge in white, the lettering cut out of it,
                // its corners rounded (some badges are drawn square and leave that to the launcher)
                float rr = Math.min(rt - l, bm - t) * 0.22f;
                for (int i = 0; i < px.length; i++) {
                    int p = px[i], x = i % s, y = i / s;
                    float dx = Math.max(0f, Math.max(l + rr - x, x - (rt - rr))), dy = Math.max(0f, Math.max(t + rr - y, y - (bm - rr)));
                    float corner = Ui.clamp(rr - (float) Math.sqrt(dx * dx + dy * dy) + 0.5f, 0f, 1f);
                    float a = corner * (p >>> 24) / 255f * (1f - smooth((luma(p) - 0.32f) / 0.4f));
                    px[i] = a <= 0f ? 0 : (Math.round(a * 248) << 24) | MARK;
                }
                size = 0.62f;
            }
        }
        b.setPixels(px, 0, s, 0, 0, s, s);
        int out = Math.round(h * size);
        if (out == s) return b;
        Bitmap scaled = Bitmap.createScaledBitmap(b, out, out, true);
        if (scaled != b) b.recycle();
        return scaled;
    }

    /**
     * Keys the ground out of the frame (x0, y0)-(x1, y1) of {@code px}, {@code w} wide: one flat colour
     * or a smooth gradient, carried in from the frame's edges (a Coons patch). What differs from it
     * becomes the ivory mark, its opacity following how much it differs, so lettering keeps its soft
     * edges; outside the frame, nothing. Null when what's left is no logo: too little or too much of
     * it, running off the edge, or a soft wash (a swoosh keyed off a gradient) instead of a clean shape.
     */
    private static int[] key(int[] px, int w, int x0, int y0, int x1, int y1) {
        int c00 = px[y0 * w + x0], c10 = px[y0 * w + x1], c01 = px[y1 * w + x0], c11 = px[y1 * w + x1];
        int[] out = new int[px.length];
        int kept = 0, soft = 0, edge = 0;
        for (int y = y0; y <= y1; y++) {
            float v = (y - y0) / (float) Math.max(1, y1 - y0);
            int left = px[y * w + x0], right = px[y * w + x1];
            for (int x = x0; x <= x1; x++) {
                float u = (x - x0) / (float) Math.max(1, x1 - x0);
                float k00 = (1 - u) * (1 - v), k10 = u * (1 - v), k01 = (1 - u) * v, k11 = u * v;
                int top = px[y0 * w + x], bot = px[y1 * w + x], p = px[y * w + x];
                int dr = r(p) - clampByte((1 - u) * r(left) + u * r(right) + (1 - v) * r(top) + v * r(bot)
                        - (k00 * r(c00) + k10 * r(c10) + k01 * r(c01) + k11 * r(c11)));
                int dg = g(p) - clampByte((1 - u) * g(left) + u * g(right) + (1 - v) * g(top) + v * g(bot)
                        - (k00 * g(c00) + k10 * g(c10) + k01 * g(c01) + k11 * g(c11)));
                int db = bl(p) - clampByte((1 - u) * bl(left) + u * bl(right) + (1 - v) * bl(top) + v * bl(bot)
                        - (k00 * bl(c00) + k10 * bl(c10) + k01 * bl(c01) + k11 * bl(c11)));
                float a = smooth((float) (Math.sqrt(dr * dr + dg * dg + db * db) - 36) / 58f) * (p >>> 24) / 255f;
                if (a <= 0f) continue;
                if (a > 0.5f) {
                    kept++;
                    if (x < x0 + 3 || x > x1 - 3 || y < y0 + 3 || y > y1 - 3) edge++;
                }
                if (a > 0.3f && a < 0.7f) soft++;
                out[y * w + x] = (Math.round(a * 248) << 24) | MARK;
            }
        }
        float cover = kept / (float) ((x1 - x0 + 1) * (y1 - y0 + 1));
        if (cover < 0.008f || cover > 0.55f || edge > (x1 - x0 + y1 - y0) * 0.45f || soft > kept * 0.14f) return null;
        // a busy picture keys into specks, lone pixels with hardly a neighbour: no logo, so no mark
        int specks = 0;
        for (int y = y0 + 1; y < y1; y++) {
            for (int x = x0 + 1; x < x1; x++) {
                if ((out[y * w + x] >>> 24) <= 124) continue;
                int near = ((out[y * w + x - 1] >>> 24) > 124 ? 1 : 0) + ((out[y * w + x + 1] >>> 24) > 124 ? 1 : 0)
                        + ((out[(y - 1) * w + x] >>> 24) > 124 ? 1 : 0) + ((out[(y + 1) * w + x] >>> 24) > 124 ? 1 : 0);
                if (near <= 1) specks++;
            }
        }
        return specks > kept * 0.06f ? null : out;
    }

    private static float smooth(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return x * x * (3 - 2 * x);
    }

    private static float luma(int c) {
        return (0.2126f * r(c) + 0.7152f * g(c) + 0.0722f * bl(c)) / 255f;
    }

    private static int r(int c) { return (c >> 16) & 255; }
    private static int g(int c) { return (c >> 8) & 255; }
    private static int bl(int c) { return c & 255; }
    private static int clampByte(float v) { return Math.max(0, Math.min(255, Math.round(v))); }
    private static int colorStep(int a, int b) {
        return (Math.abs(r(a) - r(b)) + Math.abs(g(a) - g(b)) + Math.abs(bl(a) - bl(b))) / 3;
    }

    private static void banner(Canvas c, Drawable d, int w, int h, boolean preserve) {
        c.drawColor(0xFF1E1C1A);
        Drawable copy = d.getConstantState() != null ? d.getConstantState().newDrawable().mutate() : d;
        int iw = copy.getIntrinsicWidth(), ih = copy.getIntrinsicHeight();
        if (iw > 0 && ih > 0) {
            // Preserve the entire native TV banner on non-standard grid spans. Extend just
            // its edge colours into the side gutters rather than zooming through the lettering.
            float sx = w / (float) iw, sy = h / (float) ih;
            boolean fit = preserve && Math.max(sx, sy) > Math.min(sx, sy) * 1.13f;
            if (fit && copy instanceof BitmapDrawable) {
                Bitmap b = ((BitmapDrawable) copy).getBitmap();
                if (b != null && !b.isRecycled()) {
                    float scale = Math.min(w / (float) b.getWidth(), h / (float) b.getHeight());
                    BitmapShader shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                    Matrix m = new Matrix();
                    m.setScale(scale, scale);
                    m.postTranslate((w - b.getWidth() * scale) / 2f, (h - b.getHeight() * scale) / 2f);
                    shader.setLocalMatrix(m);
                    Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
                    paint.setShader(shader);
                    c.drawRect(0, 0, w, h, paint);
                    return;
                }
            }
            float s = fit ? Math.min(sx, sy) : Math.max(sx, sy);
            int dw = Math.round(iw * s), dh = Math.round(ih * s);
            copy.setBounds((w - dw) / 2, (h - dh) / 2, (w - dw) / 2 + dw, (h - dh) / 2 + dh);
        } else {
            copy.setBounds(0, 0, w, h);
        }
        copy.draw(c);
    }

}
