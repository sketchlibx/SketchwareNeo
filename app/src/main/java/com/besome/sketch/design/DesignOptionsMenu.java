package com.besome.sketch.design;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.PopupWindow;
import android.widget.TextView;

import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;

public class DesignOptionsMenu extends PopupWindow {

    private static final int[][] ROWS = {
            {1, R.id.row_build_settings},
            {99, R.id.row_advanced_settings},
            {2, R.id.row_clean},
            {3, R.id.row_last_error},
            {5, R.id.row_source},
            {9, R.id.row_custom_java},
            {4, R.id.row_install},
            {6, R.id.row_signatures},
            {7, R.id.row_xml},
            {8, R.id.row_history},
            {10, R.id.row_git},
            {11, R.id.row_wireless}
    };

    private final Menu menu;
    private boolean closing;

    public DesignOptionsMenu(Context context, Menu menu) {
        super(context);
        this.menu = menu;
        setContentView(LayoutInflater.from(context).inflate(R.layout.design_options_menu, null));
        setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        setFocusable(true);
        setOutsideTouchable(true);
        setAnimationStyle(0);
    }

    public void show(View anchor) {
        View content = getContentView();
        for (int[] row : ROWS) {
            MenuItem item = menu.findItem(row[0]);
            TextView view = content.findViewById(row[1]);
            view.setVisibility(item.isVisible() ? View.VISIBLE : View.GONE);
            view.setText(item.getTitle());
            view.setOnClickListener(v -> {
                dismiss();
                menu.performIdentifierAction(row[0], 0);
            });
        }

        int[] location = new int[2];
        anchor.getLocationInWindow(location);
        int width = SketchwareUtil.dpToPx(248);
        int margin = SketchwareUtil.dpToPx(8);
        int available = location[1] - SketchwareUtil.dpToPx(40);

        content.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int height = Math.min(content.getMeasuredHeight(), available);

        setWidth(width);
        setHeight(height);
        closing = false;

        content.setAlpha(0f);
        content.setScaleX(0.85f);
        content.setScaleY(0.85f);
        content.setPivotX(width);
        content.setPivotY(height);

        int order = 0;
        for (int[] row : ROWS) {
            View view = content.findViewById(row[1]);
            if (view.getVisibility() != View.VISIBLE) continue;
            view.setAlpha(0f);
            view.setTranslationY(SketchwareUtil.dpToPx(8));
            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(40L + order++ * 16L)
                    .setDuration(180L)
                    .start();
        }

        showAtLocation(anchor, Gravity.NO_GRAVITY,
                Math.max(margin, location[0] + anchor.getWidth() - width),
                Math.max(margin, location[1] - height - margin));

        content.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(220L)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(null)
                .start();
    }

    @Override
    public void dismiss() {
        if (closing || !isShowing()) return;
        closing = true;
        getContentView().animate()
                .alpha(0f)
                .scaleX(0.85f)
                .scaleY(0.85f)
                .setDuration(160L)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(DesignOptionsMenu.super::dismiss)
                .start();
    }

    public void dismissNow() {
        getContentView().animate().cancel();
        super.dismiss();
    }
}
