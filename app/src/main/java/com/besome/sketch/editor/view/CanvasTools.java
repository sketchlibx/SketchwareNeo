package com.besome.sketch.editor.view;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import android.util.DisplayMetrics;
import android.view.ViewParent;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;

import com.besome.sketch.editor.view.palette.PaletteWidget;
import com.google.android.material.bottomsheet.BottomSheetDialog;


import pro.sketchware.R;
import pro.sketchware.databinding.SheetCanvasSettingsBinding;
import pro.sketchware.databinding.ViewCanvasToolsBinding;

public class CanvasTools {

    public static final int THEME_APP = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    public interface Host {
        void onCanvasStyleChanged();

        void rotateDevice();

        String getProjectId();

        String getLayoutName();

        void onSheetVisibilityChanged(boolean visible);

        void selectDevice(int widthDp, int heightDp);

        int getDeviceWidth();

        int getDeviceHeight();

        boolean isFrameEnabled();

        void setFrameEnabled(boolean enabled);
    }

    private final Context context;
    private final Host host;
    private final ViewCanvasToolsBinding binding;
    private final SharedPreferences preferences;
    private final BottomSheetBehavior<View> behavior;

    public CanvasTools(Context context, ViewCanvasToolsBinding binding, Host host) {
        this.context = context;
        this.binding = binding;
        this.host = host;
        preferences = context.getSharedPreferences("view_canvas", Context.MODE_PRIVATE);

        binding.sheetClose.setOnClickListener(v -> closeSheet());
        behavior = BottomSheetBehavior.from((View) binding.widgetSheet);
        behavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View sheet, int state) {
                if (state == BottomSheetBehavior.STATE_HIDDEN) {
                    hideKeyboard();
                    binding.getRoot().setVisibility(View.GONE);
                    host.onSheetVisibilityChanged(false);
                }
            }

            @Override
            public void onSlide(@NonNull View sheet, float offset) {
            }
        });
        binding.pinTipOk.setOnClickListener(v -> {
            preferences.edit().putBoolean("pin_tip_seen", true).apply();
            binding.pinTip.setVisibility(View.GONE);
            binding.catalog.setHighlightFirst(false);
        });
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    public PaletteWidget getSheetPalette() {
        return binding.sheetPalette;
    }

    public WidgetCatalog getCatalog() {
        return binding.catalog;
    }

    public int getFrameStyle() {
        return preferences.getInt("frame_style", 0);
    }

    public int getCanvasTheme() {
        return preferences.getInt("canvas_theme", THEME_APP);
    }

    public boolean isDotGridEnabled() {
        return preferences.getBoolean("dot_grid", true);
    }

    public boolean isSheetShowing() {
        return binding.getRoot().getVisibility() == View.VISIBLE
                && binding.widgetSheet.getVisibility() == View.VISIBLE;
    }

    public boolean isSheetItem(View view) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            if (parent == binding.widgetSheet) return true;
            parent = parent.getParent();
        }
        return false;
    }

    public void onDragStarted(View dragged) {
        hideKeyboard();
        dragged.getParent().requestDisallowInterceptTouchEvent(true);
        binding.widgetSheet.setVisibility(View.INVISIBLE);
    }

    public void onDragFinished(boolean placed) {
        if (binding.widgetSheet.getVisibility() != View.INVISIBLE) return;
        binding.widgetSheet.setVisibility(View.VISIBLE);
        if (placed) closeSheet();
    }

    public void showSheet() {
        binding.getRoot().setVisibility(View.VISIBLE);
        binding.widgetSheet.setVisibility(View.VISIBLE);
        applyFilter();
        boolean firstTime = !preferences.getBoolean("pin_tip_seen", false);
        binding.pinTip.setVisibility(firstTime ? View.VISIBLE : View.GONE);
        binding.catalog.setHighlightFirst(firstTime);
        binding.catalogScroll.scrollTo(0, 0);
        behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        host.onSheetVisibilityChanged(true);
    }

    public boolean dismissSheet() {
        if (!isSheetShowing()) return false;
        closeSheet();
        return true;
    }

    private void closeSheet() {
        hideKeyboard();
        behavior.setState(BottomSheetBehavior.STATE_HIDDEN);
    }

    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        manager.hideSoftInputFromWindow(binding.search.getWindowToken(), 0);
        binding.search.clearFocus();
    }

    private void applyFilter() {
        binding.catalog.filter(String.valueOf(binding.search.getText()));
    }

    public void showSettings() {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        SheetCanvasSettingsBinding sheet = SheetCanvasSettingsBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(sheet.getRoot());
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);

        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int thisWidth = Math.max(240, Math.round(metrics.widthPixels / metrics.density));
        int thisHeight = Math.max(400, Math.round(metrics.heightPixels / metrics.density));
        int[] deviceIds = {R.id.device_this, R.id.device_small, R.id.device_pixel, R.id.device_galaxy,
                R.id.device_foldable, R.id.device_tablet};
        int[][] sizes = {{thisWidth, thisHeight}, {360, 640}, {412, 915}, {384, 854}, {673, 841}, {800, 1280}};
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i][0] == host.getDeviceWidth() && sizes[i][1] == host.getDeviceHeight()) {
                sheet.devices.check(deviceIds[i]);
                break;
            }
        }
        sheet.devices.setOnCheckedStateChangeListener((group, ids) -> {
            int index = indexOf(deviceIds, group.getCheckedChipId());
            host.selectDevice(sizes[index][0], sizes[index][1]);
        });

        int[] frames = {R.id.frame_classic, R.id.frame_modern, R.id.frame_tablet, R.id.frame_notch,
                R.id.frame_island, R.id.frame_none};
        sheet.frames.check(host.isFrameEnabled()
                ? frames[Math.max(0, Math.min(DeviceFrameDrawable.ISLAND, getFrameStyle()))] : R.id.frame_none);
        sheet.frames.setOnCheckedStateChangeListener((group, ids) -> {
            int id = group.getCheckedChipId();
            boolean framed = id != R.id.frame_none;
            if (framed) preferences.edit().putInt("frame_style", indexOf(frames, id)).apply();
            host.setFrameEnabled(framed);
        });

        int[] themes = {R.id.theme_app, R.id.theme_light, R.id.theme_dark};
        sheet.themes.check(themes[Math.max(0, Math.min(themes.length - 1, getCanvasTheme()))]);
        sheet.themes.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) save("canvas_theme", indexOf(themes, id));
        });
        sheet.dotGrid.setChecked(isDotGridEnabled());
        sheet.dotGrid.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean("dot_grid", checked).apply();
            host.onCanvasStyleChanged();
        });
        sheet.rotate.setOnClickListener(v -> host.rotateDevice());
        dialog.show();
    }

    private int indexOf(int[] ids, int id) {
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] == id) return i;
        }
        return 0;
    }

    private void save(String key, int value) {
        preferences.edit().putInt(key, value).apply();
        host.onCanvasStyleChanged();
    }
}
