package com.besome.sketch.editor.manage.view;

import com.besome.sketch.beans.ProjectResourceBean;

import java.io.File;
import java.io.IOException;
import pro.sketchware.utility.FileUtil;
import java.util.Set;
import java.util.HashSet;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import a.a.a.jC;
import a.a.a.kC;
import a.a.a.wq;

public class ScreenResources {

    public static final String IMAGE = "image";
    public static final String SOUND = "sound";
    public static final String FONT = "font";

    private ScreenResources() {
    }

    public static class Item {
        public final String kind;
        public final String name;
        public final String fileName;
        public final byte[] bytes;

        public Item(String kind, String name, String fileName, byte[] bytes) {
            this.kind = kind;
            this.name = name;
            this.fileName = fileName;
            this.bytes = bytes;
        }
    }

    public static List<Item> collectUsed(String projectId, String screenJson) throws IOException {
        kC manager = jC.d(projectId);
        List<Item> items = new ArrayList<>();
        collect(items, IMAGE, manager.b, projectId, screenJson);
        collect(items, SOUND, manager.c, projectId, screenJson);
        collect(items, FONT, manager.d, projectId, screenJson);
        collectDrawables(items, projectId, screenJson);
        return items;
    }

    private static void collect(List<Item> items, String kind, ArrayList<ProjectResourceBean> resources,
                                String projectId, String screenJson) throws IOException {
        if (resources == null) return;
        for (ProjectResourceBean resource : resources) {
            if (resource.resName == null || !screenJson.contains("\"" + resource.resName + "\"")) continue;
            File file = new File(directory(kind, projectId), resource.resFullName);
            if (file.isFile()) {
                items.add(new Item(kind, resource.resName, resource.resFullName, Files.readAllBytes(file.toPath())));
            }
        }
    }

    private static void collectDrawables(List<Item> items, String projectId, String screenJson) throws IOException {
        File[] folders = resourceRoot(projectId).listFiles(folder -> folder.isDirectory() && isDrawable(folder.getName()));
        if (folders == null) return;
        List<String> pending = new ArrayList<>();
        pending.add(screenJson);
        Set<String> added = new HashSet<>();
        for (int i = 0; i < pending.size(); i++) {
            String text = pending.get(i);
            for (File folder : folders) {
                File[] files = folder.listFiles(File::isFile);
                if (files == null) continue;
                for (File file : files) {
                    String name = file.getName().replaceFirst("\\..*$", "");
                    boolean used = text.contains("\"" + name + "\"") || text.contains("@drawable/" + name);
                    if (!used || !added.add(folder.getName() + "/" + file.getName())) continue;
                    byte[] bytes = Files.readAllBytes(file.toPath());
                    items.add(new Item(folder.getName(), name, file.getName(), bytes));
                    if (file.getName().endsWith(".xml")) pending.add(new String(bytes, StandardCharsets.UTF_8));
                }
            }
        }
    }

    private static boolean isDrawable(String folder) {
        return folder.matches("drawable(-[a-z0-9]+)*");
    }

    private static File resourceRoot(String projectId) {
        return new File(FileUtil.getExternalStorageDir() + "/.sketchware/data/" + projectId + "/files/resource");
    }

    public static boolean isValid(String kind, String name, String fileName) {
        return (IMAGE.equals(kind) || SOUND.equals(kind) || FONT.equals(kind) || isDrawable(kind))
                && name.matches("[A-Za-z0-9_]{1,100}")
                && fileName.matches("[A-Za-z0-9_][A-Za-z0-9_.\\-]{0,150}");
    }

    public static int install(String projectId, List<Item> items) throws IOException {
        kC manager = jC.d(projectId);
        int installed = 0;
        int drawables = 0;
        for (Item item : items) {
            if (isDrawable(item.kind)) {
                File folder = new File(resourceRoot(projectId), item.kind);
                File target = new File(folder, item.fileName);
                if (target.exists()) continue;
                if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Could not create " + item.kind);
                Files.write(target.toPath(), item.bytes);
                drawables++;
                continue;
            }
            ArrayList<ProjectResourceBean> resources = IMAGE.equals(item.kind) ? manager.b
                    : SOUND.equals(item.kind) ? manager.c : manager.d;
            if (contains(resources, item.name)) continue;

            File directory = directory(item.kind, projectId);
            if (!directory.isDirectory() && !directory.mkdirs()) {
                throw new IOException("Could not create the resource folder");
            }
            File destination = new File(directory, item.fileName);
            String fileName = item.fileName;
            if (destination.exists()) {
                fileName = System.currentTimeMillis() + "_" + item.fileName;
                destination = new File(directory, fileName);
            }
            Files.write(destination.toPath(), item.bytes);
            resources.add(new ProjectResourceBean(ProjectResourceBean.PROJECT_RES_TYPE_FILE, item.name, fileName));
            installed++;
        }
        if (installed > 0) manager.y();
        return installed + drawables;
    }

    private static boolean contains(ArrayList<ProjectResourceBean> resources, String name) {
        for (ProjectResourceBean resource : resources) {
            if (name.equals(resource.resName)) return true;
        }
        return false;
    }

    private static File directory(String kind, String projectId) {
        String base = IMAGE.equals(kind) ? wq.g() : SOUND.equals(kind) ? wq.t() : wq.d();
        return new File(base, projectId);
    }
}
