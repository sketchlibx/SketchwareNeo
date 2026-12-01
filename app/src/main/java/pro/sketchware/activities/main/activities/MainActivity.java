package pro.sketchware.activities.main.activities;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.core.app.ActivityCompat;
import androidx.core.view.GravityCompat;
import androidx.core.splashscreen.SplashScreen;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.besome.sketch.lib.base.BasePermissionAppCompatActivity;
import com.besome.sketch.design.DesignActivity;
import com.besome.sketch.projects.MyProjectSettingActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.FirebaseApp;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.messaging.FirebaseMessaging;

import java.io.File;
import java.io.IOException;

import a.a.a.DB;
import a.a.a.GB;
import mod.hilal.saif.activities.tools.AppSettings;
import mod.hey.studios.project.ProjectTracker;
import mod.hey.studios.project.backup.BackupFactory;
import mod.hey.studios.project.backup.BackupRestoreManager;
import mod.hey.studios.util.Helper;
import mod.tyron.backup.SingleCopyTask;
import pro.sketchware.R;
import pro.sketchware.activities.main.fragments.projects.ProjectsFragment;
import pro.sketchware.activities.main.fragments.projects_store.ProjectsStoreFragment;
import pro.sketchware.activities.main.fragments.templates.TemplatesFragment;
import pro.sketchware.databinding.MainBinding;
import pro.sketchware.utility.DataResetter;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.UI;
import com.besome.sketch.MainDrawer;
import pro.sketchware.activities.main.fragments.ai.AiFragment;
import pro.sketchware.activities.build.BuildActivity;
import pro.sketchware.build.BuildHistoryStore;

public class MainActivity extends BasePermissionAppCompatActivity {
    private static final String PROJECTS_FRAGMENT_TAG = "projects_fragment";
    private static final String PROJECTS_STORE_FRAGMENT_TAG = "projects_store_fragment";
    private static final String TEMPLATES_FRAGMENT_TAG = "templates_fragment";
    private static final String AI_FRAGMENT_TAG = "ai_fragment";
    private ActionBarDrawerToggle drawerToggle;
    private DB u;
    private Snackbar storageAccessDenied;
    private MainBinding binding;
    private float currentDrawerSlideOffset = 0f;
    private final OnBackPressedCallback closeDrawer = new OnBackPressedCallback(true) {
        @Override
        public void handleOnBackPressed() {
            setEnabled(false);
            binding.drawerLayout.closeDrawers();
        }
    };
    private ProjectsFragment projectsFragment;
    private ProjectsStoreFragment projectsStoreFragment;
    private TemplatesFragment templatesFragment;
    private AiFragment aiFragment;
    private Fragment activeFragment;
    @IdRes
    private int currentNavItemId = R.id.item_projects;

