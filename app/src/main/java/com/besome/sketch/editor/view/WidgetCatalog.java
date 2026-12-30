package com.besome.sketch.editor.view;

import android.content.Context;
import java.util.Set;
import java.util.HashSet;
import java.util.Collections;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.besome.sketch.lib.base.BaseWidget;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public class WidgetCatalog extends LinearLayout {

    private static final int COLUMNS = 4;

    private final List<Entry> entries = new ArrayList<>();
    private final Set<String> pinned;
    private final SharedPreferences preferences;
    private boolean highlightFirst;
    private String query = "";

    public WidgetCatalog(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        preferences = context.getSharedPreferences("view_canvas", Context.MODE_PRIVATE);
        pinned = new HashSet<>(preferences.getStringSet("pinned_widgets", Collections.emptySet()));
    }

    public void togglePin(View widget) {
        if (!(widget instanceof BaseWidget tile)) return;
        String name = tile.getWidgetName();
        boolean added = pinned.add(name);
        if (!added) pinned.remove(name);
        preferences.edit().putStringSet("pinned_widgets", new HashSet<>(pinned)).apply();
        SketchwareUtil.toast(added ? name + " pinned" : name + " unpinned");
        render();
    }

    public void setHighlightFirst(boolean highlight) {
        highlightFirst = highlight;
        render();
    }

    public void adopt(View widget, View pinnedCopy, boolean layout) {
        if (widget.getParent() instanceof ViewGroup parent) parent.removeView(widget);
        if (widget instanceof BaseWidget tile) style(tile);
        if (pinnedCopy.getParent() instanceof ViewGroup copyParent) copyParent.removeView(pinnedCopy);
        if (pinnedCopy instanceof BaseWidget tile) style(tile);
        entries.add(new Entry(widget, pinnedCopy, null, layout));
    }

    public void addTitle(String title, boolean layout) {
        entries.add(new Entry(null, null, title, layout));
    }

    public void clear(boolean layout) {
        entries.removeIf(entry -> entry.layout == layout);
        render();
    }

    public void filter(String query) {
        this.query = query.trim().toLowerCase(Locale.ROOT);
        render();
    }

    private void style(BaseWidget tile) {
        tile.setOrientation(VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackgroundResource(R.drawable.bg_widget_tile);
        int padding = SketchwareUtil.dpToPx(4);
        tile.setPadding(padding, padding, padding, padding);
        for (int i = 0; i < tile.getChildCount(); i++) {
            View child = tile.getChildAt(i);
            if (child instanceof ImageView image) {
                LayoutParams params = new LayoutParams(SketchwareUtil.dpToPx(24), SketchwareUtil.dpToPx(24));
                params.gravity = Gravity.CENTER_HORIZONTAL;
                image.setLayoutParams(params);
                image.clearColorFilter();
                image.setImageTintList(null);
            } else if (child instanceof TextView text) {
                LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                params.topMargin = SketchwareUtil.dpToPx(6);
                text.setLayoutParams(params);
                text.setGravity(Gravity.CENTER);
                text.setMaxLines(2);
                text.setTextSize(10);
                text.setTextColor(ThemeUtils.getColor(getContext(), R.attr.colorOnSurface));
            }
        }
    }

    private void render() {
        for (int i = 0; i < getChildCount(); i++) {
            if (getChildAt(i) instanceof GridLayout grid) grid.removeAllViews();
        }
        removeAllViews();

        GridLayout pinnedGrid = null;
        for (Entry entry : entries) {
            if (entry.view == null || !isPinned(entry.copy) || !matches(entry.copy)) continue;
            if (pinnedGrid == null) pinnedGrid = addGrid("Pinned");
            addTile(pinnedGrid, entry.copy);
        }

        View first = null;
        for (boolean layout : new boolean[]{true, false}) {
            String title = layout ? "Layouts" : "Widgets";
            GridLayout grid = null;
            for (Entry entry : entries) {
                if (entry.layout != layout) continue;
                if (entry.view == null) {
                    title = entry.title;
                    grid = null;
                    continue;
                }
                entry.view.setForeground(null);
                if (!matches(entry.view)) continue;
                if (grid == null) grid = addGrid(title);
                addTile(grid, entry.view);
                if (first == null) first = entry.view;
            }
        }

        if (highlightFirst && first != null) {
            GradientDrawable ring = new GradientDrawable();
            ring.setCornerRadius(SketchwareUtil.dpToPx(16));
            ring.setStroke(SketchwareUtil.dpToPx(3), ThemeUtils.getColor(getContext(), R.attr.colorPrimary));
            first.setForeground(ring);
        }
    }

    private boolean isPinned(View view) {
        return view instanceof BaseWidget tile && pinned.contains(tile.getWidgetName());
    }

    private GridLayout addGrid(String title) {
        addHeader(title);
        GridLayout grid = new GridLayout(getContext());
        grid.setColumnCount(COLUMNS);
        addView(grid, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return grid;
    }

    private void addTile(GridLayout grid, View view) {
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        params.width = 0;
        params.height = SketchwareUtil.dpToPx(72);
        int margin = SketchwareUtil.dpToPx(3);
        params.setMargins(margin, margin, margin, margin);
        grid.addView(view, params);
    }

    private boolean matches(View view) {
        return query.isEmpty() || view instanceof BaseWidget widget
                && widget.getWidgetName().toLowerCase(Locale.ROOT).contains(query);
    }

    private void addHeader(String title) {
        TextView header = new TextView(getContext());
        header.setText(title);
        header.setTextSize(12);
        header.setTextColor(ThemeUtils.getColor(getContext(), R.attr.colorPrimary));
        header.setPadding(SketchwareUtil.dpToPx(4), SketchwareUtil.dpToPx(10), 0, SketchwareUtil.dpToPx(4));
        addView(header);
    }

    private record Entry(View view, View copy, String title, boolean layout) {
    }
}
