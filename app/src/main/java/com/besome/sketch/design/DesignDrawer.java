package com.besome.sketch.design;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.divider.MaterialDivider;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.MaterialShapeUtils;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.List;

import mod.hey.studios.util.Helper;
import neo.sketchware.plugin.NeoDrawerEntry;
import neo.sketchware.plugin.PluginManager;
import pro.sketchware.R;
import pro.sketchware.databinding.DesignDrawerItemBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.UI;

public class DesignDrawer extends LinearLayout {
    private static final String TAG = "DesignDrawer";
    private static final int MAX_PLUGIN_DRAWER_ENTRIES = 30;

    private final SparseArray<NeoDrawerEntry> pluginActions = new SparseArray<>();
    private LinearLayout pluginItemsContainer;

    @SuppressLint("NonConstantResourceId")
    private final View.OnClickListener drawerItemClickListener = v -> {
        Activity activity = (Activity) getContext();
        if (!(activity instanceof DesignActivity designActivity)) return;
        int id = v.getId();

        if (id == R.id.item_library_manager) {
            designActivity.toLibraryManager();
        } else if (id == R.id.item_view_manager) {
            designActivity.toViewManager();
        } else if (id == R.id.item_image_manager) {
            designActivity.toImageManager();
        } else if (id == R.id.item_sound_manager) {
            designActivity.toSoundManager();
        } else if (id == R.id.item_font_manager) {
            designActivity.toFontManager();
        } else if (id == R.id.item_lottie_manager) {
            designActivity.toLottieManager();
        } else if (id == R.id.item_java_manager) {
            designActivity.toJavaManager();
        } else if (id == R.id.item_cpp_manager) {
            designActivity.toCppManager();
        } else if (id == R.id.item_resource_manager) {
            designActivity.toResourceManager();
        } else if (id == R.id.item_resource_editor) {
            designActivity.toResourceEditor();
        } else if (id == R.id.item_assets_manager) {
            designActivity.toAssetManager();
        } else if (id == R.id.item_permission_manager) {
            designActivity.toPermissionManager();
        } else if (id == R.id.item_appcompat_manager) {
            designActivity.toAppCompatInjectionManager();
        } else if (id == R.id.item_manifest_manager) {
            designActivity.toAndroidManifestManager();
        } else if (id == R.id.item_gradle_manager) {
            Intent intent = new Intent(designActivity, pro.sketchware.activities.editor.gradle.ManageGradleActivity.class);
            intent.putExtra("sc_id", DesignActivity.sc_id);
            designActivity.startActivity(intent);
        } else if (id == R.id.item_used_custom_blocks) {
            designActivity.toCustomBlocksViewer();
        } else if (id == R.id.item_code_shrinking_manager) {
            designActivity.toProguardManager();
        } else if (id == R.id.item_stringfog_manager) {
            designActivity.toProguardManager();
        } else if (id == R.id.item_show_src) {
            designActivity.toSourceCodeViewer();
        } else if (id == R.id.item_xml_command_manager) {
            designActivity.toXMLCommandManager();
        } else if (id == R.id.item_logcat_reader) {
            designActivity.toLogReader();
        } else if (id == R.id.item_collection_manager) {
            designActivity.toCollectionManager();
        } else {
            NeoDrawerEntry pluginEntry = pluginActions.get(id);
            if (pluginEntry == null || pluginEntry.onClick() == null) {
                Log.w(TAG, "Ignoring a drawer item with no registered action: " + id);
                return;
            }
            try {
                designActivity.closeDesignDrawer();
                pluginEntry.onClick().onClick(designActivity);
            } catch (Throwable error) {
                Log.e(TAG, "Plugin drawer action failed: " + safeTitle(pluginEntry.title()), error);
                Toast.makeText(designActivity, "This plugin could not open its tool. Check Plugin Diagnostics.", Toast.LENGTH_LONG).show();
            }
        }
    };

    public DesignDrawer(Context context) {
        this(context, null);
    }

