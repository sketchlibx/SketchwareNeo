package pro.sketchware.util.library;

import android.util.Log;

import java.util.ArrayList;
import java.util.Set;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import a.a.a.Jp;
import a.a.a.ProjectBuilder;
import mod.jbk.build.BuiltInLibraries;
import mod.jbk.editor.manage.library.ExcludeBuiltInLibrariesActivity;
import pro.sketchware.activities.editor.gradle.BuiltInArtifacts;

/**
 * A class to keep track of a project's built-in libraries.
 */

public class BuiltInLibraryManager {

    private final ArrayList<String> libraryNames = new ArrayList<>();
    private final ArrayList<Jp> libraries = new ArrayList<>();
    private final List<BuiltInLibraries.BuiltInLibrary> excludedLibraries;

    private final ArrayList<String> directlyRequestedLibraryNames = new ArrayList<>();

    private final Set<String> superseded;
    private final Set<String> skippedLibraries = new HashSet<>();

    public BuiltInLibraryManager(String projectId) {
        superseded = BuiltInArtifacts.supersededLibraries(projectId);
        excludedLibraries = ExcludeBuiltInLibrariesActivity.getExcludedLibraries(projectId);
    }

    /**
     * Add a built-in library to the project libraries list.
     * Won't add a library if it's in the list already,
     * or it got excluded with {@link ExcludeBuiltInLibrariesActivity}.
     *
     * @param libraryName The built-in library's name, e.g. material-1.0.0
     */
    public void addLibrary(String libraryName) {
        addLibrary(libraryName, true);
    }

    /**
     * @param libraryName    The built-in library's name, e.g. material-1.0.0
     * @param isDirectRequest true when this call originates from an explicit selection
     *                        condition (a public {@link #addLibrary(String)} call site);
     *                        false when it originates from {@link #addDependencies(String)}
     *                        resolving another library's own transitive dependency.
     */
    private void addLibrary(String libraryName, boolean isDirectRequest) {
        if (isDirectRequest && !directlyRequestedLibraryNames.contains(libraryName)) {
            directlyRequestedLibraryNames.add(libraryName);
        }

        Optional<BuiltInLibraries.BuiltInLibrary> library = BuiltInLibraries.BuiltInLibrary.ofName(libraryName);
        boolean replaced = superseded.contains(libraryName);
        if (!replaced && (!library.isPresent() || !excludedLibraries.contains(library.get()))) {
            if (!libraryNames.contains(libraryName)) {
                Log.d(ProjectBuilder.TAG, "Added built-in library \"" + libraryName + "\" to project's dependencies");
                libraryNames.add(libraryName);
                libraries.add(new Jp(libraryName));
                addDependencies(libraryName);
            } else {
                Log.v(ProjectBuilder.TAG, "Didn't add built-in library \"" + libraryName + "\" to project's dependencies again");
            }
        } else if (skippedLibraries.add(libraryName)) {
            Log.v(ProjectBuilder.TAG, "Didn't add built-in library \"" + libraryName + "\" to project's dependencies as it's excluded or replaced by a newer local version");
            Log.v(ProjectBuilder.TAG, "Adding its dependencies though");
            addDependencies(libraryName);
        }
    }

    private void addDependencies(String libraryName) {
        for (String libraryDependency : BuiltInLibraryUtils.getKnownDependencies(libraryName)) {
            addLibrary(libraryDependency, false);
        }
    }

    public boolean isDirectlyRequired(String libraryName) {
        return directlyRequestedLibraryNames.contains(libraryName);
    }

    public boolean containsLibrary(String libraryName) {
        Optional<BuiltInLibraries.BuiltInLibrary> library = BuiltInLibraries.BuiltInLibrary.ofName(libraryName);
        if (!library.isPresent()) {
            return false;
        }
        return libraries.contains(new Jp(library.get().getName()));
    }

    /**
     * @return {@link BuiltInLibraryManager#libraries}
     */
    public ArrayList<Jp> getLibraries() {
        return libraries;
    }
}
