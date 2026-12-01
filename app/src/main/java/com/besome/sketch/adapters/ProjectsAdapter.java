package com.besome.sketch.adapters;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateUtils;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.export.ExportProjectActivity;
import com.besome.sketch.editor.manage.view.ScreenImportActivity;
import com.besome.sketch.lib.ui.LoadingDialog;
import com.besome.sketch.projects.MyProjectSettingActivity;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import java.util.Arrays;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Locale;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.text.ParseException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import a.a.a.DB;
import a.a.a.lC;
import a.a.a.mB;
import a.a.a.wq;
import a.a.a.yB;
import mod.hey.studios.project.ProjectSettingsDialog;
import mod.hey.studios.project.backup.BackupRestoreManager;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.activities.main.fragments.projects.ProjectsFragment;
import pro.sketchware.databinding.BottomSheetProjectOptionsBinding;
import pro.sketchware.databinding.MyprojectsItemBinding;
import pro.sketchware.build.BuildHistoryStore;
import pro.sketchware.utility.ThemeUtils;

public class ProjectsAdapter extends RecyclerView.Adapter<ProjectsAdapter.ProjectViewHolder> {
    private final ProjectsFragment projectsFragment;
    private final Activity activity;
    private final DB preference;
    private List<HashMap<String, Object>> shownProjects = new ArrayList<>();
    private List<HashMap<String, Object>> allProjects = new ArrayList<>();
    private Map<String, Long> shownModifiedTimes = new HashMap<>();
    /** Accessed only by the single diff executor; invalidated when the project list is refreshed. */
    private final Map<String, Long> projectModifiedTimeCache = new HashMap<>();
    private boolean timestampsDirty = true;
    private String currentQuery = "";
    private final ExecutorService diffExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger diffGeneration = new AtomicInteger();
    private Runnable pendingApplyCallback;
    private volatile boolean released;

    public ProjectsAdapter(ProjectsFragment projectsFragment, List<HashMap<String, Object>> allProjects) {
        this.projectsFragment = projectsFragment;
        activity = projectsFragment.requireActivity();
        preference = new DB(activity, "project");
        updateData(allProjects);
    }

    public void updateData(List<HashMap<String, Object>> newProjects) {
        updateData(newProjects, null);
    }

    public void updateData(List<HashMap<String, Object>> newProjects, Runnable onApplied) {
        if (released) return;
        allProjects = copyProjects(newProjects);
        timestampsDirty = true;
        if (onApplied != null) pendingApplyCallback = onApplied;
        filterData(currentQuery);
    }

