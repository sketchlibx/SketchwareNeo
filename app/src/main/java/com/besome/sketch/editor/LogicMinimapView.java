package com.besome.sketch.editor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import a.a.a.Rs;

import java.util.Collections;
import java.util.Set;

import pro.sketchware.R;
import pro.sketchware.utility.ThemeUtils;

public class LogicMinimapView extends View {
    public interface Navigator {
        float getZoom();
        void scrollBy(float dx, float dy);
    }

    private final Paint viewportFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint viewportStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint problemPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int[] paneLocation = new int[2];
    private final int[] viewLocation = new int[2];
    private final float density;
    private String eventLabel = "";
    private Set<View> problemBlocks = Collections.emptySet();
    private ViewGroup pane;
    private View viewport;
    private Navigator navigator;
    private float scale = 1f;
    private float originX;
    private float originY;
    private float contentLeft;
    private float contentTop;
    private float contentRight;
    private float contentBottom;

    public LogicMinimapView(Context context) {
        this(context, null);
    }

    public LogicMinimapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        viewportStroke.setStyle(Paint.Style.STROKE);
        viewportStroke.setStrokeWidth(1.5f * density);
        problemPaint.setStyle(Paint.Style.STROKE);
        problemPaint.setStrokeWidth(2f * density);
        setClickable(true);
    }

    public void setProblemBlocks(Set<View> blocks) {
        problemBlocks = blocks == null ? Collections.emptySet() : blocks;
        invalidate();
    }

    public void bind(ViewGroup pane, View viewport, Navigator navigator) {
        this.pane = pane;
        this.viewport = viewport;
        this.navigator = navigator;
        invalidate();
    }

    public void setEventLabel(String label) {
        eventLabel = label == null ? "" : label.trim();
        setContentDescription(eventLabel.isEmpty() ? "Logic blocks minimap"
                : "Logic blocks minimap. Starts with " + eventLabel);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (pane == null || viewport == null || navigator == null || getWidth() <= 0 || getHeight() <= 0) return;

        int primary = ThemeUtils.getColor(getContext(), R.attr.colorPrimary);
        viewportFill.setColor((primary & 0x00FFFFFF) | 0x26000000);
        viewportStroke.setColor((primary & 0x00FFFFFF) | 0xB0000000);
        problemPaint.setColor(ThemeUtils.getColor(getContext(), R.attr.colorError));

        pane.getLocationOnScreen(paneLocation);
        viewport.getLocationOnScreen(viewLocation);
        float zoom = Math.max(0.1f, navigator.getZoom());
        float viewX = (viewLocation[0] - paneLocation[0]) / zoom;
        float viewY = (viewLocation[1] - paneLocation[1]) / zoom;
        float viewW = Math.max(1f, viewport.getWidth() / zoom);
        float viewH = Math.max(1f, viewport.getHeight() / zoom);

        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = Float.MIN_VALUE;
        float maxY = Float.MIN_VALUE;
        int childCount = pane.getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = pane.getChildAt(i);
            if (child.getVisibility() == GONE || child.getWidth() <= 0 || child.getHeight() <= 0) continue;
            float childX = child.getX();
            float childY = child.getY();
            float childWidth = child instanceof Rs ? ((Rs) child).getWidthSum() : child.getWidth();
            float childHeight = child instanceof Rs ? ((Rs) child).getHeightSum() : child.getHeight();
            minX = Math.min(minX, childX);
            minY = Math.min(minY, childY);
            maxX = Math.max(maxX, childX + childWidth);
            maxY = Math.max(maxY, childY + childHeight);
        }
        if (minX == Float.MAX_VALUE) {
            minX = 0f;
            minY = 0f;
            maxX = Math.max(1f, pane.getWidth());
            maxY = Math.max(1f, pane.getHeight());
        }
        minX = Math.min(0f, minX);
        minY = Math.min(0f, minY);
        maxX = Math.max(maxX, Math.max(1f, pane.getWidth()));
        maxY = Math.max(maxY, Math.max(1f, pane.getHeight()));
        contentLeft = minX;
        contentTop = minY;
        contentRight = maxX;
        contentBottom = maxY;

        float padding = 8f * density;
        float contentWidth = Math.max(1f, contentRight - contentLeft);
        float contentHeight = Math.max(1f, contentBottom - contentTop);
        float availableWidth = Math.max(1f, getWidth() - padding * 2f);
        float availableHeight = Math.max(1f, getHeight() - padding * 2f);
        scale = Math.min(availableWidth / contentWidth, availableHeight / contentHeight);
        scale = Math.max(0.0001f, scale);
        originX = padding + (availableWidth - contentWidth * scale) / 2f;
        originY = padding + (availableHeight - contentHeight * scale) / 2f;

        int checkpoint = canvas.save();
        canvas.clipRect(padding, padding, getWidth() - padding, getHeight() - padding);
        canvas.translate(originX - contentLeft * scale, originY - contentTop * scale);
        canvas.scale(scale, scale);
        pane.draw(canvas);
        for (View problemBlock : problemBlocks) {
            if (problemBlock == null || problemBlock.getParent() != pane || problemBlock.getVisibility() != VISIBLE) continue;
            float problemLeft = problemBlock.getX();
            float problemTop = problemBlock.getY();
            float problemWidth = problemBlock instanceof Rs
                    ? ((Rs) problemBlock).getWidthSum() : problemBlock.getWidth();
            float problemHeight = problemBlock instanceof Rs
                    ? ((Rs) problemBlock).getHeightSum() : problemBlock.getHeight();
            rect.set(problemLeft, problemTop, problemLeft + problemWidth, problemTop + problemHeight);
            canvas.drawRoundRect(rect, 3f * density / scale, 3f * density / scale, problemPaint);
        }
        canvas.restoreToCount(checkpoint);

        float left = Math.max(viewX, contentLeft);
        float top = Math.max(viewY, contentTop);
        float right = Math.min(viewX + viewW, contentRight);
        float bottom = Math.min(viewY + viewH, contentBottom);
        if (right > left && bottom > top) {
            rect.set(originX + (left - contentLeft) * scale,
                    originY + (top - contentTop) * scale,
                    originX + (right - contentLeft) * scale,
                    originY + (bottom - contentTop) * scale);
            canvas.drawRoundRect(rect, 3f * density, 3f * density, viewportFill);
            canvas.drawRoundRect(rect, 3f * density, 3f * density, viewportStroke);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (pane == null || viewport == null || navigator == null || scale <= 0f) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            navigateTo(event.getX(), event.getY());
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            navigateTo(event.getX(), event.getY());
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            performClick();
            return true;
        }
        return true;
    }

    private void navigateTo(float x, float y) {
        float targetX = Math.max(contentLeft, Math.min(contentRight, contentLeft + (x - originX) / scale));
        float targetY = Math.max(contentTop, Math.min(contentBottom, contentTop + (y - originY) / scale));
        float zoom = Math.max(0.1f, navigator.getZoom());
        pane.getLocationOnScreen(paneLocation);
        viewport.getLocationOnScreen(viewLocation);
        float centerX = (viewLocation[0] - paneLocation[0]) / zoom + viewport.getWidth() / zoom / 2f;
        float centerY = (viewLocation[1] - paneLocation[1]) / zoom + viewport.getHeight() / zoom / 2f;
        navigator.scrollBy((targetX - centerX) * zoom, (targetY - centerY) * zoom);
        postInvalidateOnAnimation();
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
