package mod.khaled.logcat;

import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import com.google.android.material.shape.RelativeCornerSize;
import static pro.sketchware.utility.FileUtil.createNewFileIfNotPresent;

import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;


import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityLogcatreaderBinding;
import pro.sketchware.databinding.EasyDeleteEdittextBinding;
import pro.sketchware.databinding.ViewLogcatItemBinding;
import pro.sketchware.lib.base.BaseTextWatcher;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class LogReaderActivity extends BaseAppCompatActivity {
    public static final String EXTRA_INITIAL_DEVICE_LOGCAT = "initial_device_logcat";
    public static final String EXTRA_DEVICE_NAME = "device_name";

    private boolean deviceSnapshotMode;
    private final BroadcastReceiver logger = new Logger();
    
    
    private final ArrayList<HashMap<String, Object>> mainList = new ArrayList<>();
    private final ArrayList<HashMap<String, Object>> displayList = new ArrayList<>();
    
    private final ArrayList<HashMap<String, Object>> pendingLogs = new ArrayList<>();
    private final Handler batchHandler = new Handler(Looper.getMainLooper());
    private boolean isBatchScheduled = false;
    
    private String pkgFilter = "";
    private String packageName = "neo.sketchware";
    private boolean autoScroll = true;
    private boolean loggerRegistered;
    private boolean paused;
    private String selectedLevel = "ALL";
    private ArrayList<String> pkgFilterList = new ArrayList<>();

    private ActivityLogcatreaderBinding binding;
    private Adapter adapter;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);

        binding = ActivityLogcatreaderBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        initialize();
    }

    private void initialize() {
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(false);
        binding.logsRecyclerView.setLayoutManager(layoutManager);
        
        adapter = new Adapter(displayList);
        binding.logsRecyclerView.setAdapter(adapter);
        setupLevelFilters();

        String initialDeviceLogs = getIntent().getStringExtra(EXTRA_INITIAL_DEVICE_LOGCAT);
        deviceSnapshotMode = initialDeviceLogs != null;
        if (deviceSnapshotMode) {
            packageName = getIntent().getStringExtra(EXTRA_DEVICE_NAME);
            if (packageName == null || packageName.trim().isEmpty()) packageName = "Wireless Android device";
            binding.topAppBar.setTitle("Device Logcat");
            loadDeviceSnapshot(initialDeviceLogs);
        } else {
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction("neo.sketchware.ACTION_NEW_DEBUG_LOG");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(logger, intentFilter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(logger, intentFilter);
            }
            loggerRegistered = true;
            String projectPackage = getIntent().getStringExtra("project_package");
            if (projectPackage != null && !projectPackage.trim().isEmpty()) {
                packageName = projectPackage.trim();
                Intent historyRequest = new Intent("neo.sketchware.REQUEST_DEBUG_LOGS");
                historyRequest.setPackage(projectPackage);
                sendBroadcast(historyRequest);
            } else {
                packageName = getPackageName();
            }
        }

        binding.topAppBar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));
        binding.topAppBar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_clear) {
                mainList.clear();
                displayList.clear();
                pendingLogs.clear();
                adapter.notifyDataSetChanged();
                adapter.checkEmptyState();
            } else if (id == R.id.action_auto_scroll) {
                autoScroll = !item.isChecked();
                item.setChecked(autoScroll);
                if (autoScroll && !displayList.isEmpty()) {
                    binding.logsRecyclerView.scrollToPosition(displayList.size() - 1);
                }
            } else if (id == R.id.action_filter) {
                showFilterDialog();
            } else if (id == R.id.action_pause) {
                paused = !item.isChecked();
                item.setChecked(paused);
                item.setTitle(paused ? "Resume live updates" : "Pause live updates");
                if (!paused) applyFilters();
            } else if (id == R.id.action_export) {
                exportLogcat(mainList);
            }
            return true;
        });

        binding.searchInput.addTextChangedListener(new BaseTextWatcher() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }
        });
    }

    private void loadDeviceSnapshot(String rawLogs) {
        if (rawLogs == null || rawLogs.isEmpty()) {
            adapter.checkEmptyState();
            return;
        }
        String previousDate = "";
        String previousLevel = "";
        String previousTag = "";
        for (String line : rawLogs.split("\\r?\\n")) {
            if (line.trim().isEmpty()) continue;
            LogcatParser.Entry entry = LogcatParser.parse(line);
            if (entry == null) continue;
            HashMap<String, Object> log = new HashMap<>();
            log.put("pkgName", packageName);
            log.put("logRaw", line);
            if (entry.parsed) {
                previousDate = entry.date;
                previousLevel = entry.level;
                previousTag = entry.tag;
                log.put("date", entry.date);
                log.put("type", entry.level);
                log.put("header", entry.tag);
                log.put("body", entry.message);
                log.put("culturedLog", "true");
            } else if (!previousLevel.isEmpty()) {
                log.put("date", previousDate);
                log.put("type", previousLevel);
                log.put("header", previousTag);
                log.put("body", entry.message);
                log.put("culturedLog", "true");
            }
            mainList.add(log);
        }
        while (mainList.size() > 5000) mainList.remove(0);
        applyFilters();
    }

    private void setupLevelFilters() {
        ChipGroup group = binding.levelFilters;
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        String[][] levels = {
                {"ALL", "All"}, {"V", "Verbose"}, {"D", "Debug"}, {"I", "Info"},
                {"W", "Warnings"}, {"E", "Errors"}, {"A", "Assert"}
        };
        for (String[] level : levels) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(level[1]);
            chip.setTag(level[0]);
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setCheckedIconVisible(false);
            chip.setTextSize(12f);
            chip.setChipStrokeWidth(0f);
            chip.setEnsureMinTouchTargetSize(false);
            chip.setShapeAppearanceModel(chip.getShapeAppearanceModel().withCornerSize(new RelativeCornerSize(0.5f)));
            group.addView(chip);
            if ("ALL".equals(level[0])) group.check(chip.getId());
        }
        updateLevelChipStyles();
        group.setOnCheckedStateChangeListener((chipGroup, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            View selected = chipGroup.findViewById(checkedIds.get(0));
            if (selected != null && selected.getTag() != null) {
                selectedLevel = String.valueOf(selected.getTag());
                updateLevelChipStyles();
                TransitionManager.beginDelayedTransition((ViewGroup) binding.contentLayout, new Fade().setDuration(160L));
                applyFilters();
            }
        });
    }

    private void updateLevelChipStyles() {
        int selectedBackground = MaterialColors.getColor(binding.levelFilters, R.attr.colorSecondaryContainer);
        int selectedText = MaterialColors.getColor(binding.levelFilters, R.attr.colorOnSecondaryContainer);
        int idleBackground = MaterialColors.getColor(binding.levelFilters, R.attr.colorSurfaceContainerHigh);
        int idleText = MaterialColors.getColor(binding.levelFilters, R.attr.colorOnSurfaceVariant);
        for (int i = 0; i < binding.levelFilters.getChildCount(); i++) {
            View child = binding.levelFilters.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(chip.isChecked() ? selectedBackground : idleBackground));
                chip.setTextColor(chip.isChecked() ? selectedText : idleText);
            }
        }
    }

    private boolean matchesLog(HashMap<String, Object> log) {
        String query = Helper.getText(binding.searchInput).trim();
        if (!query.isEmpty() && !safeGet(log, "logRaw").toLowerCase(Locale.ROOT)
                .contains(query.toLowerCase(Locale.ROOT))) return false;
        if (!pkgFilterList.isEmpty() && !pkgFilterList.contains(safeGet(log, "pkgName"))) return false;
        return LogcatParser.matchesLevel(selectedLevel, safeGet(log, "type"));
    }

    private void applyFilters() {
        displayList.clear();
        for (HashMap<String, Object> log : mainList) {
            if (matchesLog(log)) displayList.add(log);
        }
        adapter.notifyDataSetChanged();
        adapter.checkEmptyState();
    }

    void showFilterDialog() {
        var dialogBinding = EasyDeleteEdittextBinding.inflate(getLayoutInflater());
        View view = dialogBinding.getRoot();
        dialogBinding.imgDelete.setVisibility(View.GONE);
        dialogBinding.easyEdInput.setText(pkgFilter);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Filter by Package Name")
                .setMessage("Separate multiple package names with a comma (,).")
                .setIcon(R.drawable.ic_mtrl_filter)
                .setView(view)
                .setPositiveButton("Apply", (dialog, which) -> {
                    pkgFilter = Helper.getText(dialogBinding.easyEdInput).trim();
                    if (pkgFilter.isEmpty()) {
                        pkgFilterList.clear();
                    } else {
                        pkgFilterList = new ArrayList<>(Arrays.asList(pkgFilter.split("\\s*,\\s*")));
                    }
                    applyFilters();
                })
                .setNeutralButton("Reset", (dialog, which) -> {
                    pkgFilter = "";
                    pkgFilterList.clear();
                    applyFilters();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String safeGet(HashMap<String, Object> log, String key) {
        Object value = log.get(key);
        return value != null ? value.toString() : "";
    }

    private void exportLogcat(ArrayList<HashMap<String, Object>> logs) {
        if (logs.isEmpty()) {
            SketchwareUtil.toastError("Nothing to Export");
            return;
        }
        try {
            String fileName = Calendar.getInstance(Locale.ENGLISH).getTimeInMillis() + ".txt";
            String filePath = Environment.getExternalStorageDirectory() + "/.sketchware/logcat/" + packageName + "/" + fileName;
            char[] starCharacters = new char[95];
            Arrays.fill(starCharacters, '*');
            String stars = new String(starCharacters);
            createNewFileIfNotPresent(filePath);
            StringBuilder contentBuilder = new StringBuilder();
            String formattedDate = new SimpleDateFormat("yyyy/MM/dd 'at' HH:mm:ss", Locale.ENGLISH).format(new Date());

            contentBuilder.append(stars).append("\n");
            contentBuilder.append("** Exported logcat for ").append(packageName).append(" on ").append(formattedDate).append(" **\n");
            contentBuilder.append(stars).append("\n\n");

            for (HashMap<String, Object> log : logs) {
                String date = safeGet(log, "date");
                String type = safeGet(log, "type");
                String tag = safeGet(log, "header");
                String body = safeGet(log, "body");

                if (!type.isEmpty()) {
                    contentBuilder.append(String.format(Locale.ENGLISH, "[%s] %s/%s: %s\n", date, type, tag, body));
                } else {
                    contentBuilder.append(safeGet(log, "logRaw")).append("\n");
                }
            }
            FileUtil.writeFile(filePath, contentBuilder.toString());
            SketchwareUtil.toast("Logcat exported successfully: " + filePath);
        } catch (Exception ex) {
            SketchwareUtil.toastError("Export failed!");
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        binding.searchInput.clearFocus();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (loggerRegistered) {
            try {
                unregisterReceiver(logger);
            } catch (IllegalArgumentException ignored) {
            }
            loggerRegistered = false;
        }
        batchHandler.removeCallbacksAndMessages(null);
    }

    private final Runnable processBatchRunnable = () -> {
        isBatchScheduled = false;
        if (pendingLogs.isEmpty()) return;
        pendingLogs.clear();
        if (!paused) applyFilters();
    };

    private class Logger extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.hasExtra("log") && intent.getStringExtra("log") != null) {
                HashMap<String, Object> map = new HashMap<>();
                
                if (intent.hasExtra("packageName")) {
                    String pkg = intent.getStringExtra("packageName");
                    map.put("pkgName", pkg);
                    packageName = pkg;
                }
                
                String logRaw = intent.getStringExtra("log");
                map.put("logRaw", logRaw);

                LogcatParser.Entry entry = LogcatParser.parse(logRaw);
                if (entry == null) return;
                if (entry.parsed) {
                    map.put("date", entry.date);
                    map.put("type", entry.level);
                    map.put("header", entry.tag);
                    map.put("body", entry.message);
                    map.put("culturedLog", "true");
                } else if (!mainList.isEmpty() && mainList.get(mainList.size() - 1).containsKey("culturedLog")) {
                    HashMap<String, Object> previous = mainList.get(mainList.size() - 1);
                    map.put("date", safeGet(previous, "date"));
                    map.put("type", safeGet(previous, "type"));
                    map.put("header", safeGet(previous, "header"));
                    map.put("body", entry.message);
                    map.put("culturedLog", "true");
                }

                mainList.add(map);
                pendingLogs.add(map);
                while (mainList.size() > 5000) mainList.remove(0);
                while (pendingLogs.size() > 500) pendingLogs.remove(0);

                if (!isBatchScheduled) {
                    isBatchScheduled = true;
                    batchHandler.postDelayed(processBatchRunnable, 200);
                }
            }
        }
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.ViewHolder> {
        private final ArrayList<HashMap<String, Object>> data;

        public Adapter(ArrayList<HashMap<String, Object>> data) {
            this.data = data;
            checkEmptyState();
        }

        public void checkEmptyState() {
            binding.noContentLayout.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            if (autoScroll && !data.isEmpty()) {
                binding.logsRecyclerView.scrollToPosition(data.size() - 1);
            }
        }

        @Override
        @NonNull
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            var listBinding = ViewLogcatItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
            return new ViewHolder(listBinding);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            var lb = holder.listBinding;
            HashMap<String, Object> itemData = data.get(position);

            if (itemData.containsKey("culturedLog")) {
                String typeStr = safeGet(itemData, "type");
                String tagStr = safeGet(itemData, "header");
                
                lb.type.setText(typeStr);
                lb.dateHeader.setText(String.format("%s | %s", safeGet(itemData, "date"), tagStr));
                lb.log.setText(safeGet(itemData, "body"));

                int indicatorColor;
                int badgeBgColor;
                int badgeTextColor;
                switch (typeStr) {
                    case "E":
                        indicatorColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorError);
                        badgeBgColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorErrorContainer);
                        badgeTextColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnErrorContainer);
                        break;
                    case "W":
                        indicatorColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorTertiary);
                        badgeBgColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorTertiaryContainer);
                        badgeTextColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnTertiaryContainer);
                        break;
                    case "I":
                        indicatorColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorSecondary);
                        badgeBgColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorSecondaryContainer);
                        badgeTextColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnSecondaryContainer);
                        break;
                    case "A":
                        indicatorColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorError);
                        badgeBgColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorErrorContainer);
                        badgeTextColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnErrorContainer);
                        break;
                    case "V":
                        indicatorColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOutline);
                        badgeBgColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorSurfaceContainerHighest);
                        badgeTextColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnSurfaceVariant);
                        break;
                    case "D":
                    default:
                        indicatorColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorPrimary);
                        badgeBgColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorPrimaryContainer);
                        badgeTextColor = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnPrimaryContainer);
                        break;
                }

                lb.severityIndicator.setBackgroundColor(indicatorColor);
                lb.badgeType.setCardBackgroundColor(badgeBgColor);
                lb.type.setTextColor(badgeTextColor);
            } else {
                lb.log.setText(safeGet(itemData, "logRaw"));
                lb.type.setText("U");
                int neutral = MaterialColors.getColor(lb.getRoot(), R.attr.colorOnSurfaceVariant);
                int neutralContainer = MaterialColors.getColor(lb.getRoot(), R.attr.colorSurfaceContainerHighest);
                lb.severityIndicator.setBackgroundColor(neutral);
                lb.badgeType.setCardBackgroundColor(neutralContainer);
                lb.type.setTextColor(neutral);
                lb.dateHeader.setText("Unknown Format");
            }

            if (itemData.containsKey("pkgName")) {
                lb.pkgName.setText(safeGet(itemData, "pkgName"));
                lb.pkgName.setVisibility(View.VISIBLE);
            } else {
                lb.pkgName.setVisibility(View.GONE);
            }
            
            lb.cardRoot.setOnLongClickListener(v -> {
                SketchwareUtil.toast("Copied to clipboard");
                ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                        .setPrimaryClip(ClipData.newPlainText("log", safeGet(itemData, "logRaw")));
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        private class ViewHolder extends RecyclerView.ViewHolder {
            private final ViewLogcatItemBinding listBinding;
            public ViewHolder(@NonNull ViewLogcatItemBinding listBinding) {
                super(listBinding.getRoot());
                this.listBinding = listBinding;
            }
        }
    }
}
