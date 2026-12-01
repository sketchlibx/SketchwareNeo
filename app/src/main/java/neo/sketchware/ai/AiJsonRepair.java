package neo.sketchware.ai;

/** Extracts one complete JSON object and repairs common raw control characters and unescaped XML/code quotes. */
public final class AiJsonRepair {
    private AiJsonRepair() {
    }

    public static String extractObject(String response) {
        if (response == null || response.trim().isEmpty()) {
            throw new IllegalArgumentException("The AI returned an empty response.");
        }

        String source = response.trim();
        if (source.startsWith("```")) {
            int firstLine = source.indexOf('\n');
            if (firstLine >= 0) source = source.substring(firstLine + 1);
            int lastFence = source.lastIndexOf("```");
            if (lastFence >= 0) source = source.substring(0, lastFence);
            source = source.trim();
        }

        int start = source.indexOf('{');
        if (start < 0) throw new IllegalArgumentException("No JSON object was found in the AI response.");

        StringBuilder repaired = new StringBuilder(source.length() + 64);
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = start; i < source.length(); i++) {
            char current = source.charAt(i);
            if (inString) {
                if (escaped) {
                    repaired.append(current);
                    escaped = false;
                    continue;
                }
                if (current == '\\') {
                    if (i + 1 < source.length() && isValidEscape(source.charAt(i + 1))) {
                        repaired.append(current);
                        escaped = true;
                    } else {
                        repaired.append("\\\\");
                    }
                    continue;
                }
                if (current == '"') {
                    int next = nextNonWhitespace(source, i + 1);
                    String nextProperty = next >= 0 ? propertyNameAt(source, i + 1) : null;
                    if (nextProperty != null && isKnownProperty(nextProperty)) {
                        repaired.append("\",\"");
                    } else if (next < 0 || source.charAt(next) == ',' || source.charAt(next) == '}'
                            || source.charAt(next) == ']' || source.charAt(next) == ':') {
                        repaired.append(current);
                        inString = false;
                    } else {
                        repaired.append("\\\"");
                    }
                    continue;
                }
                if (current == '\n') {
                    repaired.append("\\n");
                } else if (current == '\r') {
                    repaired.append("\\r");
                } else if (current == '\t') {
                    repaired.append("\\t");
                } else {
                    repaired.append(current);
                }
                continue;
            }

            if (current == '"') {
                inString = true;
                repaired.append(current);
            } else if (current == '{') {
                depth++;
                repaired.append(current);
            } else if (current == '}') {
                depth--;
                repaired.append(current);
                if (depth == 0) return repaired.toString();
                if (depth < 0) break;
            } else {
                repaired.append(current);
            }
        }

        throw new IllegalArgumentException("The AI JSON object is incomplete or has an unterminated string. No project files were changed.");
    }


    private static String propertyNameAt(String value, int start) {
        int index = start;
        int length = value.length();
        while (index < length && Character.isWhitespace(value.charAt(index))) index++;
        int nameStart = index;
        while (index < length) {
            char current = value.charAt(index);
            if (!(Character.isLetterOrDigit(current) || current == '_')) break;
            index++;
        }
        if (index == nameStart) return null;
        String name = value.substring(nameStart, index);
        while (index < length && Character.isWhitespace(value.charAt(index))) index++;
        if (index < length && value.charAt(index) == '\"') index++;
        while (index < length && Character.isWhitespace(value.charAt(index))) index++;
        return index < length && value.charAt(index) == ':' ? name : null;
    }

    private static boolean isKnownProperty(String name) {
        switch (name) {
            case "reply": case "appName": case "projectName": case "packageName":
            case "colors": case "colorPrimary": case "colorPrimaryDark": case "colorAccent":
            case "permissions": case "screens": case "itemLayouts": case "name":
            case "toolbar": case "fab": case "layout": case "variables": case "lists":
            case "components": case "onCreate": case "events": case "methods": case "type":
            case "param": case "target": case "code": case "params":
                return true;
            default:
                return false;
        }
    }

    private static boolean isValidEscape(char value) {
        return value == '"' || value == '\\' || value == '/' || value == 'b' || value == 'f'
                || value == 'n' || value == 'r' || value == 't' || value == 'u';
    }

    private static int nextNonWhitespace(String value, int start) {
        for (int i = start; i < value.length(); i++) {
            if (!Character.isWhitespace(value.charAt(i))) return i;
        }
        return -1;
    }
}
