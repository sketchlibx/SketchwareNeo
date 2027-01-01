package com.besome.sketch.design;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import android.util.Pair;
import android.view.Menu;
import android.view.MenuItem;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.Toolbar;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.view.GravityCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentPagerAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import a.a.a.wB;

import com.besome.sketch.adapters.JavaFileAdapter;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.common.SrcViewerActivity;
import com.besome.sketch.editor.manage.ManageCollectionActivity;
import com.besome.sketch.editor.manage.ViewSelectorActivity;
import com.besome.sketch.editor.manage.font.ManageFontActivity;
import com.besome.sketch.editor.manage.image.ManageImageActivity;
import com.besome.sketch.editor.manage.library.ManageLibraryActivity;
import com.besome.sketch.editor.manage.sound.ManageSoundActivity;
import com.besome.sketch.editor.LogicEditorActivity;
import com.besome.sketch.editor.manage.view.ManageViewActivity;
import com.besome.sketch.editor.manage.lottie.LottieManagerActivity;
import com.besome.sketch.editor.view.ViewProperty;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.besome.sketch.lib.ui.CustomViewPager;
import com.besome.sketch.tools.CompileLogActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import com.topjohnwu.superuser.Shell;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import org.eclipse.jgit.api.Git;
import org.spongycastle.jce.provider.BouncyCastleProvider;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.security.Security;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import a.a.a.DB;
import a.a.a.GB;
import a.a.a.ProjectBuilder;
import a.a.a.ViewEditorFragment;
import a.a.a.bB;
import a.a.a.bC;
import a.a.a.br;
import a.a.a.cC;
import a.a.a.eC;
import a.a.a.hC;
import a.a.a.jC;
import a.a.a.kC;
import a.a.a.lC;
import a.a.a.mB;
import a.a.a.Ox;
import a.a.a.rs;
import a.a.a.wq;
import a.a.a.yB;
import a.a.a.yq;
import kellinwood.security.zipsigner.ZipSigner;
import kellinwood.security.zipsigner.optional.CustomKeySigner;
import mod.hey.studios.build.BuildSettings;
import mod.jbk.export.GetKeyStoreCredentialsDialog;
import mod.jbk.export.KeystoreRepository;
import mod.jbk.export.ProjectSigningCredentialsStore;
import a.a.a.zy;
import dev.chrisbanes.insetter.Insetter;
import mod.hey.studios.shizuku.ShizukuActions;
import mod.agus.jcoderz.editor.manage.permission.ManagePermissionActivity;
import mod.agus.jcoderz.editor.manage.resource.ManageResourceActivity;
import mod.bobur.FloatingProgressWindow;
import mod.hilal.saif.activities.tools.ConfigActivity;
import mod.hey.studios.activity.managers.assets.ManageAssetsActivity;
import mod.hey.studios.activity.managers.cpp.ManageCppActivity;
import mod.hey.studios.activity.managers.java.ManageJavaActivity;
import mod.hey.studios.code.SrcCodeEditor;
import mod.sketchlibx.settings.AdvancedSettingsBottomSheet;
import mod.sketchlibx.project.history.LocalHistoryActivity;
import mod.sketchlibx.project.history.TimeMachineManager;
import mod.sketchlibx.project.git.GitClientBottomSheet;
import mod.hey.studios.project.ProjectSettings;
import neo.sketchware.buildtools.BuildToolsActivity;
import neo.sketchware.buildtools.RemoteAdbManager;
import mod.sketchlibx.importer.GradleParser;
import mod.sketchlibx.importer.ParsedGradle;
import pro.sketchware.activities.main.fragments.ai.AiToolsBottomSheetDialogFragment;
import pro.sketchware.build.BuildHistoryStore;
import mod.hey.studios.compiler.kotlin.KotlinCompilerBridge;
import mod.hey.studios.project.custom_blocks.CustomBlocksDialog;
import pro.sketchware.activities.settings.CodeShrinkingActivity;
import mod.hey.studios.project.proguard.ProguardHandler;
import mod.hey.studios.project.stringfog.ManageStringFogFragment;
import mod.hey.studios.project.stringfog.StringfogHandler;
import mod.hey.studios.util.Helper;
import mod.hey.studios.util.SystemLogPrinter;
import mod.hilal.saif.activities.android_manifest.AndroidManifestInjection;
import mod.hilal.saif.activities.tools.BlocksManager;
import mod.jbk.build.BuildProgressReceiver;
import mod.jbk.build.BuiltInLibraries;
import mod.jbk.diagnostic.CompileErrorSaver;
import mod.jbk.diagnostic.MissingFileException;
import mod.jbk.util.LogUtil;
import mod.khaled.logcat.LogReaderActivity;
import neo.sketchware.buildtools.RemoteDebugActivity;
import mod.sketchlibx.search.GlobalSearchDialog;
import mod.sketchlibx.search.SearchResult;
import mod.sketchlibx.project.git.GitWorkspace;
import mod.sketchlibx.terminal.TerminalBuildBridge;
import mod.sketchlibx.terminal.TerminalFragment;
import mod.sketchlibx.terminal.TerminalSessionManager;
import neo.sketchware.plugin.PluginManager;
import neo.sketchware.plugin.ui.PluginsTabFragment;
import pro.sketchware.R;
import pro.sketchware.databinding.DesignBinding;
import neo.sketchware.buildtools.AndroidSdkPlatformManager;
import neo.sketchware.buildtools.BuildCacheCleaner;
import pro.sketchware.diagnostics.CrashlyticsReporter;
import pro.sketchware.activities.appcompat.ManageAppCompatActivity;
import pro.sketchware.activities.editor.command.ManageXMLCommandActivity;
import pro.sketchware.activities.editor.view.CodeViewerActivity;
import pro.sketchware.activities.editor.view.ViewCodeEditorActivity;
import pro.sketchware.activities.ide.NeoIdeActivity;
import pro.sketchware.activities.resourceseditor.ResourcesEditorActivity;
import pro.sketchware.dialogs.BuildSettingsBottomSheet;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.FilePathUtil;
import pro.sketchware.activities.editor.gradle.CustomGradleBuildManager;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.apk.ApkSignatures;

public class DesignActivity extends BaseAppCompatActivity implements View.OnClickListener {
    public static String sc_id;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
    private final OnBackPressedCallback designBackCallback = new OnBackPressedCallback(true) {
        @Override
        public void handleOnBackPressed() {
            handleDesignBack();
        }
    };

