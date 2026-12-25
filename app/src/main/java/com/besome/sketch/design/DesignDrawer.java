package com.besome.sketch.design;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.transition.TransitionManager;

import com.google.android.material.divider.MaterialDivider;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.MaterialShapeUtils;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.google.android.material.transition.MaterialSharedAxis;

import java.util.List;
import java.util.Locale;

import mod.hey.studios.util.Helper;
import neo.sketchware.plugin.NeoDrawerEntry;
import neo.sketchware.plugin.PluginManager;
import neo.sketchware.plugin.ui.InstalledPluginsActivity;
import neo.sketchware.plugin.ui.PluginDetailsActivity;
import pro.sketchware.R;
import pro.sketchware.activities.editor.gradle.ManageGradleActivity;
import pro.sketchware.databinding.DesignDrawerItemBinding;
import pro.sketchware.databinding.DesignDrawerRailItemBinding;
import pro.sketchware.databinding.DesignDrawerSearchBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.UI;

public class DesignDrawer extends LinearLayout {
    private static final String TAG = "DesignDrawer";
    private static final int MAX_PLUGIN_DRAWER_ENTRIES = 30;

    private static final int SECTION_ALL = 0;
    private static final int SECTION_DESIGN = 1;
    private static final int SECTION_CODE = 2;
    private static final int SECTION_FILES = 3;
    private static final int SECTION_BUILD = 4;
    private static final int SECTION_PLUGINS = 5;
    private static final int[] SECTION_ICONS = {
            R.drawable.ic_mtrl_category, R.drawable.ic_mtrl_devices, R.drawable.ic_mtrl_code,
            R.drawable.ic_mtrl_folder, R.drawable.ic_mtrl_build_tools, R.drawable.ic_mtrl_plugin
    };
    private static final String[] SECTION_TITLES = {
            "All", "Design", "Code", "Files", "Build", "Plugins"
    };
    private static final Entry[] ENTRIES = {
            new Entry(SECTION_DESIGN, R.id.item_view_manager, R.drawable.ic_mtrl_devices,
                    R.string.design_drawer_menu_title_view, R.string.design_drawer_menu_description_view),
            new Entry(SECTION_DESIGN, R.id.item_appcompat_manager, R.drawable.ic_mtrl_inject,
                    R.string.design_drawer_menu_injection, R.string.design_drawer_menu_injection_subtitle),
            new Entry(SECTION_DESIGN, R.id.item_image_manager, R.drawable.ic_mtrl_image,
                    R.string.design_drawer_menu_title_image, R.string.design_drawer_menu_description_image),
            new Entry(SECTION_DESIGN, R.id.item_sound_manager, R.drawable.ic_mtrl_music,
                    R.string.design_drawer_menu_title_sound, R.string.design_drawer_menu_description_sound),
            new Entry(SECTION_DESIGN, R.id.item_font_manager, R.drawable.ic_mtrl_font,
                    R.string.design_drawer_menu_title_font, R.string.design_drawer_menu_description_font),
            new Entry(SECTION_DESIGN, R.id.item_lottie_manager, R.drawable.ic_mtrl_animation,
                    R.string.design_drawer_menu_title_lottie, R.string.design_drawer_menu_description_lottie),
            new Entry(SECTION_CODE, R.id.item_neo_ide, R.drawable.ic_mtrl_code,
                    R.string.design_drawer_menu_title_neo_ide,
                    R.string.design_drawer_menu_neo_ide_subtitle),
            new Entry(SECTION_CODE, R.id.item_java_manager, R.drawable.ic_mtrl_java,
                    R.string.text_title_menu_java, R.string.text_subtitle_menu_java),
            new Entry(SECTION_CODE, R.id.item_cpp_manager, R.drawable.ic_mtrl_cpp,
                    R.string.text_title_menu_cpp, R.string.text_subtitle_menu_cpp),
            new Entry(SECTION_CODE, R.id.item_show_src, R.drawable.ic_mtrl_frame_source,
                    R.string.design_drawer_menu_title_source_code, R.string.design_drawer_menu_description_source_code),
            new Entry(SECTION_CODE, R.id.item_xml_command_manager, R.drawable.ic_mtrl_code,
                    R.string.design_drawer_menu_title_xml_command, R.string.design_drawer_menu_description_xml_command),
            new Entry(SECTION_CODE, R.id.item_used_custom_blocks, R.drawable.ic_mtrl_block,
                    R.string.design_drawer_menu_customblocks, R.string.design_drawer_menu_customblocks_subtitle),
            new Entry(SECTION_FILES, R.id.item_resource_manager, R.drawable.ic_mtrl_folder,
                    R.string.text_title_menu_resource, R.string.text_subtitle_menu_resource),
            new Entry(SECTION_FILES, R.id.item_resource_editor, R.drawable.ic_mtrl_folder_code,
                    R.string.text_title_menu_resource_editor, R.string.text_subtitle_menu_resource_editor),
            new Entry(SECTION_FILES, R.id.item_assets_manager, R.drawable.ic_mtrl_file_present,
                    R.string.text_title_menu_assets, R.string.text_subtitle_menu_assets),
            new Entry(SECTION_FILES, R.id.item_collection_manager, R.drawable.ic_mtrl_bookmark,
                    R.string.design_drawer_menu_title_collection, R.string.design_drawer_menu_description_collection),
            new Entry(SECTION_BUILD, R.id.item_library_manager, R.drawable.ic_mtrl_category,
                    R.string.design_drawer_menu_title_library, R.string.design_drawer_menu_description_library),
            new Entry(SECTION_BUILD, R.id.item_permission_manager, R.drawable.ic_mtrl_shield_check,
                    R.string.text_title_menu_permission, R.string.text_subtitle_menu_permission),
            new Entry(SECTION_BUILD, R.id.item_manifest_manager, R.drawable.ic_mtrl_deployed_code,
                    R.string.design_drawer_menu_androidmanifest, R.string.design_drawer_menu_androidmanifest_subtitle),
            new Entry(SECTION_BUILD, R.id.item_gradle_manager, R.drawable.ic_mtrl_settings_applications,
                    R.string.design_drawer_menu_gradle, R.string.design_drawer_menu_gradle_subtitle),
            new Entry(SECTION_BUILD, R.id.item_code_shrinking_manager, R.drawable.ic_mtrl_shield_lock,
                    R.string.design_drawer_menu_proguard, R.string.design_drawer_menu_proguard_subtitle),
            new Entry(SECTION_BUILD, R.id.item_logcat_reader, R.drawable.ic_mtrl_article,
                    R.string.design_drawer_menu_title_logcat_reader, R.string.design_drawer_menu_subtitle_logcat_reader)
    };