    public void filterData(String query) {
        if (released) return;
        currentQuery = query == null ? "" : query;
        final int generation = diffGeneration.incrementAndGet();
        final List<HashMap<String, Object>> oldProjects = copyProjects(shownProjects);
        final List<HashMap<String, Object>> sourceProjects = copyProjects(allProjects);
        final Map<String, Long> oldModifiedTimes = new HashMap<>(shownModifiedTimes);
        final boolean refreshTimestamps = timestampsDirty;
        timestampsDirty = false;
        final String filter = currentQuery;

        try {
            diffExecutor.execute(() -> {
                List<HashMap<String, Object>> newProjects = new ArrayList<>();
                Map<String, Long> newModifiedTimes = new HashMap<>();
                for (HashMap<String, Object> project : sourceProjects) {
                    String projectId = yB.c(project, "sc_id");
                    Long cachedTime = projectModifiedTimeCache.get(projectId);
                    if (refreshTimestamps || cachedTime == null) {
                        cachedTime = findLatestProjectModification(new File(wq.e(), projectId));
                        cachedTime = Math.max(cachedTime, parseProjectRegistrationTime(yB.c(project, "my_sc_reg_dt")));
                        projectModifiedTimeCache.put(projectId, cachedTime);
                    }
                    newModifiedTimes.put(projectId, cachedTime);
                }
                if (filter.isEmpty()) {
                    newProjects.addAll(sourceProjects);
                } else {
                    for (HashMap<String, Object> project : sourceProjects) {
                        if (matchesQuery(project, filter)) newProjects.add(project);
                    }
                }
                DiffUtil.DiffResult result = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() { return oldProjects.size(); }

                @Override
                public int getNewListSize() { return newProjects.size(); }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    String oldScId = yB.c(oldProjects.get(oldItemPosition), "sc_id");
                    String newScId = yB.c(newProjects.get(newItemPosition), "sc_id");
                    return oldScId.equalsIgnoreCase(newScId);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    HashMap<String, Object> oldMap = oldProjects.get(oldItemPosition);
                    HashMap<String, Object> newMap = newProjects.get(newItemPosition);
                    for (String key : Arrays.asList("my_app_name", "my_ws_name", "sc_ver_name", "sc_ver_code", "my_sc_pkg_name")) {
                        if (!yB.c(oldMap, key).equals(yB.c(newMap, key))) return false;
                    }
                    if (yB.a(oldMap, "custom_icon") != yB.a(newMap, "custom_icon")) return false;
                    String oldId = yB.c(oldMap, "sc_id");
                    String newId = yB.c(newMap, "sc_id");
                    return Objects.equals(oldModifiedTimes.get(oldId), newModifiedTimes.get(newId));
                }
            }, true);
                mainHandler.post(() -> {
                    if (released || generation != diffGeneration.get()) return;
                    shownProjects = newProjects;
                    shownModifiedTimes = newModifiedTimes;
                    result.dispatchUpdatesTo(this);
                    Runnable callback = pendingApplyCallback;
                    pendingApplyCallback = null;
                    if (callback != null) callback.run();
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            if (!released) {
                shownProjects = copyProjects(allProjects);
                shownModifiedTimes = new HashMap<>();
                for (HashMap<String, Object> project : shownProjects) {
                    String projectId = yB.c(project, "sc_id");
                    Long cachedTime = projectModifiedTimeCache.get(projectId);
                    if (cachedTime == null) {
                        cachedTime = findLatestProjectModification(new File(wq.e(), projectId));
                        cachedTime = Math.max(cachedTime, parseProjectRegistrationTime(yB.c(project, "my_sc_reg_dt")));
                        projectModifiedTimeCache.put(projectId, cachedTime);
                    }
                    shownModifiedTimes.put(projectId, cachedTime);
                }
                notifyDataSetChanged();
                Runnable callback = pendingApplyCallback;
                pendingApplyCallback = null;
                if (callback != null) mainHandler.post(callback);
            }
        }
    }

    private List<HashMap<String, Object>> copyProjects(List<HashMap<String, Object>> source) {
        List<HashMap<String, Object>> copy = new ArrayList<>(source.size());
        for (HashMap<String, Object> project : source) copy.add(new HashMap<>(project));
        return copy;
    }

    public void release() {
        released = true;
        diffGeneration.incrementAndGet();
        diffExecutor.shutdownNow();
        pendingApplyCallback = null;
        mainHandler.removeCallbacksAndMessages(null);
    }

    @Override
    public int getItemCount() {
        return shownProjects.size();
    }

    private boolean matchesQuery(HashMap<String, Object> projectMap, String searchQuery) {
        searchQuery = searchQuery.toLowerCase(Locale.ROOT);
        for (String key : Arrays.asList("sc_id", "my_ws_name", "my_app_name", "my_sc_pkg_name")) {
            if (yB.c(projectMap, key).toLowerCase(Locale.ROOT).contains(searchQuery)) {
                return true;
            }
        }
        return false;
    }

    @DrawableRes
    public static <T> int getShapedBackgroundForList(List<T> list, int position) {
        if (list.size() == 1) return R.drawable.project_item_shape_alone;
        else if (position == 0) return R.drawable.project_item_shape_top;
        else if (position == list.size() - 1) return R.drawable.project_item_shape_bottom;
        else return R.drawable.project_item_shape_middle;
    }


    /** Reads the creation date saved in project metadata (yyyyMMddHHmmss). */
    private static long parseProjectRegistrationTime(String registrationDate) {
        if (registrationDate == null || registrationDate.trim().isEmpty()) return 0L;
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT);
        format.setLenient(false);
        try {
            Date parsed = format.parse(registrationDate.trim());
            return parsed == null ? 0L : parsed.getTime();
        } catch (ParseException ignored) {
            return 0L;
        }
    }

