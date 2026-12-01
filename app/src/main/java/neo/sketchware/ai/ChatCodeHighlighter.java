package neo.sketchware.ai;

import android.content.Context;
import android.content.res.Configuration;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Single-pass, theme-aware syntax highlighting for fenced code blocks in AI chat. */
public final class ChatCodeHighlighter {
    static final int COMMENT = 0;
    static final int STRING = 1;
    static final int NUMBER = 2;
    static final int KEYWORD = 3;
    static final int TYPE = 4;
    static final int TAG = 5;
    static final int ATTRIBUTE = 6;

    private static final int MAX_HIGHLIGHT_CHARS = 20000;

    private static final int[] DARK_COLORS = {
            0xFF7A7E85, 0xFF6AAB73, 0xFF2AACB8, 0xFFCF8E6D, 0xFF7FB2E5, 0xFFE8BF6A, 0xFFC77DBB
    };
    private static final int[] LIGHT_COLORS = {
            0xFF8C8C8C, 0xFF067D17, 0xFF1750EB, 0xFF0033B3, 0xFF00627A, 0xFF0033B3, 0xFF871094
    };

    private static final String C_COMMENT = "//[^\\n]*|/\\*[\\s\\S]*?(?:\\*/|\\z)";
    private static final String DOUBLE_QUOTED = "\"(?:\\\\.|[^\"\\\\\\n])*\"?";
    private static final String SINGLE_QUOTED = "'(?:\\\\.|[^'\\\\\\n])*'?";
    private static final String NUMBER_PATTERN =
            "\\b0[xX][0-9a-fA-F_]+[lL]?\\b|\\b\\d[\\d_]*(?:\\.\\d+)?(?:[eE][+-]?\\d+)?[fFdDlL]?\\b";
    private static final String TYPE_PATTERN = "\\b[A-Z][A-Za-z0-9_]*\\b";

    private static final String JAVA_KEYWORDS = "abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|goto|if|implements|import|instanceof|int|interface|long|native|new|null|package|private|protected|public|return|short|static|strictfp|super|switch|synchronized|this|throw|throws|transient|true|false|try|var|void|volatile|while|record";
    private static final String KOTLIN_KEYWORDS = "abstract|annotation|as|break|by|catch|class|companion|const|constructor|continue|crossinline|data|do|else|enum|false|final|finally|for|fun|if|import|in|init|inline|inner|interface|internal|is|lateinit|noinline|null|object|open|operator|out|override|package|private|protected|public|reified|return|sealed|super|suspend|this|throw|true|try|typealias|val|var|vararg|when|where|while";
    private static final String JS_KEYWORDS = "async|await|break|case|catch|class|const|continue|debugger|default|delete|do|else|enum|export|extends|false|finally|for|from|function|get|if|implements|import|in|instanceof|interface|let|new|null|of|private|protected|public|readonly|return|set|static|super|switch|this|throw|true|try|type|typeof|undefined|var|void|while|with|yield";
    private static final String GRADLE_KEYWORDS = "def|if|else|for|while|return|new|null|true|false|class|import|package|try|catch|finally|switch|case|default|plugins|id|apply|plugin|android|dependencies|repositories|buildscript|allprojects|subprojects|task|ext|implementation|api|compileOnly|runtimeOnly|testImplementation|androidTestImplementation|classpath|buildTypes|defaultConfig|compileOptions|sourceSets|signingConfigs|productFlavors";

    private static final Map<String, Object[]> CACHE = new HashMap<>();

    private ChatCodeHighlighter() {}

