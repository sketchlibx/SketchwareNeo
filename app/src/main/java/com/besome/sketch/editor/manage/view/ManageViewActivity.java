package com.besome.sketch.editor.manage.view;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentPagerAdapter;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.besome.sketch.beans.EventBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;

import a.a.a.By;
import a.a.a.Fw;
import a.a.a.MA;
import a.a.a.bB;
import a.a.a.eC;
import a.a.a.jC;
import a.a.a.mB;
import a.a.a.wq;
import a.a.a.xw;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageViewBinding;

public class ManageViewActivity extends BaseAppCompatActivity implements OnClickListener, ViewPager.OnPageChangeListener {
    private static final int TAB_COUNT = 3;
    private ManageViewBinding binding;
    private static final int REQUEST_CODE_ADD_ACTIVITY = 264;
    private static final int REQUEST_CODE_ADD_CUSTOM_VIEW = 266;
    private static final int REQUEST_CODE_CLONE_SCREEN = 268;
    private final int[] x = new int[19];
    // signature mustn't be changed: used in La/a/a/Bw;->a(Landroidx/recyclerview/widget/RecyclerView;II)V, La/a/a/tw;->a(Landroidx/recyclerview/widget/RecyclerView;II)V
    public FloatingActionButton s;
    private MaterialCardView actionButtonsContainer;
    private boolean selecting = false;
    private String isAppCompatEnabled = "N";
    private Fw activitiesFragment;
    private Fw fragmentsFragment;
    private xw customViewsFragment;
    private RecyclerView.Adapter<?> customViewAdapter;
    private RecyclerView.AdapterDataObserver customViewSelectionObserver;
    private ViewPager viewPager;
    private String sc_id;

    public final String a(int var1, String var2) {
        String var3 = wq.b(var1);
        StringBuilder var4 = new StringBuilder();
        var4.append(var3);
        int[] var5 = x;
        int var6 = var5[var1] + 1;
        var5[var1] = var6;
        var4.append(var6);
        String var9 = var4.toString();
        ArrayList<ViewBean> var12 = jC.a(sc_id).d(var2);
        var2 = var9;

        while (true) {
            boolean var7 = false;
            Iterator<ViewBean> var10 = var12.iterator();

            boolean var13;
            while (true) {
                var13 = var7;
                if (!var10.hasNext()) {
                    break;
                }

                if (var2.equals(var10.next().id)) {
                    var13 = true;
                    break;
                }
            }

            if (!var13) {
                return var2;
            }

            StringBuilder var8 = new StringBuilder();
            var8.append(var3);
            int[] var11 = x;
            var6 = var11[var1] + 1;
            var11[var1] = var6;
            var8.append(var6);
            var2 = var8.toString();
        }
    }

    @Override
    public void onPageScrollStateChanged(int var1) {
    }

    @Override
    public void onPageScrolled(int var1, float var2, int var3) {
    }

    public final void a(ProjectFileBean var1, ArrayList<ViewBean> var2) {
        jC.a(sc_id);
        for (ViewBean viewBean : eC.a(var2)) {
            viewBean.id = a(viewBean.type, var1.getXmlName());
            jC.a(sc_id).a(var1.getXmlName(), viewBean);
            if (viewBean.type == ViewBean.VIEW_TYPE_WIDGET_BUTTON && var1.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) {
                jC.a(sc_id).a(var1.getJavaName(), EventBean.EVENT_TYPE_VIEW, viewBean.type, viewBean.id, "onClick");
            }
        }
    }

    // signature mustn't be changed: used in La/a/a/Dw;->onLongClick(Landroid/view/View;)Z, La/a/a/vw;->onLongClick(Landroid/view/View;)Z
    public void a(boolean var1) {
        selecting = var1;
        invalidateOptionsMenu();

        if (selecting) {
            actionButtonsContainer.setVisibility(View.VISIBLE);
            s.hide();
        } else {
            actionButtonsContainer.setVisibility(View.GONE);
            s.show();
        }

        activitiesFragment.a(selecting);
        fragmentsFragment.a(selecting);
        customViewsFragment.a(selecting);
        refreshTabTitles();
        if (selecting && binding != null) binding.tabLayout.post(this::refreshTabTitles);
    }

