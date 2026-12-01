package com.besome.sketch.editor;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.FrameLayout;

public class LogicEditorSurface extends FrameLayout {
    public interface PinchListener {
        void onPinchStart();

        void onPinch(float scaleFactor);

        void onPinchEnd();
    }

    private final ScaleGestureDetector detector;
    private PinchListener listener;
    private boolean pinching;

    public LogicEditorSurface(Context context) {
        this(context, null);
    }

    public LogicEditorSurface(Context context, AttributeSet attrs) {
        super(context, attrs);
        detector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector scaleDetector) {
                pinching = true;
                if (listener != null) listener.onPinchStart();
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector scaleDetector) {
                if (listener != null) listener.onPinch(scaleDetector.getScaleFactor());
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector scaleDetector) {
                pinching = false;
                if (listener != null) listener.onPinchEnd();
            }
        });
    }

    public void setPinchListener(PinchListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (listener == null) return false;
        detector.onTouchEvent(event);
        return event.getPointerCount() >= 2 || pinching;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (listener == null) return super.onTouchEvent(event);
        detector.onTouchEvent(event);
        return true;
    }
}