    public static CharSequence highlight(Context context, String language, String code) {
        if (code == null) return "";
        if (code.length() > MAX_HIGHLIGHT_CHARS) return code;
        boolean night = (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        int[] palette = night ? DARK_COLORS : LIGHT_COLORS;
        SpannableStringBuilder builder = new SpannableStringBuilder(code);
        for (int[] token : tokenize(language, code)) {
            builder.setSpan(new ForegroundColorSpan(palette[token[2]]), token[0], token[1], Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return builder;
    }

    static List<int[]> tokenize(String language, String code) {
        List<int[]> tokens = new ArrayList<>();
        if (code == null || code.isEmpty()) return tokens;
        Object[] compiled = compiledFor(resolveLanguage(language, code));
        if (compiled == null) return tokens;
        Pattern pattern = (Pattern) compiled[0];
        int[] kinds = (int[]) compiled[1];
        Matcher matcher = pattern.matcher(code);
        while (matcher.find()) {
            if (matcher.end() == matcher.start()) continue;
            for (int group = 1; group <= kinds.length; group++) {
                if (matcher.start(group) >= 0) {
                    tokens.add(new int[]{matcher.start(group), matcher.end(group), kinds[group - 1]});
                    break;
                }
            }
        }
        return tokens;
    }

    static String resolveLanguage(String language, String code) {
        String value = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        switch (value) {
            case "java": return "java";
            case "kotlin": case "kt": case "kts": return "kotlin";
            case "javascript": case "js": case "jsx": case "typescript": case "ts": case "tsx": case "node": return "js";
            case "json": case "jsonc": return "json";
            case "xml": case "svg": case "android": return "xml";
            case "html": case "htm": return "html";
            case "css": case "scss": case "less": return "css";
            case "gradle": case "groovy": return "gradle";
            default: break;
        }
        String head = code.trim();
        if (head.startsWith("<")) return "xml";
        if (head.startsWith("{") || head.startsWith("[")) return "json";
        if (head.contains("import java.") || head.contains("public class ") || head.contains("@Override")) return "java";
        if (head.contains("fun ") && (head.contains("val ") || head.contains("var "))) return "kotlin";
        return "java";
    }

    private static synchronized Object[] compiledFor(String language) {
        Object[] cached = CACHE.get(language);
        if (cached != null) return cached;
        List<String> regexes = new ArrayList<>();
        List<Integer> kinds = new ArrayList<>();
        switch (language) {
            case "xml":
            case "html":
                add(regexes, kinds, "<!--[\\s\\S]*?(?:-->|\\z)", COMMENT);
                add(regexes, kinds, DOUBLE_QUOTED + "|" + SINGLE_QUOTED, STRING);
                add(regexes, kinds, "</?[A-Za-z][\\w:.-]*|/?>", TAG);
                add(regexes, kinds, "[A-Za-z_:][\\w:.-]*(?=\\s*=)", ATTRIBUTE);
                break;
            case "json":
                add(regexes, kinds, C_COMMENT, COMMENT);
                add(regexes, kinds, "\"(?:\\\\.|[^\"\\\\\\n])*\"(?=\\s*:)", ATTRIBUTE);
                add(regexes, kinds, DOUBLE_QUOTED, STRING);
                add(regexes, kinds, "-?\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b", NUMBER);
                add(regexes, kinds, "\\b(?:true|false|null)\\b", KEYWORD);
                break;
            case "css":
                add(regexes, kinds, "/\\*[\\s\\S]*?(?:\\*/|\\z)", COMMENT);
                add(regexes, kinds, DOUBLE_QUOTED + "|" + SINGLE_QUOTED, STRING);
                add(regexes, kinds, "#[0-9a-fA-F]{3,8}\\b|-?\\d*\\.?\\d+(?:px|em|rem|%|dp|sp|vh|vw|s|ms|deg)?\\b", NUMBER);
                add(regexes, kinds, "@[\\w-]+", KEYWORD);
                add(regexes, kinds, "[A-Za-z-]+(?=\\s*:(?!:))", ATTRIBUTE);
                add(regexes, kinds, "[.#][A-Za-z_][\\w-]*|\\b[a-z][a-z0-9]*(?=\\s*[{,])", TAG);
                break;
            case "kotlin":
                addCLike(regexes, kinds, KOTLIN_KEYWORDS, true);
                break;
            case "js":
                addCLike(regexes, kinds, JS_KEYWORDS, true);
                break;
            case "gradle":
                addCLike(regexes, kinds, GRADLE_KEYWORDS, false);
                break;
            default:
                addCLike(regexes, kinds, JAVA_KEYWORDS, false);
                break;
        }
        StringBuilder joined = new StringBuilder();
        int[] kindArray = new int[kinds.size()];
        for (int i = 0; i < regexes.size(); i++) {
            if (i > 0) joined.append('|');
            joined.append('(').append(regexes.get(i)).append(')');
            kindArray[i] = kinds.get(i);
        }
        Object[] result = {Pattern.compile(joined.toString()), kindArray};
        CACHE.put(language, result);
        return result;
    }

    private static void addCLike(List<String> regexes, List<Integer> kinds, String keywords, boolean backtickStrings) {
        add(regexes, kinds, C_COMMENT, COMMENT);
        String strings = DOUBLE_QUOTED + "|" + SINGLE_QUOTED;
        if (backtickStrings) strings += "|`(?:\\\\.|[^`\\\\])*`?";
        add(regexes, kinds, strings, STRING);
        add(regexes, kinds, NUMBER_PATTERN, NUMBER);
        add(regexes, kinds, "(?:@[A-Za-z_]\\w*)|\\b(?:" + keywords + ")\\b", KEYWORD);
        add(regexes, kinds, TYPE_PATTERN, TYPE);
    }

    private static void add(List<String> regexes, List<Integer> kinds, String regex, int kind) {
        regexes.add(regex);
        kinds.add(kind);
    }
}
