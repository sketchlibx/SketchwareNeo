package pro.sketchware.activities.ide;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class IdeNode {

    public enum Kind {
        FOLDER, FILE, SCREEN_JAVA, LAYOUT, MANIFEST, RESOURCE, GRADLE, READ_ONLY
    }

    public final String name;
    public final String path;
    public final Kind kind;
    public final int depth;
    public final List<IdeNode> children = new ArrayList<>();
    public File file;
    public String source;
    public boolean expanded;

    public IdeNode(String name, String path, Kind kind, int depth, File file) {
        this.name = name;
        this.path = path;
        this.kind = kind;
        this.depth = depth;
        this.file = file;
    }

    public boolean isFolder() {
        return kind == Kind.FOLDER;
    }

    public IdeNode child(String childName, Kind childKind, File childFile) {
        for (IdeNode node : children) {
            if (node.name.equals(childName) && node.isFolder() == (childKind == Kind.FOLDER)) return node;
        }
        IdeNode node = new IdeNode(childName, path + "/" + childName, childKind, depth + 1, childFile);
        children.add(node);
        return node;
    }
}