    /** The project directory mtime misses edits made inside existing nested files. */
    private static long findLatestProjectModification(File projectDirectory) {
        if (projectDirectory == null || !projectDirectory.exists()) return 0L;
        long latest = projectDirectory.lastModified();
        ArrayDeque<File> pending = new ArrayDeque<>();
        HashSet<String> visited = new HashSet<>();
        pending.push(projectDirectory);
        int inspected = 0;
        final int maxEntries = 60000;
        while (!pending.isEmpty() && inspected < maxEntries) {
            File current = pending.pop();
            String path;
            try { path = current.getCanonicalPath(); }
            catch (Exception ignored) { path = current.getAbsolutePath(); }
            if (!visited.add(path)) continue;
            latest = Math.max(latest, current.lastModified());
            inspected++;
            if (!current.isDirectory()) continue;
            File[] children = current.listFiles();
            if (children == null) continue;
            for (File child : children) {
                String name = child.getName();
                if (child.isDirectory() && ("build".equals(name) || "cpp_build".equals(name)
                        || ".gradle".equals(name) || ".git".equals(name))) {
                    continue;
                }
                pending.push(child);
            }
        }
        return latest;
    }

    @Override
    public void onBindViewHolder(@NonNull ProjectViewHolder holder, int position) {
        holder.itemView.setBackgroundResource(getShapedBackgroundForList(shownProjects, position));
        HashMap<String, Object> projectMap = shownProjects.get(position);
        String scId = yB.c(projectMap, "sc_id");

        holder.binding.tvProjectId.setText(scId);
        holder.binding.imgIcon.setImageResource(R.drawable.default_icon);

        if (yB.c(projectMap, "sc_ver_code").isEmpty()) {
            projectMap.put("sc_ver_code", "1");
            projectMap.put("sc_ver_name", "1.0");
            lC.b(scId, projectMap);
        }

        if (yB.b(projectMap, "sketchware_ver") <= 0) {
            projectMap.put("sketchware_ver", 61);
            lC.b(scId, projectMap);
        }

        if (yB.a(projectMap, "custom_icon")) {
            String iconFolder = wq.e() + File.separator + scId;
            File iconFile = new File(iconFolder, "icon.png");
            if (iconFile.exists()) {
                Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".provider", iconFile);
                holder.binding.imgIcon.setImageURI(uri);
            } else {
                holder.binding.imgIcon.setImageResource(R.drawable.default_icon);
            }
        }

        holder.binding.imgPin.setVisibility(isPinned(projectMap) ? View.VISIBLE : View.GONE);

        String vName = yB.c(projectMap, "sc_ver_name");
        String vCode = yB.c(projectMap, "sc_ver_code");

