package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Shared record artwork. Each surface owns its own playback clock. */
final class StudioDisc {
    final RecordSpin spin = new RecordSpin();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect crop = new Rect();
    private final RectF sleeve = new RectF(-34, -34, 34, 34);
    private final Path mask = new Path();

    StudioDisc() {
        mask.addCircle(0, 0, 34, Path.Direction.CW);
    }

    void draw(Canvas canvas, View owner, Bitmap artwork, boolean playing,
              float cx, float cy, float diameter) {
        int save = canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(diameter / 80f, diameter / 80f);
        paint.setColor(0x55ffffff);
        canvas.drawCircle(0, 0, 40, paint);
        paint.setColor(0xff111624);
        canvas.drawCircle(0, 0, 39, paint);
        paint.setColor(0xff414757);
        canvas.drawCircle(0, 0, 36, paint);
        if (artwork != null && !artwork.isRecycled()) {
            int w = artwork.getWidth(), h = artwork.getHeight(), side = Math.min(w, h);
            crop.set((w-side)/2, (h-side)/2, (w+side)/2, (h+side)/2);
            canvas.clipPath(mask);
            canvas.rotate(spin.angle(SystemClock.uptimeMillis(), playing));
            paint.setColor(Color.WHITE);
            canvas.drawBitmap(artwork, crop, sleeve, paint);
            if (playing) owner.postInvalidateDelayed(40);
        } else {
            spin.pause();
            paint.setColor(Liquid.tone(0xff91f2d5));
            for (int i = -2; i <= 2; i++) {
                float half = (32 - 9 * Math.abs(i)) / 2f;
                canvas.drawRoundRect(8*i-2, -half, 8*i+2, half, 2, 2, paint);
            }
        }
        canvas.restoreToCount(save);
    }
}