    private static boolean isFirebaseInitialized(Context context) {
        try {
            return FirebaseApp.getApps(context) != null && !FirebaseApp.getApps(context).isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void g(int i) {
        if (i == 9501) {
            allFilesAccessCheck();
            if (activeFragment instanceof ProjectsFragment) {
                projectsFragment.refreshProjectsList();
            }
        }
    }

    @Override
    public void h(int i) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + getApplicationContext().getPackageName()));
        startActivityForResult(intent, i);
    }

    @Override
    public void l() {
    }

    @Override
    public void m() {
    }

    public void n() {
        if (activeFragment instanceof ProjectsFragment) {
            projectsFragment.refreshProjectsList();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK) {
            switch (requestCode) {
                case 105:
                    DataResetter.a(this, data.getBooleanExtra("onlyConfig", true));
                    break;
                case 111:
                    invalidateOptionsMenu();
                    break;
                case 113:
                    if (data != null && data.getBooleanExtra("not_show_popup_anymore", false)) {
                        u.a("U1I2", (Object) false);
                    }
                    break;
                case 212:
                    if (!(data.getStringExtra("save_as_new_id") == null ? "" : data.getStringExtra("save_as_new_id")).isEmpty() && isStoragePermissionGranted()) {
                        if (activeFragment instanceof ProjectsFragment) {
                            projectsFragment.refreshProjectsList();
                        }
                    }
                    break;
            }
        }
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        drawerToggle.onConfigurationChanged(newConfig);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null
                && !getSharedPreferences("onboarding", MODE_PRIVATE).getBoolean("completed", false)) {
            Intent onboarding = new Intent(this, OnboardingActivity.class);
            onboarding.putExtra(OnboardingActivity.EXTRA_MAIN_INTENT, getIntent());
            startActivity(onboarding);
            finish();
            return;
        }
        enableEdgeToEdgeNoContrast();

        binding = MainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(null);
        }
        
        binding.statusBarOverlapper.setMinimumHeight(UI.getStatusBarHeight(this));
        UI.addSystemWindowInsetToPadding(binding.appbar, true, false, true, false);

        u = new DB(getApplicationContext(), "U1");
        int u1I0 = u.a("U1I0", -1);
        long u1I1 = u.e("U1I1");
        if (u1I1 <= 0) {
            u.a("U1I1", System.currentTimeMillis());
        }
        if (System.currentTimeMillis() - u1I1 > 1000 * 60 * 60 * 24) {
            u.a("U1I0", Integer.valueOf(u1I0 + 1));
        }

        binding.drawerLayout.setScrimColor(Color.TRANSPARENT);
        binding.drawerLayout.setDrawerElevation(0f);

        binding.layoutCoordinator.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                float radius = SketchwareUtil.dpToPx(24) * currentDrawerSlideOffset;
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        binding.layoutCoordinator.setClipToOutline(true);

        drawerToggle = new ActionBarDrawerToggle(this, binding.drawerLayout, binding.toolbar, R.string.app_name, R.string.app_name);
        binding.drawerLayout.addDrawerListener(drawerToggle);
        binding.drawerLayout.addDrawerListener(new DrawerLayout.DrawerListener() {
            @Override
            public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {
                currentDrawerSlideOffset = slideOffset;
                binding.layoutCoordinator.setTranslationX(drawerView.getWidth() * slideOffset);
                binding.layoutCoordinator.invalidateOutline();
            }
            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                closeDrawer.setEnabled(true);
                getOnBackPressedDispatcher().addCallback(closeDrawer);
            }
            @Override
            public void onDrawerClosed(@NonNull View drawerView) {}
            @Override
            public void onDrawerStateChanged(int newState) {}
        });

        binding.btnToolbarNotification.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, BuildActivity.class)));
        updateBuildNotificationBadge();

        ImageButton btnSettings = findViewById(R.id.btn_toolbar_settings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> {
                if (currentNavItemId == R.id.item_ai) {
                    startActivity(new Intent(MainActivity.this, neo.sketchware.ai.AiAgentSettingsActivity.class));
                } else {
                    startActivity(new Intent(MainActivity.this, AppSettings.class));
                }
            });
        }

        boolean hasStorageAccess = isStoragePermissionGranted();
        if (!hasStorageAccess) {
            showNoticeNeedStorageAccess();
        } else {
            allFilesAccessCheck();
        }

        if (Intent.ACTION_VIEW.equals(getIntent().getAction())) {
            Uri data = getIntent().getData();
            if (data != null) {
                new SingleCopyTask(this, new SingleCopyTask.CallBackTask() {
                    @Override
                    public void onCopyPreExecute() {}
                    @Override
                    public void onCopyProgressUpdate(int progress) {}
                    @Override
                    public void onCopyPostExecute(@NonNull String path, boolean wasSuccessful, @NonNull String reason) {
                        if (wasSuccessful) {
                            BackupRestoreManager manager = new BackupRestoreManager(MainActivity.this, projectsFragment);
                            if (BackupFactory.zipContainsFile(path, "local_libs")) {
                                new MaterialAlertDialogBuilder(MainActivity.this)
                                        .setTitle("Warning")
                                        .setMessage(BackupRestoreManager.getRestoreIntegratedLocalLibrariesMessage(false, -1, -1, null))
                                        .setPositiveButton("Copy", (dialog, which) -> manager.doRestore(path, true))
                                        .setNegativeButton("Don't copy", (dialog, which) -> manager.doRestore(path, false))
                                        .setNeutralButton(R.string.common_word_cancel, null)
                                        .show();
                            } else {
                                manager.doRestore(path, true);
                            }
                            getIntent().setData(null);
                        } else {
                            SketchwareUtil.toastError("Failed to copy backup file to temporary location: " + reason, Toast.LENGTH_LONG);
                        }
                    }
                }).copyFile(data);
            }
        } 

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.item_projects) {
                navigateToProjectsFragment();
                return true;
            } else if (id == R.id.item_sketchub) {
                navigateToSketchubFragment();
                return true;
            } else if (id == R.id.item_templates) {
                navigateToTemplatesFragment();
                return true;
            } else if (id == R.id.item_ai) {
                navigateToAiFragment();
                return true;
            }
            return false;
        });

        if (savedInstanceState != null) {
            projectsFragment = (ProjectsFragment) getSupportFragmentManager().findFragmentByTag(PROJECTS_FRAGMENT_TAG);
            projectsStoreFragment = (ProjectsStoreFragment) getSupportFragmentManager().findFragmentByTag(PROJECTS_STORE_FRAGMENT_TAG);
            templatesFragment = (TemplatesFragment) getSupportFragmentManager().findFragmentByTag(TEMPLATES_FRAGMENT_TAG);
            aiFragment = (AiFragment) getSupportFragmentManager().findFragmentByTag(AI_FRAGMENT_TAG);
            currentNavItemId = savedInstanceState.getInt("selected_tab_id");
            Fragment current = getFragmentForNavId(currentNavItemId);
            if (current instanceof ProjectsFragment) {
                navigateToProjectsFragment();
            } else if (current instanceof ProjectsStoreFragment) {
                navigateToSketchubFragment();
            } else if (current instanceof TemplatesFragment) {
                navigateToTemplatesFragment();
            } else if (current instanceof AiFragment) {
                navigateToAiFragment();
            }
            return;
        }

        navigateToProjectsFragment();
    }

    private String tagForNavId(int navItemId) {
        if (navItemId == R.id.item_projects) return PROJECTS_FRAGMENT_TAG;
        if (navItemId == R.id.item_sketchub) return PROJECTS_STORE_FRAGMENT_TAG;
        if (navItemId == R.id.item_templates) return TEMPLATES_FRAGMENT_TAG;
        if (navItemId == R.id.item_ai) return AI_FRAGMENT_TAG;
        return PROJECTS_FRAGMENT_TAG;
    }

    private Fragment getFragmentForNavId(int navItemId) {
        if (navItemId == R.id.item_projects) return projectsFragment;
        if (navItemId == R.id.item_sketchub) return projectsStoreFragment;
        if (navItemId == R.id.item_templates) return templatesFragment;
        if (navItemId == R.id.item_ai) return aiFragment;
        throw new IllegalArgumentException();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selected_tab_id", currentNavItemId);
    }

    private void navigateToProjectsFragment() {
        Fragment shown = navigateToFragment(PROJECTS_FRAGMENT_TAG,
                projectsFragment == null ? new ProjectsFragment() : projectsFragment, R.id.item_projects);
        if (shown instanceof ProjectsFragment) projectsFragment = (ProjectsFragment) shown;
    }

    private void navigateToSketchubFragment() {
        Fragment shown = navigateToFragment(PROJECTS_STORE_FRAGMENT_TAG,
                projectsStoreFragment == null ? new ProjectsStoreFragment() : projectsStoreFragment, R.id.item_sketchub);
        if (shown instanceof ProjectsStoreFragment) projectsStoreFragment = (ProjectsStoreFragment) shown;
    }

    private void navigateToTemplatesFragment() {
        Fragment shown = navigateToFragment(TEMPLATES_FRAGMENT_TAG,
                templatesFragment == null ? new TemplatesFragment() : templatesFragment, R.id.item_templates);
        if (shown instanceof TemplatesFragment) templatesFragment = (TemplatesFragment) shown;
    }

    private void navigateToAiFragment() {
        Fragment shown = navigateToFragment(AI_FRAGMENT_TAG,
                aiFragment == null ? new AiFragment() : aiFragment, R.id.item_ai);
        if (shown instanceof AiFragment) aiFragment = (AiFragment) shown;
    }

    /**
     * Performs a single synchronous navigation transaction. This prevents rapid tab taps from
     * queuing duplicate add() operations for the same Fragment while an earlier commit is pending.
     */
    @NonNull
    private Fragment navigateToFragment(@NonNull String tag, @NonNull Fragment candidate, int navItemId) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return candidate;

        fm.executePendingTransactions();
        Fragment target = fm.findFragmentByTag(tag);
        if (target == null) target = candidate;

        // A fragment restored by FragmentManager must always win over a stale cached field.
        if (target.isAdded() && target.getTag() != null && !tag.equals(target.getTag())) {
            Fragment tagged = fm.findFragmentByTag(target.getTag());
            if (tagged != null) target = tagged;
        }

        FragmentTransaction transaction = fm.beginTransaction().setReorderingAllowed(true);
        int containerId = binding.container.getId();
        for (Fragment fragment : fm.getFragments()) {
            if (fragment != null && fragment.isAdded() && fragment.getId() == containerId && fragment != target
                    && !fragment.isHidden()) {
                transaction.hide(fragment);
            }
        }
        if (!target.isAdded()) {
            transaction.add(containerId, target, tag);
        } else if (target.isDetached()) {
            transaction.attach(target);
            transaction.show(target);
        } else {
            transaction.show(target);
        }
        transaction.setPrimaryNavigationFragment(target);
        transaction.commitNow();

        activeFragment = target;
        currentNavItemId = navItemId;
        return target;
    }

    /** Opens a project generated from the AI tab in the regular Sketchware editor. */
    public void openProject(String scId) {
        Intent intent = new Intent(this, DesignActivity.class);
        ProjectTracker.setScId(scId);
        intent.putExtra("sc_id", scId);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    /** Opens project details for a project generated or updated by the AI tab. */
    public void editProject(String scId) {
        Intent intent = new Intent(this, MyProjectSettingActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", scId);
        intent.putExtra("is_update", true);
        if (projectsFragment != null) {
            projectsFragment.openProjectSettings.launch(intent);
        } else {
            startActivity(intent);
        }
    }

    public void openDrawer() {
        binding.drawerLayout.openDrawer(GravityCompat.START);
    }

    public void refreshProjects() {
        if (projectsFragment != null) {
            projectsFragment.refreshProjectsList();
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        return drawerToggle.onOptionsItemSelected(item) || super.onOptionsItemSelected(item);
    }

    @Override
    public void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        drawerToggle.syncState();
        if (isFirebaseInitialized(this)) {
            FirebaseMessaging.getInstance().subscribeToTopic("all");
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateBuildNotificationBadge();
        if (binding != null && !getSupportFragmentManager().isStateSaved()) {
            Fragment selected = getSupportFragmentManager().findFragmentByTag(tagForNavId(currentNavItemId));
            if (selected == null || selected != activeFragment || selected.isHidden()) {
                // R.id values are not compile-time constants with non-final resource IDs.
                // Keep this as an if/else chain instead of a switch statement.
                if (currentNavItemId == R.id.item_sketchub) {
                    navigateToSketchubFragment();
                } else if (currentNavItemId == R.id.item_templates) {
                    navigateToTemplatesFragment();
                } else if (currentNavItemId == R.id.item_ai) {
                    navigateToAiFragment();
                } else {
                    navigateToProjectsFragment();
                }
            }
        }
        if (binding.leftDrawer != null) {
            ((MainDrawer) binding.leftDrawer).refreshProfile();
        }
        
        long freeMegabytes = GB.c();
        if (freeMegabytes < 100 && freeMegabytes > 0) {
            showNoticeNotEnoughFreeStorageSpace();
        }
        if (isStoragePermissionGranted() && storageAccessDenied != null && storageAccessDenied.isShown()) {
            storageAccessDenied.dismiss();
        }
        Bundle bundle = new Bundle();
        bundle.putString(FirebaseAnalytics.Param.SCREEN_NAME, "MainActivity");
        bundle.putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity");
        mAnalytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle);
    }

    private void allFilesAccessCheck() {
        if (Build.VERSION.SDK_INT > 29) {
            File optOutFile = new File(getFilesDir(), ".skip_all_files_access_notice");
            boolean granted = Environment.isExternalStorageManager();

            if (!optOutFile.exists() && !granted) {
                MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
                dialog.setIcon(R.drawable.ic_expire_48dp);
                dialog.setTitle("Android 11 storage access");
                dialog.setMessage("Starting with Android 11, Sketchware Neo needs a new permission to avoid taking ages to build projects. Don't worry, we can't do more to storage than with current granted permissions.");
                dialog.setPositiveButton(Helper.getResString(R.string.common_word_settings), (v, which) -> {
                    FileUtil.requestAllFilesAccessPermission(this);
                    v.dismiss();
                });
                dialog.setNegativeButton("Skip", null);
                dialog.setNeutralButton("Don't show anymore", (v, which) -> {
                    try {
                        if (!optOutFile.createNewFile())
                            throw new IOException("Failed to create file " + optOutFile);
                    } catch (IOException e) {
                        Log.e("MainActivity", "Error while trying to create Don't show Android 11 hint dialog file: " + e.getMessage(), e);
                    }
                    v.dismiss();
                });
                dialog.show();
            }
        }
    }

    private void showNoticeNeedStorageAccess() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(Helper.getResString(R.string.common_message_permission_title_storage));
        dialog.setIcon(R.drawable.color_about_96);
        dialog.setMessage(Helper.getResString(R.string.common_message_permission_need_load_project));
        dialog.setPositiveButton(Helper.getResString(R.string.common_word_ok), (v, which) -> {
            v.dismiss();
            ActivityCompat.requestPermissions(this, new String[]{
                Manifest.permission.WRITE_EXTERNAL_STORAGE, 
                Manifest.permission.READ_EXTERNAL_STORAGE, 
                "com.termux.permission.RUN_COMMAND"
            }, 9501);
        });
        dialog.show();
    }

    private void showNoticeNotEnoughFreeStorageSpace() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(Helper.getResString(R.string.common_message_insufficient_storage_space_title));
        dialog.setIcon(R.drawable.high_priority_96_red);
        dialog.setMessage(Helper.getResString(R.string.common_message_insufficient_storage_space));
        dialog.setPositiveButton(Helper.getResString(R.string.common_word_ok), null);
        dialog.show();
    }

    public void s() {
        if (storageAccessDenied == null || !storageAccessDenied.isShown()) {
            storageAccessDenied = Snackbar.make(binding.layoutCoordinator, Helper.getResString(R.string.common_message_permission_denied), Snackbar.LENGTH_INDEFINITE);
            storageAccessDenied.setAction(Helper.getResString(R.string.common_word_settings), v -> {
                storageAccessDenied.dismiss();
                ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.WRITE_EXTERNAL_STORAGE, 
                    Manifest.permission.READ_EXTERNAL_STORAGE, 
                    "com.termux.permission.RUN_COMMAND"
                }, 9501);
            });
            storageAccessDenied.setActionTextColor(Color.YELLOW);
            storageAccessDenied.show();
        }
    }
    private void updateBuildNotificationBadge() {
        if (binding == null) return;
        int count = BuildHistoryStore.getUnreadFailureProjectCount(this);
        binding.buildNotificationDot.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        if (count > 0) binding.buildNotificationDot.setText(count > 99 ? "99+" : String.valueOf(count));
    }

}
