package com.bkggds.denrecorder;

import android.content.Context;
import android.widget.ScrollView;

/**
 * A ScrollView that never grows taller than a given height, so cards stay
 * readable and scrollable in landscape where the screen is short.
 */
final class MaxHeightScrollView extends ScrollView {

    private final int maxHeight;

    MaxHeightScrollView(Context context, int maxHeight) {
        super(context);
        this.maxHeight = Math.max(1, maxHeight);
        setFillViewport(false);
        setVerticalScrollBarEnabled(false);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Keep an exact height when the caller asked for one (e.g. a fixed
        // number of list rows) and only cap it at maxHeight. A plain WRAP
        // content height becomes AT_MOST(maxHeight).
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        int size = MeasureSpec.getSize(heightMeasureSpec);
        if (mode == MeasureSpec.UNSPECIFIED) {
            super.onMeasure(widthMeasureSpec,
                    MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
            return;
        }
        int cappedSize = Math.min(size, maxHeight);
        int capped = MeasureSpec.makeMeasureSpec(cappedSize, mode);
        super.onMeasure(widthMeasureSpec, capped);
    }
}
