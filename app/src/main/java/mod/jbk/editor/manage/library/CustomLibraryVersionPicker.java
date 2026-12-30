package mod.jbk.editor.manage.library;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;

import dev.aldi.sayuti.editor.manage.LibraryDownloaderDialogFragment;
import dev.aldi.sayuti.editor.manage.LocalLibrariesUtil;
import mod.hey.studios.build.BuildSettings;
import pro.sketchware.R;
import pro.sketchware.activities.editor.gradle.BuiltInArtifacts;
import pro.sketchware.activities.ide.IdeDialogs;
import pro.sketchware.databinding.DialogIdeSearchBinding;
import pro.sketchware.utility.SketchwareUtil;

public class CustomLibraryVersionPicker {

    private final AppCompatActivity activity;
    private final String scId;

    public CustomLibraryVersionPicker(AppCompatActivity activity, String scId) {
        this.activity = activity;
        this.scId = scId;
    }

    public void show() {
        Map<String, String> libraries = BuiltInArtifacts.builtInCoordinates();
        DialogIdeSearchBinding binding = DialogIdeSearchBinding.inflate(activity.getLayoutInflater());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, R.layout.item_ide_result, new ArrayList<>());
        binding.results.setAdapter(adapter);
        fill(adapter, libraries, "");
        binding.input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                fill(adapter, libraries, s.toString().trim().toLowerCase(Locale.ROOT));
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle("Choose a built-in library")
                .setView(binding.getRoot())
                .setNegativeButton("Close", null)
                .show();

        binding.results.setOnItemClickListener((parent, view, position, id) -> {
            String coordinate = adapter.getItem(position).split("\n")[0];
            dialog.dismiss();
            askVersion(coordinate, libraries.get(coordinate));
        });
    }

    private void fill(ArrayAdapter<String> adapter, Map<String, String> libraries, String query) {
        adapter.clear();
        for (Map.Entry<String, String> library : libraries.entrySet()) {
            if (library.getKey().contains(query)) {
                adapter.add(library.getKey() + "\nBuilt-in " + library.getValue());
            }
        }
    }

    private void askVersion(String coordinate, String builtInVersion) {
        IdeDialogs.input(activity, coordinate, "Version newer than " + builtInVersion, "", version -> {
            if (BuiltInArtifacts.compareVersions(version, builtInVersion) <= 0) {
                SketchwareUtil.toastError("Enter a version newer than " + builtInVersion);
                return;
            }
            download(coordinate + ":" + version);
        });
    }

    private void download(String dependency) {
        Bundle bundle = new Bundle();
        bundle.putBoolean("notAssociatedWithProject", false);
        bundle.putSerializable("buildSettings", new BuildSettings(scId));
        bundle.putString("localLibFile", LocalLibrariesUtil.getLocalLibFile(scId).getAbsolutePath());
        bundle.putString("scId", scId);
        bundle.putString("prefillDependency", dependency);

        LibraryDownloaderDialogFragment fragment = new LibraryDownloaderDialogFragment();
        fragment.setArguments(bundle);
        fragment.setOnLibraryDownloadedTask(dependencies -> {
            LocalLibrariesUtil.clearCache();
            SketchwareUtil.toast("The new version will be used in the next build");
        });
        fragment.show(activity.getSupportFragmentManager(), "library_downloader_dialog");
    }
}