    @Override
    public void onPageSelected(int var1) {
        if (!selecting) s.show();
        refreshTabTitles();
    }

    // signature mustn't be changed: used in La/a/a/Fw;->b(Lcom/besome/sketch/beans/ProjectFileBean;)V
    public void b(String var1) {
        customViewsFragment.a(var1);
        customViewsFragment.g();
    }

    // signature mustn't be changed: used in La/a/a/Fw;->b(Lcom/besome/sketch/beans/ProjectFileBean;)V, La/a/a/Fw;->f()V
    public void c(String var1) {
        customViewsFragment.b(var1);
        customViewsFragment.g();
    }

    public ArrayList<String> l() {
        ArrayList<String> projectLayoutFiles = new ArrayList<>();
        projectLayoutFiles.add("debug");
        ArrayList<ProjectFileBean> activitiesFiles = activitiesFragment.c();
        ArrayList<ProjectFileBean> fragmentsFiles = fragmentsFragment.c();
        ArrayList<ProjectFileBean> customViewsFiles = customViewsFragment.c();

        for (ProjectFileBean projectFileBean : activitiesFiles) {
            projectLayoutFiles.add(projectFileBean.fileName);
        }
        for (ProjectFileBean projectFileBean : fragmentsFiles) {
            projectLayoutFiles.add(projectFileBean.fileName);
        }
        for (ProjectFileBean projectFileBean : customViewsFiles) {
            projectLayoutFiles.add(projectFileBean.fileName);
        }

        return projectLayoutFiles;
    }

