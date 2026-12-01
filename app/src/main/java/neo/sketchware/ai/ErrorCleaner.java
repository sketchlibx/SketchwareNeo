package neo.sketchware.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ErrorCleaner {

    private static final Pattern ANSI_ESCAPE = Pattern.compile("\\u001B\\[[;\\d]*m");
    private static final Pattern ERROR_HEADER = Pattern.compile(
            "(?i)^ERROR\\s+in\\s+(.+?)(?:\\s*\\(at\\s+line\\s+(\\d+)\\))?$");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern ROOT_CAUSE = Pattern.compile(
            "(?i)([^\\r\\n]*(?:cannot be resolved|does not exist|is not accessible|cannot find symbol|incompatible types|method .* cannot be applied|is abstract; cannot be instantiated|duplicate class|already defined)[^\\r\\n]*)");

    private static final String[] NOISE_LINE_PREFIXES = {
            "* What went wrong", "* Try:", "* Get more help", "* Exception is:", "	at ",
            "A problem occurred configuring", "A problem occurred evaluating", "> Task :",
            "FAILURE: Build failed", "BUILD FAILED", "See the profiling report",
            "Deprecated Gradle features", "You can use '--warning-mode",
            "For more on this, please refer", "Run with --stacktrace", "Run with --info",
            "Run with --debug", "Run with --scan", "Note: Some input files use unchecked"
    };

    private ErrorCleaner() { }

    public static String clean(String rawError) {
        if (rawError == null || rawError.isBlank()) return "";
        String noAnsi = ANSI_ESCAPE.matcher(rawError).replaceAll("");
        String[] lines = noAnsi.split("\\r?\\n", -1);
        List<String> preamble = new ArrayList<>();
        LinkedHashMap<String, Diagnostic> groups = new LinkedHashMap<>();
        List<String> currentBlock = new ArrayList<>();
        int stackTraceLines = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (isNoise(trimmed)) continue;
            if (ERROR_HEADER.matcher(trimmed).matches()) {
                flush(currentBlock, groups);
                currentBlock.clear();
                currentBlock.add(trimmed);
                stackTraceLines = 0;
                continue;
            }
            if (trimmed.startsWith("at ")) {
                stackTraceLines++;
                if (stackTraceLines > 3) continue;
            } else {
                stackTraceLines = 0;
            }
            if (currentBlock.isEmpty()) {
                if (preamble.size() < 12) preamble.add(trimmed);
            } else if (currentBlock.size() < 18) {
                currentBlock.add(trimmed);
            }
        }
        flush(currentBlock, groups);

        StringBuilder result = new StringBuilder(3000);
        int groupLimit = 8;
        if (groups.isEmpty()) {
            LinkedHashSet<String> seenDiagnostics = new LinkedHashSet<>();
            int duplicateCount = 0;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || isNoise(trimmed)) continue;
                if (isCompilerErrorLine(trimmed) && !seenDiagnostics.add(normalize(trimmed))) {
                    duplicateCount++;
                    continue;
                }
                appendLimited(result, trimmed, 3000);
                if (result.length() >= 3000) break;
            }
            if (duplicateCount > 0) result.append("\n").append(duplicateCount).append(" duplicate compiler diagnostic line(s) omitted.");
        } else {
            for (String line : preamble) appendLimited(result, line, 2400);
            int emitted = 0;
            for (Map.Entry<String, Diagnostic> entry : groups.entrySet()) {
                if (emitted++ >= groupLimit) break;
                Diagnostic diagnostic = entry.getValue();
                if (result.length() > 0) result.append("\n\n");
                for (String line : diagnostic.firstBlock) appendLimited(result, line, 3400);
                if (diagnostic.locations.size() > 1) {
                    result.append("\nRepeated at ").append(diagnostic.locations.size() - 1)
                            .append(" more location(s): ");
                    int count = 0;
                    for (int i = 1; i < diagnostic.locations.size() && count < 5; i++, count++) {
                        if (count > 0) result.append(", ");
                        result.append(diagnostic.locations.get(i));
                    }
                    if (diagnostic.locations.size() > 6) result.append(", …");
                    result.append(" (same diagnostic; grouped)");
                }
            }
            if (groups.size() > groupLimit) {
                result.append("\n\n").append(groups.size() - groupLimit)
                        .append(" additional distinct diagnostic group(s) omitted.");
            }
        }
        String cleaned = result.toString().trim();
        if (cleaned.length() > 4200) cleaned = cleaned.substring(0, 4200).trim() + "\n… (diagnostics compacted)";
        return cleaned;
    }

    private static void flush(List<String> block, Map<String, Diagnostic> groups) {
        if (block == null || block.isEmpty()) return;
        String location = block.get(0);
        Matcher header = ERROR_HEADER.matcher(location);
        if (header.matches()) {
            String path = header.group(1) == null ? location : header.group(1).trim();
            String line = header.group(2);
            location = line == null ? path : path + ":" + line;
        }
        String rootCause = null;
        for (String line : block) {
            Matcher matcher = ROOT_CAUSE.matcher(line);
            if (matcher.matches()) {
                rootCause = normalize(matcher.group(1));
                break;
            }
        }
        String key = rootCause == null ? normalize(block.get(block.size() - 1)) : rootCause;
        if (key.isBlank()) key = normalize(location);
        Diagnostic existing = groups.get(key);
        if (existing == null) groups.put(key, new Diagnostic(new ArrayList<>(block), location));
        else if (!existing.locations.contains(location)) existing.locations.add(location);
    }

    private static boolean isNoise(String line) {
        for (String prefix : NOISE_LINE_PREFIXES) if (line.startsWith(prefix)) return true;
        return false;
    }

    private static boolean isCompilerErrorLine(String line) {
        String value = line.toLowerCase(Locale.ROOT);
        return value.startsWith("error:") || value.contains(": error:") || value.startsWith("e: ")
                || value.contains(" cannot be resolved ") || value.contains(" cannot find symbol")
                || value.contains(" does not exist") || value.contains(" is not accessible");
    }

    private static String normalize(String value) {
        return WHITESPACE.matcher(value == null ? "" : value.trim().toLowerCase(Locale.ROOT)).replaceAll(" ");
    }

    private static void appendLimited(StringBuilder target, String line, int maxChars) {
        if (target.length() >= maxChars) return;
        if (target.length() > 0 && target.charAt(target.length() - 1) != '\n') target.append('\n');
        int available = maxChars - target.length();
        target.append(line, 0, Math.min(line.length(), Math.max(0, available)));
    }

    private static final class Diagnostic {
        final List<String> firstBlock;
        final List<String> locations = new ArrayList<>();
        Diagnostic(List<String> firstBlock, String location) {
            this.firstBlock = firstBlock;
            locations.add(location);
        }
    }
}
