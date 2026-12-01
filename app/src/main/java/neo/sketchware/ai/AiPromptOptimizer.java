package neo.sketchware.ai;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Conservative prompt cleanup shared by every AI provider. Never rewrites code or XML. */
public final class AiPromptOptimizer {
    private static final int MAX_SYSTEM_CHARS = 12000;
    private static final int MAX_USER_CHARS = 48000;
    private static final int MAX_LOCAL_CHAT_CHARS = 3000;
    private static final Pattern TOO_MANY_BLANK_LINES = Pattern.compile("\\n[ \\t]*\\n(?:[ \\t]*\\n)+");
    private static final Pattern SENTENCE_BOUNDARY = Pattern.compile("(?<=[.!?])\\s+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private AiPromptOptimizer() {}

    public static String compact(String input) {
        if (input == null) return "";
        String text = input.replace("\r\n", "\n").replace('\r', '\n').trim();
        text = removeRepeatedProse(text);
        return TOO_MANY_BLANK_LINES.matcher(text).replaceAll("\n\n").trim();
    }

    public static String optimizeSystem(String input) {
        return limit(compact(input), MAX_SYSTEM_CHARS,
                "\n[System instructions shortened. Preserve the output format and safety rules above.]\n", true);
    }

    public static String optimizeUser(String input) {
        return limit(compact(input), MAX_USER_CHARS,
                "\n\n[Middle context omitted; beginning and ending context retained.]\n\n", true);
    }

    /** Smaller chat envelope for the native 2K-context GGUF runtime. */
    public static String optimizeLocalChat(String input) {
        return limit(compact(input), MAX_LOCAL_CHAT_CHARS,
                "\n\n[Middle chat context omitted to fit the on-device model. Current request retained.]\n\n", true);
    }

    /** Keeps task instructions short enough for the native model's fixed 2K context. */
    public static String optimizeLocalSystem(String input, AiManager.Feature feature) {
        int max = localSystemLimit(feature);
        return limit(compact(input), max,
                "\n[Middle system context omitted; keep the schema and output rules.]\n", true);
    }

    /** Bounds task input after duplicate prose has been removed; head and tail are retained. */
    public static String optimizeLocalUser(String input, AiManager.Feature feature) {
        int max = maxLocalUserChars(feature);
        return limit(compact(input), max,
                "\n\n[Middle task context omitted for the on-device context limit; beginning and end retained.]\n\n", true);
    }

    private static int localSystemLimit(AiManager.Feature feature) {
        if (feature == AiManager.Feature.BLOCKS || feature == AiManager.Feature.CUSTOM_BLOCKS) return 1400;
        if (feature == AiManager.Feature.ERROR_FIX) return 1800;
        if (feature == AiManager.Feature.PROJECT_SCREEN) return 1200;
        if (feature == AiManager.Feature.LAYOUTS || feature == AiManager.Feature.LOGIC) return 1000;
        if (feature == AiManager.Feature.PROJECT) return 1000;
        return 900;
    }

    public static int maxLocalUserChars(AiManager.Feature feature) {
        if (feature == AiManager.Feature.BLOCKS || feature == AiManager.Feature.CUSTOM_BLOCKS) return 1800;
        if (feature == AiManager.Feature.PROJECT_SCREEN) return 1700;
        if (feature == AiManager.Feature.ERROR_FIX) return 2600;
        if (feature == AiManager.Feature.LAYOUTS || feature == AiManager.Feature.LOGIC) return 1900;
        if (feature == AiManager.Feature.PROJECT) return 2000;
        return 2000;
    }

    /** Structured inputs must remain whole; never silently cut code, XML, block JSON or project specs. */
    public static boolean requiresCompleteInput(AiManager.Feature feature) {
        return feature == AiManager.Feature.BLOCKS || feature == AiManager.Feature.CUSTOM_BLOCKS
                || feature == AiManager.Feature.LOGIC || feature == AiManager.Feature.LAYOUTS
                || feature == AiManager.Feature.PROJECT || feature == AiManager.Feature.PROJECT_SCREEN;
    }

    private static String removeRepeatedProse(String input) {
        String[] lines = input.split("\\n", -1);
        StringBuilder output = new StringBuilder(input.length());
        Set<String> seenSentences = new HashSet<>();
        Set<String> seenLines = new HashSet<>();
        boolean inCodeFence = false;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence;
                output.append(line);
            } else if (inCodeFence || looksLikeStructuredContent(trimmed)) {
                output.append(line);
            } else {
                String lineKey = proseKey(trimmed);
                if (lineKey.length() >= 32 && !seenLines.add(lineKey)) {
                    // Remove exact repeated prose/validation lines, including repeated list items.
                } else if (trimmed.length() >= 80) {
                    output.append(removeRepeatedSentences(line, seenSentences));
                } else {
                    output.append(line);
                }
            }
            if (i < lines.length - 1) output.append('\n');
        }
        return output.toString();
    }

    private static boolean looksLikeStructuredContent(String line) {
        if (line.isEmpty()) return false;
        return line.startsWith("{") || line.startsWith("[") || line.startsWith("<") ||
                line.startsWith("<?xml") || line.startsWith("import ") || line.startsWith("package ") ||
                line.startsWith("//") || line.startsWith("/*") || line.startsWith("*") ||
                line.contains(" = ") || line.contains("=>") || line.contains("</") ||
                line.contains("<escape>") || line.contains("```") || line.contains("`") || line.contains("|") ||
                line.contains(";") || line.contains("(") || line.contains(")") ||
                line.contains("{") || line.contains("}") || line.contains("->") || line.startsWith("@") ||
                line.startsWith("\"") || line.matches("^[A-Za-z_][\\w:.-]*\\s*=.*");
    }

    private static String proseKey(String line) {
        String value = line.replaceFirst("^(?:[-*+]\\s+|\\d+[.)]\\s+)", "");
        return WHITESPACE.matcher(value).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
    }

    private static String removeRepeatedSentences(String line, Set<String> seen) {
        String[] sentences = SENTENCE_BOUNDARY.split(line);
        if (sentences.length < 2) return line;
        StringBuilder result = new StringBuilder(line.length());
        for (String sentence : sentences) {
            String trimmed = sentence.trim();
            if (trimmed.length() >= 80) {
                String key = WHITESPACE.matcher(trimmed).replaceAll(" ").toLowerCase(Locale.ROOT);
                if (!seen.add(key)) continue;
            }
            if (result.length() > 0) result.append(' ');
            result.append(trimmed);
        }
        return result.toString();
    }

    private static String limit(String text, int max, String marker, boolean preserveTail) {
        if (text.length() <= max) return text;
        int head = preserveTail ? (max - marker.length()) * 2 / 3 : max - marker.length();
        int tail = preserveTail ? max - marker.length() - head : 0;
        if (head < 0) head = 0;
        if (tail <= 0) return text.substring(0, Math.max(0, max - marker.length())) + marker;
        return text.substring(0, head) + marker + text.substring(text.length() - tail);
    }
}
