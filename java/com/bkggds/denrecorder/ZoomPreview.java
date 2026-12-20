package com.bkggds.denrecorder;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/**
 * The preview box of the trim screen: a touch layer around the frame and the
 * player that can be pinched, double-tapped and dragged. Portrait recordings
 * stay a narrow strip in the middle of the box, so zooming in makes the detail
 * under the handles readable; landscape ones zoom the same way.
 */
final class ZoomPreview extends FrameLayout {

    interface OnZoomChangeListener {
        void onZoomChanged(float zoom);
    }

    private static final float MAX_ZOOM = 4f;
    private static final float DOUBLE_TAP_ZOOM = 2.25f;

    private final FrameLayout content;
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector tapDetector;
    private final float[] clamped = new float[2];

    private float zoom = 1f;
    private float translationX;
    private float translationY;
    private float boxWidth;
    private float boxHeight;
    private float baseWidth;
    private float baseHeight;
    /** Width / height of the video, or 0 when it is not known. */
    private float aspect;
    private float lastX;
    private float lastY;
    private ValueAnimator animator;
    private OnZoomChangeListener zoomListener;

    ZoomPreview(Context context) {
        super(context);
        setClipChildren(true);
        setClipToPadding(true);

        content = new FrameLayout(context);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScaleBegin(ScaleGestureDetector detector) {
                        cancelAnimator();
                        return true;
                    }

                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        float target = clamp(zoom * detector.getScaleFactor(), 1f, MAX_ZOOM);
                        zoomAround(target, detector.getFocusX(), detector.getFocusY());
                        return true;
                    }
                });

        tapDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDoubleTap(MotionEvent event) {
                        if (zoom > 1.05f) {
                            animateTo(1f, 0f, 0f);
                        } else {
                            zoomToPoint(DOUBLE_TAP_ZOOM, event.getX(), event.getY());
                        }
                        return true;
                    }
                });
        setClickable(true);
    }

    /** The layer that holds the frame and the player; both transform together. */
    FrameLayout content() {
        return content;
    }

    void setVideoAspect(int videoWidth, int videoHeight) {
        aspect = videoWidth > 0 && videoHeight > 0
                ? videoWidth / (float) videoHeight : 0f;
        computeBaseSize();
        clampPan();
        applyTransform();
    }

    void setOnZoomChangeListener(OnZoomChangeListener listener) {
        zoomListener = listener;
    }

    float getZoom() {
        return zoom;
    }

    /** The corner chip: one tap zooms in, another brings the whole frame back. */
    void toggleZoom() {
        if (zoom > 1.05f) {
            animateTo(1f, 0f, 0f);
        } else {
            animateTo(DOUBLE_TAP_ZOOM, 0f, 0f);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        boxWidth = w;
        boxHeight = h;
        content.setPivotX(w / 2f);
        content.setPivotY(h / 2f);
        computeBaseSize();
        clampPan();
        applyTransform();
    }

    private void computeBaseSize() {
        if (boxWidth <= 0 || boxHeight <= 0) return;
        if (aspect > 0f) {
            baseWidth = boxWidth;
            baseHeight = boxWidth / aspect;
            if (baseHeight > boxHeight) {
                baseHeight = boxHeight;
                baseWidth = boxHeight * aspect;
            }
        } else {
            baseWidth = boxWidth;
            baseHeight = boxHeight;
        }
    }

    private void zoomToPoint(float targetZoom, float focusX, float focusY) {
        float ratio = targetZoom / Math.max(0.0001f, zoom);
        float cx = focusX - boxWidth / 2f;
        float cy = focusY - boxHeight / 2f;
        float targetX = cx - (cx - translationX) * ratio;
        float targetY = cy - (cy - translationY) * ratio;
        clampFor(targetZoom, targetX, targetY);
        animateTo(targetZoom, clamped[0], clamped[1]);
    }

    private void zoomAround(float targetZoom, float focusX, float focusY) {
        if (Math.abs(targetZoom - zoom) < 0.0001f) return;
        float oldZoom = zoom;
        float ratio = targetZoom / oldZoom;
        float cx = focusX - boxWidth / 2f;
        float cy = focusY - boxHeight / 2f;
        translationX = cx - (cx - translationX) * ratio;
        translationY = cy - (cy - translationY) * ratio;
        zoom = targetZoom;
        if (zoom <= 1.001f) {
            zoom = 1f;
            translationX = 0f;
            translationY = 0f;
        }
        clampPan();
        applyTransform();
        notifyZoom();
    }

    private void clampPan() {
        clampFor(zoom, translationX, translationY);
        translationX = clamped[0];
        translationY = clamped[1];
    }

    private void clampFor(float targetZoom, float x, float y) {
        float maxX = Math.max(0f, (baseWidth * targetZoom - boxWidth) / 2f);
        float maxY = Math.max(0f, (baseHeight * targetZoom - boxHeight) / 2f);
        clamped[0] = Math.max(-maxX, Math.min(maxX, x));
        clamped[1] = Math.max(-maxY, Math.min(maxY, y));
    }

    private void applyTransform() {
        content.setScaleX(zoom);
        content.setScaleY(zoom);
        content.setTranslationX(translationX);
        content.setTranslationY(translationY);
    }

    private void animateTo(final float targetZoom, final float targetX, final float targetY) {
        cancelAnimator();
        final float startZoom = zoom;
        final float startX = translationX;
        final float startY = translationY;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(220L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            zoom = startZoom + (targetZoom - startZoom) * f;
            translationX = startX + (targetX - startX) * f;
            translationY = startY + (targetY - startY) * f;
            if (zoom <= 1.001f) {
                zoom = 1f;
                translationX = 0f;
                translationY = 0f;
            }
            applyTransform();
            notifyZoom();
        });
        animator.start();
    }

    private void cancelAnimator() {
        if (animator != null) {
            ValueAnimator old = animator;
            animator = null;
            old.cancel();
        }
    }

    private void notifyZoom() {
        if (zoomListener != null) zoomListener.onZoomChanged(zoom);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                cancelAnimator();
                lastX = event.getX();
                lastY = event.getY();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                break;
            default:
                break;
        }

        boolean multiBefore = event.getPointerCount() > 1 || scaleDetector.isInProgress();
        scaleDetector.onTouchEvent(event);
        boolean multi = multiBefore || event.getPointerCount() > 1 || scaleDetector.isInProgress();

        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE && !multi && zoom > 1.001f) {
            float x = event.getX();
            float y = event.getY();
            translationX += x - lastX;
            translationY += y - lastY;
            clampPan();
            applyTransform();
        }

        tapDetector.onTouchEvent(event);

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        } else {
            lastX = event.getX();
            lastY = event.getY();
        }
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimator();
        super.onDetachedFromWindow();
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }
}
