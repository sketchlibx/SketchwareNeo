package com.besome.sketch.tools;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CompileErrorParser {
    private static final Pattern ECJ_HEADER = Pattern.compile(
            "(?m)^\\s*(\\d+)\\.\\s+(ERROR|WARNING)\\s+in\\s+(.+?)\\s+\\(at line\\s+(\\d+)\\)\\s*$");
    private static final Pattern JAVAC_LINE = Pattern.compile(
            "(?m)^(\\S.*?\\.(?:java|kt)):(\\d+):\\s*(error|warning):\\s*(.+)$");
    private static final Pattern RESOURCE_LINE = Pattern.compile(
            "(?m)^(\\S.*?\\.xml):(\\d+)(?::\\d+)?:\\s*(error|warning):\\s*(.+)$");
    private static final Pattern GENERIC_ERROR = Pattern.compile("(?m)^\\s*error:\\s*(.+)$");

    private CompileErrorParser() {
    }

    public static final class Entry {
        public boolean warning;
        public int number;
        public String filePath = "";
        public String fileName = "";
        public int line;
        public String message = "";
        public String errorLine = "";
        public String rawBlock = "";
        public List<String> snippet = new ArrayList<>();
        public int snippetFirstLine;

        public boolean hasLocation() {
            return !filePath.isEmpty() && line > 0;
        }

        public boolean isXml() {
            return fileName.toLowerCase(Locale.ROOT).endsWith(".xml");
        }

        public boolean isJava() {
            return fileName.toLowerCase(Locale.ROOT).endsWith(".java");
        }
    }

    public static List<Entry> parse(String log) {
        List<Entry> entries = new ArrayList<>();
        if (log == null || log.isEmpty()) return entries;
        String text = log.replace("\r\n", "\n").replace('\r', '\n');

        Matcher ecj = ECJ_HEADER.matcher(text);
        List<int[]> headers = new ArrayList<>();
        while (ecj.find()) headers.add(new int[]{ecj.start(), ecj.end()});
        ecj.reset();
        int index = 0;
        while (ecj.find()) {
            int blockEnd = index + 1 < headers.size() ? headers.get(index + 1)[0] : text.length();
            String body = text.substring(ecj.end(), blockEnd);
            int divider = body.indexOf("----------");
            if (divider >= 0) body = body.substring(0, divider);
            Entry entry = new Entry();
            entry.number = parseInt(ecj.group(1));
            entry.warning = "WARNING".equals(ecj.group(2));
            setPath(entry, ecj.group(3).trim());
            entry.line = parseInt(ecj.group(4));
            String[] lines = body.split("\n");
            List<String> kept = new ArrayList<>();
            for (String raw : lines) if (!raw.trim().isEmpty()) kept.add(raw);
            int caretIndex = -1;
            for (int i = 0; i < kept.size(); i++) {
                String trimmed = kept.get(i).trim();
                if (!trimmed.isEmpty() && trimmed.replace("^", "").isEmpty()) {
                    caretIndex = i;
                    break;
                }
            }
            if (caretIndex > 0) entry.errorLine = kept.get(caretIndex - 1).trim();
            StringBuilder message = new StringBuilder();
            for (int i = caretIndex + 1; i < kept.size(); i++) {
                if (message.length() > 0) message.append(' ');
                message.append(kept.get(i).trim());
            }
            if (caretIndex < 0 && !kept.isEmpty()) message.append(kept.get(kept.size() - 1).trim());
            entry.message = message.toString();
            entry.rawBlock = text.substring(headers.get(index)[0], blockEnd).trim();
            entries.add(entry);
            index++;
        }

        collectSingleLine(text, JAVAC_LINE, entries);
        collectSingleLine(text, RESOURCE_LINE, entries);

        if (entries.isEmpty()) {
            Matcher generic = GENERIC_ERROR.matcher(text);
            while (generic.find()) {
                Entry entry = new Entry();
                entry.number = entries.size() + 1;
                entry.message = generic.group(1).trim();
                entry.rawBlock = generic.group(0).trim();
                entries.add(entry);
            }
        }

        for (int i = 0; i < entries.size(); i++) entries.get(i).number = i + 1;
        return entries;
    }

    private static void collectSingleLine(String text, Pattern pattern, List<Entry> entries) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String path = matcher.group(1).trim();
            int line = parseInt(matcher.group(2));
            boolean duplicate = false;
            for (Entry existing : entries) {
                if (existing.filePath.equals(path) && existing.line == line) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) continue;
            Entry entry = new Entry();
            setPath(entry, path);
            entry.line = line;
            entry.warning = "warning".equals(matcher.group(3));
            entry.message = matcher.group(4).trim();
            entry.rawBlock = matcher.group(0).trim();
            entries.add(entry);
        }
    }

    private static void setPath(Entry entry, String path) {
        entry.filePath = path;
        entry.fileName = path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static void loadSnippet(Entry entry, File resolvedFile, int radius) {
        entry.snippet.clear();
        if (resolvedFile == null || !resolvedFile.isFile() || entry.line <= 0 || resolvedFile.length() > 1024 * 1024) return;
        try {
            List<String> lines = Files.readAllLines(resolvedFile.toPath(), StandardCharsets.UTF_8);
            if (entry.line > lines.size()) return;
            int first = Math.max(1, entry.line - radius);
            int last = Math.min(lines.size(), entry.line + radius);
            entry.snippetFirstLine = first;
            for (int number = first; number <= last; number++) entry.snippet.add(lines.get(number - 1));
            if (entry.errorLine.isEmpty()) entry.errorLine = lines.get(entry.line - 1).trim();
        } catch (Exception ignored) {
        }
    }
}
