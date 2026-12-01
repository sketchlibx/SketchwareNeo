package mod.khaled.logcat;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LogcatParser {
    public static final String VERBOSE = "V";
    public static final String DEBUG = "D";
    public static final String INFO = "I";
    public static final String WARNING = "W";
    public static final String ERROR = "E";
    public static final String ASSERT = "A";

    private static final Pattern THREADTIME = Pattern.compile(
            "^(\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d{3})\\s+(?:\\d+\\s+\\d+\\s+|\\d+\\s+\\d+\\s+\\d+\\s+)?([VDIWEFA])\\s+(.+?)\\s*:(?:\\s(.*))?$",
            Pattern.DOTALL);
    private static final Pattern TIME = Pattern.compile(
            "^(\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d{3})\\s+([VDIWEFA])/(.+?)\\(\\s*\\d+\\)\\s*:(?:\\s(.*))?$",
            Pattern.DOTALL);
    private static final Pattern BRIEF = Pattern.compile(
            "^([VDIWEFA])/(.+?)\\(\\s*\\d+\\)\\s*:(?:\\s(.*))?$",
            Pattern.DOTALL);
    private static final Pattern STACK_TRACE = Pattern.compile(
            "^(?:[\\w$.]+(?:Exception|Error|Throwable)\\b.*|Caused by:.*|FATAL EXCEPTION.*)(?:(?:\\r?\\n|\\r).*)*$",
            Pattern.DOTALL);

    private LogcatParser() {
    }

    public static final class Entry {
        public final boolean parsed;
        public final String date;
        public final String level;
        public final String tag;
        public final String message;

        Entry(boolean parsed, String date, String level, String tag, String message) {
            this.parsed = parsed;
            this.date = date;
            this.level = level;
            this.tag = tag;
            this.message = message;
        }
    }

    public static Entry parse(String raw) {
        if (raw == null) return null;
        String line = raw.replaceAll("\\s+$", "");
        if (line.isEmpty()) return null;

        Matcher matcher = THREADTIME.matcher(line);
        if (matcher.matches()) return build(matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
        matcher = TIME.matcher(line);
        if (matcher.matches()) return build(matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
        matcher = BRIEF.matcher(line);
        if (matcher.matches()) return build("", matcher.group(1), matcher.group(2), matcher.group(3));
        if (STACK_TRACE.matcher(line).matches()) return new Entry(true, "", ERROR, "Crash", line.trim());
        return new Entry(false, "", "", "", line.trim());
    }

    private static Entry build(String date, String level, String tag, String message) {
        return new Entry(true, date.trim(), normalizeLevel(level), tag.trim(), message == null ? "" : message.trim());
    }

    public static String normalizeLevel(String level) {
        if (level == null) return "";
        String value = level.trim().toUpperCase(Locale.ROOT);
        if (value.equals("F")) return ASSERT;
        return value;
    }

    public static boolean matchesLevel(String selected, String entryLevel) {
        if (selected == null || selected.equals("ALL")) return true;
        return selected.equals(entryLevel);
    }
}
