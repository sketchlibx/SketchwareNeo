package pro.sketchware.activities.preview;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.editor.view.ItemView;

import pro.sketchware.R;
import pro.sketchware.utility.ThemeUtils;

public class BlueprintOverlayView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final int[] hostLocation = new int[2];
    private final int[] childLocation = new int[2];
    private final float density;
    private ViewGroup source;

    public BlueprintOverlayView(Context context) {
        this(context, null);
    }

    public BlueprintOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f * density);
        fill.setStyle(Paint.Style.FILL);
        label.setTextSize(10 * density);
        label.setTypeface(android.graphics.Typeface.MONOSPACE);
        grid.setStrokeWidth(1f);
    }

    public void setSource(ViewGroup source) {
        this.source = source;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int background = ThemeUtils.getColor(getContext(), R.attr.colorSurfaceContainerLowest);
        int line = ThemeUtils.getColor(getContext(), R.attr.colorPrimary);
        int text = ThemeUtils.getColor(getContext(), R.attr.colorOnSurfaceVariant);
        canvas.drawColor(background);

        grid.setColor((line & 0x00FFFFFF) | 0x1A000000);
        float step = 16 * density;
        for (float x = 0; x < getWidth(); x += step) canvas.drawLine(x, 0, x, getHeight(), grid);
        for (float y = 0; y < getHeight(); y += step) canvas.drawLine(0, y, getWidth(), y, grid);

        if (source == null) return;
        getLocationInWindow(hostLocation);
        stroke.setColor(line);
        fill.setColor((line & 0x00FFFFFF) | 0x14000000);
        label.setColor(text);
        draw(canvas, source, 0);
    }

    private void draw(Canvas canvas, ViewGroup parent, int depth) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() <= 0 || child.getHeight() <= 0) continue;
            child.getLocationInWindow(childLocation);
            float left = childLocation[0] - hostLocation[0];
            float top = childLocation[1] - hostLocation[1];
            RectF rect = new RectF(left, top, left + child.getWidth(), top + child.getHeight());
            boolean isItem = child instanceof ItemView;
            if (isItem) {
                canvas.drawRect(rect, fill);
                stroke.setPathEffect(depth == 0 ? null : new android.graphics.DashPathEffect(new float[]{8 * density, 5 * density}, 0));
                canvas.drawRect(rect, stroke);
                ViewBean bean = ((ItemView) child).getBean();
                if (bean != null) {
                    String name = ViewBean.getViewTypeName(bean.type) + (bean.id == null || bean.id.isEmpty() ? "" : "  @" + bean.id);
                    canvas.save();
                    canvas.clipRect(rect);
                    canvas.drawText(name, rect.left + 4 * density, rect.top + 12 * density, label);
                    canvas.restore();
                }
            }
            if (child instanceof ViewGroup group) draw(canvas, group, isItem ? depth + 1 : depth);
        }
    }
}
