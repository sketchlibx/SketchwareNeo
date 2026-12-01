package neo.sketchware.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalizes Java returned by an AI model into an onCreate body plus class-level helper members.
 * Models often return a full Activity class, imports or setContentView(); those are unwrapped here
 * instead of failing the whole generation.
 */
final class AiJavaFragments {
    private static final Pattern PACKAGE_OR_IMPORT = Pattern.compile("(?m)^[ \\t]*(?:package|import)\\s+[^;\\n]+;[ \\t]*\\r?\\n?");
    private static final Pattern SET_CONTENT_VIEW = Pattern.compile("(?m)^[ \\t]*setContentView\\s*\\([^;]*\\)\\s*;[ \\t]*\\r?\\n?");
    private static final Pattern SUPER_ON_CREATE = Pattern.compile("(?m)^[ \\t]*super\\s*\\.\\s*onCreate\\s*\\([^;]*\\)\\s*;[ \\t]*\\r?\\n?");
    private static final Pattern CLASS_HEAD = Pattern.compile("(?:^|\\n)[ \\t]*(?:@\\w+(?:\\([^)]*\\))?\\s*)*(?:(?:public|protected|private|abstract|final|static)\\s+)*class\\s+\\w+[^{;]*\\{");
    private static final Pattern ON_CREATE_HEAD = Pattern.compile("(?:@Override\\s*)?(?:(?:public|protected|private)\\s+)?void\\s+onCreate\\s*\\(\\s*(?:final\\s+)?Bundle\\s+\\w+\\s*\\)\\s*\\{");
    private static final Pattern METHOD_HEADER = Pattern.compile(
            "^(?:@\\w+(?:\\([^)]*\\))?\\s*)*(?:(?:public|protected|private)\\s+)?(?:static\\s+)?(?:final\\s+)?(?:synchronized\\s+)?"
                    + "([\\w.<>\\[\\],?\\s]+?)\\s+(\\w+)\\s*\\(([^)]*)\\)\\s*(?:throws\\s+[\\w.,\\s]+)?$", Pattern.DOTALL);

    static final class Member {
        final String text;
        final boolean method;
        final String returnType;
        final String name;
        final String params;
        final String body;

        Member(String text, boolean method, String returnType, String name, String params, String body) {
            this.text = text;
            this.method = method;
            this.returnType = returnType;
            this.name = name;
            this.params = params;
            this.body = body;
        }
    }

    private AiJavaFragments() {}

    /** Returns {onCreateCode, helperMethods}. */
    static String[] normalize(String onCreateCode, String helperMethods) {
        String create = clean(onCreateCode);
        String helpers = clean(helperMethods);

        String[] fromCreate = unwrap(create);
        create = fromCreate[0];
        String extraHelpers = fromCreate[1];

        String[] fromHelpers = unwrap(helpers);
        if (!fromHelpers[2].isEmpty()) {
            helpers = fromHelpers[1];
            if (!fromHelpers[0].trim().isEmpty()) {
                create = create.isEmpty() ? fromHelpers[0] : create + "\n" + fromHelpers[0];
            }
        }

        String mergedHelpers = (helpers + "\n" + extraHelpers).trim();
        return new String[]{stripOnCreateNoise(create).trim(), mergedHelpers};
    }

    /** Returns {onCreateBody, classLevelMembers, wrapped}; plain statements come back unchanged with wrapped empty. */
    private static String[] unwrap(String code) {
        if (code.isEmpty()) return new String[]{"", "", ""};
        Matcher classHead = CLASS_HEAD.matcher(code);
        if (classHead.find()) {
            int open = classHead.end() - 1;
            int close = matchBrace(code, open);
            String classBody = close > open ? code.substring(open + 1, close) : code.substring(open + 1);
            String[] split = splitOnCreate(classBody);
            return new String[]{split[0], split[1], "1"};
        }
        Matcher createHead = ON_CREATE_HEAD.matcher(code);
        if (createHead.find()) {
            String[] split = splitOnCreate(code);
            return new String[]{split[0], split[1], "1"};
        }
        return new String[]{code, "", ""};
    }

