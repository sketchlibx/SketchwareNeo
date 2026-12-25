package pro.sketchware.activities.ide;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import pro.sketchware.R;
import pro.sketchware.databinding.DialogIdeSearchBinding;
import pro.sketchware.utility.SketchwareUtil;

public class ProjectSearchDialog {

    public interface Listener {
        void onResultSelected(File file, int line);
    }

    private static final int MAX_RESULTS = 200;
    private static final long MAX_FILE_SIZE = 1024 * 1024;
    private static final String[] TEXT_EXTENSIONS = {
            ".java", ".kt", ".xml", ".gradle", ".kts", ".toml", ".properties", ".pro", ".json",
            ".txt", ".md", ".c", ".h", ".cpp", ".hpp", ".cmake"
    };

    private final Activity activity;
    private final File projectDirectory;
    private final Set<String> excludedNames;
    private final Listener listener;
    private final List<Match> matches = new ArrayList<>();

    public ProjectSearchDialog(Activity activity, File projectDirectory, Set<String> excludedNames,
                               Listener listener) {
        this.activity = activity;
        this.projectDirectory = projectDirectory;
        this.excludedNames = excludedNames;
        this.listener = listener;
    }

    public void show(String initialQuery) {
        DialogIdeSearchBinding binding = DialogIdeSearchBinding.inflate(activity.getLayoutInflater());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, R.layout.item_ide_result, new ArrayList<>());
        binding.results.setAdapter(adapter);
        binding.input.setText(initialQuery);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle("Find in files")
                .setView(binding.getRoot())
                .setNegativeButton("Close", null)
                .show();

        binding.input.setOnEditorActionListener((view, actionId, event) -> {
            String query = String.valueOf(binding.input.getText()).trim().toLowerCase(Locale.ROOT);
            if (!query.isEmpty()) search(query, adapter, dialog);
            return true;
        });
        if (!initialQuery.isEmpty()) search(initialQuery.toLowerCase(Locale.ROOT), adapter, dialog);
        binding.results.setOnItemClickListener((parent, view, position, id) -> {
            Match match = matches.get(position);
            dialog.dismiss();
            listener.onResultSelected(match.file(), match.line());
        });
    }

    private void search(String query, ArrayAdapter<String> adapter, AlertDialog dialog) {
        new Thread(() -> {
            List<Match> found = new ArrayList<>();
            searchDirectory(projectDirectory, query, found);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (!dialog.isShowing()) return;
                matches.clear();
                matches.addAll(found);
                adapter.clear();
                for (Match match : found) {
                    adapter.add(match.file().getName() + ":" + match.line() + "\n" + match.text());
                }
                if (found.isEmpty()) SketchwareUtil.toast("No results");
            });
        }).start();
    }

    private void searchDirectory(File directory, String query, List<Match> found) {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (found.size() >= MAX_RESULTS) return;
            if (directory.equals(projectDirectory) && excludedNames.contains(file.getName())) continue;
            if (file.isDirectory()) {
                searchDirectory(file, query, found);
            } else if (isSearchable(file)) {
                searchFile(file, query, found);
            }
        }
    }

    private boolean isSearchable(File file) {
        if (file.length() > MAX_FILE_SIZE) return false;
        String name = file.getName().toLowerCase(Locale.ROOT);
        for (String extension : TEXT_EXTENSIONS) {
            if (name.endsWith(extension)) return true;
        }
        return false;
    }

    private void searchFile(File file, String query, List<Match> found) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String text;
            int line = 1;
            while ((text = reader.readLine()) != null && found.size() < MAX_RESULTS) {
                if (text.toLowerCase(Locale.ROOT).contains(query)) {
                    found.add(new Match(file, line, text.trim()));
                }
                line++;
            }
        } catch (IOException e) {
            found.add(new Match(file, 1, "Could not read file"));
        }
    }

    private record Match(File file, int line, String text) {
    }
}
