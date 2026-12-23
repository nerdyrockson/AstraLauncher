package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;

/** Keep lower rows laid out for D-pad focus, but paint only the dock at rest. */
public final class DockGrid extends RecyclerView {
    private int limit = Integer.MAX_VALUE;
    public DockGrid(Context context, AttributeSet attrs) { super(context, attrs); }
    void visibleLimit(int count) {
        if (limit != count) {
            limit = count;
            invalidate();
        }
    }
    @Override public boolean drawChild(Canvas canvas, View child, long time) {
        if (limit != Integer.MAX_VALUE) {
            int position = getChildAdapterPosition(child);
            if (position == NO_POSITION) position = getChildLayoutPosition(child);
            if (position >= limit) return false;
        }
        return super.drawChild(canvas, child, time);
    }
}
