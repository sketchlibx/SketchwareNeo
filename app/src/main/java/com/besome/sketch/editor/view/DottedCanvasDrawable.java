package com.besome.sketch.editor.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class DottedCanvasDrawable extends Drawable {

    private final Paint background = new Paint();
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float spacing;
    private final float radius;

    public DottedCanvasDrawable(int backgroundColor, int dotColor, float density) {
        background.setColor(backgroundColor);
        dot.setColor(dotColor);
        spacing = 16f * density;
        radius = density;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect bounds = getBounds();
        canvas.drawRect(bounds, background);
        for (float x = bounds.left + spacing / 2f; x < bounds.right; x += spacing) {
            for (float y = bounds.top + spacing / 2f; y < bounds.bottom; y += spacing) {
                canvas.drawCircle(x, y, radius, dot);
            }
        }
    }

    @Override
    public void setAlpha(int alpha) {
        dot.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        dot.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
