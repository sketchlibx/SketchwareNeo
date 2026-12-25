package pro.sketchware.activities.ide;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

import io.github.rosemoe.sora.lang.EmptyLanguage;
import io.github.rosemoe.sora.widget.CodeEditor;
import mod.jbk.code.CodeEditorColorSchemes;
import mod.jbk.code.CodeEditorLanguages;

public class IdeLanguages {

    private IdeLanguages() {
    }

    public static void apply(CodeEditor editor, String fileName) {
        String scope = scopeFor(fileName);
        if (scope == null) {
            editor.setEditorLanguage(new EmptyLanguage());
        } else {
            editor.setEditorLanguage(CodeEditorLanguages.loadTextMateLanguage(scope));
        }
        editor.setColorScheme(CodeEditorColorSchemes.loadTextMateColorScheme(editor.getContext(),
                CodeEditorColorSchemes.isDarkAppearance(editor.getContext())
                        ? CodeEditorColorSchemes.THEME_DRACULA
                        : CodeEditorColorSchemes.THEME_GITHUB));
    }

    private static String scopeFor(String fileName) {
        String name = fileName.toLowerCase(Locale.ROOT);
        if (name.equals("cmakelists.txt") || name.endsWith(".cmake")) return CodeEditorLanguages.SCOPE_NAME_CMAKE;
        String extension = name.substring(name.lastIndexOf('.') + 1);
        return switch (extension) {
            case "java", "aidl" -> CodeEditorLanguages.SCOPE_NAME_JAVA;
            case "kt", "kts" -> CodeEditorLanguages.SCOPE_NAME_KOTLIN;
            case "xml", "svg" -> CodeEditorLanguages.SCOPE_NAME_XML;
            case "json" -> CodeEditorLanguages.SCOPE_NAME_JSON;
            case "gradle" -> CodeEditorLanguages.SCOPE_NAME_GROOVY;
            case "c" -> CodeEditorLanguages.SCOPE_NAME_C;
            case "cpp", "cc", "cxx", "h", "hpp" -> CodeEditorLanguages.SCOPE_NAME_CPP;
            case "sh", "mk", "pro", "properties", "toml" -> CodeEditorLanguages.SCOPE_NAME_SHELL;
            case "md" -> CodeEditorLanguages.SCOPE_NAME_MARKDOWN;
            default -> null;
        };
    }

    public static String format(String fileName, String code) throws JSONException {
        String name = fileName.toLowerCase(Locale.ROOT);
        if (name.endsWith(".json")) {
            String json = code.trim();
            return json.startsWith("[") ? new JSONArray(json).toString(2) : new JSONObject(json).toString(2);
        }
        boolean braces = name.matches(".*\\.(java|kt|kts|gradle|c|cc|cpp|cxx|h|hpp|aidl)$");
        return braces ? indent(code) : tidy(code);
    }

    private static String tidy(String code) {
        StringBuilder result = new StringBuilder();
        boolean blank = false;
        for (String line : code.split("\n", -1)) {
            String trimmed = line.replaceAll("\\s+$", "");
            if (trimmed.isEmpty() && blank) continue;
            blank = trimmed.isEmpty();
            result.append(trimmed).append('\n');
        }
        return result.toString().replaceAll("\n+$", "\n");
    }

    private static String indent(String code) {
        StringBuilder result = new StringBuilder();
        Deque<Integer> opened = new ArrayDeque<>();
        int depth = 0;
        boolean inComment = false;
        boolean inTextBlock = false;
        boolean blank = false;

        for (String raw : code.split("\n", -1)) {
            boolean keep = inTextBlock;
            String line = keep ? raw : raw.trim();
            if (!keep && line.isEmpty()) {
                if (!blank) result.append('\n');
                blank = true;
                continue;
            }
            blank = false;

            int change = 0;
            int leadingClosers = 0;
            boolean leading = true;
            for (int i = 0; i < line.length(); i++) {
                char current = line.charAt(i);
                if (inComment) {
                    if (line.startsWith("*/", i)) {
                        inComment = false;
                        i++;
                    }
                } else if (line.startsWith("\"\"\"", i)) {
                    inTextBlock = !inTextBlock;
                    i += 2;
                    leading = false;
                } else if (inTextBlock) {
                    leading = false;
                } else if (line.startsWith("//", i)) {
                    break;
                } else if (line.startsWith("/*", i)) {
                    inComment = true;
                    i++;
                    leading = false;
                } else if (current == '"' || current == '\'') {
                    leading = false;
                    for (i++; i < line.length() && line.charAt(i) != current; i++) {
                        if (line.charAt(i) == '\\') i++;
                    }
                } else if (current == '{' || current == '(' || current == '[') {
                    change++;
                    leading = false;
                } else if (current == '}' || current == ')' || current == ']') {
                    change--;
                    if (leading) leadingClosers++;
                } else if (!Character.isWhitespace(current)) {
                    leading = false;
                }
            }

            if (keep) {
                result.append(raw);
            } else {
                int level = Math.max(0, leadingClosers > 0 ? depth - 1 : depth);
                if (line.startsWith(".")) level++;
                result.append("    ".repeat(level));
                if (line.startsWith("*")) result.append(' ');
                result.append(line);
            }
            result.append('\n');
            if (change > 0) {
                opened.push(change);
                depth++;
            }
            for (int closing = -change; closing > 0 && !opened.isEmpty(); ) {
                int group = opened.pop();
                if (group > closing) {
                    opened.push(group - closing);
                    break;
                }
                closing -= group;
                depth--;
            }
        }
        return result.toString().replaceAll("\n+$", "\n");
    }
}
