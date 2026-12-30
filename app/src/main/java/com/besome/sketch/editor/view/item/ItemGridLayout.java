package com.besome.sketch.editor.view.item;

import android.content.Context;
import android.view.View;

import com.besome.sketch.editor.view.ItemView;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ItemGridLayout extends ItemLinearLayout {

    private static final Pattern COLUMNS = Pattern.compile("android:columnCount\\s*=\\s*\"(\\d+)\"");
    private static final Pattern SPAN = Pattern.compile("android:layout_columnSpan\\s*=\\s*\"(\\d+)\"");

    public ItemGridLayout(Context context) {
        super(context);
    }

    private int read(Pattern pattern, String inject, int fallback) {
        if (inject == null) return fallback;
        Matcher matcher = pattern.matcher(inject);
        return matcher.find() ? Math.max(1, Math.min(20, Integer.parseInt(matcher.group(1)))) : fallback;
    }

    private int columnCount() {
        return read(COLUMNS, getBean() == null ? null : getBean().inject, 2);
    }

    private int spanOf(View child, int columns) {
        if (!(child instanceof ItemView item) || item.getBean() == null) return 1;
        return Math.min(columns, read(SPAN, item.getBean().inject, 1));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int columns = columnCount();
        int cell = Math.max(0, width - getPaddingLeft() - getPaddingRight()) / columns;
        int column = 0;
        int rowHeight = 0;
        int height = getPaddingTop() + getPaddingBottom();

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams params = (LayoutParams) child.getLayoutParams();
            int span = spanOf(child, columns);
            if (column + span > columns) {
                height += rowHeight;
                rowHeight = 0;
                column = 0;
            }
            int available = Math.max(0, cell * span - params.leftMargin - params.rightMargin);
            int childWidth;
            if (params.width == LayoutParams.MATCH_PARENT || (params.width == 0 && params.weight > 0)) {
                childWidth = MeasureSpec.makeMeasureSpec(available, MeasureSpec.EXACTLY);
            } else if (params.width == LayoutParams.WRAP_CONTENT) {
                childWidth = MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST);
            } else {
                childWidth = MeasureSpec.makeMeasureSpec(params.width, MeasureSpec.EXACTLY);
            }
            child.measure(childWidth, params.height >= 0
                    ? MeasureSpec.makeMeasureSpec(params.height, MeasureSpec.EXACTLY)
                    : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            rowHeight = Math.max(rowHeight, child.getMeasuredHeight() + params.topMargin + params.bottomMargin);
            column += span;
        }
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(Math.max(height + rowHeight, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int columns = columnCount();
        int cell = Math.max(0, right - left - getPaddingLeft() - getPaddingRight()) / columns;
        int column = 0;
        int rowTop = getPaddingTop();
        int rowHeight = 0;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams params = (LayoutParams) child.getLayoutParams();
            int span = spanOf(child, columns);
            if (column + span > columns) {
                rowTop += rowHeight;
                rowHeight = 0;
                column = 0;
            }
            int childLeft = getPaddingLeft() + column * cell + params.leftMargin;
            int childTop = rowTop + params.topMargin;
            child.layout(childLeft, childTop, childLeft + child.getMeasuredWidth(),
                    childTop + child.getMeasuredHeight());
            rowHeight = Math.max(rowHeight, child.getMeasuredHeight() + params.topMargin + params.bottomMargin);
            column += span;
        }
    }
}