    public final ActivityResultLauncher<Intent> changeOpenFile = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == Activity.RESULT_OK) {
            assert result.getData() != null;
            projectFile = result.getData().getParcelableExtra("project_file");
            refresh();
        }
    });

    private DesignBinding binding;
    private ImageView xmlLayoutOrientation;
    private boolean B;
    private int currentTabNumber;
    private CustomViewPager viewPager;
    private CoordinatorLayout coordinatorLayout;
    private DrawerLayout drawer;
    private yq q;
    private DB r;
    private DB t;
    private Menu bottomMenu;
    private final ActivityResultLauncher<Intent> versionHistoryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    String restoredScId = DesignActivity.sc_id;
                    finish();
                    Intent intent = new Intent(DesignActivity.this, DesignActivity.class);
                    intent.putExtra("sc_id", restoredScId);
                    startActivity(intent);
                }
            });
    private PopupMenu bottomPopupMenu;
    private DesignOptionsMenu optionsMenu;
    private MaterialButton btnRun;
    private MaterialButton btnOptions;
    private MaterialButton btnDevicePreview;
    private TextView textZoomPercent;
    private PopupWindow previewZoomPopup;
    private boolean previewZoomLocked;
    private View btnAiTools;
    private View aiPreviewTools;
    private View designAppBar;
    private View designBottomBar;
    private boolean previewFullscreen;
    private int appBarVisibility = View.VISIBLE;
    private int bottomBarVisibility = View.VISIBLE;
    private ProjectFileBean projectFile;
    private TextView fileName;
    private String currentJavaFileName;
    private ViewEditorFragment viewTabAdapter;
    private FloatingProgressWindow fProgress;

    private final ActivityResultLauncher<Intent> openCollectionManager = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK) {
            if (viewTabAdapter != null) {
                viewTabAdapter.j();
            }
        }
    });

    private final ActivityResultLauncher<Intent> openResourcesManager = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK) {
            if (viewTabAdapter != null && viewPager.getCurrentItem() == 0) {
                viewTabAdapter.i();
                refreshViewTabAdapter();
            }
        }
    });

    private final ActivityResultLauncher<Intent> openViewCodeEditor = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK) {
            if (viewTabAdapter != null) {
                viewTabAdapter.i();
            }
            refresh();
        }
    });

    private rs eventTabAdapter;
    private br componentTabAdapter;
    private PluginsTabFragment pluginsTabAdapter;
    private boolean pluginsTabEnabled;
    private Toolbar toolbar;

    private final ActivityResultLauncher<Intent> openImageManager = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK) {
            refresh();
        }
    });

    private final ActivityResultLauncher<Intent> openLibraryManager = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK) {
            refresh();
            if (viewTabAdapter != null) {
                viewTabAdapter.n();
            }
        }
    });

    private final ActivityResultLauncher<Intent> openViewManager = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK) {
            refresh();
        }
    });

    private BuildTask currentBuildTask;
    private static volatile BuildTask activeBuildTask;
    private final BroadcastReceiver buildCancelReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (BuildTask.ACTION_CANCEL_BUILD.equals(intent.getAction()) && currentBuildTask != null) {
                String token = intent.getStringExtra("build_token");
                if (token != null && token.equals(currentBuildTask.buildToken)) currentBuildTask.cancelBuild();
            }
        }
    };

    private final TerminalBuildBridge.Host terminalBuildHost = new TerminalBuildBridge.Host() {
        @Override
        public boolean isBuildRunning() {
            return currentBuildTask != null && currentBuildTask.running;
        }

        @Override
        public boolean startBuild(TerminalBuildBridge.Listener listener) {
            if (Looper.myLooper() != Looper.getMainLooper() || isFinishing() || isDestroyed() || isBuildRunning()) return false;
            BuildTask buildTask = new BuildTask(DesignActivity.this, listener);
            currentBuildTask = buildTask;
            buildTask.execute();
            return true;
        }

        @Override
        public void cancelBuild() {
            BuildTask buildTask = currentBuildTask;
            if (buildTask != null && buildTask.running && !buildTask.canceled) buildTask.cancelBuild();
        }
    };

    private void saveVersionCodeInformationToProject() {
        HashMap<String, Object> projectMetadata = lC.b(sc_id);
        if (projectMetadata != null) {
            projectMetadata.put("sketchware_ver", GB.d(getApplicationContext()));
            lC.b(sc_id, projectMetadata);

            String projectFilePath = wq.e() + File.separator + sc_id + File.separator + "project";
            File projectFileActual = new File(projectFilePath);
            if (projectFileActual.exists()) {
                projectFileActual.setLastModified(System.currentTimeMillis());
            }
        }
    }

    private void recoverInterruptedBuildState() {
        BuildTask active = activeBuildTask;
        if (active != null && active.running) return;

        r.a("P1I10", Boolean.FALSE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                for (StatusBarNotification notification : manager.getActiveNotifications()) {
                    if (BuildTask.CHANNEL_ID.equals(notification.getNotification().getChannelId())) {
                        manager.cancel(notification.getId());
                    }
                }
            }
        }
    }

    private void loadProject(boolean haveSavedState) {
        projectFile = getDefaultProjectFile();
        jC.a(sc_id, haveSavedState);
        jC.b(sc_id, haveSavedState);
        kC var2 = jC.d(sc_id, haveSavedState);
        jC.c(sc_id, haveSavedState);
        cC.c(sc_id);
        bC.d(sc_id);
        if (!haveSavedState) {
            var2.f();
            var2.g();
            var2.e();
        }
    }

    private ProjectFileBean getDefaultProjectFile() {
        return jC.b(sc_id).b(ProjectFileBean.DEFAULT_XML_NAME);
    }

    private void refreshFileSelector() {
        if (projectFile == null) {
            projectFile = getDefaultProjectFile();
        }

        String javaFileName = projectFile.getJavaName();
        String xmlFileName = projectFile.getXmlName();

        if (!javaFileName.isEmpty()) {
            currentJavaFileName = javaFileName;
        }

        if (viewPager.getCurrentItem() == 0) {
            if (!ProjectFileBean.DEFAULT_XML_NAME.equals(xmlFileName) && jC.b(sc_id).b(xmlFileName) == null) {
                projectFile = getDefaultProjectFile();
                xmlFileName = ProjectFileBean.DEFAULT_XML_NAME;
            }
            fileName.setText(xmlFileName);
        } else {
            if (!ProjectFileBean.DEFAULT_JAVA_NAME.equals(currentJavaFileName) && jC.b(sc_id).a(currentJavaFileName) == null) {
                projectFile = getDefaultProjectFile();
                currentJavaFileName = ProjectFileBean.DEFAULT_JAVA_NAME;
            }
            fileName.setText(currentJavaFileName);
        }
    }

    private void refreshViewTabAdapter() {
        if (viewTabAdapter != null && projectFile != null) {
            int orientation = projectFile.orientation;
            if (orientation == ProjectFileBean.ORIENTATION_PORTRAIT) {
                xmlLayoutOrientation.setImageResource(R.drawable.ic_screen_portrait_grey600_24dp);
            } else if (orientation == ProjectFileBean.ORIENTATION_LANDSCAPE) {
                xmlLayoutOrientation.setImageResource(R.drawable.ic_screen_landscape_grey600_24dp);
            } else {
                xmlLayoutOrientation.setImageResource(R.drawable.ic_screen_rotation_grey600_24dp);
            }
            viewTabAdapter.initialize(projectFile);
        }
    }

    private void refreshEventTabAdapter() {
        if (eventTabAdapter != null && projectFile != null) {
            eventTabAdapter.setCurrentActivity(projectFile);
            eventTabAdapter.refreshEvents();
        }
    }

    private void refreshComponentTabAdapter() {
        if (componentTabAdapter != null && projectFile != null) {
            componentTabAdapter.setProjectFile(projectFile);
            componentTabAdapter.refreshData();
        }
    }

    private void refresh() {
        refreshFileSelector();
        if (viewPager.getCurrentItem() == 0) {
            refreshViewTabAdapter();
        } else {
            refreshEventTabAdapter();
            refreshComponentTabAdapter();
        }
    }

    public void setTouchEventEnabled(boolean touchEventEnabled) {
        if (touchEventEnabled) {
            viewPager.enableTouchEvent();
        } else {
            viewPager.disableTouchEvent();
        }
    }

    private void indicateCompileErrorOccurred(String projectId, String error) {
        new CompileErrorSaver(projectId).writeLogsToFile(error);
        if (isFinishing() || isDestroyed() || !projectId.equals(sc_id)) return;
        Snackbar snackbar = Snackbar.make(coordinatorLayout, "Show compile log", Snackbar.LENGTH_INDEFINITE);
        snackbar.setAction(Helper.getResString(R.string.common_word_show), v -> {
            if (!mB.a() && !isFinishing() && !isDestroyed() && projectId.equals(sc_id)) {
                snackbar.dismiss();
                Intent intent = new Intent(getApplicationContext(), CompileLogActivity.class);
                intent.putExtra("error", error);
                intent.putExtra("sc_id", projectId);
                intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
            }
        });
        snackbar.show();
    }

    @Override
    public void finish() {
        jC.a();
        cC.a();
        bC.a();
        setResult(RESULT_CANCELED, getIntent());
        super.finish();
    }

    private void checkForUnsavedProjectData() {
        if (jC.c(sc_id).g() || jC.b(sc_id).g() || jC.d(sc_id).q() || jC.a(sc_id).d() || jC.a(sc_id).c()) {
            askIfToRestoreOldUnsavedProjectData();
        }
    }

    private void installBuiltApk() {
        boolean rootInstallEnabled = ConfigActivity.isSettingEnabled(ConfigActivity.SETTING_ROOT_AUTO_INSTALL_PROJECTS);
        boolean shizukuInstallEnabled = ConfigActivity.isSettingEnabled(ConfigActivity.SETTING_SHIZUKU_AUTO_INSTALL);
        File apkFile = new File(q.finalToInstallApkPath);
        if (!apkFile.isFile() || apkFile.length() <= 0L) {
            runOnUiThread(() -> SketchwareUtil.toastError("Build completed, but the signed APK could not be found."));
            return;
        }

        if (!rootInstallEnabled) {
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (shizukuInstallEnabled) installUsingShizuku();
                else requestPackageInstallerInstall();
            });
            return;
        }

        long length = apkFile.length();
        String quotedApkPath = "'" + apkFile.getAbsolutePath().replace("'", "'\\''") + "'";
        Shell.getShell(shell -> {
            if (shell.isRoot()) {
                List<String> stdout = new LinkedList<>();
                List<String> stderr = new LinkedList<>();
                Shell.cmd("cat " + quotedApkPath + " | pm install -r -S " + length)
                        .to(stdout, stderr).submit(result -> runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (result.isSuccess()) {
                                SketchwareUtil.toast("Package installed successfully!");
                                if (ConfigActivity.isSettingEnabled(ConfigActivity.SETTING_ROOT_AUTO_OPEN_AFTER_INSTALLING)) {
                                    Intent launcher = getPackageManager().getLaunchIntentForPackage(q.packageName);
                                    if (launcher != null) startActivity(launcher);
                                    else SketchwareUtil.toastError("Couldn't launch project: no launcher activity was found.");
                                }
                            } else if (shizukuInstallEnabled && ShizukuActions.hasPermission()) {
                                LogUtil.w("DesignActivity", "Root install failed; trying Shizuku. stdout: " + stdout + ", stderr: " + stderr);
                                installUsingShizuku();
                            } else {
                                String sharedErrorMessage = "Failed to install package, result code: " + result.getCode() + ". ";
                                LogUtil.e("DesignActivity", sharedErrorMessage + "stdout: " + stdout + ", stderr: " + stderr);
                                SketchwareUtil.toastError(sharedErrorMessage + "Opening Android installer.", Toast.LENGTH_LONG);
                                requestPackageInstallerInstall();
                            }
                        }));
            } else {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (shizukuInstallEnabled) installUsingShizuku();
                    else {
                        SketchwareUtil.toastError("No root access granted. Continuing with Android package installer.");
                        requestPackageInstallerInstall();
                    }
                });
            }
        });
    }

    private void installUsingShizuku() {
        File apk = new File(q.finalToInstallApkPath);
        boolean launchAfterInstall = ConfigActivity.isSettingEnabled(ConfigActivity.SETTING_SHIZUKU_AUTO_OPEN);
        k();
        ShizukuActions.installApkAndMaybeLaunch(
                this, apk, q.packageName, launchAfterInstall, (success, message) -> {
                    h();
                    if (isFinishing() || isDestroyed()) return;
                    if (success) {
                        SketchwareUtil.toast("Shizuku: " + message);
                    } else {
                        SketchwareUtil.toastError("Shizuku install failed: " + message + ". Opening package installer.");
                        requestPackageInstallerInstall();
                    }
                });
    }

    private void requestPackageInstallerInstall() {
        if (isFinishing() || isDestroyed()) return;
        try {
            File apk = new File(q.finalToInstallApkPath);
            if (!apk.isFile() || apk.length() <= 0L) {
                SketchwareUtil.toastError("The APK is missing or empty.");
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            Uri apkUri = FileProvider.getUriForFile(getApplicationContext(), getApplicationContext().getPackageName() + ".provider", apk);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            startActivity(intent);
        } catch (Exception error) {
            LogUtil.e("DesignActivity", "Could not open package installer", error);
            SketchwareUtil.toastError("Could not open Android package installer: " + error.getMessage());
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }

    private void handleDesignBack() {
        if (viewTabAdapter != null && viewTabAdapter.dismissAddWidget()) return;
        if (drawer != null && drawer.isDrawerVisible(GravityCompat.END)) {
            drawer.closeDrawer(GravityCompat.END);
            return;
        }
        if (viewTabAdapter != null && viewTabAdapter.dismissTreeDrawer()) return;
        if (viewTabAdapter != null && viewTabAdapter.isPropertyViewVisible()) {
            hideViewPropertyView();
            return;
        }
        if (previewFullscreen) {
            setPreviewFullscreen(false);
            return;
        }
        if (currentTabNumber > 0) {
            currentTabNumber--;
            viewPager.setCurrentItem(currentTabNumber);
        } else if (t.c("P12I2")) {
            k();
            saveChangesAndCloseProject();
        } else {
            showSaveBeforeQuittingDialog();
        }
    }

    private void showDevicePreviewSheet() {
        if (currentTabNumber != 0 || viewTabAdapter == null) {
            SketchwareUtil.toast("Device preview settings are available in the layout editor.");
            return;
        }
        View sheet = getLayoutInflater().inflate(R.layout.bottom_sheet_device_preview, null, false);
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        ChipGroup presets = sheet.findViewById(R.id.device_preset_group);
        ChipGroup frames = sheet.findViewById(R.id.device_frame_group);
        TextInputLayout widthLayout = sheet.findViewById(R.id.device_width_layout);
        TextInputLayout heightLayout = sheet.findViewById(R.id.device_height_layout);
        TextInputEditText widthInput = sheet.findViewById(R.id.device_width_input);
        TextInputEditText heightInput = sheet.findViewById(R.id.device_height_input);

        SharedPreferences preferences = getSharedPreferences("design_preview", MODE_PRIVATE);
        String widthKey = "width";
        String heightKey = "height";
        String frameKey = "frame";
        float density = getResources().getDisplayMetrics().density;
        if (density <= 0f) density = 1f;
        int defaultWidth = Math.max(240, Math.round(getResources().getDisplayMetrics().widthPixels / density));
        int defaultHeight = Math.max(400, Math.round(getResources().getDisplayMetrics().heightPixels / density));
        int width = preferences.getInt(widthKey, defaultWidth);
        int height = preferences.getInt(heightKey, defaultHeight);
        boolean phoneFrame = preferences.getBoolean(frameKey, false);
        widthInput.setText(String.valueOf(width));
        heightInput.setText(String.valueOf(height));
        frames.check(phoneFrame ? R.id.chip_frame_phone : R.id.chip_frame_none);

        int presetId = R.id.chip_device_custom;
        if (width == 360 && height == 800) presetId = R.id.chip_device_phone;
        else if (width == 800 && height == 1280) presetId = R.id.chip_device_tablet;
        else if (width == 393 && height == 852) presetId = R.id.chip_device_iphone;
        presets.check(presetId);

        sheet.findViewById(R.id.chip_device_phone).setOnClickListener(v -> {
            widthInput.setText("360");
            heightInput.setText("800");
            presets.check(R.id.chip_device_phone);
        });
        sheet.findViewById(R.id.chip_device_tablet).setOnClickListener(v -> {
            widthInput.setText("800");
            heightInput.setText("1280");
            presets.check(R.id.chip_device_tablet);
        });
        sheet.findViewById(R.id.chip_device_iphone).setOnClickListener(v -> {
            widthInput.setText("393");
            heightInput.setText("852");
            presets.check(R.id.chip_device_iphone);
        });
        sheet.findViewById(R.id.chip_device_custom).setOnClickListener(v -> presets.check(R.id.chip_device_custom));

        Runnable clearErrors = () -> {
            widthLayout.setError(null);
            heightLayout.setError(null);
        };
        widthInput.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) presets.check(R.id.chip_device_custom); });
        heightInput.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) presets.check(R.id.chip_device_custom); });

        View.OnClickListener apply = v -> {
            clearErrors.run();
            int selectedWidth;
            int selectedHeight;
            try {
                selectedWidth = Integer.parseInt(widthInput.getText() == null ? "" : widthInput.getText().toString().trim());
                selectedHeight = Integer.parseInt(heightInput.getText() == null ? "" : heightInput.getText().toString().trim());
            } catch (NumberFormatException error) {
                widthLayout.setError("Enter a valid width");
                heightLayout.setError("Enter a valid height");
                return;
            }
            if (selectedWidth < 200 || selectedWidth > 2000) {
                widthLayout.setError("Use 200–2000 dp");
                return;
            }
            if (selectedHeight < 300 || selectedHeight > 3000) {
                heightLayout.setError("Use 300–3000 dp");
                return;
            }
            boolean usePhoneFrame = frames.getCheckedChipId() == R.id.chip_frame_phone;
            preferences.edit().putInt(widthKey, selectedWidth).putInt(heightKey, selectedHeight)
                    .putBoolean(frameKey, usePhoneFrame).apply();
            viewTabAdapter.setPreviewDeviceSettings(selectedWidth, selectedHeight, usePhoneFrame);
            if (v.getId() == R.id.btn_device_fullscreen) {
                dialog.dismiss();
                setPreviewFullscreen(true);
            } else {
                dialog.dismiss();
            }
        };
        sheet.findViewById(R.id.btn_apply_device).setOnClickListener(apply);
        sheet.findViewById(R.id.btn_device_fullscreen).setOnClickListener(apply);
        dialog.setContentView(sheet);
        dialog.setOnShowListener(ignored -> {
            dialog.getBehavior().setMaxHeight(Math.round(getResources().getDisplayMetrics().heightPixels * 0.82f));
            dialog.getBehavior().setFitToContents(true);
            dialog.getBehavior().setSkipCollapsed(true);
            dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
            if (dialog.getWindow() != null) {
                dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }

    private void setPreviewFullscreen(boolean fullscreen) {
        if (previewFullscreen == fullscreen) return;
        previewFullscreen = fullscreen;
        if (fullscreen) {
            appBarVisibility = designAppBar == null ? View.VISIBLE : designAppBar.getVisibility();
            bottomBarVisibility = designBottomBar == null ? View.VISIBLE : designBottomBar.getVisibility();
            if (designAppBar != null) designAppBar.setVisibility(View.GONE);
            if (designBottomBar != null) designBottomBar.setVisibility(View.GONE);
            if (viewTabAdapter != null) viewTabAdapter.setPreviewFullscreen(true);
        } else {
            if (designAppBar != null) designAppBar.setVisibility(appBarVisibility);
            if (designBottomBar != null) designBottomBar.setVisibility(bottomBarVisibility);
            if (viewTabAdapter != null) viewTabAdapter.setPreviewFullscreen(false);
        }
    }

    public void hideViewPropertyView() {
        if (viewTabAdapter != null) viewTabAdapter.a(false);
    }

    private void saveChangesAndCloseProject() {
        k();
        SaveChangesProjectCloser saveChangesProjectCloser = new SaveChangesProjectCloser(this);
        saveChangesProjectCloser.execute();
    }

    private void saveProject() {
        k();
        ProjectSaver projectSaver = new ProjectSaver(this);
        projectSaver.execute();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = DesignBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        getOnBackPressedDispatcher().addCallback(this, designBackCallback);
        designAppBar = binding.designAppbar;
        designBottomBar = binding.bottomBar;
        if (!isStoragePermissionGranted()) {
            finish();
        }

        if (savedInstanceState == null) {
            sc_id = getIntent().getStringExtra("sc_id");
        } else {
            sc_id = savedInstanceState.getString("sc_id");
        }
        previewZoomLocked = getSharedPreferences("design_preview", MODE_PRIVATE)
                .getBoolean("zoom_locked", false);

        r = new DB(getApplicationContext(), "P1");
        t = new DB(getApplicationContext(), "P12");
        recoverInterruptedBuildState();

        TerminalSessionManager.releaseAllExcept(this, sc_id);
        TerminalBuildBridge.register(sc_id, terminalBuildHost);

        toolbar = binding.toolbar;
        toolbar.setSubtitle(sc_id);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        drawer = binding.drawerLayout;
        drawer.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);

        Insetter.builder().margin(WindowInsetsCompat.Type.navigationBars()).applyToView(binding.container);

        coordinatorLayout = binding.layoutCoordinator;
        fileName = binding.fileName;

        binding.fileNameContainer.setOnClickListener(this);
        btnDevicePreview = binding.btnDevicePreview;
        btnDevicePreview.setOnClickListener(v -> showDevicePreviewSheet());
        aiPreviewTools = binding.layoutAiPreviewTools;
        textZoomPercent = binding.textZoomPercent;
        binding.btnZoomOut.setOnClickListener(v -> stepPreviewZoom(-0.1f));
        binding.btnZoomIn.setOnClickListener(v -> stepPreviewZoom(0.1f));
        textZoomPercent.setOnClickListener(v -> {
            if (currentTabNumber != 0 || viewTabAdapter == null || previewZoomLocked) return;
            viewTabAdapter.setPreviewZoomPercent(100);
            textZoomPercent.setText("100%");
        });
        textZoomPercent.setOnLongClickListener(v -> {
            showPreviewZoomPopup(v);
            return true;
        });
        binding.btnCanvas.setOnClickListener(v -> {
            if (viewTabAdapter != null) viewTabAdapter.showCanvasSettings();
        });
        btnAiTools = binding.btnAiTools;
        btnAiTools.setOnClickListener(v -> showAiToolsSheet());

        btnRun = binding.btnRun;
        btnRun.setOnClickListener(v -> {
            if (currentBuildTask != null && currentBuildTask.running) {
                if (!currentBuildTask.canceled && !currentBuildTask.isBuildFinished) {
                    currentBuildTask.cancelBuild();
                } else {
                    Snackbar.make(btnRun, "The previous build is finishing. Run again when it has stopped.", Snackbar.LENGTH_LONG).show();
                }
                return;
            }

            BuildTask buildTask = new BuildTask(this);
            currentBuildTask = buildTask;
            buildTask.execute();
        });
        if (savedInstanceState == null && getIntent().getBooleanExtra("auto_build", false)) {
            getIntent().removeExtra("auto_build");
            btnRun.post(() -> {
                if (!isFinishing() && btnRun != null && btnRun.isAttachedToWindow()) {
                    btnRun.performClick();
                }
            });
        }

        btnOptions = binding.btnOptions;
        btnOptions.setOnClickListener(v -> optionsMenu.show(btnOptions));

        bottomPopupMenu = new PopupMenu(this, btnOptions);
        bottomMenu = bottomPopupMenu.getMenu();

        bottomMenu.add(Menu.NONE, 1, Menu.NONE, "Build Settings").setOnMenuItemClickListener(item -> {
            BuildSettingsBottomSheet sheet = BuildSettingsBottomSheet.newInstance(sc_id);
            sheet.show(getSupportFragmentManager(), BuildSettingsBottomSheet.TAG);
            return true;
        });

        bottomMenu.add(Menu.NONE, 99, Menu.NONE, "Advanced Settings").setOnMenuItemClickListener(item -> {
            AdvancedSettingsBottomSheet advSheet = new AdvancedSettingsBottomSheet(sc_id, currentJavaFileName, this);
            advSheet.show(getSupportFragmentManager(), "AdvancedSettings");
            return true;
        });

        bottomMenu.add(Menu.NONE, 2, Menu.NONE, "Clean temporary files").setVisible(false).setOnMenuItemClickListener(item -> {
            new Thread(() -> {
                FileUtil.deleteFile(q.projectMyscPath);
                updateBottomMenu();
                runOnUiThread(() -> SketchwareUtil.toast("Done cleaning temporary files!"));
            }).start();
            return true;
        });

        bottomMenu.add(Menu.NONE, 3, Menu.NONE, "Last compile error").setOnMenuItemClickListener(item -> {
            new CompileErrorSaver(sc_id).showLastErrors(this);
            return true;
        });

        bottomMenu.add(Menu.NONE, 5, Menu.NONE, "Show source code").setOnMenuItemClickListener(item -> {
            showCurrentActivitySrcCode();
            return true;
        });

        bottomMenu.add(Menu.NONE, 9, Menu.NONE, "Edit Custom Java")
            .setVisible(false)
            .setOnMenuItemClickListener(item -> {
                toCustomJavaEditor();
                return true;
        });

        bottomMenu.add(Menu.NONE, 4, Menu.NONE, "Install last built APK").setVisible(false).setOnMenuItemClickListener(item -> {
            if (FileUtil.isExistFile(q.finalToInstallApkPath)) {
                installBuiltApk();
            } else SketchwareUtil.toast("APK doesn't exist anymore");
            return true;
        });

        bottomMenu.add(Menu.NONE, 6, Menu.NONE, "APK signatures").setVisible(false).setOnMenuItemClickListener(item -> {
            ApkSignatures apkSignatures = new ApkSignatures(this, q.finalToInstallApkPath);
            apkSignatures.showSignaturesDialog();
            return true;
        });

        bottomMenu.add(Menu.NONE, 7, Menu.NONE, "Direct XML editor").setOnMenuItemClickListener(item -> {
            toViewCodeEditor();
            return true;
        });



        boolean isVersionHistoryEnabled = new ProjectSettings(sc_id).getValue("enable_version_history", "false").equals("true");
        bottomMenu.add(Menu.NONE, 8, Menu.NONE, "Version History")
            .setVisible(isVersionHistoryEnabled)
            .setOnMenuItemClickListener(item -> {
                Intent intent = new Intent(DesignActivity.this, LocalHistoryActivity.class);
        intent.putExtra("sc_id", sc_id);
        versionHistoryLauncher.launch(intent);
        return true;
        });

        bottomMenu.add(Menu.NONE, 11, Menu.NONE, "Wireless debugging").setOnMenuItemClickListener(item -> {
            Intent intent = new Intent(this, RemoteDebugActivity.class);
            intent.putExtra("sc_id", sc_id);
            startActivity(intent);
            return true;
        });

        bottomMenu.add(Menu.NONE, 10, Menu.NONE, "Git Client").setOnMenuItemClickListener(item -> {
            checkAndInitGit();
            return true;
        });

        optionsMenu = new DesignOptionsMenu(this, bottomMenu);
        optionsMenu.setOnDismissListener(() -> btnOptions.setChecked(false));

        xmlLayoutOrientation = binding.imgOrientation;
        viewPager = binding.viewpager;
        viewPager.setAdapter(new ViewPagerAdapter(getSupportFragmentManager()));
        viewPager.setOffscreenPageLimit(3);
        viewPager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            private int scrollState = ViewPager.SCROLL_STATE_IDLE;
            private boolean pendingRefresh;

            @Override
            public void onPageScrollStateChanged(int state) {
                scrollState = state;
                if (state == ViewPager.SCROLL_STATE_IDLE && pendingRefresh) {
                    pendingRefresh = false;
                    refresh();
                }
            }

            @Override
            public void onPageSelected(int position) {
                if (currentTabNumber == 1) {
                    if (eventTabAdapter != null) eventTabAdapter.c();
                } else if (currentTabNumber == 2 && componentTabAdapter != null) {
                    componentTabAdapter.unselectAll();
                }

                updateSourceMenuVisibility(position);
                if (aiPreviewTools != null) {
                    aiPreviewTools.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
                }

                if (position == 0) {
                    if (viewTabAdapter != null) {
                        textZoomPercent.setText(viewTabAdapter.getPreviewZoomPercent() + "%");
                        viewTabAdapter.showHidePropertyView(true);
                        xmlLayoutOrientation.setImageResource(R.drawable.ic_mtrl_screen);
                    }
                } else {
                    if (viewTabAdapter != null) {
                        xmlLayoutOrientation.setImageResource(R.drawable.ic_mtrl_code);
                        viewTabAdapter.showHidePropertyView(false);
                    }
                }
                if (scrollState == ViewPager.SCROLL_STATE_IDLE) {
                    refresh();
                } else {
                    pendingRefresh = true;
                }
                currentTabNumber = position;
                invalidateOptionsMenu();
            }
        });
        updateSourceMenuVisibility(viewPager.getCurrentItem());
        aiPreviewTools.setVisibility(viewPager.getCurrentItem() == 0 ? View.VISIBLE : View.GONE);
        viewPager.getAdapter().notifyDataSetChanged();
        binding.tabLayout.setupWithViewPager(viewPager);

        IntentFilter filter = new IntentFilter(BuildTask.ACTION_CANCEL_BUILD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(buildCancelReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(buildCancelReceiver, filter);
        }

        fProgress = new FloatingProgressWindow();
    }

