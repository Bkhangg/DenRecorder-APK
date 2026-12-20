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
        int capped = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST);
        super.onMeasure(widthMeasureSpec, capped);
    }
}
