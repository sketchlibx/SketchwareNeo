package pro.sketchware.activities.ide;

import android.app.Activity;
import android.view.View;


import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import pro.sketchware.R;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;

public class ExplorerFileActions {

    public interface Listener {
        boolean prepare(File target);

        void onCompleted(File removed);
    }

    private static final String NEW_FILE = "New file";
    private static final String NEW_FOLDER = "New folder";
    private static final String RENAME = "Rename";
    private static final String DELETE = "Delete";
    private static final String COPY = "Copy";
    private static final String MOVE = "Move";
    private static final String PASTE = "Paste";

    private static File clipboard;
    private static boolean moveClipboard;

    private final Activity activity;
    private final List<File> roots;
    private final String packageName;
    private final Listener listener;

    public ExplorerFileActions(Activity activity, List<File> roots, String packageName, Listener listener) {
        this.activity = activity;
        this.roots = roots;
        this.packageName = packageName;
        this.listener = listener;
    }

    public boolean show(View anchor, File target, boolean directory, List<IdePopup.Item> extras) {
        List<IdePopup.Item> items = new ArrayList<>(extras);
        if (target != null && isInsideRoots(target)) {
            if (directory) {
                items.add(new IdePopup.Item(NEW_FILE, R.drawable.ic_mtrl_add, () -> newFile(target)));
                items.add(new IdePopup.Item(NEW_FOLDER, R.drawable.ic_mtrl_folder,
                        () -> askName(NEW_FOLDER, "", name -> createFolder(target, name))));
                if (clipboard != null && clipboard.exists() && isInsideRoots(clipboard)) {
                    items.add(new IdePopup.Item(PASTE, R.drawable.ic_mtrl_check, () -> paste(target)));
                }
            }
            if (!roots.contains(target)) {
                items.add(new IdePopup.Item(RENAME, R.drawable.ic_mtrl_edit,
                        () -> askName(RENAME, target.getName(), name -> rename(target, name))));
                items.add(new IdePopup.Item(COPY, R.drawable.ic_mtrl_copy, () -> pick(target, false)));
                items.add(new IdePopup.Item(MOVE, R.drawable.ic_mtrl_sync, () -> pick(target, true)));
                items.add(new IdePopup.Item(DELETE, R.drawable.ic_mtrl_delete, () -> confirmDelete(target)));
            }
        }
        if (items.isEmpty()) return false;
        IdePopup.show(anchor, items);
        return true;
    }

    public void newFile(File folder) {
        askName(NEW_FILE, "", name -> createFile(folder, name));
    }

    private void pick(File target, boolean move) {
        clipboard = target;
        moveClipboard = move;
        SketchwareUtil.toast("Open a folder's menu and choose Paste");
    }

    private boolean isInsideRoots(File target) {
        try {
            String path = target.getCanonicalPath();
            for (File root : roots) {
                String rootPath = root.getCanonicalPath();
                if (path.equals(rootPath) || path.startsWith(rootPath + File.separator)) return true;
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    private void askName(String title, String current, NameAction action) {
        IdeDialogs.input(activity, title, "Name", current, action::run);
    }

    private void createFile(File folder, String name) {
        File file = new File(folder, name);
        if (file.exists()) {
            SketchwareUtil.toastError(name + " already exists");
            return;
        }
        try {
            if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Could not create folder");
            if (!file.createNewFile()) throw new IOException("Could not create file");
            if (name.endsWith(".java")) {
                String className = name.substring(0, name.length() - ".java".length());
                FileUtil.writeFile(file.getAbsolutePath(),
                        "package " + packageName + ";\n\npublic class " + className + " {\n}\n");
            }
            listener.onCompleted(null);
        } catch (IOException e) {
            SketchwareUtil.toastError(e.getMessage());
        }
    }

    private void createFolder(File parent, String name) {
        if (new File(parent, name).mkdirs()) {
            listener.onCompleted(null);
        } else {
            SketchwareUtil.toastError("Could not create " + name);
        }
    }

    private void rename(File target, String name) {
        File destination = new File(target.getParentFile(), name);
        if (destination.exists()) {
            SketchwareUtil.toastError(name + " already exists");
            return;
        }
        if (!listener.prepare(target)) return;
        if (target.renameTo(destination)) {
            listener.onCompleted(target);
        } else {
            SketchwareUtil.toastError("Could not rename " + target.getName());
        }
    }

    private void confirmDelete(File target) {
        IdeDialogs.confirm(activity, "Delete " + target.getName() + "?", "This cannot be undone.", DELETE, () -> {
            if (!listener.prepare(target)) return;
            FileUtil.deleteFile(target.getAbsolutePath());
            if (target.exists()) {
                SketchwareUtil.toastError("Could not delete " + target.getName());
            } else {
                listener.onCompleted(target);
            }
        });
    }

    private void paste(File folder) {
        File source = clipboard;
        File destination = new File(folder, source.getName());
        if (destination.exists()) {
            SketchwareUtil.toastError(source.getName() + " already exists");
            return;
        }
        if ((folder.getAbsolutePath() + File.separator).startsWith(source.getAbsolutePath() + File.separator)) {
            SketchwareUtil.toastError("A folder cannot be pasted into itself");
            return;
        }
        if (moveClipboard) {
            if (!listener.prepare(source)) return;
            if (source.renameTo(destination)) {
                clipboard = null;
                listener.onCompleted(source);
            } else {
                SketchwareUtil.toastError("Could not move " + source.getName());
            }
            return;
        }
        try {
            copy(source, destination);
            listener.onCompleted(null);
        } catch (IOException e) {
            SketchwareUtil.toastError("Could not copy " + source.getName());
        }
    }

    private void copy(File source, File destination) throws IOException {
        if (source.isDirectory()) {
            if (!destination.mkdirs()) throw new IOException("Could not create folder");
            File[] children = source.listFiles();
            if (children == null) return;
            for (File child : children) {
                copy(child, new File(destination, child.getName()));
            }
            return;
        }
        try (InputStream input = new FileInputStream(source);
             OutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int length;
            while ((length = input.read(buffer)) != -1) {
                output.write(buffer, 0, length);
            }
        }
    }

    private interface NameAction {
        void run(String name);
    }
}
