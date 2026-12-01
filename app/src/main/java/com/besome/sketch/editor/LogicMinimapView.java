package com.besome.sketch.editor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import pro.sketchware.R;
import pro.sketchware.utility.ThemeUtils;

public class LogicMinimapView extends View {
    public interface Navigator {
        float getZoom();

        void scrollBy(float dx, float dy);
    }

    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint viewportFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint viewportStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int[] paneLocation = new int[2];
    private final int[] viewLocation = new int[2];
    private final float density;
    private final Paint problemPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eventLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String eventLabel = "";
    private java.util.Set<View> problemBlocks = java.util.Collections.emptySet();
    private ViewGroup pane;
    private View viewport;
    private Navigator navigator;
    private float scale = 1f;
    private float originX;
    private float originY;
    private float contentLeft;
    private float contentTop;
    private float eventLabelBottom;

    public LogicMinimapView(Context context) {
        this(context, null);
    }

    public LogicMinimapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        viewportStroke.setStyle(Paint.Style.STROKE);
        viewportStroke.setStrokeWidth(1.5f * density);
        eventLabelPaint.setTextSize(11f * density);
        eventLabelPaint.setFakeBoldText(true);
    }

    public void setProblemBlocks(java.util.Set<View> blocks) {
        this.problemBlocks = blocks == null ? java.util.Collections.emptySet() : blocks;
        invalidate();
    }

    public void bind(ViewGroup pane, View viewport, Navigator navigator) {
        this.pane = pane;
        this.viewport = viewport;
        this.navigator = navigator;
    }

    public void setEventLabel(String label) {
        eventLabel = label == null ? "" : label.trim();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (pane == null || viewport == null || navigator == null) return;
        int onSurfaceVariant = ThemeUtils.getColor(getContext(), R.attr.colorOnSurfaceVariant);
        int lightBlue = ThemeUtils.getColor(getContext(), R.attr.colorPrimary);
        blockPaint.setColor((onSurfaceVariant & 0x00FFFFFF) | 0x99000000);
        eventLabelPaint.setColor(onSurfaceVariant);
        viewportFill.setColor((lightBlue & 0x00FFFFFF) | 0x26000000);
        viewportStroke.setColor((lightBlue & 0x00FFFFFF) | 0x8C000000);
        problemPaint.setColor(0xFFE5484D);

        float zoom = Math.max(0.1f, navigator.getZoom());
        pane.getLocationOnScreen(paneLocation);
        viewport.getLocationOnScreen(viewLocation);
        float viewX = (viewLocation[0] - paneLocation[0]) / zoom;
        float viewY = (viewLocation[1] - paneLocation[1]) / zoom;
        float viewW = Math.max(1f, viewport.getWidth() / zoom);
        float viewH = Math.max(1f, viewport.getHeight() / zoom);

        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = 0;
        float maxY = 0;
        int count = pane.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = pane.getChildAt(i);
            if (child.getVisibility() != VISIBLE || child.getWidth() == 0) continue;
            minX = Math.min(minX, child.getLeft());
            minY = Math.min(minY, child.getTop());
            maxX = Math.max(maxX, child.getRight());
            maxY = Math.max(maxY, child.getBottom());
        }
        if (minX == Float.MAX_VALUE) {
            minX = 0;
            minY = 0;
            maxX = Math.max(1f, viewW);
            maxY = Math.max(1f, viewH);
        }
        maxX = Math.max(maxX, minX + 1f);
        maxY = Math.max(maxY, minY + 1f);

        float pad = 8 * density;
        float labelHeight = eventLabel.isEmpty() ? 0f : 18f * density;
        eventLabelBottom = pad + labelHeight;
        float contentW = Math.max(1f, maxX - minX);
        float contentH = Math.max(1f, maxY - minY);
        float availableHeight = Math.max(1f, getHeight() - 2 * pad - labelHeight);
        scale = Math.min((getWidth() - 2 * pad) / contentW, availableHeight / contentH);
        originX = pad + ((getWidth() - 2 * pad) - contentW * scale) / 2f;
        originY = pad + labelHeight + (availableHeight - contentH * scale) / 2f;
        if (!eventLabel.isEmpty()) {
            String label = eventLabel;
            float maxTextWidth = getWidth() - 2f * pad;
            if (eventLabelPaint.measureText(label) > maxTextWidth) {
                while (label.length() > 3 && eventLabelPaint.measureText(label + "…") > maxTextWidth) {
                    label = label.substring(0, label.length() - 1);
                }
                label += "…";
            }
            canvas.drawText(label, pad, pad + eventLabelPaint.getTextSize(), eventLabelPaint);
        }
        contentLeft = minX;
        contentTop = minY;

        for (int i = 0; i < count; i++) {
            View child = pane.getChildAt(i);
            if (child.getVisibility() != VISIBLE || child.getWidth() == 0) continue;
            rect.set(originX + (child.getLeft() - minX) * scale, originY + (child.getTop() - minY) * scale,
                    originX + (child.getRight() - minX) * scale,
                    originY + (child.getBottom() - minY) * scale);
            if (rect.width() < 2.5f * density) rect.right = rect.left + 2.5f * density;
            float minimumBlockHeight = Math.min(5f * density,
                    Math.max(2.5f * density, availableHeight / Math.max(1f, count * 1.6f)));
            if (rect.height() < minimumBlockHeight) {
                float centerY = (rect.top + rect.bottom) / 2f;
                rect.top = centerY - minimumBlockHeight / 2f;
                rect.bottom = centerY + minimumBlockHeight / 2f;
            }
            rect.top = Math.max(pad + labelHeight, rect.top);
            rect.bottom = Math.min(getHeight() - pad, rect.bottom);
            canvas.drawRoundRect(rect, 2f * density, 2f * density, problemBlocks.contains(child) ? problemPaint : blockPaint);
        }
        float vLeft = Math.max(viewX, minX);
        float vTop = Math.max(viewY, minY);
        float vRight = Math.min(viewX + viewW, maxX);
        float vBottom = Math.min(viewY + viewH, maxY);
        if (vRight <= vLeft || vBottom <= vTop) return;
        rect.set(originX + (vLeft - minX) * scale, originY + (vTop - minY) * scale,
                originX + (vRight - minX) * scale, originY + (vBottom - minY) * scale);
        canvas.drawRoundRect(rect, 3f * density, 3f * density, viewportFill);
        canvas.drawRoundRect(rect, 3f * density, 3f * density, viewportStroke);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (pane == null || viewport == null || navigator == null || scale <= 0f) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (event.getY() <= eventLabelBottom) return false;
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float zoom = Math.max(0.1f, navigator.getZoom());
            float targetX = contentLeft + (event.getX() - originX) / scale;
            float targetY = contentTop + (event.getY() - originY) / scale;
            pane.getLocationOnScreen(paneLocation);
            viewport.getLocationOnScreen(viewLocation);
            float centerX = (viewLocation[0] - paneLocation[0]) / zoom + viewport.getWidth() / zoom / 2f;
            float centerY = (viewLocation[1] - paneLocation[1]) / zoom + viewport.getHeight() / zoom / 2f;
            navigator.scrollBy((targetX - centerX) * zoom, (targetY - centerY) * zoom);
            postInvalidateOnAnimation();
            return true;
        }
        return action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
    }
}
