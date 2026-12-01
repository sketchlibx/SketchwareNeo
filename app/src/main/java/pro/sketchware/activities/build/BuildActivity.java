package pro.sketchware.activities.build;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.besome.sketch.tools.CompileLogActivity;
import pro.sketchware.R;
import pro.sketchware.build.BuildHistoryStore;
import pro.sketchware.databinding.ActivityBuildBinding;
import pro.sketchware.databinding.ItemBuildHistoryBinding;
import pro.sketchware.utility.ThemeUtils;
import mod.hey.studios.project.backup.BackupFactory;

public class BuildActivity extends BaseAppCompatActivity {

    private ActivityBuildBinding binding;
    private HistoryAdapter adapter;
    private int filter;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        enableEdgeToEdgeNoContrast();
        binding = ActivityBuildBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBarLayout, (view, insets) -> {
            Insets statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(view.getPaddingLeft(), statusBars.top, view.getPaddingRight(), view.getPaddingBottom());
            return insets;
        });
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_build_tips) {
                showTips();
                return true;
            }
            return false;
        });
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter();
        binding.recyclerView.setAdapter(adapter);
        binding.filters.setSingleSelection(true);
        binding.filters.setSelectionRequired(true);
        binding.filters.addOnButtonCheckedListener((group, checkedId, checked) -> {
            if (!checked) return;
            filter = checkedId == R.id.tab_builds ? 1
                    : checkedId == R.id.tab_backups ? 2
                    : checkedId == R.id.tab_tips ? 3 : 0;
            if (group.getCheckedButtonId() != checkedId) group.check(checkedId);
            refresh();
        });
        filter = 0;
        binding.filters.check(R.id.tab_all);
        BuildHistoryStore.markViewed(this);
        refresh();
    }

    private void refresh() {
        if (filter == 2) {
            adapter.submitBackups(findBackups());
            binding.emptyTitle.setText("No backups found");
            binding.emptyMessage.setText("Create a project backup from the project menu to see it here.");
        } else if (filter == 3) {
            adapter.submitTips(getBuildTips());
            binding.emptyTitle.setText("Build tips");
            binding.emptyMessage.setText("Practical checks for reliable debug and release builds.");
        } else if (filter == 1) {
            adapter.submit(BuildHistoryStore.getEntries(this));
            binding.emptyTitle.setText("No builds yet");
            binding.emptyMessage.setText("Successful builds and build problems will appear here.");
        } else {
            adapter.submitAll(BuildHistoryStore.getEntries(this), findBackups());
            binding.emptyTitle.setText("No activity yet");
            binding.emptyMessage.setText("Your builds and saved project backups will appear here.");
        }
        binding.emptyState.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private List<File> findBackups() {
        File directory = new File(BackupFactory.getBackupDir());
        List<File> backups = new ArrayList<>();
        collectBackups(directory, 0, backups);
        backups.sort((first, second) -> Long.compare(second.lastModified(), first.lastModified()));
        return backups;
    }

    private void collectBackups(File directory, int depth, List<File> result) {
        if (directory == null || depth > 4 || result.size() >= 1000 || !directory.isDirectory()) return;
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (result.size() >= 1000) return;
            if (child.isFile() && child.getName().toLowerCase(Locale.ROOT)
                    .endsWith("." + BackupFactory.EXTENSION)) {
                result.add(child);
            } else if (child.isDirectory()) {
                collectBackups(child, depth + 1, result);
            }
        }
    }

    private List<BuildTip> getBuildTips() {
        List<BuildTip> tips = new ArrayList<>();
        tips.add(new BuildTip("SDK platform", "Install the Android platform and matching build tools selected by this project.", R.drawable.ic_mtrl_settings));
        tips.add(new BuildTip("Resolve the first compiler error", "Later errors can be side effects of the first failure. Start with the earliest real error in Compile Log.", R.drawable.ic_mtrl_warning));
        tips.add(new BuildTip("Check app identity", "Verify the application ID, manifest permissions and version code before making a release build.", R.drawable.ic_mtrl_info));
        tips.add(new BuildTip("Protect release signing", "Keep a secure copy of your release keystore and remember its passwords. A debug key is not a replacement for your release key.", R.drawable.ic_mtrl_shield_check));
        tips.add(new BuildTip("Keep a recent backup", "Create a project backup before changing libraries, shrinking rules or project structure.", R.drawable.ic_mtrl_history));
        tips.add(new BuildTip("Review shrinking rules", "When R8 removes code used through reflection or libraries, add only the required keep rules and test the release APK.", R.drawable.ic_mtrl_code));
        return tips;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null && adapter != null) refresh();
    }

    private void shareBackup(File backup) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", backup);
            Intent share = new Intent(Intent.ACTION_SEND)
                    .setType("application/octet-stream")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share backup"));
        } catch (Exception error) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage("Could not share this backup: " + error.getMessage())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    private void showTips() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Build tips")
                .setMessage("Check the compile log when a build fails. Keep the selected Android SDK platform installed and verify the signing key before making a release build.")
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void openEntry(BuildHistoryStore.Entry entry) {
        if (!entry.success) {
            Intent intent = new Intent(this, CompileLogActivity.class);
            intent.putExtra("sc_id", entry.projectId);
            intent.putExtra("error", entry.error);
            startActivity(intent);
            return;
        }
        File apk = entry.apkPath == null || entry.apkPath.isEmpty() ? null : new File(entry.apkPath);
        if (apk == null || !apk.isFile()) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage("The APK file is no longer available.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception error) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage("Could not open the package installer: " + error.getMessage())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    private final class HistoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_HEADER = 0;
        private static final int TYPE_ENTRY = 1;
        private static final int TYPE_BACKUP = 2;
        private static final int TYPE_TIP = 3;
        private final List<Object> rows = new ArrayList<>();

        void submit(List<BuildHistoryStore.Entry> entries) {
            rows.clear();
            String currentGroup = null;
            for (BuildHistoryStore.Entry entry : entries) {
                String group = getGroupLabel(entry.finishedAt);
                if (!group.equals(currentGroup)) {
                    rows.add(group);
                    currentGroup = group;
                }
                rows.add(entry);
            }
            notifyDataSetChanged();
        }

        void submitBackups(List<File> backups) {
            ArrayList<Object> items = new ArrayList<>(backups);
            submitRows(items);
        }

        void submitTips(List<BuildTip> tips) {
            rows.clear();
            rows.addAll(tips);
            notifyDataSetChanged();
        }

        void submitAll(List<BuildHistoryStore.Entry> entries, List<File> backups) {
            ArrayList<Object> items = new ArrayList<>(entries.size() + backups.size());
            items.addAll(entries);
            items.addAll(backups);
            items.sort((first, second) -> Long.compare(getTimestamp(second), getTimestamp(first)));
            submitRows(items);
        }

        private void submitRows(List<Object> items) {
            rows.clear();
            String currentGroup = null;
            for (Object item : items) {
                String group = getGroupLabel(getTimestamp(item));
                if (!group.equals(currentGroup)) {
                    rows.add(group);
                    currentGroup = group;
                }
                rows.add(item);
            }
            notifyDataSetChanged();
        }

        private long getTimestamp(Object item) {
            return item instanceof File ? ((File) item).lastModified() : ((BuildHistoryStore.Entry) item).finishedAt;
        }

        private String getGroupLabel(long timestamp) {
            if (DateUtils.isToday(timestamp)) return "TODAY";
            if (DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS)) return "YESTERDAY";
            return DateFormat.getMediumDateFormat(BuildActivity.this).format(timestamp).toUpperCase(Locale.getDefault());
        }

        @Override
        public int getItemViewType(int position) {
            Object row = rows.get(position);
            if (row instanceof String) return TYPE_HEADER;
            if (row instanceof File) return TYPE_BACKUP;
            if (row instanceof BuildTip) return TYPE_TIP;
            return TYPE_ENTRY;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_HEADER) {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_build_history_header, parent, false);
                return new HeaderHolder(view);
            }
            if (viewType == TYPE_TIP) {
                View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_build_tip, parent, false);
                return new TipHolder(view);
            }
            return new EntryHolder(ItemBuildHistoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Object row = rows.get(position);
            if (holder instanceof HeaderHolder) {
                ((HeaderHolder) holder).title.setText((String) row);
                return;
            }
            if (holder instanceof TipHolder) {
                BuildTip tip = (BuildTip) row;
                TipHolder tipHolder = (TipHolder) holder;
                tipHolder.icon.setImageResource(tip.icon);
                tipHolder.title.setText(tip.title);
                tipHolder.message.setText(tip.message);
                return;
            }
            ItemBuildHistoryBinding item = ((EntryHolder) holder).binding;
            if (row instanceof File backup) {
                item.title.setText(backup.getName());
                item.packageName.setText(backup.getParentFile() == null ? "" : backup.getParentFile().getAbsolutePath());
                item.time.setText(DateUtils.getRelativeTimeSpanString(backup.lastModified(),
                        System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
                item.status.setText("Backup");
                item.status.setTextColor(ThemeUtils.getColor(BuildActivity.this, R.attr.colorOnSecondaryContainer));
                item.statusIcon.setImageResource(R.drawable.ic_backup);
                item.statusIcon.setColorFilter(ThemeUtils.getColor(BuildActivity.this, R.attr.colorOnSecondaryContainer));
                item.details.setText(Formatter.formatFileSize(BuildActivity.this, backup.length()));
                item.action.setText("SHARE");
                item.action.setVisibility(View.VISIBLE);
                item.action.setOnClickListener(view -> shareBackup(backup));
                holder.itemView.setOnClickListener(view -> shareBackup(backup));
                return;
            }
            BuildHistoryStore.Entry entry = (BuildHistoryStore.Entry) row;
            item.title.setText(entry.projectName == null || entry.projectName.isEmpty() ? entry.projectId : entry.projectName);
            item.packageName.setText(entry.packageName == null ? "" : entry.packageName);
            item.time.setText(DateUtils.getRelativeTimeSpanString(entry.finishedAt,
                    System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            item.status.setText(entry.success ? "Built" : "Build failed");
            item.status.setTextColor(ThemeUtils.getColor(BuildActivity.this,
                    entry.success ? R.attr.colorPrimary : R.attr.colorError));
            item.statusIcon.setImageResource(entry.success ? R.drawable.ic_mtrl_check : R.drawable.ic_mtrl_error_outline);
            item.statusIcon.setColorFilter(ThemeUtils.getColor(BuildActivity.this,
                    entry.success ? R.attr.colorOnSecondaryContainer : R.attr.colorOnErrorContainer));
            item.details.setText(entry.success
                    ? String.format(Locale.getDefault(), "%.1f s · %s", entry.durationMillis() / 1000f,
                    Formatter.formatFileSize(BuildActivity.this, entry.apkBytes))
                    : (entry.error == null || entry.error.isEmpty() ? "Build did not finish" : entry.error));
            item.action.setText(entry.success ? "INSTALL" : "OPEN PROBLEM");
            File apk = entry.apkPath == null || entry.apkPath.trim().isEmpty() ? null : new File(entry.apkPath);
            boolean apkAvailable = apk != null && apk.isFile() && apk.length() > 0L;
            item.action.setVisibility(entry.success ? (apkAvailable ? View.VISIBLE : View.GONE) : View.VISIBLE);
            item.action.setOnClickListener(view -> openEntry(entry));
            holder.itemView.setOnClickListener(view -> openEntry(entry));
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }

        final class HeaderHolder extends RecyclerView.ViewHolder {
            final TextView title;

            HeaderHolder(View view) {
                super(view);
                title = (TextView) view;
            }
        }

        final class EntryHolder extends RecyclerView.ViewHolder {
            final ItemBuildHistoryBinding binding;

            EntryHolder(ItemBuildHistoryBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }

        final class TipHolder extends RecyclerView.ViewHolder {
            final android.widget.ImageView icon;
            final TextView title;
            final TextView message;

            TipHolder(View view) {
                super(view);
                icon = view.findViewById(R.id.tip_icon);
                title = view.findViewById(R.id.tip_title);
                message = view.findViewById(R.id.tip_message);
            }
        }
    }

    private static final class BuildTip {
        final String title;
        final String message;
        final int icon;

        BuildTip(String title, String message, int icon) {
            this.title = title;
            this.message = message;
            this.icon = icon;
        }
    }

}