    /** Splits source into {onCreate method body, everything else}. */
    private static String[] splitOnCreate(String source) {
        Matcher createHead = ON_CREATE_HEAD.matcher(source);
        if (!createHead.find()) return new String[]{"", source.trim()};
        int open = createHead.end() - 1;
        int close = matchBrace(source, open);
        String body = close > open ? source.substring(open + 1, close) : source.substring(open + 1);
        String rest = (source.substring(0, createHead.start()) + (close > open ? source.substring(close + 1) : "")).trim();
        return new String[]{body, rest};
    }

    private static String stripOnCreateNoise(String code) {
        return SUPER_ON_CREATE.matcher(SET_CONTENT_VIEW.matcher(code).replaceAll("")).replaceAll("");
    }

    private static String clean(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.startsWith("```")) {
            int newline = value.indexOf('\n');
            value = newline >= 0 ? value.substring(newline + 1) : "";
        }
        int fence = value.lastIndexOf("```");
        if (fence >= 0) value = value.substring(0, fence);
        value = PACKAGE_OR_IMPORT.matcher(value).replaceAll("");
        return value.trim();
    }

    /** Splits class-level members (methods, fields, blocks) at nesting depth zero. */
    static List<Member> splitMembers(String source) {
        List<Member> members = new ArrayList<>();
        if (source == null) return members;
        int start = 0;
        int i = 0;
        int length = source.length();
        while (i < length) {
            char c = source.charAt(i);
            if (c == '"' || c == '\'') {
                i = skipQuoted(source, i);
                continue;
            }
            if (c == '/' && i + 1 < length && (source.charAt(i + 1) == '/' || source.charAt(i + 1) == '*')) {
                i = skipComment(source, i);
                continue;
            }
            if (c == ';') {
                String text = source.substring(start, i + 1).trim();
                if (!text.isEmpty()) members.add(new Member(text, false, "", "", "", ""));
                start = i + 1;
            } else if (c == '{') {
                int close = matchBrace(source, i);
                if (close < 0) close = length - 1;
                String header = source.substring(start, i).trim();
                String text = source.substring(start, close + 1).trim();
                Matcher header_ = METHOD_HEADER.matcher(header);
                if (header_.matches() && !isControlKeyword(header_.group(2))) {
                    members.add(new Member(text, true, header_.group(1).trim(), header_.group(2), header_.group(3).trim(),
                            source.substring(i + 1, close)));
                } else if (!text.isEmpty()) {
                    members.add(new Member(text, false, "", "", "", ""));
                }
                start = close + 1;
                i = close + 1;
                continue;
            }
            i++;
        }
        String tail = source.substring(Math.min(start, length)).trim();
        if (!tail.isEmpty()) members.add(new Member(tail, false, "", "", "", ""));
        return members;
    }

    private static boolean isControlKeyword(String name) {
        return "if".equals(name) || "for".equals(name) || "while".equals(name) || "switch".equals(name)
                || "catch".equals(name) || "synchronized".equals(name);
    }

    static int matchBrace(String s, int openIdx) {
        int depth = 0;
        int i = openIdx;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '"' || c == '\'') {
                i = skipQuoted(s, i);
                continue;
            }
            if (c == '/' && i + 1 < s.length() && (s.charAt(i + 1) == '/' || s.charAt(i + 1) == '*')) {
                i = skipComment(s, i);
                continue;
            }
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return i;
            i++;
        }
        return -1;
    }

    static int matchParen(String s, int openIdx) {
        int depth = 0;
        int i = openIdx;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '"' || c == '\'') {
                i = skipQuoted(s, i);
                continue;
            }
            if (c == '/' && i + 1 < s.length() && (s.charAt(i + 1) == '/' || s.charAt(i + 1) == '*')) {
                i = skipComment(s, i);
                continue;
            }
            if (c == '(') depth++;
            else if (c == ')' && --depth == 0) return i;
            i++;
        }
        return -1;
    }

    private static int skipQuoted(String s, int i) {
        char quote = s.charAt(i);
        int j = i + 1;
        while (j < s.length()) {
            char c = s.charAt(j);
            if (c == '\\') { j += 2; continue; }
            if (c == quote || c == '\n') return j + 1;
            j++;
        }
        return s.length();
    }

    private static int skipComment(String s, int i) {
        if (s.charAt(i + 1) == '/') {
            int end = s.indexOf('\n', i);
            return end < 0 ? s.length() : end + 1;
        }
        int end = s.indexOf("*/", i + 2);
        return end < 0 ? s.length() : end + 2;
    }
}
