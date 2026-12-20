package com.bkggds.denrecorder;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Soft drop shadow for the floating bottom navigation pill. The drawable has a
 * transparent margin on every side so the blur has room to spread beyond the
 * pill itself.
 */
final class PillShadowDrawable extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private final float pad;
    private final float radius;
    private final int fill;
    private final int stroke;
    private final boolean darkTheme;

    PillShadowDrawable(float density, float radiusDp, int fill, int stroke, boolean darkTheme) {
        this.density = density;
        this.pad = 16f * density;
        this.radius = radiusDp * density;
        this.fill = fill;
        this.stroke = stroke;
        this.darkTheme = darkTheme;
    }

    @Override
    public void draw(Canvas canvas) {
        rect.set(getBounds());
        rect.inset(pad, pad);
        float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2f);

        if (darkTheme) {
            // On the near-black background a black shadow alone is invisible:
            // a faint light halo keeps the raised pill readable.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            paint.setShadowLayer(14f * density, 0f, 0f, 0x1FFFFFFF);
            canvas.drawRoundRect(rect, r, r, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        paint.setShadowLayer(18f * density, 0f, 6f * density,
                darkTheme ? 0xD9000000 : 0x40000000);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.clearShadowLayer();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(stroke);
        canvas.drawRoundRect(rect, r, r, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
