package com.besome.sketch.editor.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class DeviceFrameDrawable extends Drawable {

    public static final int CLASSIC = 0;
    public static final int MODERN = 1;
    public static final int TABLET = 2;
    public static final int NOTCH = 3;
    public static final int ISLAND = 4;

    private static final int[] SIDE = {10, 9, 22, 8, 10};
    private static final int[] TOP = {46, 9, 30, 8, 10};
    private static final int[] BOTTOM = {54, 9, 30, 8, 10};
    private static final int[] RADIUS = {46, 38, 30, 42, 54};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int style;
    private final float density;

    public DeviceFrameDrawable(int style, float density) {
        this.style = style;
        this.density = density;
    }

    public static int side(int style, float density) {
        return Math.round(SIDE[style] * density);
    }

    public static int top(int style, float density) {
        return Math.round(TOP[style] * density);
    }

    public static int bottom(int style, float density) {
        return Math.round(BOTTOM[style] * density);
    }

    public static float radius(int style, float density) {
        return RADIUS[style] * density;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect bounds = getBounds();
        float radius = radius(style, density);
        RectF outer = new RectF(bounds);
        RectF screen = new RectF(bounds.left + side(style, density), bounds.top + top(style, density),
                bounds.right - side(style, density), bounds.bottom - bottom(style, density));
        float screenRadius = style == CLASSIC ? 4f * density : Math.max(8f * density, radius - side(style, density));

        Path body = new Path();
        body.addRoundRect(outer, radius, radius, Path.Direction.CW);
        body.addRoundRect(screen, screenRadius, screenRadius, Path.Direction.CCW);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff14161b);
        canvas.drawPath(body, paint);

        drawRing(canvas, outer, radius, 1.5f, 3f, 0xff8b919c);
        drawRing(canvas, screen, screenRadius, -1f, 1f, 0xff2b2f37);

        paint.setStyle(Paint.Style.FILL);
        drawButtons(canvas, bounds);
        drawSensors(canvas, outer.centerX(), screen);
    }

    private void drawRing(Canvas canvas, RectF rect, float radius, float inset, float width, int color) {
        RectF ring = new RectF(rect);
        ring.inset(inset * density, inset * density);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width * density);
        paint.setColor(color);
        float ringRadius = Math.max(0f, radius - inset * density);
        canvas.drawRoundRect(ring, ringRadius, ringRadius, paint);
    }

    private void drawButtons(Canvas canvas, Rect bounds) {
        paint.setColor(0xffc3c8d1);
        float right = bounds.right;
        float height = bounds.height();
        float width = 4f * density;
        canvas.drawRoundRect(right - width, bounds.top + height * 0.18f, right,
                bounds.top + height * 0.28f, width, width, paint);
        canvas.drawRoundRect(right - width, bounds.top + height * 0.31f, right,
                bounds.top + height * 0.36f, width, width, paint);
    }

    private void drawSensors(Canvas canvas, float centerX, RectF screen) {
        switch (style) {
            case CLASSIC -> {
                paint.setColor(0xff3a3f49);
                canvas.drawRoundRect(centerX - 30f * density, screen.top - 24f * density,
                        centerX + 30f * density, screen.top - 18f * density, 3f * density, 3f * density, paint);
                drawLens(canvas, centerX - 48f * density, screen.top - 21f * density, 5f);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2f * density);
                paint.setColor(0xff6c727d);
                canvas.drawCircle(centerX, screen.bottom + 27f * density, 17f * density, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            case MODERN -> drawLens(canvas, centerX, screen.top + 14f * density, 6f);
            case TABLET -> drawLens(canvas, centerX, screen.top - 15f * density, 5f);
            case NOTCH -> {
                paint.setColor(0xff14161b);
                canvas.drawRoundRect(centerX - 70f * density, screen.top - 14f * density,
                        centerX + 70f * density, screen.top + 22f * density, 14f * density, 14f * density, paint);
                drawLens(canvas, centerX + 34f * density, screen.top + 9f * density, 5f);
            }
            default -> {
                paint.setColor(0xff000000);
                canvas.drawRoundRect(centerX - 46f * density, screen.top + 7f * density,
                        centerX + 46f * density, screen.top + 31f * density, 12f * density, 12f * density, paint);
                drawLens(canvas, centerX + 28f * density, screen.top + 19f * density, 4f);
            }
        }
    }

    private void drawLens(Canvas canvas, float x, float y, float size) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff000000);
        canvas.drawCircle(x, y, size * density, paint);
        paint.setColor(0xff2d4a6b);
        canvas.drawCircle(x, y, size * 0.45f * density, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