private void checkAndInitGit() {
        String gitWorkspacePath = FileUtil.getExternalStorageDir() + "/.sketchware/data/" + sc_id + "/git_workspace";
        File gitWorkspace = new File(gitWorkspacePath);
        File gitDir = new File(gitWorkspace, ".git");

        if (!gitDir.exists() || !gitDir.isDirectory()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Initialize Git Repository")
                    .setMessage("This project does not have a Git repository yet. It will be created safely in a permanent workspace away from junk files:\n" + gitWorkspacePath)
                    .setPositiveButton("Initialize", (dialog, which) -> {
                        try {
                            GitWorkspace.initialize(gitWorkspace);

                            SketchwareUtil.toast("Git Repository Initialized Safely!");
                            openGitClient();
                        } catch (Exception e) {
                            SketchwareUtil.toastError("Failed to init Git: " + e.getMessage());
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            openGitClient();
        }
    }

    private void openGitClient() {
        GitClientBottomSheet sheet = new GitClientBottomSheet(sc_id);
        sheet.show(getSupportFragmentManager(), "GitClient");
    }

    private boolean isDebugApkExists() {
        if (q != null) return FileUtil.isExistFile(q.finalToInstallApkPath);
        return false;
    }

    private void updateBottomMenu() {
        if (bottomMenu != null) {
            handler.post(() -> {
                bottomMenu.findItem(2).setVisible(q != null && FileUtil.isExistFile(q.projectMyscPath));
                var isDebugApkExists = isDebugApkExists();
                bottomMenu.findItem(4).setVisible(isDebugApkExists);
                bottomMenu.findItem(6).setVisible(isDebugApkExists);
            });
        }
    }


    private void updateSourceMenuVisibility(int position) {
        if (bottomMenu == null) return;
        boolean customJavaEnabled = new ProjectSettings(sc_id)
                .getValue(ProjectSettings.SETTING_ENABLE_CUSTOM_JAVA, "false")
                .equals("true");
        boolean codeTab = position != 0;
        bottomMenu.findItem(7).setVisible(position == 0);
        bottomMenu.findItem(5).setVisible(position == 0 || (codeTab && !customJavaEnabled));
        bottomMenu.findItem(9).setVisible(codeTab && customJavaEnabled);
    }

    public void refreshAdvancedSettingsUI() {
        if (bottomMenu == null) return;
        handler.post(() -> updateSourceMenuVisibility(currentTabNumber));
        invalidateOptionsMenu();
    }

    @Override
    public void onDestroy() {
        TerminalBuildBridge.unregister(sc_id, terminalBuildHost);
        if (optionsMenu != null) optionsMenu.dismissNow();
        super.onDestroy();
        if (isFinishing()) TerminalSessionManager.releaseProject(this, sc_id);
        unregisterReceiver(buildCancelReceiver);
        if (fProgress != null) fProgress.exit();
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (ConfigActivity.isSettingEnabled(ConfigActivity.SETTING_FLOATING_PROGRESS_WINDOW)
                && Settings.canDrawOverlays(this)
                && currentBuildTask != null && !currentBuildTask.canceled && !currentBuildTask.isBuildFinished
                && fProgress != null) {
            fProgress.start(getApplicationContext());
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.design_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.design_actionbar_titleopen_drawer) {
            if (!drawer.isDrawerOpen(GravityCompat.END)) {
                drawer.openDrawer(GravityCompat.END);
            }
        } else if (itemId == R.id.design_option_menu_title_save_project) {
            saveProject();
        } else if (itemId == R.id.design_option_menu_search) {
            handleSearchIconClick();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void handleSearchIconClick() {
        if (currentTabNumber == 1) {
            showEventSearchPopup();
        } else {
            openGlobalSearch();
        }
    }


    private void openGlobalSearch() {
        GlobalSearchDialog dialog = new GlobalSearchDialog(sc_id, this);
        dialog.show(getSupportFragmentManager(), "GlobalSearch");
    }

    private void showEventSearchPopup() {
        View anchor = toolbar.findViewById(R.id.design_option_menu_search);
        if (anchor == null) anchor = toolbar;

        PopupMenu searchPopupMenu = new PopupMenu(this, anchor);
        searchPopupMenu.getMenu().add(Menu.NONE, 1, Menu.NONE, "Global Search");
        searchPopupMenu.getMenu().add(Menu.NONE, 2, Menu.NONE, Helper.getResString(R.string.logic_search_events));
        searchPopupMenu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                openGlobalSearch();
            } else if (item.getItemId() == 2) {
                if (eventTabAdapter != null) eventTabAdapter.toggleSearchBar();
            }
            return true;
        });
        searchPopupMenu.show();
    }

    @Override
    public void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        k();

        HashMap<String, Object> projectInfo = lC.b(sc_id);
        getSupportActionBar().setTitle(yB.c(projectInfo, "my_ws_name"));
        q = new yq(getApplicationContext(), wq.d(sc_id), projectInfo);

        try {
            ProjectLoader projectLoader = new ProjectLoader(this, savedInstanceState);
            projectLoader.execute();
        } catch (Exception e) {
            crashlytics.log("ProjectLoader failed");
            crashlytics.recordException(e);
        } finally {
            SystemLogPrinter.stop();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isStoragePermissionGranted()) finish();
        long freeMegabytes = GB.c();
        if (freeMegabytes < 100L && freeMegabytes > 0L) warnAboutInsufficientStorageSpace();
        if (fProgress != null) fProgress.stop();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        outState.putString("sc_id", sc_id);
        super.onSaveInstanceState(outState);
        if (!isStoragePermissionGranted()) finish();
        if (!B) {
            UnsavedChangesSaver unsavedChangesSaver = new UnsavedChangesSaver(this);
            unsavedChangesSaver.execute();
        }
    }

    @Override
    public void onClick(View view) {
        if (view.getId() == R.id.file_name_container) {
            if (viewPager.getCurrentItem() == 0) showAvailableViews();
            else showAvailableJavaFiles();
        }
    }

    private void showSaveBeforeQuittingDialog() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(Helper.getResString(R.string.design_quit_title_exit_projet));
        dialog.setIcon(R.drawable.ic_mtrl_exit);
        dialog.setMessage(Helper.getResString(R.string.design_quit_message_confirm_save));
        dialog.setPositiveButton(Helper.getResString(R.string.design_quit_button_save_and_exit), (v, which) -> {
            if (!mB.a()) {
                v.dismiss();
                try {
                    saveChangesAndCloseProject();
                } catch (Exception e) {
                    crashlytics.recordException(e);
                    h();
                }
            }
        });
        dialog.setNegativeButton(Helper.getResString(R.string.common_word_exit), (v, which) -> {
            if (!mB.a()) {
                v.dismiss();
                try {
                    k();
                    DiscardChangesProjectCloser discardChangesProjectCloser = new DiscardChangesProjectCloser(this);
                    discardChangesProjectCloser.execute();
                } catch (Exception e) {
                    crashlytics.recordException(e);
                    h();
                }
            }
        });
        dialog.setNeutralButton(Helper.getResString(R.string.common_word_cancel), null);
        dialog.show();
    }

    private void warnAboutInsufficientStorageSpace() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setTitle(Helper.getResString(R.string.common_word_warning));
        dialog.setIcon(R.drawable.break_warning_96_red);
        dialog.setMessage(Helper.getResString(R.string.common_message_insufficient_storage_space));
        dialog.setPositiveButton(Helper.getResString(R.string.common_word_ok), null);
        dialog.show();
    }

    private void askIfToRestoreOldUnsavedProjectData() {
        B = true;
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(this);
        dialog.setIcon(R.drawable.ic_mtrl_history);
        dialog.setTitle(Helper.getResString(R.string.design_restore_data_title));
        dialog.setMessage(Helper.getResString(R.string.design_restore_data_message_confirm));
        dialog.setPositiveButton(Helper.getResString(R.string.common_word_restore), (v, which) -> {
            if (!mB.a()) {
                boolean g = jC.c(sc_id).g();
                boolean g2 = jC.b(sc_id).g();
                boolean q = jC.d(sc_id).q();
                boolean d = jC.a(sc_id).d();
                boolean c = jC.a(sc_id).c();
                if (g) jC.c(sc_id).h();
                if (g2) jC.b(sc_id).h();
                if (q) jC.d(sc_id).r();
                if (d) jC.a(sc_id).h();
                if (c) jC.a(sc_id).f();
                if (g) {
                    jC.b(sc_id).a(jC.c(sc_id));
                    jC.a(sc_id).a(jC.c(sc_id).d());
                }
                if (g2 || g) jC.a(sc_id).a(jC.b(sc_id));
                if (q) {
                    jC.a(sc_id).c(jC.d(sc_id));
                    jC.a(sc_id).a(jC.d(sc_id));
                }
                refresh();
                B = false;
                v.dismiss();
            }
        });
        dialog.setNegativeButton(Helper.getResString(R.string.common_word_no), (v, which) -> {
            B = false;
            v.dismiss();
        });
        dialog.setCancelable(false);
        dialog.show();
    }

    private void showCurrentActivitySrcCode() {
        if (projectFile == null) return;
        k();
        new Thread(() -> {
            var filename = currentTabNumber == 0 ? projectFile.getXmlName() : Helper.getText(fileName);
            var code = new yq(getApplicationContext(), sc_id).getFileSrc(filename, jC.b(sc_id), jC.a(sc_id), jC.c(sc_id));
            runOnUiThread(() -> {
                if (isFinishing()) return;
                h();
                if (code.isEmpty()) {
                    SketchwareUtil.toast("Failed to generate source.");
                    return;
                }
                var scheme = filename.endsWith(".xml") ? CodeViewerActivity.SCHEME_XML : CodeViewerActivity.SCHEME_JAVA;
                launchActivity(CodeViewerActivity.class, null, new Pair<>("code", code), new Pair<>("sc_id", sc_id), new Pair<>("scheme", scheme));
            });
        }).start();
    }

    public boolean isPreviewZoomLocked() {
        return previewZoomLocked;
    }

    public void onPreviewZoomChanged(int percent) {
        if (textZoomPercent != null) textZoomPercent.setText(percent + "%");
    }

    public void setPreviewToolsVisible(boolean visible) {
        if (aiPreviewTools == null) return;
        aiPreviewTools.setVisibility(visible && viewPager.getCurrentItem() == 0 ? View.VISIBLE : View.GONE);
    }

    private void stepPreviewZoom(float delta) {
        if (currentTabNumber != 0 || viewTabAdapter == null || previewZoomLocked) return;
        textZoomPercent.setText(viewTabAdapter.stepPreviewZoom(delta) + "%");
    }

    private int previewZoomDp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable previewZoomRowBackground(boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(ThemeUtils.getColor(this,
                selected ? R.attr.colorPrimaryContainer : R.attr.colorSurfaceContainerHigh));
        drawable.setCornerRadius(previewZoomDp(14));
        return drawable;
    }

    private void showPreviewZoomPopup(View anchor) {
        if (currentTabNumber != 0 || viewTabAdapter == null) return;
        if (previewZoomPopup != null && previewZoomPopup.isShowing()) previewZoomPopup.dismiss();

        int currentPercent = Math.max(25, Math.min(200, viewTabAdapter.getPreviewZoomPercent()));
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(ThemeUtils.getColor(this, R.attr.colorSurfaceContainer));
        card.setStrokeColor(ThemeUtils.getColor(this, R.attr.colorOutlineVariant));
        card.setStrokeWidth(previewZoomDp(1));
        card.setRadius(previewZoomDp(24));
        card.setCardElevation(previewZoomDp(8));
        card.setUseCompatPadding(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(previewZoomDp(12), previewZoomDp(10), previewZoomDp(12), previewZoomDp(10));
        card.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Preview zoom");
        title.setTextSize(15f);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        title.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurface));
        heading.addView(title, new LinearLayout.LayoutParams(0, previewZoomDp(30), 1f));
        TextView currentValue = new TextView(this);
        currentValue.setText(currentPercent + "%");
        currentValue.setTextSize(14f);
        currentValue.setTypeface(currentValue.getTypeface(), Typeface.BOLD);
        currentValue.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        currentValue.setTextColor(ThemeUtils.getColor(this, R.attr.colorPrimary));
        heading.addView(currentValue, new LinearLayout.LayoutParams(previewZoomDp(58), previewZoomDp(30)));
        content.addView(heading);

        final int[] presetValues = {68, 94, 100};
        final String[] presetNames = {"Fit screen", "Fit width", "Actual size"};
        final LinearLayout[] presetRows = new LinearLayout[presetValues.length];
        final TextView[] presetLabels = new TextView[presetValues.length];
        final TextView[] presetPercents = new TextView[presetValues.length];
        final Slider zoomSlider = new Slider(this);
        for (int i = 0; i < presetValues.length; i++) {
            final int percent = presetValues[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(previewZoomDp(12), 0, previewZoomDp(12), 0);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, previewZoomDp(38));
            rowParams.topMargin = previewZoomDp(4);
            content.addView(row, rowParams);
            TextView label = new TextView(this);
            label.setText(presetNames[i]);
            label.setTextSize(13f);
            row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            TextView percentText = new TextView(this);
            percentText.setText(percent + "%");
            percentText.setTextSize(13f);
            percentText.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            row.addView(percentText, new LinearLayout.LayoutParams(previewZoomDp(54), ViewGroup.LayoutParams.MATCH_PARENT));
            presetRows[i] = row;
            presetLabels[i] = label;
            presetPercents[i] = percentText;
            row.setOnClickListener(v -> {
                if (previewZoomLocked) return;
                viewTabAdapter.setPreviewZoomPercent(percent);
                textZoomPercent.setText(percent + "%");
                currentValue.setText(percent + "%");
                zoomSlider.setValue(percent);
                updatePreviewZoomPresetStyles(presetValues, presetRows, presetLabels, presetPercents, percent);
            });
        }

        TextView sliderLabel = new TextView(this);
        sliderLabel.setText("Custom zoom");
        sliderLabel.setTextSize(13f);
        sliderLabel.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
        LinearLayout.LayoutParams sliderLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sliderLabelParams.topMargin = previewZoomDp(9);
        content.addView(sliderLabel, sliderLabelParams);

        zoomSlider.setValueFrom(25f);
        zoomSlider.setValueTo(200f);
        zoomSlider.setStepSize(1f);
        zoomSlider.setValue(currentPercent);
        LinearLayout.LayoutParams sliderParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, previewZoomDp(34));
        content.addView(zoomSlider, sliderParams);

        CheckBox lockZoom = new CheckBox(this);
        lockZoom.setText("Lock zoom level");
        lockZoom.setTextSize(13f);
        lockZoom.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurface));
        lockZoom.setChecked(previewZoomLocked);
        LinearLayout.LayoutParams lockParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, previewZoomDp(36));
        lockParams.topMargin = previewZoomDp(2);
        content.addView(lockZoom, lockParams);

        MaterialButton fullscreenButton = new MaterialButton(this);
        fullscreenButton.setText(previewFullscreen ? "Exit full screen" : "Full screen");
        fullscreenButton.setTextSize(13f);
        fullscreenButton.setInsetTop(0);
        fullscreenButton.setInsetBottom(0);
        fullscreenButton.setBackgroundTintList(ColorStateList.valueOf(
                ThemeUtils.getColor(this, R.attr.colorPrimaryContainer)));
        fullscreenButton.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnPrimaryContainer));
        LinearLayout.LayoutParams fullscreenParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, previewZoomDp(38));
        fullscreenParams.topMargin = previewZoomDp(3);
        content.addView(fullscreenButton, fullscreenParams);
        fullscreenButton.setOnClickListener(v -> {
            setPreviewFullscreen(!previewFullscreen);
            if (previewZoomPopup != null) previewZoomPopup.dismiss();
        });

        Runnable updateLockState = () -> {
            boolean enabled = !previewZoomLocked;
            zoomSlider.setEnabled(enabled);
            for (LinearLayout row : presetRows) row.setEnabled(enabled);
            updatePreviewZoomPresetStyles(presetValues, presetRows, presetLabels, presetPercents,
                    viewTabAdapter.getPreviewZoomPercent());
        };
        lockZoom.setOnCheckedChangeListener((button, checked) -> {
            previewZoomLocked = checked;
            getSharedPreferences("design_preview", MODE_PRIVATE).edit()
                    .putBoolean("zoom_locked", checked).apply();
            updateLockState.run();
        });
        zoomSlider.addOnChangeListener((slider, value, fromUser) -> {
            int percent = Math.round(value);
            viewTabAdapter.setPreviewZoomPercent(percent);
            textZoomPercent.setText(percent + "%");
            currentValue.setText(percent + "%");
            updatePreviewZoomPresetStyles(presetValues, presetRows, presetLabels, presetPercents, percent);
        });
        updateLockState.run();

        View decor = getWindow().getDecorView();
        Rect visibleFrame = new Rect();
        decor.getWindowVisibleDisplayFrame(visibleFrame);
        int popupWidth = Math.max(1, Math.min(previewZoomDp(320),
                visibleFrame.width() - previewZoomDp(16)));
        card.measure(View.MeasureSpec.makeMeasureSpec(popupWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int maxPopupHeight = Math.max(1, visibleFrame.height() - previewZoomDp(16));
        int measuredHeight = card.getMeasuredHeight();
        View popupContent = card;
        int popupHeight = Math.min(measuredHeight, maxPopupHeight);
        if (measuredHeight > maxPopupHeight) {
            android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
            scrollView.setFillViewport(false);
            scrollView.setVerticalScrollBarEnabled(true);
            scrollView.setClipToPadding(false);
            scrollView.addView(card, new android.widget.ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            popupContent = scrollView;
        }
        previewZoomPopup = new PopupWindow(popupContent, popupWidth, popupHeight, true);
        previewZoomPopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        previewZoomPopup.setOutsideTouchable(true);
        previewZoomPopup.setElevation(previewZoomDp(8));
        previewZoomPopup.setOnDismissListener(() -> previewZoomPopup = null);
        int[] anchorLocation = new int[2];
        int[] decorLocation = new int[2];
        anchor.getLocationOnScreen(anchorLocation);
        decor.getLocationOnScreen(decorLocation);
        int margin = previewZoomDp(8);
        int screenX = anchorLocation[0] + anchor.getWidth() - popupWidth;
        screenX = Math.max(visibleFrame.left + margin,
                Math.min(screenX, visibleFrame.right - popupWidth - margin));
        int screenY = anchorLocation[1] - popupHeight - margin;
        if (screenY < visibleFrame.top + margin) {
            screenY = Math.min(anchorLocation[1] + anchor.getHeight() + margin,
                    visibleFrame.bottom - popupHeight - margin);
        }
        screenY = Math.max(visibleFrame.top + margin,
                Math.min(screenY, visibleFrame.bottom - popupHeight - margin));
        int x = screenX - decorLocation[0];
        int y = screenY - decorLocation[1];
        previewZoomPopup.showAtLocation(decor, Gravity.TOP | Gravity.LEFT, x, y);
    }

    private void updatePreviewZoomPresetStyles(int[] values, LinearLayout[] rows, TextView[] labels,
                                               TextView[] percentages, int currentPercent) {
        for (int i = 0; i < values.length; i++) {
            boolean selected = values[i] == currentPercent;
            rows[i].setBackground(previewZoomRowBackground(selected));
            int textColor = ThemeUtils.getColor(this,
                    selected ? R.attr.colorOnPrimaryContainer : R.attr.colorOnSurface);
            labels[i].setTextColor(textColor);
            percentages[i].setTextColor(textColor);
            rows[i].setAlpha(rows[i].isEnabled() ? 1f : 0.55f);
        }
    }

    public void closeDesignDrawer() {
        if (drawer != null && drawer.isDrawerVisible(GravityCompat.END)) {
            drawer.closeDrawer(GravityCompat.END);
        }
    }

    private void showAiToolsSheet() {
        AiToolsBottomSheetDialogFragment.newInstance()
                .show(getSupportFragmentManager(), "design_ai_tools");
    }

    public void refreshProjectAfterAiChange() {
        if (isFinishing() || isDestroyed() || viewPager == null || sc_id == null) return;
        String previousXmlName = projectFile == null ? ProjectFileBean.DEFAULT_XML_NAME : projectFile.getXmlName();
        String previousJavaName = currentJavaFileName;
        // AI writes directly to the project files. Recreate the editor's managers so adapters,
        // event lists and component lists no longer point at the pre-update in-memory snapshot.
        B = false;
        jC.a();
        cC.a();
        bC.a();
        loadProject(false);
        ProjectFileBean restoredSelection = jC.b(sc_id).b(previousXmlName);
        projectFile = restoredSelection == null ? getDefaultProjectFile() : restoredSelection;
        if (previousJavaName != null && !previousJavaName.trim().isEmpty()
                && jC.b(sc_id).a(previousJavaName) != null) {
            currentJavaFileName = previousJavaName;
        } else {
            currentJavaFileName = projectFile == null ? ProjectFileBean.DEFAULT_JAVA_NAME : projectFile.getJavaName();
        }
        refresh();
    }

    private String readAiSource(String projectId, String fileName, int maxChars) {
        if (projectId == null || fileName == null || fileName.trim().isEmpty()) return "";
        try {
            String source = new yq(getApplicationContext(), projectId).getFileSrc(fileName, jC.b(projectId), jC.a(projectId), jC.c(projectId));
            if (source == null) return "";
            String safe = source.replaceAll("(?i)(api[_-]?key|access[_-]?token|client[_-]?secret|password|secret)([\"']?\\s*[:=]\\s*[\"'])[^\"']*([\"'])", "$1$2[redacted]$3");
            if (safe.length() > maxChars) safe = safe.substring(0, maxChars) + "\n[Source truncated for AI context]";
            return safe;
        } catch (Exception ignored) {
            return "";
        }
    }

    private void toCustomJavaEditor() {
        if (projectFile == null) return;

        boolean isCustomJavaEnabled = new ProjectSettings(sc_id).getValue(ProjectSettings.SETTING_ENABLE_CUSTOM_JAVA, "false").equals("true");
        if (!isCustomJavaEnabled) {
            SketchwareUtil.toastError("Custom Java is disabled. Enable it in Advanced Settings first.");
            return;
        }

        k();
        new Thread(() -> {
            String tempJavaFileName = projectFile.getJavaName();
            if (tempJavaFileName == null || tempJavaFileName.isEmpty()) {
                tempJavaFileName = currentJavaFileName;
            }

            if (tempJavaFileName == null || tempJavaFileName.isEmpty()) {
                runOnUiThread(() -> { h(); SketchwareUtil.toastError("No Java file selected"); });
                return;
            }

            final String javaFileName = tempJavaFileName;

            String customJavaDir = FileUtil.getExternalStorageDir() + "/.sketchware/data/" + sc_id + "/custom_java/";
            FileUtil.makeDir(customJavaDir);
            String customJavaPath = customJavaDir + javaFileName;

            if (!FileUtil.isExistFile(customJavaPath)) {
                String source = new yq(getApplicationContext(), sc_id).getFileSrc(javaFileName, jC.b(sc_id), jC.a(sc_id), jC.c(sc_id));
                FileUtil.writeFile(customJavaPath, source);
            }

            runOnUiThread(() -> {
                if (isFinishing()) return;
                h();
                Intent intent = new Intent(DesignActivity.this, SrcCodeEditor.class);
                intent.putExtra("content", customJavaPath);
                intent.putExtra("title", "Custom " + javaFileName);
                intent.putExtra("sc_id", sc_id);
                startActivity(intent);
            });
        }).start();
    }

    private void showAvailableJavaFiles() {
        var dialog = new MaterialAlertDialogBuilder(this).create();
        dialog.setTitle(R.string.design_file_selector_title_java);
        dialog.setIcon(R.drawable.ic_mtrl_java);
        View customView = wB.a(this, R.layout.file_selector_popup_select_java);
        RecyclerView recyclerView = customView.findViewById(R.id.file_list);
        recyclerView.setLayoutManager(new LinearLayoutManager(getApplicationContext(), RecyclerView.VERTICAL, false));
        var adapter = new JavaFileAdapter(sc_id);
        adapter.setOnItemClickListener(projectFileBean -> {
            projectFile = projectFileBean;
            refreshFileSelector();
            refreshEventTabAdapter();
            refreshComponentTabAdapter();
            dialog.dismiss();
        });
        recyclerView.setAdapter(adapter);
        dialog.setView(customView);
        dialog.show();
    }

    private void showAvailableViews() {
        Intent intent = new Intent(getApplicationContext(), ViewSelectorActivity.class);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("current_xml", projectFile.getXmlName());
        intent.putExtra("is_custom_view", projectFile.fileType == 1 || projectFile.fileType == 2);
        changeOpenFile.launch(intent);
    }

    void toNeoIde() {
        launchActivity(NeoIdeActivity.class, openViewCodeEditor);
    }

    void toViewCodeEditor() {
        if (projectFile == null) return;
        k();
        new Thread(() -> {
            String filename = Helper.getText(fileName);
            var xmlGenerator = new Ox(q.N, projectFile);
            var projectDataManager = jC.a(sc_id);
            var viewBeans = projectDataManager.d(filename);
            var viewFab = projectDataManager.h(filename);
            xmlGenerator.setExcludeAppCompat(true);
            xmlGenerator.a(eC.a(viewBeans), viewFab);
            String content = xmlGenerator.b();
            runOnUiThread(() -> {
                if (isFinishing()) return;
                h();
                launchActivity(ViewCodeEditorActivity.class, openViewCodeEditor, new Pair<>("title", filename), new Pair<>("content", content));
            });
        }).start();
    }

    void toLogReader() {
        Intent intent = new Intent(getApplicationContext(), LogReaderActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        if (q != null && q.packageName != null) intent.putExtra("project_package", q.packageName);
        startActivity(intent);
    }

    void toCollectionManager() { launchActivity(ManageCollectionActivity.class, openCollectionManager); }

    void toAndroidManifestManager() {
        if (projectFile == null) return;
        launchActivity(AndroidManifestInjection.class, null, new Pair<>("file_name", currentJavaFileName));
    }

    void toAppCompatInjectionManager() { if (projectFile != null) launchActivity(ManageAppCompatActivity.class, null, new Pair<>("file_name", projectFile.getXmlName())); }
    void toAssetManager() { launchActivity(ManageAssetsActivity.class, null); }
    void toCppManager()   { launchActivity(ManageCppActivity.class,   null, new Pair<>("pkgName", q.packageName)); }
    void toCustomBlocksViewer() { new CustomBlocksDialog().show(this, sc_id); }
    void toJavaManager() { launchActivity(ManageJavaActivity.class, null, new Pair<>("pkgName", q.packageName)); }
    void toPermissionManager() { launchActivity(ManagePermissionActivity.class, null); }
    void toProguardManager() { launchActivity(CodeShrinkingActivity.class, null); }
    void toResourceManager() { launchActivity(ManageResourceActivity.class, openResourcesManager); }
    void toResourceEditor() { launchActivity(ResourcesEditorActivity.class, openResourcesManager); }
    void toStringFogManager() { toProguardManager(); }
    void toFontManager() { launchActivity(ManageFontActivity.class, null); }
    void toLottieManager() { launchActivity(LottieManagerActivity.class, null); }
    void toImageManager() { launchActivity(ManageImageActivity.class, openImageManager); }
    void toLibraryManager() { launchActivity(ManageLibraryActivity.class, openLibraryManager); }
    void toViewManager() {
        Intent intent = new Intent(getApplicationContext(), ManageViewActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        openViewManager.launch(intent);
    }
    void toSoundManager() { launchActivity(ManageSoundActivity.class, null); }
    void toSourceCodeViewer() { launchActivity(SrcViewerActivity.class, null, new Pair<>("current", Helper.getText(fileName))); }
    void toXMLCommandManager() { launchActivity(ManageXMLCommandActivity.class, null); }

    @SafeVarargs
    private void launchActivity(Class<? extends Activity> toLaunch, ActivityResultLauncher<Intent> optionalLauncher, Pair<String, String>... extras) {
        Intent intent = new Intent(getApplicationContext(), toLaunch);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", sc_id);
        for (Pair<String, String> extra : extras) {
            intent.putExtra(extra.first, extra.second);
        }

        if (optionalLauncher == null) startActivity(intent);
        else optionalLauncher.launch(intent);
    }

    private abstract static class BaseTask {
        protected final WeakReference<DesignActivity> activityRef;
        protected BaseTask(DesignActivity activity) { activityRef = new WeakReference<>(activity); }
        protected DesignActivity getActivity() { return activityRef.get(); }
    }

    private static class BuildTask extends BaseTask implements BuildProgressReceiver {
        public static final String ACTION_CANCEL_BUILD = "com.besome.sketch.design.ACTION_CANCEL_BUILD";
        private static final String CHANNEL_ID = "build_notification_channel";
        private static final Semaphore BUILD_LOCK = new Semaphore(1, true);
        private static final AtomicInteger NEXT_NOTIFICATION_ID = new AtomicInteger(1000);
        private final Object terminalStateLock = new Object();
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();
        private final NotificationManager notificationManager;
        private final int notificationId = NEXT_NOTIFICATION_ID.incrementAndGet();
        private final String buildToken = Integer.toString(notificationId) + "-" + Long.toString(System.nanoTime());
        private final String buildScId;
        private final Context appContext;
        private final MaterialButton btnRun;
        private final MaterialButton btnOptions;
        private final LinearLayout progressContainer;
        private final TextView progressText;
        private final LinearProgressIndicator progressBar;
        public volatile boolean canceled;
        private volatile boolean isBuildFinished;
        private boolean isShowingNotification = false;
        private FloatingProgressWindow fProgress;
        private final TerminalBuildBridge.Listener terminalListener;
        private volatile boolean terminalResultReported;
        private long buildStartedAt;
        private boolean releaseBuild;
        private volatile boolean buildSucceeded;
        private String buildCacheProjectPath;
        private String builtApkPath;
        private GetKeyStoreCredentialsDialog.Credentials signingCredentials;
        volatile boolean running;

        public BuildTask(DesignActivity activity) {
            this(activity, null);
        }

        public BuildTask(DesignActivity activity, TerminalBuildBridge.Listener terminalListener) {
            super(activity);
            buildScId = DesignActivity.sc_id;
            appContext = activity.getApplicationContext();
            notificationManager = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
            btnRun = activity.btnRun;
            btnOptions = activity.btnOptions;
            progressContainer = activity.binding.progressContainer;
            progressText = activity.binding.progressText;
            progressBar = activity.binding.progress;
            fProgress = activity.fProgress;
            this.terminalListener = terminalListener;
        }

        private void reportTerminalSuccess(String apkPath) {
            if (terminalResultReported) return;
            terminalResultReported = true;
            BuildHistoryStore.record(appContext, buildScId, true, buildStartedAt, apkPath, null);
            if (terminalListener != null) terminalListener.onSuccess(apkPath);
            DesignActivity activity = getActivity();
            if (activity != null && terminalListener == null) {
                activity.runOnUiThread(() -> Snackbar.make(activity.coordinatorLayout,
                        "APK built successfully", Snackbar.LENGTH_LONG).setAction("OK", view -> { }).show());
            }
        }

        private void reportTerminalFailure(String message) {
            if (terminalResultReported) return;
            terminalResultReported = true;
            BuildHistoryStore.record(appContext, buildScId, false, buildStartedAt, null, message);
            if (terminalListener != null) terminalListener.onFailure(message);
        }

        private void reportTerminalCanceled() {
            if (terminalListener == null || terminalResultReported) return;
            terminalResultReported = true;
            terminalListener.onCanceled();
        }

        private boolean markFailureUnlessCanceled() {
            synchronized (terminalStateLock) {
                if (canceled || isBuildFinished) return false;
                isBuildFinished = true;
                return true;
            }
        }

        private boolean markSuccessUnlessCanceled() {
            synchronized (terminalStateLock) {
                if (canceled || isBuildFinished) return false;
                isBuildFinished = true;
                return true;
            }
        }

        public void execute() {
            DesignActivity activity = getActivity();
            if (activity == null) return;
            int compileSdk = new ProjectSettings(buildScId).getCompileSdkVersion();
            if (!AndroidSdkPlatformManager.isPlatformInstalled(compileSdk)) {
                new MaterialAlertDialogBuilder(activity)
                        .setTitle("Android SDK platform required")
                        .setMessage("Android API " + compileSdk + " is selected, but its platform is not installed. Download it from Build Tools before building this project.")
                        .setPositiveButton("Open Build Tools", (dialog, which) ->
                                activity.startActivity(new Intent(activity, BuildToolsActivity.class).putExtra("sc_id", buildScId)))
                        .setNegativeButton("Cancel", null)
                        .show();
                reportTerminalFailure("Android API " + compileSdk + " is not installed.");
                return;
            }

            BuildSettings settings = new BuildSettings(buildScId);
            releaseBuild = settings.isReleaseBuildMode();
            String selectedKeystoreId = settings.getSelectedKeystoreId();
            boolean usesDefaultDebugKey = !releaseBuild
                    && BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID.equals(selectedKeystoreId);
            if (usesDefaultDebugKey) {
                beginBuild();
                return;
            }

            KeystoreRepository.Entry keystore = new KeystoreRepository(activity).findById(selectedKeystoreId);
            if (keystore == null || !keystore.getFile().isFile() || keystore.getFile().length() == 0L) {
                showBuildSettingsRequiredDialog(activity, releaseBuild
                        ? "Release mode requires a valid custom keystore. Select one in Build Settings."
                        : "The selected debug keystore is missing. Choose another key or use the default debug key in Build Settings.");
                return;
            }

            ProjectSigningCredentialsStore.Credentials savedCredentials =
                    ProjectSigningCredentialsStore.get(activity, buildScId, keystore.getId());
            if (savedCredentials != null) {
                signingCredentials = savedCredentials.toSigningCredentials(keystore.getPath());
                beginBuild();
                return;
            }

            GetKeyStoreCredentialsDialog credentialsDialog = new GetKeyStoreCredentialsDialog(activity,
                    R.drawable.ic_mtrl_key,
                    releaseBuild ? "Release signing credentials" : "Debug signing credentials",
                    "Enter the passwords for " + keystore.getName() + ".",
                    keystore.getPath(), keystore.getAlias());
            credentialsDialog.setListener(credentials -> {
                signingCredentials = credentials;
                try {
                    new KeystoreRepository(activity).updateAlias(keystore.getId(), credentials.getKeyAlias());
                    ProjectSigningCredentialsStore.save(activity, buildScId, keystore.getId(),
                            credentials.getKeyAlias(), credentials.getKeyStorePassword(),
                            credentials.getKeyPassword(), credentials.getSigningAlgorithm());
                } catch (Exception credentialError) {
                    Log.w("DesignActivity$BuildTask", "Could not save encrypted signing credentials", credentialError);
                }
                beginBuild();
            });
            credentialsDialog.setCancelListener(this::cancelBeforeBuild);
            credentialsDialog.show();
        }

        private void showBuildSettingsRequiredDialog(DesignActivity activity, String message) {
            new MaterialAlertDialogBuilder(activity)
                    .setTitle("Keystore selection required")
                    .setMessage(message)
                    .setNegativeButton("Cancel", (dialog, which) -> cancelBeforeBuild())
                    .setPositiveButton("Build Settings", (dialog, which) -> {
                        BuildSettingsBottomSheet sheet = BuildSettingsBottomSheet.newInstance(buildScId);
                        sheet.show(activity.getSupportFragmentManager(), BuildSettingsBottomSheet.TAG);
                        finishBeforeBuildFailure("Build settings need a valid keystore selection before building.");
                    })
                    .setOnCancelListener(dialog -> cancelBeforeBuild())
                    .show();
        }

        private void finishBeforeBuildFailure(String message) {
            synchronized (terminalStateLock) {
                isBuildFinished = true;
            }
            reportTerminalFailure(message);
            executorService.shutdown();
        }

        private void cancelBeforeBuild() {
            synchronized (terminalStateLock) {
                canceled = true;
                isBuildFinished = true;
            }
            reportTerminalCanceled();
            executorService.shutdown();
        }

        private void beginBuild() {
            if (canceled || isBuildFinished) return;
            buildStartedAt = System.currentTimeMillis();
            running = true;
            activeBuildTask = this;
            onPreExecute();
            executorService.execute(this::doInBackground);
        }

        private void onPreExecute() {
            DesignActivity activity = getActivity();
            if (activity == null) return;
            if (fProgress != null) fProgress.resetProgress();
            activity.runOnUiThread(() -> {
                updateRunButton(true);
                activity.r.a("P1I10", Boolean.TRUE);
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                maybeShowNotification();
            });
        }

        private void doInBackground() {
            DesignActivity activity = getActivity();
            boolean buildLockAcquired = false;
            try {
                if (activity == null) {
                    canceled = true;
                    return;
                }
                onProgress("Waiting for another build to finish...", 1);
                while (!canceled && !buildLockAcquired) {
                    buildLockAcquired = BUILD_LOCK.tryAcquire(250, TimeUnit.MILLISECONDS);
                }
                if (canceled) return;
                new CompileErrorSaver(buildScId).deleteSavedLogs();
                TimeMachineManager.takeSnapshot(buildScId);
                var sc_id = buildScId;
                CustomGradleBuildManager.prepareBuild(sc_id);
                if (canceled) return;
                var q = new yq(activity.getApplicationContext(), sc_id);
                buildCacheProjectPath = q.projectMyscPath;
                builtApkPath = q.finalToInstallApkPath;
                activity.q = q;
                onProgress("Deleting temporary files...", 1);
                FileUtil.deleteFile(q.projectMyscPath);
                if (canceled) return;
                q.c(activity.getApplicationContext());
                if (canceled) return;
                q.a();
                q.a(activity.getApplicationContext(), wq.e("600"));
                if (yB.a(lC.b(sc_id), "custom_icon")) {
                    q.aa(wq.e() + File.separator + sc_id + File.separator + "mipmaps");
                    if (yB.a(lC.b(sc_id), "isIconAdaptive", false)) {
                        q.createLauncherIconXml("""
                                <?xml version="1.0" encoding="utf-8"?>
                                <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android" >
                                <background android:drawable="@mipmap/ic_launcher_background"/>
                                <foreground android:drawable="@mipmap/ic_launcher_foreground"/>
                                <monochrome android:drawable="@mipmap/ic_launcher_monochrome"/>
                                </adaptive-icon>""");
                    } else {
                        q.a(wq.e() + File.separator + sc_id + File.separator + "icon.png");
                    }
                }
                if (canceled) return;
                onProgress("Generating source code...", 2);
                kC kC = jC.d(sc_id);
                kC.b(q.resDirectoryPath + File.separator + "drawable-xhdpi");
                kC = jC.d(sc_id);
                kC.c(q.resDirectoryPath + File.separator + "raw");
                kC = jC.d(sc_id);
                kC.a(q.assetsPath + File.separator + "fonts");
                ProjectBuilder builder = new ProjectBuilder(this, activity.getApplicationContext(), q);
                var fileManager = jC.b(sc_id);
                var dataManager = jC.a(sc_id);
                var libraryManager = jC.c(sc_id);
                q.a(libraryManager, fileManager, dataManager,
                        releaseBuild ? yq.ExportType.SIGN_APP : yq.ExportType.DEBUG_APP);
                builder.buildBuiltInLibraryInformation();
                q.b(fileManager, dataManager, libraryManager, builder.getBuiltInLibraryManager());
                q.f();
                q.e();
                builder.maybeExtractAapt2();
                if (canceled) return;
                onProgress("Extracting built-in libraries...", 3);
                BuiltInLibraries.extractCompileAssets(this);
                if (canceled) return;
                onProgress("AAPT2 is running...", 8);
                builder.compileResources();
                if (canceled) return;
                onProgress("Generating view binding...", 11);
                builder.generateViewBinding();
                if (canceled) return;
                onProgress("Java is compiling...", 13);
                builder.compileJavaCode();
                if (canceled) return;
                onProgress("Compiling C/C++ Native Code...", 14);
                builder.compileNativeCode();
                if (canceled) return;
                StringfogHandler stringfogHandler = new StringfogHandler(sc_id);
                stringfogHandler.start(this, builder);
                if (canceled) return;
                ProguardHandler proguardHandler = new ProguardHandler(sc_id);
                proguardHandler.start(this, builder);
                if (canceled) return;
                onProgress(builder.getDxRunningText(), 17);
                boolean isMultiDexEnabled = new ProjectSettings(sc_id).getValue("multidex", "false").equals("true");
                if (isMultiDexEnabled) builder.setMultiDexEnabled(true);
                builder.createDexFilesFromClasses();
                if (canceled) return;
                onProgress("Merging DEX files...", 18);
                builder.getDexFilesReady();
                if (canceled) return;
                onProgress("Building APK...", 19);
                builder.buildApk();
                if (canceled) return;
                if (signingCredentials != null) {
                    onProgress("Aligning APK...", 20);
                    builder.runZipalign(builder.yq.unsignedUnalignedApkPath,
                            builder.yq.unsignedAlignedApkPath);
                }
                onProgress("Signing APK...", 20);
                if (signingCredentials == null) {
                    builder.signDebugApk();
                } else {
                    Security.addProvider(new BouncyCastleProvider());
                    CustomKeySigner.signZip(
                            new ZipSigner(),
                            signingCredentials.getKeyStorePath(),
                            signingCredentials.getKeyStorePassword().toCharArray(),
                            signingCredentials.getKeyAlias(),
                            signingCredentials.getKeyPassword().toCharArray(),
                            signingCredentials.getSigningAlgorithm(),
                            builder.yq.unsignedAlignedApkPath,
                            builder.yq.finalToInstallApkPath
                    );
                }
                if (canceled) return;
                if (!markSuccessUnlessCanceled()) return;
                buildSucceeded = true;
                builtApkPath = q.finalToInstallApkPath;
                if (terminalListener == null) {
                    if (RemoteAdbManager.isRemoteRunEnabled(appContext, buildScId)) {
                        try {
                            RemoteAdbManager.deploy(appContext, q.finalToInstallApkPath, q.packageName);
                            DesignActivity remoteActivity = getActivity();
                            if (remoteActivity != null) remoteActivity.runOnUiThread(() ->
                                    SketchwareUtil.toast("Build installed and launched on the wireless test device."));
                        } catch (Exception remoteInstallError) {
                            Log.e("DesignActivity$BuildTask", "Build succeeded, but wireless deployment failed.", remoteInstallError);
                            DesignActivity remoteActivity = getActivity();
                            if (remoteActivity != null) remoteActivity.runOnUiThread(() ->
                                    SketchwareUtil.toastError("Build succeeded, but wireless install failed: "
                                            + (remoteInstallError.getMessage() == null
                                            ? remoteInstallError.getClass().getSimpleName() : remoteInstallError.getMessage())));
                        }
                    } else {
                        try {
                            activity.installBuiltApk();
                        } catch (RuntimeException installError) {
                            activity.runOnUiThread(() -> SketchwareUtil.toastError("Build succeeded, but the APK installer could not be opened: "
                                    + (installError.getMessage() == null ? installError.getClass().getSimpleName() : installError.getMessage())));
                        }
                    }
                }
                try {
                    PluginManager.notifyBuildSuccess(sc_id);
                } catch (RuntimeException notificationError) {
                    Log.w("DesignActivity$BuildTask", "Build succeeded, but a plugin could not be notified.", notificationError);
                }
                reportTerminalSuccess(q.finalToInstallApkPath);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                synchronized (terminalStateLock) { canceled = true; }
            } catch (MissingFileException e) {
                CrashlyticsReporter.record(appContext, e, "project_build_missing_file", buildScId);
                if (!markFailureUnlessCanceled()) return;
                String message = (e.isMissingDirectory() ? "A required directory is missing: " : "A required file is missing: ")
                        + e.getMissingFile().getAbsolutePath();
                reportTerminalFailure(message);
                DesignActivity currentActivity = getActivity();
                if (currentActivity != null) currentActivity.runOnUiThread(() -> {
                    boolean isMissingDirectory = e.isMissingDirectory();
                    MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(currentActivity);
                    if (isMissingDirectory) {
                        dialog.setTitle("Missing directory detected");
                        dialog.setMessage("A directory important for building is missing. "
                                + "Sketchware Neo can try creating " + e.getMissingFile().getAbsolutePath()
                                + " if you'd like to.");
                        dialog.setNeutralButton("Create", (v, which) -> {
                            v.dismiss();
                            if (!e.getMissingFile().mkdirs()) SketchwareUtil.toastError("Failed to create directory / directories!");
                        });
                    } else {
                        dialog.setTitle("Missing file detected");
                        dialog.setMessage("A file needed for building is missing. Put the correct file back to "
                                + e.getMissingFile().getAbsolutePath() + " and try building again.");
                    }
                    dialog.setPositiveButton("Dismiss", null);
                    dialog.show();
                });
            } catch (zy e) {
                CrashlyticsReporter.record(appContext, e, "project_build", buildScId);
                if (!markFailureUnlessCanceled()) return;
                reportTerminalFailure(e.getMessage());
                DesignActivity currentActivity = getActivity();
                if (currentActivity != null) {
                    currentActivity.indicateCompileErrorOccurred(buildScId, e.getMessage());
                    PluginManager.notifyBuildError(buildScId, e.getMessage());
                }
            } catch (Throwable tr) {
                CrashlyticsReporter.record(appContext, tr, "project_build_unhandled", buildScId);
                if (!markFailureUnlessCanceled()) return;
                LogUtil.e("DesignActivity$BuildTask", "Failed to build project", tr);
                String error = Log.getStackTraceString(tr);
                reportTerminalFailure(tr.getClass().getSimpleName() + ": " + tr.getMessage());
                DesignActivity currentActivity = getActivity();
                if (currentActivity != null) {
                    currentActivity.indicateCompileErrorOccurred(buildScId, error);
                    PluginManager.notifyBuildError(buildScId, error);
                }
            } finally {
                boolean cleanupOwnsBuildLock = false;
                try {
                    if (buildSucceeded && buildCacheProjectPath != null
                            && ConfigActivity.isSettingEnabled(ConfigActivity.SETTING_AUTO_CLEANUP_AFTER_BUILD)) {
                        cleanupOwnsBuildLock = scheduleAutomaticBuildCleanup(buildCacheProjectPath, buildScId, builtApkPath);
                    }
                } catch (RuntimeException cleanupSetupError) {
                    Log.w("DesignActivity$BuildTask", "Automatic cleanup could not be scheduled; generated files were left untouched.", cleanupSetupError);
                }
                if (buildLockAcquired && !cleanupOwnsBuildLock) BUILD_LOCK.release();
                boolean canceledAtEnd;
                boolean unfinishedAtEnd = false;
                synchronized (terminalStateLock) {
                    canceledAtEnd = canceled;
                    if (canceledAtEnd) isBuildFinished = true;
                    else if (!isBuildFinished) {
                        isBuildFinished = true;
                        unfinishedAtEnd = true;
                    }
                }
                if (canceledAtEnd) reportTerminalCanceled();
                else if (unfinishedAtEnd) reportTerminalFailure("The build stopped before it finished.");
                executorService.shutdown();
                new DB(appContext, "P1").a("P1I10", Boolean.FALSE);
                DesignActivity currentActivity = getActivity();
                if (currentActivity != null) currentActivity.runOnUiThread(this::onPostExecute);
                else {
                    running = false;
                    if (activeBuildTask == this) activeBuildTask = null;
                    cancelBuildNotifications();
                }
            }
        }

        @Override
        public void onProgress(String progress, int step) {
            int totalSteps = 20;
            DesignActivity activity = getActivity();
            if (activity == null) return;
            if (terminalListener != null && step >= 0 && !canceled) terminalListener.onProgress(progress);
            activity.runOnUiThread(() -> {
                if (activity.isDestroyed()) return;
                if (canceled) {
                    progressBar.setIndeterminate(true);
                    progressText.setText("Cancellation requested. Finishing the active build step…");
                    return;
                }
                progressText.setText(progress);
                progressBar.setIndeterminate(step < 0);
                if (step >= 0) {
                    int boundedStep = Math.max(0, Math.min(step, totalSteps));
                    int progressInt = (boundedStep * 100) / totalSteps;
                    progressBar.setProgress(progressInt, true);
                }
                if (step >= 0) {
                    Log.d("DesignActivity$BuildTask", step + " / " + totalSteps);
                    updateNotification(progress + " (" + step + " / " + totalSteps + ")");
                } else {
                    updateNotification(progress + " (working…)");
                }
            });
            if (!canceled && fProgress != null) fProgress.updateProgress(step);
        }

        private boolean scheduleAutomaticBuildCleanup(String projectPath, String projectId, String apkPath) {
            try {
                Thread cleanupThread = new Thread(() -> {
                    try {
                        BuildCacheCleaner.Result cleanup = BuildCacheCleaner.cleanAfterSuccessfulBuild(
                                projectPath, projectId, apkPath);
                        if (cleanup.success) Log.i("DesignActivity$BuildTask", cleanup.message);
                        else Log.w("DesignActivity$BuildTask", "Automatic build cleanup was skipped: " + cleanup.message);
                    } catch (RuntimeException cleanupError) {
                        Log.w("DesignActivity$BuildTask", "Automatic build cleanup failed without affecting the APK.", cleanupError);
                    } finally {
                        BUILD_LOCK.release();
                    }
                }, "neo-build-cache-cleanup-" + projectId);
                cleanupThread.setDaemon(true);
                cleanupThread.start();
                return true;
            } catch (Throwable startError) {
                Log.w("DesignActivity$BuildTask", "Could not start automatic build cleanup; build cache was left untouched.", startError);
                return false;
            }
        }

        private void onPostExecute() {
            if (fProgress != null) fProgress.stop();
            if (isShowingNotification && notificationManager != null) {
                notificationManager.cancel(notificationId);
                isShowingNotification = false;
            }
            DesignActivity activity = getActivity();
            if (activity == null) {
                running = false;
                if (activeBuildTask == this) activeBuildTask = null;
                cancelBuildNotifications();
                return;
            }
            Runnable cleanup = () -> {
                try {
                    if (!activity.isDestroyed()) {
                        updateRunButton(false);
                        activity.updateBottomMenu();
                        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    }
                } finally {
                    running = false;
                    if (activeBuildTask == this) activeBuildTask = null;
                    cancelBuildNotifications();
                }
            };
            if (Looper.myLooper() == Looper.getMainLooper()) cleanup.run();
            else activity.runOnUiThread(cleanup);
        }

        public void cancelBuild() {
            synchronized (terminalStateLock) {
                if (!running || canceled || isBuildFinished) return;
                canceled = true;
            }
            updateNotification("Cancellation requested; finishing the active build step…");
            DesignActivity activity = getActivity();
            if (activity != null) activity.runOnUiThread(() -> {
                if (!activity.isDestroyed()) {
                    btnRun.setEnabled(false);
                    btnRun.setText("Stop");
                    progressBar.setIndeterminate(true);
                    progressText.setText("Cancelling building...");
                }
            });
        }

        private void cancelBuildNotifications() {
            if (notificationManager == null) return;
            notificationManager.cancel(notificationId);
            if (Build.VERSION.SDK_INT >= 26) {
                for (StatusBarNotification notification : notificationManager.getActiveNotifications()) {
                    if (CHANNEL_ID.equals(notification.getNotification().getChannelId())) {
                        notificationManager.cancel(notification.getId());
                    }
                }
            }
        }

        private void maybeShowNotification() {
            DesignActivity activity = getActivity();
            if (activity == null) return;
            if (!isShowingNotification) {
                createNotificationChannelIfNeeded();
                NotificationCompat.Builder builder = new NotificationCompat.Builder(activity, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_mtrl_code)
                        .setContentTitle("Building project")
                        .setContentText("Starting build...")
                        .setOngoing(true)
                        .setProgress(0, 0, true);
                if (!canceled) builder.addAction(R.drawable.ic_cancel_white_96dp, "Cancel build", getCancelPendingIntent());
                notificationManager.notify(notificationId, builder.build());
                isShowingNotification = true;
            }
        }

        private void updateNotification(String progress) {
            DesignActivity activity = getActivity();
            if (activity == null) return;
            NotificationCompat.Builder builder = new NotificationCompat.Builder(activity, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_mtrl_code)
                    .setContentTitle("Building project")
                    .setContentText(progress)
                    .setOngoing(true)
                    .setProgress(0, 0, true);
            if (!canceled) builder.addAction(R.drawable.ic_cancel_white_96dp, "Cancel build", getCancelPendingIntent());
            notificationManager.notify(notificationId, builder.build());
        }

        private PendingIntent getCancelPendingIntent() {
            DesignActivity activity = getActivity();
            if (activity == null) return null;
            Intent cancelIntent = new Intent(BuildTask.ACTION_CANCEL_BUILD);
            cancelIntent.putExtra("build_token", buildToken);
            return PendingIntent.getBroadcast(activity, notificationId, cancelIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        private void createNotificationChannelIfNeeded() {
            DesignActivity activity = getActivity();
            if (activity == null) return;
            CharSequence name = "Build Notifications";
            String description = "Notifications for build progress";
            int importance = NotificationManager.IMPORTANCE_LOW;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);
            notificationManager.createNotificationChannel(channel);
        }

        private void updateRunButton(boolean isRunning) {
            var context = getActivity();
            if (context == null || context.isDestroyed()) return;
            btnRun.setEnabled(true);
            btnRun.setBackgroundTintList(ColorStateList.valueOf(ThemeUtils.getColor(context, isRunning ? R.attr.colorErrorContainer : R.attr.colorPrimary)));
            btnRun.setIcon(ContextCompat.getDrawable(context, isRunning ? R.drawable.ic_mtrl_stop : R.drawable.ic_mtrl_run));
            btnRun.setIconTint(ColorStateList.valueOf(ThemeUtils.getColor(context, isRunning ? R.attr.colorOnErrorContainer : R.attr.colorSurfaceContainerLowest)));
            btnRun.setTextColor(ColorStateList.valueOf(ThemeUtils.getColor(context, isRunning ? R.attr.colorOnErrorContainer : R.attr.colorSurfaceContainerLowest)));
            btnRun.setText(isRunning ? "Stop" : "Run");
            btnOptions.setEnabled(!isRunning);
            progressContainer.setVisibility(isRunning ? View.VISIBLE : View.GONE);
        }
    }

    private static class ProjectLoader extends BaseTask {
        private final Bundle savedInstanceState;
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();

        public ProjectLoader(DesignActivity activity, Bundle savedInstanceState) {
            super(activity);
            this.savedInstanceState = savedInstanceState;
        }

        public void execute() {
            getActivity().k();
            executorService.execute(this::doInBackground);
        }

        private void doInBackground() {
            DesignActivity activity = getActivity();
            if (activity != null) {
                activity.loadProject(savedInstanceState != null);
                String requestedScreen = activity.getIntent().getStringExtra("open_screen");
                if (savedInstanceState == null && requestedScreen != null && !requestedScreen.trim().isEmpty()) {
                    hC registry = jC.b(DesignActivity.sc_id);
                    if (registry != null && registry.b() != null) {
                        for (ProjectFileBean bean : registry.b()) {
                            if (bean != null && bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY
                                    && requestedScreen.equals(bean.fileName)) {
                                activity.projectFile = bean;
                                activity.currentJavaFileName = bean.getJavaName();
                                break;
                            }
                        }
                    }
                }
                activity.runOnUiThread(() -> {
                    activity.updateBottomMenu();
                    activity.refresh();
                    activity.h();
                    if (savedInstanceState == null) {
                        activity.checkForUnsavedProjectData();
                    }
                });
            }
        }
    }

    private static class DiscardChangesProjectCloser extends BaseTask {
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();

        public DiscardChangesProjectCloser(DesignActivity activity) {
            super(activity);
        }

        public void execute() {
            getActivity().k();
            executorService.execute(this::doInBackground);
        }

        private void doInBackground() {
            DesignActivity activity = getActivity();
            if (activity != null) {
                var sc_id = DesignActivity.sc_id;
                jC.d(sc_id).v();
                jC.d(sc_id).w();
                jC.d(sc_id).u();
                activity.runOnUiThread(() -> {
                    activity.h();
                    activity.finish();
                });
            }
        }
    }

    private static class ProjectSaver extends BaseTask {
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();

        public ProjectSaver(DesignActivity activity) {
            super(activity);
        }

        public void execute() {
            getActivity().k();
            executorService.execute(this::doInBackground);
        }

        private void doInBackground() {
            DesignActivity activity = getActivity();
            if (activity != null) {
                var sc_id = DesignActivity.sc_id;
                jC.d(sc_id).a();
                jC.b(sc_id).m();
                jC.a(sc_id).j();
                jC.d(sc_id).x();
                jC.c(sc_id).l();

                TimeMachineManager.takeSnapshot(sc_id);

                activity.runOnUiThread(() -> {
                    bB.a(activity.getApplicationContext(), Helper.getResString(R.string.common_message_complete_save), bB.TOAST_NORMAL).show();
                    activity.saveVersionCodeInformationToProject();
                    activity.h();
                    jC.d(sc_id).f();
                    jC.d(sc_id).g();
                    jC.d(sc_id).e();
                });
            }
        }
    }

    private static class SaveChangesProjectCloser extends BaseTask {
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();

        public SaveChangesProjectCloser(DesignActivity activity) {
            super(activity);
        }

        public void execute() {
            getActivity().k();
            executorService.execute(this::doInBackground);
        }

        private void doInBackground() {
            DesignActivity activity = getActivity();
            if (activity != null) {
                var sc_id = DesignActivity.sc_id;
                jC.d(sc_id).a();
                jC.b(sc_id).m();
                jC.a(sc_id).j();
                jC.d(sc_id).x();
                jC.c(sc_id).l();
                jC.d(sc_id).h();

                TimeMachineManager.takeSnapshot(sc_id);

                activity.runOnUiThread(() -> {
                    bB.a(activity.getApplicationContext(), Helper.getResString(R.string.common_message_complete_save), bB.TOAST_NORMAL).show();
                    activity.saveVersionCodeInformationToProject();
                    activity.h();
                    activity.finish();
                });
            }
        }
    }

    private static class UnsavedChangesSaver extends BaseTask {
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();

        public UnsavedChangesSaver(DesignActivity activity) {
            super(activity);
        }

        public void execute() {
            executorService.execute(this::doInBackground);
        }

        private void doInBackground() {
            DesignActivity activity = getActivity();
            if (activity != null) {
                eC ecInstance = jC.a(sc_id);
                synchronized (ecInstance) {
                    ecInstance.k();
                }
            }
        }
    }

    private class ViewPagerAdapter extends FragmentPagerAdapter {
        private final String[] labels;

        public ViewPagerAdapter(FragmentManager fragmentManager) {
            super(fragmentManager);
            labels = new String[]{
                    Helper.getResString(R.string.design_tab_title_view),
                    Helper.getResString(R.string.design_tab_title_event),
                    Helper.getResString(R.string.design_tab_title_component),
                    "Terminal"};
        }

        @Override public int getCount() { return labels.length; }
        @Override public CharSequence getPageTitle(int position) { return labels[position]; }

        @Override
        @NonNull
        public Object instantiateItem(@NonNull ViewGroup container, int position) {
            Fragment fragment = (Fragment) super.instantiateItem(container, position);
            if (position == 0) viewTabAdapter = (ViewEditorFragment) fragment;
            else if (position == 1) eventTabAdapter = (rs) fragment;
            else if (position == 2) componentTabAdapter = (br) fragment;
            return fragment;
        }

        @Override
        @NonNull
        public Fragment getItem(int position) {
            if (position == 0) return new ViewEditorFragment();
            else if (position == 1) return new rs();
            else if (position == 2) return new br();
            else return new TerminalFragment();
        }
    }

    public void jumpToFileAndTab(String searchFileName, int tabIndex) {
        ProjectFileBean fileBean = jC.b(sc_id).b(searchFileName);
        if (fileBean == null) {
            fileBean = jC.b(sc_id).a(searchFileName);
        }

        if (fileBean != null) {
            this.projectFile = fileBean;
            refreshFileSelector();
            viewPager.setCurrentItem(tabIndex);
            refresh();
            SketchwareUtil.toast("Jumped to " + searchFileName);
        } else {
            SketchwareUtil.toastError("Could not find file: " + searchFileName);
        }
    }

    public void handleSearchResult(SearchResult result) {
        ProjectFileBean fileBean = jC.b(sc_id).b(result.fileName);
        if (fileBean == null) {
            fileBean = jC.b(sc_id).a(result.fileName);
        }

        if (fileBean != null) {
            k();

            boolean isDifferentFile = (this.projectFile == null) ||
                (!this.projectFile.getJavaName().equals(fileBean.getJavaName()));

            this.projectFile = fileBean;
            refreshFileSelector();
            viewPager.setCurrentItem(result.tabIndex, false);
            refresh();

            int delayTime = isDifferentFile ? 850 : 350;

            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    if (result.category.equals("View") && result.targetId != null) {

                        if (result.title.contains("(Drawer")) {
                            if (!drawer.isDrawerOpen(GravityCompat.END)) {
                                drawer.openDrawer(GravityCompat.END);
                            }
                        }

                        if (viewTabAdapter != null) {
                            viewTabAdapter.showHidePropertyView(true);
                        }

                        ViewProperty viewProperty = binding.viewProperty;
                        if (viewProperty != null) {
                            viewProperty.setVisibility(View.VISIBLE);
                            viewProperty.a(result.targetId);
                        }

                    } else if (result.category.equals("Logic Block") && result.targetId != null && result.eventName != null) {
                        Intent intent = new Intent(DesignActivity.this, LogicEditorActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        intent.putExtra("sc_id", sc_id);
                        intent.putExtra("id", result.targetId);
                        intent.putExtra("event", result.eventName);
                        intent.putExtra("project_file", projectFile);
                        intent.putExtra("event_text", result.eventName);
                        startActivity(intent);
                    } else if (result.category.equals("Component") || result.category.equals("Variable") || result.category.equals("List")) {
                        SketchwareUtil.toast("Switched to " + result.category + " tab");
                    }
                } catch (Exception e) {
                    Log.e("DeepLink", "Failed to resolve deep link", e);
                } finally {
                    h();
                }
            }, delayTime);

        } else {
            SketchwareUtil.toastError("Could not find file: " + result.fileName);
        }
    }

    public void reloadProjectAfterTimeTravel() {
        k();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                jC.a();
                cC.a();
                bC.a();

                Intent intent = getIntent();
                finish();
                startActivity(intent);
                SketchwareUtil.toast("Reverted successfully");
            } catch (Exception e) {
                h();
                SketchwareUtil.toastError("Failed to restart design interface: " + e.getMessage());
            }
        }, 1000);
    }
}