        holder.binding.appName.setText(yB.c(projectMap, "my_app_name"));
        holder.binding.packageName.setText(yB.c(projectMap, "my_sc_pkg_name"));
        holder.binding.tvVersionText.setText("v" + (vName.isEmpty() ? "1.0" : vName) + " (" + (vCode.isEmpty() ? "1" : vCode) + ")");
        BuildHistoryStore.Entry latestBuild = BuildHistoryStore.latestForProject(activity, scId);
        if (latestBuild == null) {
            holder.binding.buildStatusContainer.setVisibility(View.GONE);
        } else {
            holder.binding.buildStatusContainer.setVisibility(View.VISIBLE);
            boolean success = latestBuild.success;
            holder.binding.tvBuildStatus.setText(success ? "Built" : "Build failed");
            holder.binding.buildStatusContainer.setCardBackgroundColor(ThemeUtils.getColor(activity,
                    success ? R.attr.colorPrimaryContainer : R.attr.colorErrorContainer));
            holder.binding.tvBuildStatus.setTextColor(ThemeUtils.getColor(activity,
                    success ? R.attr.colorOnPrimaryContainer : R.attr.colorOnErrorContainer));
        }
        long modifiedAt = shownModifiedTimes.containsKey(scId)
                ? shownModifiedTimes.get(scId) : Math.max(findLatestProjectModification(new File(wq.e(), scId)),
                parseProjectRegistrationTime(yB.c(projectMap, "my_sc_reg_dt")));
        long now = System.currentTimeMillis();
        if (modifiedAt <= 0L) modifiedAt = now;
        if (modifiedAt > now) modifiedAt = now;
        holder.binding.tvUpdated.setText(now - modifiedAt < DateUtils.MINUTE_IN_MILLIS
                ? "Just now" : DateUtils.getRelativeTimeSpanString(modifiedAt, now, DateUtils.MINUTE_IN_MILLIS));

        holder.itemView.setTag("custom");

        holder.binding.getRoot().setOnClickListener(v -> {
            if (!mB.a()) projectsFragment.toDesignActivity(scId);
        });

        View.OnClickListener showProjectSettingsDialog = v -> {
            mB.a(v);
            int currentPosition = holder.getAbsoluteAdapterPosition();
            if (currentPosition != RecyclerView.NO_POSITION) {
                showProjectOptionsBottomSheet(projectMap, currentPosition);
            }
        };