    private final LinearLayout[] sections = new LinearLayout[SECTION_TITLES.length];
    private final DesignDrawerRailItemBinding[] railItems =
            new DesignDrawerRailItemBinding[SECTION_TITLES.length];
    private LinearLayout allPluginsContainer;
    private FrameLayout sectionContainer;
    private DesignDrawerSearchBinding search;
    private TextView emptyResult;
    private TextView sectionTitle;
    private ScrollView sectionScroll;
    private int selectedSection = SECTION_ALL;

    @SuppressLint("NonConstantResourceId")
    private final View.OnClickListener drawerItemClickListener = v -> {
        Activity activity = (Activity) getContext();
        if (!(activity instanceof DesignActivity designActivity)) return;
        int id = v.getId();

        if (id == R.id.item_neo_ide) {
            designActivity.toNeoIde();
        } else if (id == R.id.item_library_manager) {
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
            Intent intent = new Intent(designActivity, ManageGradleActivity.class);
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
        }
    };

    public DesignDrawer(Context context) {
        this(context, null);
    }

    public DesignDrawer(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);

        initializeBackground(context);
        LinearLayout rail = createRail(context);
        LinearLayout panel = createPanel(context);
        createSections(context, rail);
        applyInsets((View) rail.getParent(), panel);
        selectSection(selectedSection);
    }

    private void initializeBackground(Context context) {
        ShapeAppearanceModel shape = ShapeAppearanceModel.builder()
                .setTopLeftCornerSize(SketchwareUtil.getDip(24))
                .setBottomLeftCornerSize(SketchwareUtil.getDip(24))
                .build();

        MaterialShapeDrawable background = new MaterialShapeDrawable(shape);
        background.setFillColor(ColorStateList.valueOf(
                ThemeUtils.getColor(context, R.attr.colorSurfaceContainerLow)));
        background.initializeElevationOverlay(context);
        setBackground(background);
        setElevation(3f);
    }

    private LinearLayout createRail(Context context) {
        ScrollView railScroll = new ScrollView(context);
        railScroll.setClipToPadding(false);
        railScroll.setVerticalScrollBarEnabled(false);
        addView(railScroll, new LinearLayout.LayoutParams(
                SketchwareUtil.dpToPx(60), LayoutParams.MATCH_PARENT));

        LinearLayout rail = new LinearLayout(context);
        rail.setOrientation(VERTICAL);
        rail.setPadding(0, SketchwareUtil.dpToPx(8), 0, SketchwareUtil.dpToPx(8));
        railScroll.addView(rail);

        addView(new MaterialDivider(context), new LinearLayout.LayoutParams(
                SketchwareUtil.dpToPx(1), LayoutParams.MATCH_PARENT));
        return rail;
    }

    private LinearLayout createPanel(Context context) {
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(VERTICAL);
        addView(panel, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1.0f));

        sectionTitle = createSectionTitle(context);
        panel.addView(sectionTitle);

        search = DesignDrawerSearchBinding.inflate(LayoutInflater.from(context), panel, false);
        panel.addView(search.getRoot());
        search.input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterAll();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        sectionScroll = new ScrollView(context);
        sectionScroll.setClipToPadding(false);
        sectionScroll.setScrollBarStyle(SCROLLBARS_OUTSIDE_OVERLAY);
        panel.addView(sectionScroll, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, 0, 1.0f));

        sectionContainer = new FrameLayout(context);
        sectionScroll.addView(sectionContainer);
        return panel;
    }

    private void createSections(Context context, LinearLayout rail) {
        for (int i = 0; i < sections.length; i++) {
            sections[i] = new LinearLayout(context);
            sections[i].setOrientation(VERTICAL);
            sections[i].setPadding(0, 0, 0, SketchwareUtil.dpToPx(8));
            sectionContainer.addView(sections[i]);
            addRailItem(rail, i);
        }

        for (Entry entry : ENTRIES) {
            addDrawerItem(entry, sections[SECTION_ALL]);
            addDrawerItem(entry, sections[entry.section()]);
        }

        allPluginsContainer = new LinearLayout(context);
        allPluginsContainer.setOrientation(VERTICAL);
        sections[SECTION_ALL].addView(allPluginsContainer);

        emptyResult = new TextView(context);
        emptyResult.setText("No results");
        emptyResult.setGravity(Gravity.CENTER);
        emptyResult.setTextColor(ThemeUtils.getColor(context, R.attr.colorOnSurfaceVariant));
        emptyResult.setPadding(0, SketchwareUtil.dpToPx(32), 0, SketchwareUtil.dpToPx(32));
        sections[SECTION_ALL].addView(emptyResult);
    }

    private void applyInsets(View railScroll, LinearLayout panel) {
        UI.addSystemWindowInsetToPadding(railScroll, false, true, false, false);
        UI.addSystemWindowInsetToPadding(panel, false, true, false, false);
        ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            int bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            int rightInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).right;
            v.setPadding(0, 0, rightInset, bottomInset + SketchwareUtil.dpToPx(4));
            return insets;
        });
    }

    private TextView createSectionTitle(Context context) {
        TextView title = new TextView(context);
        TypedValue typedValue = new TypedValue();
        context.getTheme().resolveAttribute(R.attr.textAppearanceTitleMedium, typedValue, true);
        title.setTextAppearance(typedValue.resourceId);
        title.setTextColor(ThemeUtils.getColor(context, R.attr.colorPrimary));
        title.setPadding(SketchwareUtil.dpToPx(16), SketchwareUtil.dpToPx(16),
                SketchwareUtil.dpToPx(16), SketchwareUtil.dpToPx(12));
        return title;
    }

    private void addRailItem(LinearLayout rail, int section) {
        DesignDrawerRailItemBinding item = DesignDrawerRailItemBinding.inflate(
                LayoutInflater.from(getContext()), rail, false);
        item.icon.setImageResource(SECTION_ICONS[section]);
        item.label.setText(SECTION_TITLES[section]);
        item.getRoot().setContentDescription(SECTION_TITLES[section]);
        item.getRoot().setOnClickListener(v -> selectSection(section));
        railItems[section] = item;
        rail.addView(item.getRoot());
    }

    private void selectSection(int section) {
        boolean changed = section != selectedSection;

        if (changed) {
            hideKeyboard();
            MaterialSharedAxis transition =
                    new MaterialSharedAxis(MaterialSharedAxis.Y, section > selectedSection);
            transition.setDuration(220);
            TransitionManager.beginDelayedTransition(sectionContainer, transition);
            sectionScroll.scrollTo(0, 0);
        }
        selectedSection = section;

        for (int i = 0; i < sections.length; i++) {
            boolean selected = i == section;
            sections[i].setVisibility(selected ? VISIBLE : GONE);
            railItems[i].getRoot().setSelected(selected);
            railItems[i].indicator.setCardBackgroundColor(selected
                    ? ThemeUtils.getColor(getContext(), R.attr.colorSecondaryContainer)
                    : Color.TRANSPARENT);
            railItems[i].icon.setColorFilter(ThemeUtils.getColor(getContext(), selected
                    ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurfaceVariant));
        }

        if (changed) {
            View indicator = railItems[section].indicator;
            indicator.setScaleX(0.6f);
            indicator.animate().scaleX(1f).setDuration(220).start();
        }

        sectionTitle.setText(SECTION_TITLES[section]);
        search.getRoot().setVisibility(section == SECTION_ALL ? VISIBLE : GONE);
        refreshPlugins();
    }

    private void refreshPlugins() {
        if (selectedSection == SECTION_PLUGINS) {
            renderPlugins();
        } else if (selectedSection == SECTION_ALL) {
            allPluginsContainer.removeAllViews();
            for (PluginManager.PluginInfo info : getActivePlugins()) {
                addPlugin(allPluginsContainer, info);
            }
            filterAll();
        }
    }

    private void filterAll() {
        String query = String.valueOf(search.input.getText()).trim().toLowerCase(Locale.ROOT);
        LinearLayout all = sections[SECTION_ALL];
        boolean found = false;

        for (int i = 0; i < ENTRIES.length; i++) {
            found |= filterRow(all.getChildAt(i), query);
        }
        for (int i = 0; i < allPluginsContainer.getChildCount(); i++) {
            found |= filterRow(allPluginsContainer.getChildAt(i), query);
        }
        emptyResult.setVisibility(found ? GONE : VISIBLE);
    }

    private boolean filterRow(View view, String query) {
        boolean matches = ((DrawerItem) view).matches(query);
        view.setVisibility(matches ? VISIBLE : GONE);
        return matches;
    }

    private void hideKeyboard() {
        InputMethodManager manager =
                (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) manager.hideSoftInputFromWindow(getWindowToken(), 0);
        search.input.clearFocus();
    }

    private List<PluginManager.PluginInfo> getActivePlugins() {
        List<PluginManager.PluginInfo> plugins = PluginManager.getInstalledPluginInfos(getContext());
        plugins.removeIf(info -> !info.enabled());
        plugins.sort((first, second) -> pluginName(first).compareToIgnoreCase(pluginName(second)));
        return plugins;
    }

    private void renderPlugins() {
        LinearLayout container = sections[SECTION_PLUGINS];
        container.removeAllViews();

        List<PluginManager.PluginInfo> plugins = getActivePlugins();
        for (PluginManager.PluginInfo info : plugins) {
            addPlugin(container, info);
        }

        if (plugins.isEmpty()) {
            addPluginRow(container, R.drawable.ic_mtrl_plugin, "No active plugins",
                    "Turn plugins on from Manage plugins", v -> openPluginManager());
        }

        addDrawerDivider(container);
        addPluginRow(container, R.drawable.ic_mtrl_settings, "Manage plugins",
                "Search, turn on or off, install and remove", v -> openPluginManager());
    }

    private String pluginName(PluginManager.PluginInfo info) {
        return info.name() == null || info.name().isBlank() ? info.pluginId() : info.name();
    }

    private void addPlugin(LinearLayout container, PluginManager.PluginInfo info) {
        String name = pluginName(info);
        addPluginRow(container, R.drawable.ic_mtrl_plugin, name, info.version(), v -> {
            Intent intent = new Intent(getContext(), PluginDetailsActivity.class);
            intent.putExtra(PluginDetailsActivity.EXTRA_PLUGIN_ID, info.pluginId());
            getContext().startActivity(intent);
        });

        int added = 0;
        for (NeoDrawerEntry entry : PluginManager.getDrawerEntries(info.pluginId())) {
            if (entry == null || entry.onClick() == null) continue;
            String title = safeTitle(entry.title());
            if (title.isEmpty()) continue;
            if (added++ >= MAX_PLUGIN_DRAWER_ENTRIES) break;

            int icon = entry.iconResId() > 0 ? entry.iconResId() : android.R.drawable.ic_menu_info_details;
            DrawerItem option = addPluginRow(container, icon, title,
                    safeDescription(entry.description()), v -> runPluginAction(entry));
            ((LayoutParams) option.getLayoutParams()).setMarginStart(SketchwareUtil.dpToPx(28));
        }
    }

    private DrawerItem addPluginRow(LinearLayout container, int iconResId, String title,
                              String description, View.OnClickListener listener) {
        DrawerItem item = new DrawerItem(getContext());
        try {
            item.setContent(iconResId, title, description);
        } catch (Resources.NotFoundException e) {
            item.setContent(android.R.drawable.ic_menu_info_details, title, description);
        }
        item.setOnClickListener(View.generateViewId(), listener);
        container.addView(item, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return item;
    }

    private void runPluginAction(NeoDrawerEntry entry) {
        if (!(getContext() instanceof DesignActivity designActivity)) return;
        try {
            designActivity.closeDesignDrawer();
            entry.onClick().onClick(designActivity);
        } catch (Throwable error) {
            Log.e(TAG, "Plugin drawer action failed: " + safeTitle(entry.title()), error);
            Toast.makeText(designActivity, "This plugin could not open its tool. Check Plugin Diagnostics.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openPluginManager() {
        getContext().startActivity(new Intent(getContext(), InstalledPluginsActivity.class));
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus) refreshPlugins();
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
        int maxWidth = SketchwareUtil.dpToPx(320);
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

    private void addDrawerItem(Entry entry, ViewGroup view) {
        DrawerItem drawerItem = new DrawerItem(getContext());
        drawerItem.setContent(entry.icon(), Helper.getResString(drawerItem, entry.title()),
                Helper.getResString(drawerItem, entry.description()));
        drawerItem.setOnClickListener(entry.id(), drawerItemClickListener);
        view.addView(drawerItem, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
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

    private record Entry(int section, int id, int icon, int title, int description) {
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

        public boolean matches(String query) {
            String text = binding.tvRootTitle.getText() + " " + binding.tvSubTitle.getText();
            return text.toLowerCase(Locale.ROOT).contains(query);
        }

        public void setOnClickListener(int id, OnClickListener listener) {
            binding.getRoot().setId(id);
            binding.getRoot().setOnClickListener(listener);
        }
    }
}