    public final void m() {
        ArrayList<ProjectFileBean> allScreens = new ArrayList<>(activitiesFragment.c());
        allScreens.addAll(fragmentsFragment.c());
        jC.b(sc_id).a(allScreens);
        jC.b(sc_id).b(customViewsFragment.c());
        jC.b(sc_id).l();
        jC.b(sc_id).j();
        jC.a(sc_id).a(jC.b(sc_id));
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        ProjectFileBean projectFileBean;
        if (requestCode == AddViewActivity.REQUEST_CODE_EDIT) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra("project_file")) {
                ProjectFileBean updated = data.getParcelableExtra("project_file");
                boolean changed = false;
                if (updated != null) {
                    for (Fw screenList : new Fw[]{activitiesFragment, fragmentsFragment}) {
                        if (screenList == null) continue;
                        for (ProjectFileBean current : screenList.c()) {
                            if (current != null && current.fileName != null && current.fileName.equals(updated.fileName)) {
                                current.copy(updated);
                                changed = true;
                                screenList.g();
                                break;
                            }
                        }
                    }
                }
                if (changed) m();
            }
        } else if (requestCode == REQUEST_CODE_CLONE_SCREEN) {
            if (resultCode == RESULT_OK) {
                if (activitiesFragment != null) activitiesFragment.g();
                if (fragmentsFragment != null) fragmentsFragment.g();
                if (customViewsFragment != null) customViewsFragment.g();
            }
        } else if (requestCode == REQUEST_CODE_ADD_ACTIVITY) {
            if (resultCode == RESULT_OK && data != null) {
                projectFileBean = data.getParcelableExtra("project_file");
                if (projectFileBean == null) return;
                if (isFragment(projectFileBean)) {
                    fragmentsFragment.a(projectFileBean);
                    fragmentsFragment.g();
                } else {
                    activitiesFragment.a(projectFileBean);
                    if (projectFileBean.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_DRAWER)) {
                        b(projectFileBean.getDrawerName());
                    }
                    if (projectFileBean.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_DRAWER)
                            || projectFileBean.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_FAB)) {
                        jC.c(sc_id).c().useYn = "Y";
                    }
                }

                if (data.hasExtra("preset_views")) {
                    a(projectFileBean, data.getParcelableArrayListExtra("preset_views"));
                }
            }
        } else if (requestCode == REQUEST_CODE_ADD_CUSTOM_VIEW && resultCode == RESULT_OK && data != null) {
            projectFileBean = data.getParcelableExtra("project_file");
            if (projectFileBean != null) {
                customViewsFragment.a(projectFileBean);
                customViewsFragment.g();
                if (data.hasExtra("preset_views")) {
                    a(projectFileBean, data.getParcelableArrayListExtra("preset_views"));
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (selecting) {
            a(false);
        } else {
            k();

            try {
                new Handler().postDelayed(() -> new a(this).execute(), 500L);
            } catch (Exception e) {
                e.printStackTrace();
                h();
            }
        }
    }

    @Override
    public void onClick(View v) {
        if (!mB.a()) {
            int viewId = v.getId();
            if (viewId == R.id.btn_cancel) {
                if (selecting) {
                    a(false);
                }
            } else if (viewId == R.id.btn_delete) {
                if (selecting) {
                    activitiesFragment.f();
                    fragmentsFragment.f();
                    customViewsFragment.f();
                    a(false);
                    activitiesFragment.g();
                    fragmentsFragment.g();
                    customViewsFragment.g();
                    bB.a(getApplicationContext(), getString(R.string.common_message_complete_delete), bB.TOAST_WARNING).show();
                    refreshTabTitles();
                    s.show();
                }
            } else if (viewId == R.id.btn_export_selected) {
                exportSelectedScreens();
            } else if (viewId == R.id.fab) {
                a(false);
                int tab = viewPager.getCurrentItem();
                boolean screenTab = tab < 2;
                Intent intent = new Intent(this, screenTab ? AddViewActivity.class : AddCustomViewActivity.class);
                intent.putStringArrayListExtra("screen_names", l());
                if (screenTab) {
                    intent.putExtra("request_code", REQUEST_CODE_ADD_ACTIVITY);
                    if (tab == 1) intent.putExtra("initial_view_type", AddViewActivity.VIEW_TYPE_FRAGMENT);
                }
                startActivityForResult(intent, screenTab ? REQUEST_CODE_ADD_ACTIVITY : REQUEST_CODE_ADD_CUSTOM_VIEW);
            }
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!super.isStoragePermissionGranted()) {
            finish();
            return;
        }

        binding = ManageViewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        MaterialToolbar topAppBar = binding.topAppBar;
        topAppBar.setNavigationOnClickListener(v -> onBackPressed());

        actionButtonsContainer = binding.layoutBtnGroup;
        Button delete = binding.btnDelete;
        Button cancel = binding.btnCancel;
        Button export = binding.btnExportSelected;
        delete.setText(R.string.common_word_delete);
        cancel.setText(R.string.common_word_cancel);
        delete.setOnClickListener(this);
        cancel.setOnClickListener(this);
        export.setOnClickListener(this);

        if (savedInstanceState == null) {
            sc_id = getIntent().getStringExtra("sc_id");
            isAppCompatEnabled = getIntent().getStringExtra("compatUseYn");
        } else {
            sc_id = savedInstanceState.getString("sc_id");
            isAppCompatEnabled = savedInstanceState.getString("compatUseYn");
        }

        TabLayout tabLayout = binding.tabLayout;
        viewPager = binding.viewPager;
        viewPager.setAdapter(new ManageViewActivity.b(getSupportFragmentManager()));
        viewPager.setOffscreenPageLimit(TAB_COUNT);
        viewPager.addOnPageChangeListener(this);
        tabLayout.setupWithViewPager(viewPager);
        tabLayout.post(this::refreshTabTitles);
        s = binding.fab;
        s.setOnClickListener(this);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.manage_screen_menu, menu);
        menu.findItem(R.id.menu_screen_delete).setVisible(!selecting);
        menu.findItem(R.id.menu_screen_clone).setVisible(!selecting);
        menu.findItem(R.id.menu_screen_edit).setVisible(!selecting);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem menuItem) {
        if (menuItem.getItemId() == R.id.menu_screen_delete) {
            a(!selecting);
            return true;
        }
        if (menuItem.getItemId() == R.id.menu_screen_edit) {
            if (!selecting) showEditScreenPicker();
            return true;
        }
        if (menuItem.getItemId() == R.id.menu_screen_clone) {
            if (selecting) {
                return true;
            }
            Intent intent = new Intent(this, ScreenImportActivity.class);
            intent.putExtra(ScreenImportActivity.EXTRA_TARGET_PROJECT_ID, sc_id);
            intent.putExtra(ScreenImportActivity.EXTRA_SOURCE_PROJECT_ID, sc_id);
            intent.putExtra(ScreenImportActivity.EXTRA_CLONE_MODE, true);
            startActivityForResult(intent, REQUEST_CODE_CLONE_SCREEN);
            return true;
        }
        return super.onOptionsItemSelected(menuItem);
    }

    private void showEditScreenPicker() {
        if (activitiesFragment == null || fragmentsFragment == null) return;
        ArrayList<ProjectFileBean> editableScreens = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        for (ProjectFileBean bean : activitiesFragment.c()) addEditableScreen(bean, editableScreens, labels);
        for (ProjectFileBean bean : fragmentsFragment.c()) addEditableScreen(bean, editableScreens, labels);
        if (editableScreens.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Edit screen settings")
                    .setMessage("No editable screens were found in this project.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Choose screen to edit")
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    ProjectFileBean selected = editableScreens.get(which);
                    Intent intent = new Intent(this, AddViewActivity.class);
                    intent.putExtra("request_code", AddViewActivity.REQUEST_CODE_EDIT);
                    intent.putExtra("project_file", selected);
                    intent.putStringArrayListExtra("screen_names", l());
                    startActivityForResult(intent, AddViewActivity.REQUEST_CODE_EDIT);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addEditableScreen(ProjectFileBean bean, ArrayList<ProjectFileBean> screens, ArrayList<String> labels) {
        if (bean == null || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW) return;
        screens.add(bean);
        String type = switch (bean.fileType) {
            case ProjectFileBean.PROJECT_FILE_TYPE_SHEET -> "Bottom Sheet DialogFragment";
            case ProjectFileBean.PROJECT_FILE_TYPE_DIALOG_FRAGMENT -> "DialogFragment";
            case ProjectFileBean.PROJECT_FILE_TYPE_FRAGMENT -> "Fragment";
            default -> "Activity";
        };
        labels.add(bean.fileName + "  ·  " + type);
    }

    private boolean isFragment(ProjectFileBean bean) {
        if (bean == null) return false;
        if (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_FRAGMENT
                || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_SHEET
                || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DIALOG_FRAGMENT) return true;
        String name = bean.fileName == null ? "" : bean.fileName;
        return name.endsWith("_fragment") || name.endsWith("_dialog_fragment") || name.endsWith("_bottomdialog_fragment");
    }

    private void exportSelectedScreens() {
        ArrayList<String> selected = new ArrayList<>();
        for (Fw screenList : new Fw[]{activitiesFragment, fragmentsFragment}) {
            if (screenList == null || screenList.c() == null) continue;
            for (ProjectFileBean bean : screenList.c()) if (bean.isSelected) selected.add(bean.fileName);
        }
        if (customViewsFragment != null && customViewsFragment.c() != null) {
            for (ProjectFileBean bean : customViewsFragment.c()) if (bean.isSelected) selected.add(bean.fileName);
        }
        if (selected.isEmpty()) {
            bB.a(this, "Select at least one screen or custom view to export.", bB.TOAST_WARNING).show();
            return;
        }
        new Thread(() -> {
            File output = null;
            String failure = null;
            try {
                output = ScreenPackageManager.createExportFile(this, sc_id, selected,
                        new ScreenPackageManager.ExportOptions(true, false));
            } catch (Exception exception) {
                failure = exception.getMessage();
            }
            File exported = output;
            String error = failure;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (exported == null) {
                    bB.a(this, error == null ? "Selected items could not be exported." : error, bB.TOAST_WARNING).show();
                    return;
                }
                try {
                    Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", exported);
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType(ScreenPackageManager.MIME_TYPE);
                    share.putExtra(Intent.EXTRA_STREAM, uri);
                    share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(share, "Export selected screens"));
                } catch (Exception exception) {
                    bB.a(this, "Could not share the export: " + exception.getMessage(), bB.TOAST_WARNING).show();
                }
            });
        }, "view-manager-export").start();
    }

    private void observeCustomViewSelectionChanges() {
        if (customViewsFragment == null || customViewsFragment.f == null) return;
        RecyclerView.Adapter<?> currentAdapter = customViewsFragment.f.getAdapter();
        if (currentAdapter == null || currentAdapter == customViewAdapter) return;
        if (customViewAdapter != null && customViewSelectionObserver != null) {
            customViewAdapter.unregisterAdapterDataObserver(customViewSelectionObserver);
        }
        customViewAdapter = currentAdapter;
        customViewSelectionObserver = new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {
                refreshTabTitles();
            }

            @Override
            public void onItemRangeChanged(int positionStart, int itemCount) {
                refreshTabTitles();
            }

            @Override
            public void onItemRangeChanged(int positionStart, int itemCount, Object payload) {
                refreshTabTitles();
            }
        };
        customViewAdapter.registerAdapterDataObserver(customViewSelectionObserver);
    }

    public void refreshTabTitles() {
        if (viewPager == null || viewPager.getAdapter() == null) return;
        ManageViewActivity.b adapter = (ManageViewActivity.b) viewPager.getAdapter();
        adapter.refreshTitles();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!super.isStoragePermissionGranted()) {
            finish();
            return;
        }
        observeCustomViewSelectionChanges();
    }

    @Override
    public void onDestroy() {
        if (customViewAdapter != null && customViewSelectionObserver != null) {
            customViewAdapter.unregisterAdapterDataObserver(customViewSelectionObserver);
        }
        super.onDestroy();
    }

    @Override
    public void onSaveInstanceState(Bundle newState) {
        newState.putString("sc_id", sc_id);
        newState.putString("compatUseYn", isAppCompatEnabled);
        super.onSaveInstanceState(newState);
    }

    private static class a extends MA {
        private final WeakReference<ManageViewActivity> activity;

        public a(ManageViewActivity activity) {
            super(activity.getApplicationContext());
            this.activity = new WeakReference<>(activity);
            activity.addTask(this);
        }

        @Override
        public void a() {
            var activity = this.activity.get();
            activity.h();
            activity.setResult(RESULT_OK);
            activity.finish();
        }

        @Override
        public void a(String var1) {
            activity.get().h();
        }

        @Override
        public void b() throws By {
            var activity = this.activity.get();
            try {
                publishProgress(activity.getString(R.string.common_message_progress));
                activity.m();
            } catch (Exception e) {
                e.printStackTrace();
                throw new By(activity.getString(R.string.common_error_unknown));
            }
        }

    }

    public class b extends FragmentPagerAdapter {
        private final String[] baseTitles = {"Activity", "Fragment", "Custom View"};
        public String[] f = baseTitles.clone();

        public b(FragmentManager fragmentManager) {
            super(fragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT);
        }

        @Override
        public int getCount() {
            return TAB_COUNT;
        }

        @Override
        public CharSequence getPageTitle(int position) {
            return f[position];
        }

        void refreshTitles() {
            ArrayList<ProjectFileBean> activityItems = activitiesFragment == null ? null : activitiesFragment.c();
            ArrayList<ProjectFileBean> fragmentItems = fragmentsFragment == null ? null : fragmentsFragment.c();
            ArrayList<ProjectFileBean> customItems = customViewsFragment == null ? null : customViewsFragment.c();
            f[0] = makeTitle(baseTitles[0], activityItems);
            f[1] = makeTitle(baseTitles[1], fragmentItems);
            f[2] = makeTitle(baseTitles[2], customItems);
            notifyDataSetChanged();
        }

        private String makeTitle(String title, ArrayList<ProjectFileBean> items) {
            if (items == null) return title + " (0)";
            int selected = 0;
            for (ProjectFileBean bean : items) if (bean.isSelected) selected++;
            return selecting ? title + " (" + selected + "/" + items.size() + ")" : title + " (" + items.size() + ")";
        }

        @Override
        @NonNull
        public Object instantiateItem(@NonNull ViewGroup container, int position) {
            Fragment fragment = (Fragment) super.instantiateItem(container, position);
            if (position == 0) activitiesFragment = (Fw) fragment;
            else if (position == 1) fragmentsFragment = (Fw) fragment;
            else {
                customViewsFragment = (xw) fragment;
                observeCustomViewSelectionChanges();
            }
            return fragment;
        }

        @Override
        @NonNull
        public Fragment getItem(int position) {
            if (position == 2) return new xw();
            Fw fragment = new Fw();
            Bundle arguments = new Bundle();
            arguments.putBoolean("show_fragments", position == 1);
            fragment.setArguments(arguments);
            return fragment;
        }
    }
}