        holder.binding.expand.setOnClickListener(showProjectSettingsDialog);
        holder.binding.imgIcon.setOnClickListener(v -> toProjectSettingOrRequestPermission(projectMap, position));
        holder.binding.getRoot().setOnLongClickListener(v -> {
            showProjectOptionsBottomSheet(projectMap, holder.getAbsoluteAdapterPosition());
            return true;
        });
    }

    @NonNull
    @Override
    public ProjectViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        MyprojectsItemBinding binding = MyprojectsItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ProjectViewHolder(binding);
    }

    private void deleteProject(HashMap<String, Object> projectMap, int position) {
        LoadingDialog progressDialog = new LoadingDialog(activity);
        progressDialog.show();
        String scId = yB.c(projectMap, "sc_id");
        new Thread(() -> {
            lC.a(activity, scId);
            Set<String> pinnedProjectIds = getPinnedProjectIds();
            if (pinnedProjectIds.remove(scId)) {
                preference.a("pinnedProject", pinnedProjectIds.isEmpty() ? "-1" : String.join(",", pinnedProjectIds), true);
            }
            activity.runOnUiThread(() -> {
                progressDialog.dismiss();
                projectsFragment.refreshProjectsList();
            });
        }).start();
    }

    private void toProjectSettingOrRequestPermission(HashMap<String, Object> project, int index) {
        Intent intent = new Intent(activity, MyProjectSettingActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", yB.c(project, "sc_id"));
        intent.putExtra("is_update", true);
        intent.putExtra("index", index);
        projectsFragment.openProjectSettings.launch(intent);
    }

    private void showProjectSettingDialog(HashMap<String, Object> project) {
        new ProjectSettingsDialog(activity, yB.c(project, "sc_id")).show();
    }

    private void backupProject(HashMap<String, Object> project) {
        String scId = yB.c(project, "sc_id");
        String appName = yB.c(project, "my_ws_name");
        new BackupRestoreManager(activity).backup(scId, appName);
    }

    private void toExportProjectActivity(HashMap<String, Object> project) {
        Intent intent = new Intent(activity, ExportProjectActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", yB.c(project, "sc_id"));
        activity.startActivity(intent);
    }

    private Set<String> getPinnedProjectIds() {
        Set<String> pinnedProjectIds = new LinkedHashSet<>();
        String savedPins = preference.a("pinnedProject", "-1");
        if (savedPins == null || savedPins.trim().isEmpty() || "-1".equals(savedPins.trim())) {
            return pinnedProjectIds;
        }
        for (String value : savedPins.split(",")) {
            String scId = value.trim();
            if (!scId.isEmpty() && !"-1".equals(scId)) {
                pinnedProjectIds.add(scId);
            }
        }
        return pinnedProjectIds;
    }

    private void changePinState(HashMap<String, Object> projectMap) {
        String scId = yB.c(projectMap, "sc_id").trim();
        if (scId.isEmpty()) {
            return;
        }
        Set<String> pinnedProjectIds = getPinnedProjectIds();
        if (!pinnedProjectIds.add(scId)) {
            pinnedProjectIds.remove(scId);
        }
        String savedPins = pinnedProjectIds.isEmpty() ? "-1" : String.join(",", pinnedProjectIds);
        preference.a("pinnedProject", savedPins, true);
        notifyItemRangeChanged(0, getItemCount());
        projectsFragment.refreshProjectsList();
    }

    private boolean isPinned(HashMap<String, Object> projectMap) {
        return getPinnedProjectIds().contains(yB.c(projectMap, "sc_id"));
    }

    private void showProjectOptionsBottomSheet(HashMap<String, Object> projectMap, int position) {
        BottomSheetDialog projectOptionsBSD = new BottomSheetDialog(activity);
        BottomSheetProjectOptionsBinding binding = BottomSheetProjectOptionsBinding.inflate(LayoutInflater.from(activity));
        projectOptionsBSD.setContentView(binding.getRoot());

        binding.title.setText(yB.c(projectMap, "my_ws_name"));
        binding.tvProjectId.setText(yB.c(projectMap, "sc_id"));

        binding.projectSettings.setOnClickListener(v -> {
            toProjectSettingOrRequestPermission(projectMap, position);
            projectOptionsBSD.dismiss();
        });

        binding.projectBackup.setOnClickListener(v -> {
            backupProject(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.importActivity.setOnClickListener(v -> {
            Intent intent = new Intent(activity, ScreenImportActivity.class);
            intent.putExtra(ScreenImportActivity.EXTRA_TARGET_PROJECT_ID, yB.c(projectMap, "sc_id"));
            intent.putExtra(ScreenImportActivity.EXTRA_CLONE_MODE, false);
            activity.startActivity(intent);
            projectOptionsBSD.dismiss();
        });

        binding.pinProject.setOnClickListener(v -> {
            changePinState(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.exportSign.setOnClickListener(v -> {
            toExportProjectActivity(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.projectConfig.setOnClickListener(v -> {
            showProjectSettingDialog(projectMap);
            projectOptionsBSD.dismiss();
        });

        binding.projectDelete.setOnClickListener(v -> {
            projectOptionsBSD.dismiss();
            MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(activity);
            dialog.setIcon(R.drawable.icon_delete);
            dialog.setTitle(Helper.getResString(R.string.delete_project_dialog_title));
            dialog.setMessage(Helper.getResString(R.string.delete_project_dialog_message).replace("%1$s", yB.c(projectMap, "my_app_name")));
            dialog.setPositiveButton(Helper.getResString(R.string.common_word_delete), (v1, which) -> {
                deleteProject(projectMap, position);
                v1.dismiss();
            });
            dialog.setNegativeButton(Helper.getResString(R.string.common_word_cancel), null);
            dialog.show();
        });

        if (isPinned(projectMap)) {
            binding.pinIcon.setImageResource(R.drawable.ic_mtrl_unpin);
            binding.pinText.setText("Unpin project");
        } else {
            binding.pinIcon.setImageResource(R.drawable.ic_mtrl_pin);
            binding.pinText.setText("Pin project");
        }

        projectOptionsBSD.show();
    }

    public static class ProjectViewHolder extends RecyclerView.ViewHolder {
        final MyprojectsItemBinding binding;
        ProjectViewHolder(MyprojectsItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