    @SuppressLint("NonConstantResourceId")
    public DesignDrawer(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        setFocusable(true);
        setClickable(true);

        ShapeAppearanceModel shape = ShapeAppearanceModel.builder()
                .setTopLeftCornerSize(SketchwareUtil.getDip(24))
                .setBottomLeftCornerSize(SketchwareUtil.getDip(24))
                .build();

        MaterialShapeDrawable background = new MaterialShapeDrawable(shape);
        background.setFillColor(ColorStateList.valueOf(ThemeUtils.getColor(context, R.attr.colorSurfaceContainerLow)));
        background.initializeElevationOverlay(context);
        setBackground(background);
        setElevation(3f);
        setPadding(0, 0, 0, SketchwareUtil.dpToPx(4));

        ScrollView scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        scrollView.setScrollBarStyle(SCROLLBARS_OUTSIDE_OVERLAY);
        addView(scrollView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1.0f));

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(VERTICAL);
        content.setPadding(0, 0, 0, SketchwareUtil.dpToPx(8));
        scrollView.addView(content, new ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        UI.addSystemWindowInsetToPadding(scrollView, false, true, false, false);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            int bottomInset = insets.getSystemWindowInsetBottom();
            int rightInset = insets.getSystemWindowInsetRight();
            if (bottomInset > SketchwareUtil.dpToPx(150)) bottomInset = 0;
            v.setPadding(0, 0, rightInset, bottomInset + SketchwareUtil.dpToPx(4));
            return insets;
        });

        addDrawerSubheaderItem(R.string.design_drawer_menu_title, content);
        addDrawerItem(R.id.item_library_manager, R.drawable.ic_mtrl_category, R.string.design_drawer_menu_title_library, R.string.design_drawer_menu_description_library, content);
        addDrawerItem(R.id.item_view_manager, R.drawable.ic_mtrl_devices, R.string.design_drawer_menu_title_view, R.string.design_drawer_menu_description_view, content);
        addDrawerItem(R.id.item_image_manager, R.drawable.ic_mtrl_image, R.string.design_drawer_menu_title_image, R.string.design_drawer_menu_description_image, content);
        addDrawerItem(R.id.item_sound_manager, R.drawable.ic_mtrl_music, R.string.design_drawer_menu_title_sound, R.string.design_drawer_menu_description_sound, content);
        addDrawerItem(R.id.item_font_manager, R.drawable.ic_mtrl_font, R.string.design_drawer_menu_title_font, R.string.design_drawer_menu_description_font, content);
        addDrawerItem(R.id.item_lottie_manager, R.drawable.ic_mtrl_animation, R.string.design_drawer_menu_title_lottie, R.string.design_drawer_menu_description_lottie, content);
        addDrawerItem(R.id.item_java_manager, R.drawable.ic_mtrl_java, R.string.text_title_menu_java, R.string.text_subtitle_menu_java, content);
        addDrawerItem(R.id.item_cpp_manager, R.drawable.ic_mtrl_cpp, R.string.text_title_menu_cpp, R.string.text_subtitle_menu_cpp, content);
        addDrawerItem(R.id.item_resource_manager, R.drawable.ic_mtrl_folder, R.string.text_title_menu_resource, R.string.text_subtitle_menu_resource, content);
        addDrawerItem(R.id.item_resource_editor, R.drawable.ic_mtrl_folder_code, R.string.text_title_menu_resource_editor, R.string.text_subtitle_menu_resource_editor, content);
        addDrawerItem(R.id.item_assets_manager, R.drawable.ic_mtrl_file_present, R.string.text_title_menu_assets, R.string.text_subtitle_menu_assets, content);
        addDrawerItem(R.id.item_permission_manager, R.drawable.ic_mtrl_shield_check, R.string.text_title_menu_permission, R.string.text_subtitle_menu_permission, content);
        addDrawerItem(R.id.item_appcompat_manager, R.drawable.ic_mtrl_inject, R.string.design_drawer_menu_injection, R.string.design_drawer_menu_injection_subtitle, content);
        addDrawerItem(R.id.item_manifest_manager, R.drawable.ic_mtrl_deployed_code, R.string.design_drawer_menu_androidmanifest, R.string.design_drawer_menu_androidmanifest_subtitle, content);
        addDrawerItem(R.id.item_gradle_manager, R.drawable.ic_mtrl_settings_applications, R.string.design_drawer_menu_gradle, R.string.design_drawer_menu_gradle_subtitle, content);
        addDrawerItem(R.id.item_used_custom_blocks, R.drawable.ic_mtrl_block, R.string.design_drawer_menu_customblocks, R.string.design_drawer_menu_customblocks_subtitle, content);
        addDrawerItem(R.id.item_code_shrinking_manager, R.drawable.ic_mtrl_shield_lock, R.string.design_drawer_menu_proguard, R.string.design_drawer_menu_proguard_subtitle, content);
        addDrawerItem(R.id.item_show_src, R.drawable.ic_mtrl_frame_source, R.string.design_drawer_menu_title_source_code, R.string.design_drawer_menu_description_source_code, content);
        addDrawerItem(R.id.item_xml_command_manager, R.drawable.ic_mtrl_code, R.string.design_drawer_menu_title_xml_command, R.string.design_drawer_menu_description_xml_command, content);
        addDrawerItem(R.id.item_logcat_reader, R.drawable.ic_mtrl_article, R.string.design_drawer_menu_title_logcat_reader, R.string.design_drawer_menu_subtitle_logcat_reader, content);

        pluginItemsContainer = new LinearLayout(getContext());
        pluginItemsContainer.setOrientation(VERTICAL);
        content.addView(pluginItemsContainer, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        refreshPluginEntries();

        addDrawerDivider(this);
        addDrawerItem(R.id.item_collection_manager, R.drawable.ic_mtrl_bookmark, R.string.design_drawer_menu_title_collection, R.string.design_drawer_menu_description_collection, this);
    }

    /** Refreshes installed plugin actions whenever the project tools drawer is opened. */
    public void refreshPluginEntries() {
        if (pluginItemsContainer == null) return;
        pluginItemsContainer.removeAllViews();
        pluginActions.clear();

        List<NeoDrawerEntry> entries;
        try {
            entries = PluginManager.getDrawerEntries();
        } catch (Throwable error) {
            Log.e(TAG, "Unable to read plugin drawer entries", error);
            pluginItemsContainer.setVisibility(GONE);
            return;
        }
        if (entries == null || entries.isEmpty()) {
            pluginItemsContainer.setVisibility(GONE);
            return;
        }

        pluginItemsContainer.setVisibility(VISIBLE);
        addDrawerSubheaderItem("Plugins", pluginItemsContainer, true);
        int added = 0;
        for (NeoDrawerEntry entry : entries) {
            if (entry == null || entry.onClick() == null) continue;
            String title = safeTitle(entry.title());
            if (title.isEmpty()) continue;
            if (added >= MAX_PLUGIN_DRAWER_ENTRIES) break;

            String description = safeDescription(entry.description());
            int viewId = View.generateViewId();
            int icon = entry.iconResId() > 0 ? entry.iconResId() : android.R.drawable.ic_menu_info_details;
            DrawerItem item = new DrawerItem(getContext());
            try {
                item.setContent(icon, title, description);
            } catch (Throwable invalidIcon) {
                item.setContent(android.R.drawable.ic_menu_info_details, title, description);
            }
            item.setOnClickListener(viewId, drawerItemClickListener);
            pluginItemsContainer.addView(item, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            pluginActions.put(viewId, entry);
            added++;
        }

        if (added == 0) {
            pluginItemsContainer.setVisibility(GONE);
            pluginItemsContainer.removeAllViews();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        MaterialShapeUtils.setParentAbsoluteElevation(this);
    }

    @Override
    public void setElevation(float elevation) {
        super.setElevation(elevation);
        MaterialShapeUtils.setElevation(this, elevation);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int maxWidth = SketchwareUtil.dpToPx(300);
        switch (MeasureSpec.getMode(widthSpec)) {
            case MeasureSpec.EXACTLY:
                break;
            case MeasureSpec.AT_MOST:
                widthSpec = MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(widthSpec), maxWidth), MeasureSpec.EXACTLY);
                break;
            case MeasureSpec.UNSPECIFIED:
                widthSpec = MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.EXACTLY);
                break;
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    private void addDrawerItem(int id, int iconResId, Object title, Object description, ViewGroup view) {
        DrawerItem drawerItem = new DrawerItem(getContext());
        String titleStr = (title instanceof Integer) ? Helper.getResString(drawerItem, (Integer) title) : (String) title;
        String descStr = (description instanceof Integer) ? Helper.getResString(drawerItem, (Integer) description) : (String) description;
        drawerItem.setContent(iconResId, titleStr, descStr);
        drawerItem.setOnClickListener(id, drawerItemClickListener);
        view.addView(drawerItem, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private void addDrawerSubheaderItem(@StringRes int subheaderResId, ViewGroup view) {
        addDrawerSubheaderItem(getContext().getString(subheaderResId), view, false);
    }

    private void addDrawerSubheaderItem(String text, ViewGroup view, boolean compact) {
        TextView subheader = new TextView(getContext());
        subheader.setEllipsize(TextUtils.TruncateAt.END);
        subheader.setGravity(Gravity.CENTER_VERTICAL);
        subheader.setText(text);

        TypedValue typedValue = new TypedValue();
        getContext().getTheme().resolveAttribute(R.attr.textAppearanceLabelLarge, typedValue, true);
        subheader.setTextAppearance(getContext(), typedValue.resourceId);
        subheader.setTextColor(ThemeUtils.getColor(getContext(), R.attr.colorPrimary));

        LayoutParams textLp = new LayoutParams(LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.topMargin = SketchwareUtil.dpToPx(compact ? 12 : 16);
        textLp.bottomMargin = SketchwareUtil.dpToPx(compact ? 6 : 8);
        textLp.setMarginStart(SketchwareUtil.dpToPx(20));
        subheader.setLayoutParams(textLp);
        view.addView(subheader, 0);
    }

    private void addDrawerDivider(ViewGroup view) {
        MaterialDivider divider = new MaterialDivider(getContext());
        divider.setDividerInsetEnd(SketchwareUtil.dpToPx(20));
        divider.setDividerInsetStart(SketchwareUtil.dpToPx(20));
        LayoutParams dividerLp = new LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dividerLp.topMargin = SketchwareUtil.dpToPx(8);
        dividerLp.bottomMargin = SketchwareUtil.dpToPx(8);
        divider.setLayoutParams(dividerLp);
        view.addView(divider);
    }

    private String safeTitle(String value) {
        if (value == null) return "";
        String title = value.trim();
        if (title.length() > 80) title = title.substring(0, 80);
        return title;
    }

    private String safeDescription(String value) {
        if (value == null) return "";
        String description = value.trim();
        if (description.length() > 140) description = description.substring(0, 140);
        return description;
    }

    private static class DrawerItem extends LinearLayout {
        private final DesignDrawerItemBinding binding;

        public DrawerItem(Context context) {
            this(context, null);
        }

        public DrawerItem(Context context, AttributeSet attrs) {
            super(context, attrs);
            LayoutInflater inflater = LayoutInflater.from(context);
            binding = DesignDrawerItemBinding.inflate(inflater, this, true);
        }

        public void setContent(int iconResId, String rootTitleText, String subTitleText) {
            binding.imgIcon.setImageResource(iconResId);
            binding.tvRootTitle.setText(rootTitleText);
            binding.tvSubTitle.setText(subTitleText);
        }

        public void setOnClickListener(int id, OnClickListener listener) {
            binding.getRoot().setId(id);
            binding.getRoot().setOnClickListener(listener);
        }
    }
}
