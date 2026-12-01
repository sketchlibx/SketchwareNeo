package com.besome.sketch.editor.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

public class LogicEditorScrollView extends FrameLayout {
    private float offsetX;
    private float offsetY;
    private final int scaledTouchSlop;
    private boolean isDragged;
    private boolean scrollEnabled = true;
    private boolean horizontalScrollEnabled = true;
    private float lastPosX = -1f;
    private float lastPosY = -1f;
    private ValueAnimator scrollAnimator;

    public LogicEditorScrollView(Context context) {
        this(context, null);
    }

    public LogicEditorScrollView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LogicEditorScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public LogicEditorScrollView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        scaledTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public void addView(View child) {
        if (getChildCount() > 0) throw new IllegalStateException("LogicEditorScrollView supports one block canvas child.");
        super.addView(child);
    }

    public boolean getScrollEnabled() {
        return scrollEnabled;
    }

    public void setScrollEnabled(boolean enabled) {
        scrollEnabled = enabled;
        if (!enabled) cancelSmoothScroll();
    }

    public void setHorizontalScrollEnabled(boolean enabled) {
        horizontalScrollEnabled = enabled;
        if (!enabled) scrollTo(0, getScrollY());
        else scrollTo(getScrollX(), getScrollY());
    }

    private int getMaxScrollX() {
        if (!horizontalScrollEnabled || getChildCount() == 0) return 0;
        View child = getChildAt(0);
        float sx = Math.max(0.01f, child.getScaleX());
        float transformedRight = child.getLeft() + child.getPivotX() * (1f - sx)
                + child.getWidth() * sx + child.getTranslationX();
        return Math.max(0, (int) Math.ceil(transformedRight - getWidth() + getPaddingRight()));
    }

    private int getMaxScrollY() {
        if (getChildCount() == 0) return 0;
        View child = getChildAt(0);
        float sy = Math.max(0.01f, child.getScaleY());
        float transformedBottom = child.getTop() + child.getPivotY() * (1f - sy)
                + child.getHeight() * sy + child.getTranslationY();
        return Math.max(0, (int) Math.ceil(transformedBottom - getHeight() + getPaddingBottom()));
    }

    @Override
    public void scrollTo(int x, int y) {
        super.scrollTo(Math.max(0, Math.min(getMaxScrollX(), horizontalScrollEnabled ? x : 0)),
                Math.max(0, Math.min(getMaxScrollY(), y)));
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (!scrollEnabled || !isPossibleScroll()) return false;
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            offsetX = x;
            offsetY = y;
            isDragged = false;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            isDragged = false;
        } else if (action == MotionEvent.ACTION_MOVE) {
            int dx = (int) Math.abs(offsetX - x);
            int dy = (int) Math.abs(offsetY - y);
            if (horizontalScrollEnabled) isDragged = dx > scaledTouchSlop || dy > scaledTouchSlop;
            else isDragged = dy > scaledTouchSlop && dy >= dx;
        }
        return isDragged;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!scrollEnabled || !isPossibleScroll()) return false;
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            cancelSmoothScroll();
            lastPosX = x;
            lastPosY = y;
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (lastPosX < 0f) lastPosX = x;
            if (lastPosY < 0f) lastPosY = y;
            int dx = horizontalScrollEnabled ? Math.round(lastPosX - x) : 0;
            int dy = Math.round(lastPosY - y);
            lastPosX = x;
            lastPosY = y;
            scrollTo(getScrollX() + dx, getScrollY() + dy);
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            lastPosX = -1f;
            lastPosY = -1f;
            isDragged = false;
            return true;
        }
        return true;
    }

    public void smoothScrollBy(int dx, int dy) {
        if (!scrollEnabled || getChildCount() == 0) return;
        int startX = getScrollX();
        int startY = getScrollY();
        int targetX = Math.max(0, Math.min(getMaxScrollX(), startX + (horizontalScrollEnabled ? dx : 0)));
        int targetY = Math.max(0, Math.min(getMaxScrollY(), startY + dy));
        cancelSmoothScroll();
        if (startX == targetX && startY == targetY) return;
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(220L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(valueAnimator -> {
            float fraction = valueAnimator.getAnimatedFraction();
            scrollTo(startX + Math.round((targetX - startX) * fraction),
                    startY + Math.round((targetY - startY) * fraction));
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (scrollAnimator == animator) {
                    scrollTo(targetX, targetY);
                    scrollAnimator = null;
                }
            }
        });
        scrollAnimator = animator;
        animator.start();
    }

    private void cancelSmoothScroll() {
        ValueAnimator running = scrollAnimator;
        scrollAnimator = null;
        if (running != null) running.cancel();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        post(() -> scrollTo(getScrollX(), getScrollY()));
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelSmoothScroll();
        super.onDetachedFromWindow();
    }

    private boolean isPossibleScroll() {
        return getChildCount() > 0 && scrollEnabled && (getMaxScrollX() > 0 || getMaxScrollY() > 0);
    }
}
