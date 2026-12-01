package pro.sketchware.xml;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AndroidResourceStringEscaper {

    private AndroidResourceStringEscaper() {
    }

    public static String escapeXmlAttribute(String value) {
        if (value == null) return "";

        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&apos;");
                case '\n' -> escaped.append("&#10;");
                case '\r' -> escaped.append("&#13;");
                default -> escaped.append(character);
            }
        }
        return escaped.toString();
    }

    public static String escapeXmlText(String value) {
        if (value == null) return "";

        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> {
                    if ((countTrailingBackslashes(value, i) & 1) == 0) {
                        escaped.append("\\'");
                    } else {
                        escaped.append(character);
                    }
                }
                case '\n' -> escaped.append("&#10;");
                case '\r' -> escaped.append("&#13;");
                default -> escaped.append(character);
            }
        }
        return escaped.toString();
    }

    public static boolean needsApostropheNormalization(File resourceRoot) throws IOException {
        if (resourceRoot == null || !resourceRoot.isDirectory()) return false;

        File[] directories = resourceRoot.listFiles();
        if (directories == null) {
            throw new IOException("Could not list resource directory: " + resourceRoot.getAbsolutePath());
        }

        for (File directory : directories) {
            if (!directory.isDirectory() || !isValuesDirectory(directory.getName())) continue;

            File[] files = directory.listFiles();
            if (files == null) {
                throw new IOException("Could not list values directory: " + directory.getAbsolutePath());
            }

            for (File file : files) {
                if (!file.isFile() || !file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".xml")) {
                    continue;
                }
                String source = readUtf8(file);
                if (source != null && !normalizeXmlTextNodes(source).equals(source)) return true;
            }
        }
        return false;
    }

    public static int normalizeValuesResources(File resourceRoot) throws IOException {
        if (resourceRoot == null || !resourceRoot.isDirectory()) return 0;

        File[] directories = resourceRoot.listFiles();
        if (directories == null) {
            throw new IOException("Could not list resource directory: " + resourceRoot.getAbsolutePath());
        }

        int normalizedFiles = 0;
        for (File directory : directories) {
            if (!directory.isDirectory() || !isValuesDirectory(directory.getName())) continue;

            File[] files = directory.listFiles();
            if (files == null) {
                throw new IOException("Could not list values directory: " + directory.getAbsolutePath());
            }

            for (File file : files) {
                if (!file.isFile() || !file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".xml")) {
                    continue;
                }

                String source = readUtf8(file);
                if (source == null) continue;
                String normalized = normalizeXmlTextNodes(source);
                if (!normalized.equals(source)) {
                    writeAtomically(file, normalized);
                    normalizedFiles++;
                }
            }
        }
        return normalizedFiles;
    }

    private static boolean isValuesDirectory(String name) {
        return "values".equals(name) || name.startsWith("values-");
    }

    private static String readUtf8(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE)
                || (bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF))) {
            return null;
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void writeAtomically(File file, String content) throws IOException {
        Path target = file.toPath();
        Path temporary = target.resolveSibling(file.getName() + ".apostrophe.tmp");
        Files.write(temporary, content.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static String normalizeXmlTextNodes(String xml) {
        StringBuilder normalized = new StringBuilder(xml.length() + 8);
        int index = 0;

        while (index < xml.length()) {
            if (xml.startsWith("<!--", index)) {
                int end = xml.indexOf("-->", index + 4);
                if (end < 0) {
                    normalized.append(xml, index, xml.length());
                    break;
                }
                normalized.append(xml, index, end + 3);
                index = end + 3;
                continue;
            }

            if (xml.startsWith("<![CDATA[", index)) {
                int contentStart = index + 9;
                int end = xml.indexOf("]]>", contentStart);
                if (end < 0) end = xml.length();
                normalized.append(xml, index, contentStart);
                appendEscapedText(xml, contentStart, end, normalized);
                if (end < xml.length()) {
                    normalized.append("]]>");
                    index = end + 3;
                } else {
                    index = end;
                }
                continue;
            }

            if (xml.charAt(index) == '<') {
                int end = findTagEnd(xml, index);
                normalized.append(xml, index, end);
                index = end;
                continue;
            }

            int end = xml.indexOf('<', index);
            if (end < 0) end = xml.length();
            appendEscapedText(xml, index, end, normalized);
            index = end;
        }

        return normalized.toString();
    }

    private static int findTagEnd(String xml, int start) {
        char quote = 0;
        for (int i = start + 1; i < xml.length(); i++) {
            char character = xml.charAt(i);
            if (quote != 0) {
                if (character == quote) quote = 0;
            } else if (character == '\'' || character == '"') {
                quote = character;
            } else if (character == '>') {
                return i + 1;
            }
        }
        return xml.length();
    }

    private static void appendEscapedText(String source, int start, int end, StringBuilder output) {
        int index = start;
        while (index < end) {
            if (source.startsWith("&apos;", index)) {
                appendEscapedApostrophe(output);
                index += 6;
                continue;
            }

            int numericEntityEnd = getNumericApostropheEntityEnd(source, index, end);
            if (numericEntityEnd > index) {
                appendEscapedApostrophe(output);
                index = numericEntityEnd;
                continue;
            }

            char character = source.charAt(index++);
            if (character == '\'') {
                appendEscapedApostrophe(output);
            } else {
                output.append(character);
            }
        }
    }

    private static int getNumericApostropheEntityEnd(String source, int start, int end) {
        if (start + 3 >= end || source.charAt(start) != '&' || source.charAt(start + 1) != '#') {
            return -1;
        }

        int semicolon = source.indexOf(';', start + 2);
        if (semicolon < 0 || semicolon >= end) return -1;

        String number = source.substring(start + 2, semicolon);
        try {
            int codePoint;
            if (number.startsWith("x") || number.startsWith("X")) {
                codePoint = Integer.parseInt(number.substring(1), 16);
            } else {
                codePoint = Integer.parseInt(number, 10);
            }
            return codePoint == 39 ? semicolon + 1 : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static void appendEscapedApostrophe(StringBuilder output) {
        int trailingBackslashes = 0;
        for (int i = output.length() - 1; i >= 0 && output.charAt(i) == '\\'; i--) {
            trailingBackslashes++;
        }
        if ((trailingBackslashes & 1) == 0) output.append('\\');
        output.append('\'');
    }

    private static int countTrailingBackslashes(String value, int endIndex) {
        int count = 0;
        for (int i = endIndex - 1; i >= 0 && value.charAt(i) == '\\'; i--) {
            count++;
        }
        return count;
    }
}
