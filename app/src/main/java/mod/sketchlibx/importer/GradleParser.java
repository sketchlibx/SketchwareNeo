package mod.sketchlibx.importer;

import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import a.a.a.lC;
import mod.hey.studios.build.BuildSettings;
import mod.hey.studios.project.ProjectSettings;
import mod.hey.studios.project.proguard.ProguardHandler;

/**
 * Parses build.gradle (Groovy DSL) and build.gradle.kts (Kotlin DSL).
 *
 * Handles both DSL forms for every field:
 *   applicationId "com.example"      ← Groovy (no equals)
 *   applicationId = "com.example"    ← Kotlin DSL (with equals)
 *
 * Resolves simple, static integer variables used by versionCode without
 * executing Gradle/Groovy code. Dynamic expressions and version-catalog
 * references remain untouched and use the project's existing safe value.
 */
public class GradleParser {

    private static final String TAG = "GradleParser";

    // ── Patterns for defaultConfig fields ─────────────────────────────────────

    // Both Groovy and KTS: optional '=' between key and value
    private static final Pattern P_VARIABLE_REFERENCE = Pattern.compile(
            "\\$\\{([A-Za-z_][A-Za-z0-9_.]*)\\}|\\$([A-Za-z_][A-Za-z0-9_.]*)");
    private static final Pattern P_APP_ID = Pattern.compile(
            "applicationId\\s*=?\\s*[\"']([^\"']+)[\"']");
    private static final Pattern P_VER_CODE = Pattern.compile(
            "\\bversionCode\\s*=?\\s*([^\\r\\n;}]+)");
    private static final Pattern P_VER_NAME = Pattern.compile(
            "versionName\\s*=?\\s*[\"']([^\"']+)[\"']");
    private static final Pattern P_MIN_SDK = Pattern.compile(
            "minSdk(?:Version)?\\s*=?\\s*(\\d+)");
    private static final Pattern P_TARGET_SDK = Pattern.compile(
            "targetSdk(?:Version)?\\s*=?\\s*(\\d+)");
    private static final Pattern P_COMPILE_SDK = Pattern.compile(
            "compileSdk(?:Version)?\\s*=?\\s*(\\d+)");
    private static final Pattern P_NAMESPACE = Pattern.compile(
            "namespace\\s*=?\\s*[\"']([^\"']+)[\"']");
    private static final Pattern P_APP_NAME_RES_VALUE = Pattern.compile(
            "resValue\\s*\\(?\\s*[\"']string[\"']\\s*,\\s*[\"']app_name[\"']\\s*,\\s*[\"']([^\"']+)[\"']");
    private static final Pattern P_JAVA_VERSION = Pattern.compile(
            "sourceCompatibility\\s*=?\\s*(?:JavaVersion\\.VERSION_)?[\"']?([0-9._]+)[\"']?");
    private static final Pattern P_PROGUARD_FILE = Pattern.compile(
            "proguardFiles?\\s*\\(?[^)]*getDefaultProguardFile\\([\"']([^\"']+)[\"']\\)");
    private static final Pattern P_CONSUMER_RULES = Pattern.compile(
            "consumerProguardFiles?\\s*\\(?\\s*[\"']([^\"']+)[\"']");
    private static final Pattern P_DEPENDENCY = Pattern.compile(
            "^[ \\t]*([A-Za-z][A-Za-z0-9_]*)[ \\t]*\\(?[ \\t]*[\"']([^:\"'\\s]+):([^:\"'\\s]+)(?::([^:\"'\\s@]*))?(?::[^\"'\\s]*)?(?:@[A-Za-z0-9]+)?[\"']",
            Pattern.MULTILINE);
    private static final Pattern P_FLAVOR_NAME = Pattern.compile(
            "^\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\{", Pattern.MULTILINE);

    // ── Entry point ───────────────────────────────────────────────────────────

    /**
     * @param appModuleDir  The app module folder (contains build.gradle or build.gradle.kts).
     */
    public ParsedGradle parse(File appModuleDir) {
        File gradle    = new File(appModuleDir, "build.gradle");
        File gradleKts = new File(appModuleDir, "build.gradle.kts");

        File target = null;
        if (gradle.exists())          target = gradle;
        else if (gradleKts.exists())  target = gradleKts;

        ParsedGradle parsed = parseFile(target, appModuleDir);
        // Android Gradle properties can live either beside the root settings.gradle
        // or inside the app module. Parse root first, then module so module values win.
        // Without this, parsePropertiesInto() existed but was never called by the import flow,
        // so an explicit android.enableR8 setting was silently ignored.
        File projectRoot = appModuleDir == null ? null : appModuleDir.getParentFile();
        File rootProperties = projectRoot == null ? null : new File(projectRoot, "gradle.properties");
        File moduleProperties = appModuleDir == null ? null : new File(appModuleDir, "gradle.properties");
        if (rootProperties != null && rootProperties.isFile()) parsePropertiesInto(rootProperties, parsed);
        if (moduleProperties != null && moduleProperties.isFile()
                && (rootProperties == null || !moduleProperties.getAbsolutePath().equals(rootProperties.getAbsolutePath()))) {
            parsePropertiesInto(moduleProperties, parsed);
        }
        return parsed;
    }

    public ParsedGradle parseFile(File buildGradleFile, File appModuleDir) {
        ParsedGradle result = new ParsedGradle();

        String content = buildGradleFile != null && buildGradleFile.exists()
                ? readFile(buildGradleFile) : null;

        if (content == null) {
            Log.w(TAG, "No build.gradle found. Using safe defaults.");
            return result;
        }

        // ── App identity ───────────────────────────────────────────────────────
        result.applicationId = extractString(content, P_APP_ID,    result.applicationId);
        result.versionName   = extractString(content, P_VER_NAME,  result.versionName);
        Integer resolvedVersionCode = extractVersionCode(content);
        if (resolvedVersionCode != null) result.versionCode = resolvedVersionCode;
        result.minSdk        = extractInt(content,    P_MIN_SDK,    result.minSdk);
        result.targetSdk     = extractInt(content,    P_TARGET_SDK, result.targetSdk);
        result.compileSdk    = extractInt(content,    P_COMPILE_SDK, result.compileSdk);
        result.namespace     = extractStringOrNull(content, P_NAMESPACE);
        result.appName       = extractStringOrNull(content, P_APP_NAME_RES_VALUE);
        result.javaVersion   = normalizeJavaVersion(extractString(content, P_JAVA_VERSION, result.javaVersion));

        if (isValidPackageName(result.applicationId) && isPresent(content, P_APP_ID)) {
            result.explicitFields.add(ParsedGradle.FIELD_APPLICATION_ID);
        } else if (isPresent(content, P_APP_ID)) {
            Log.w(TAG, "applicationId is not a static Java-style package name; preserving the existing Sketchware package.");
        }
        if (isValidPackageName(result.namespace) && isPresent(content, P_NAMESPACE)) {
            result.explicitFields.add(ParsedGradle.FIELD_NAMESPACE);
        } else if (isPresent(content, P_NAMESPACE)) {
            Log.w(TAG, "namespace is not a static Java-style package name; preserving the existing Sketchware package.");
        }
        if (resolvedVersionCode != null) {
            result.explicitFields.add(ParsedGradle.FIELD_VERSION_CODE);
        } else if (P_VER_CODE.matcher(stripComments(content)).find()) {
            Log.w(TAG, "versionCode is dynamic or could not be resolved statically; preserving the existing project version code.");
        }
        if (isStaticString(result.appName) && isPresent(content, P_APP_NAME_RES_VALUE)) {
            result.explicitFields.add(ParsedGradle.FIELD_APP_NAME);
        }
        if (isStaticString(result.versionName) && isPresent(content, P_VER_NAME)) {
            result.explicitFields.add(ParsedGradle.FIELD_VERSION_NAME);
        } else if (isPresent(content, P_VER_NAME)) {
            Log.w(TAG, "versionName is not static; preserving the existing Sketchware version name.");
        }
        if (isPresent(content, P_MIN_SDK))         result.explicitFields.add(ParsedGradle.FIELD_MIN_SDK);
        if (isPresent(content, P_TARGET_SDK))     result.explicitFields.add(ParsedGradle.FIELD_TARGET_SDK);
        if (isPresent(content, P_COMPILE_SDK))    result.explicitFields.add(ParsedGradle.FIELD_COMPILE_SDK);
        if (isPresent(content, P_JAVA_VERSION))   result.explicitFields.add(ParsedGradle.FIELD_JAVA_VERSION);

        // ── viewBinding / dataBinding / multiDex ───────────────────────────────
        String buildFeatures = extractNamedBlock(stripComments(content), "buildFeatures");
        if (buildFeatures != null) {
            result.viewBindingEnabled = isGradleFeatureEnabled(buildFeatures, "viewBinding", false);
            result.dataBindingEnabled = isGradleFeatureEnabled(buildFeatures, "dataBinding", false);
            result.buildConfigEnabled = isGradleFeatureEnabled(buildFeatures, "buildConfig", true);
            result.explicitFields.add(ParsedGradle.FIELD_VIEW_BINDING);
            if (Pattern.compile("(?m)\\bbuildConfig\\s*=?\\s*(?:true|false)\\b").matcher(buildFeatures).find()) {
                result.explicitFields.add(ParsedGradle.FIELD_BUILD_CONFIG);
            }
        }
        boolean multiDexMentioned = content.contains("multiDexEnabled")
                || content.contains("androidx.multidex:multidex");
        result.multiDexEnabled = content.contains("multiDexEnabled true")
                || content.contains("multiDexEnabled = true")
                || content.contains("androidx.multidex:multidex");
        if (multiDexMentioned) result.explicitFields.add(ParsedGradle.FIELD_MULTIDEX);

        // ── Proguard / consumer rules ──────────────────────────────────────────
        if (appModuleDir != null) {
            result.proguardRulesPath = resolveRelativePath(appModuleDir, extractStringOrNull(content, P_PROGUARD_FILE));
            if (result.proguardRulesPath == null) {
                File defaultProguard = new File(appModuleDir, "proguard-rules.pro");
                if (defaultProguard.exists()) result.proguardRulesPath = defaultProguard.getAbsolutePath();
            }
            result.consumerRulesPath = resolveRelativePath(appModuleDir, extractStringOrNull(content, P_CONSUMER_RULES));
        }

        String releaseBlock = extractNamedBlock(content, "buildTypes");
        result.minifyEnabledInRelease = releaseBlock != null
                && (releaseBlock.contains("minifyEnabled true") || releaseBlock.contains("minifyEnabled = true")
                    || releaseBlock.contains("isMinifyEnabled = true"));
        if (releaseBlock != null && (releaseBlock.contains("minifyEnabled") || releaseBlock.contains("isMinifyEnabled"))) {
            result.explicitFields.add(ParsedGradle.FIELD_MINIFY_ENABLED);
        }

        // ── Flavors / build types (names only, best effort) ────────────────────
        String flavorsBlock = extractNamedBlock(content, "productFlavors");
        if (flavorsBlock != null) {
            Matcher fm = P_FLAVOR_NAME.matcher(flavorsBlock);
            while (fm.find()) result.productFlavors.add(fm.group(1));
        }
        if (releaseBlock != null) {
            Matcher bm = P_FLAVOR_NAME.matcher(releaseBlock);
            while (bm.find()) result.buildTypes.add(bm.group(1));
        }

        // ── Signing config — detected only, never imported ─────────────────────
        result.hasSigningConfig = content.contains("signingConfigs");
        if (result.hasSigningConfig) {
            Log.w(TAG, "signingConfigs block found — NOT imported. Signing must be set up manually.");
        }

        // ── Language detection ─────────────────────────────────────────────────
        result.hasKotlin = content.contains("kotlin-android")
                || content.contains("org.jetbrains.kotlin")
                || content.contains("kotlin(\"android\")");

        // ── Material3 ─────────────────────────────────────────────────────────
        result.hasMaterial3 = content.contains("material3")
                || content.contains("androidx.compose.material3");

        // ── Library detection from dependencies {} block ───────────────────────
        String depsBlock = extractDependenciesBlock(content);
        if (depsBlock != null) {
            parseDependencies(depsBlock, result);
        }

        // ── Native lib detection ───────────────────────────────────────────────
        if (appModuleDir != null) {
            boolean hasCMake = content.contains("cmake {") || new File(appModuleDir, "CMakeLists.txt").exists()
                    || new File(appModuleDir, "src/main/cpp/CMakeLists.txt").exists();
            boolean hasNdkBuild = content.contains("ndkBuild {") || new File(appModuleDir, "src/main/jni/Android.mk").exists()
                    || new File(appModuleDir, "jni/Android.mk").exists();

            boolean hasNativeSourceTree = hasNativeSourceOrArchive(new File(appModuleDir, "src/main/cpp"))
                    || hasNativeSourceOrArchive(new File(appModuleDir, "src/main/jni"))
                    || hasNativeSourceOrArchive(new File(appModuleDir, "jni"));
            result.hasNativeLibs = hasCMake || hasNdkBuild
                    || content.contains("externalNativeBuild")
                    || new File(appModuleDir, "src/main/jniLibs").exists()
                    || hasNativeSourceTree
                    || hasNativeSharedLibrary(new File(appModuleDir, "libs"));

            result.nativeBuildSystem = hasCMake ? ParsedGradle.NativeBuildSystem.CMAKE
                    : hasNdkBuild ? ParsedGradle.NativeBuildSystem.NDK_BUILD
                    : ParsedGradle.NativeBuildSystem.NONE;

            // ── Local .aar / .jar detection ───────────────────────────────────
            File libsDir = new File(appModuleDir, "libs");
            if (libsDir.exists() && libsDir.isDirectory()) {
                File[] libFiles = libsDir.listFiles();
                if (libFiles != null) {
                    for (File f : libFiles) {
                        String name = f.getName().toLowerCase();
                        if (name.endsWith(".aar") || name.endsWith(".jar")) {
                            result.localLibPaths.add(f.getAbsolutePath());
                            Log.d(TAG, "Local lib found: " + f.getName());
                        }
                    }
                }
            }
        }

        Log.d(TAG, "Parsed gradle: appId=" + result.applicationId
                + " vCode=" + result.versionCode
                + " minSdk=" + result.minSdk);
        return result;
    }

    private boolean hasNativeSourceOrArchive(File dir) {
        if (dir == null || !dir.isDirectory()) return false;
        File[] files = dir.listFiles();
        if (files == null) return false;
        for (File file : files) {
            if (file.isDirectory()) {
                String n = file.getName();
                if (n.equals(".git") || n.equals(".gradle") || n.equals("build") || n.equals(".cxx")) continue;
                if (hasNativeSourceOrArchive(file)) return true;
            } else {
                String n = file.getName().toLowerCase(java.util.Locale.ROOT);
                if (n.endsWith(".c") || n.endsWith(".cc") || n.endsWith(".cpp") || n.endsWith(".cxx")
                        || n.endsWith(".a") || n.endsWith(".so")) return true;
            }
        }
        return false;
    }

    private boolean hasNativeSharedLibrary(File dir) {
        if (dir == null || !dir.isDirectory()) return false;
        File[] files = dir.listFiles();
        if (files == null) return false;
        for (File file : files) {
            if (file.isDirectory()) {
                String n = file.getName();
                if (n.equals(".git") || n.equals(".gradle") || n.equals("build")) continue;
                if (hasNativeSharedLibrary(file)) return true;
            } else if (file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".so")) {
                return true;
            }
        }
        return false;
    }

    public List<GradleDependency> parseDependencyList(String content) {
        List<GradleDependency> result = new ArrayList<>();
        if (content == null) return result;
        String source = stripComments(content);
        String block = extractDependenciesBlock(source);
        if (block == null) return result;
        Map<String, String> stringVariables = collectStaticStringVariables(source);
        Matcher m = P_DEPENDENCY.matcher(block);
        while (m.find()) {
            String version = m.group(4);
            if (version != null && !version.isEmpty()) {
                version = resolveStaticString(version, stringVariables);
                // Dynamic Gradle expressions, catalog providers and property lookups are
                // intentionally left to Gradle rather than sent to the Maven-only resolver.
                if (version == null || version.contains("$") || version.contains("libs.")) continue;
            }
            result.add(new GradleDependency(m.group(1), m.group(2), m.group(3),
                    version == null || version.isEmpty() ? null : version));
        }
        return result;
    }

    /** Resolves simple Groovy/Kotlin string variables in a dependency coordinate. */
    public String resolveStaticStringValue(String expression, String gradleContent) {
        if (expression == null || gradleContent == null) return expression;
        return resolveStaticString(expression, collectStaticStringVariables(stripComments(gradleContent)));
    }

    private String resolveStaticString(String expression, Map<String, String> variables) {
        if (expression == null || expression.isEmpty()) return expression;
        String value = expression;
        for (int pass = 0; pass < 8; pass++) {
            Matcher matcher = P_VARIABLE_REFERENCE.matcher(value);
            if (!matcher.find()) return value;
            StringBuffer output = new StringBuffer();
            do {
                String name = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
                String replacement = variables.get(name);
                if (replacement == null && name.contains(".")) {
                    replacement = variables.get(name.substring(name.lastIndexOf('.') + 1));
                }
                if (replacement == null) return value;
                matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
            } while (matcher.find());
            matcher.appendTail(output);
            value = output.toString();
        }
        return value;
    }

    private Map<String, String> collectStaticStringVariables(String source) {
        Map<String, String> variables = new HashMap<>();
        Pattern declaration = Pattern.compile("(?m)^\\s*(?:def|val|var|String)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*(?::\\s*[A-Za-z_][A-Za-z0-9_<>?.]*\\s*)?=\\s*['\"]([^'\"]*)['\"]");
        Matcher declared = declaration.matcher(source);
        while (declared.find()) variables.put(declared.group(1), declared.group(2));

        Pattern qualified = Pattern.compile("(?m)^\\s*(?:rootProject\\.)?ext\\.([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*['\"]([^'\"]*)['\"]");
        Matcher ext = qualified.matcher(source);
        while (ext.find()) {
            String name = ext.group(1);
            String value = ext.group(2);
            variables.put(name, value);
            variables.put("ext." + name, value);
            variables.put("rootProject.ext." + name, value);
            variables.put("project.ext." + name, value);
        }

        String extBlock = extractNamedBlock(source, "ext");
        if (extBlock != null) {
            Pattern property = Pattern.compile("(?m)^\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*['\"]([^'\"]*)['\"]");
            Matcher properties = property.matcher(extBlock);
            while (properties.find()) {
                String name = properties.group(1);
                String value = properties.group(2);
                variables.put(name, value);
                variables.put("ext." + name, value);
                variables.put("rootProject.ext." + name, value);
                variables.put("project.ext." + name, value);
            }
        }
        return variables;
    }

    private static boolean isGradleFeatureEnabled(String block, String feature, boolean fallback) {
        Matcher matcher = Pattern.compile("(?m)\\b" + Pattern.quote(feature)
                + "\\s*=?\\s*(true|false)\\b").matcher(block);
        return matcher.find() ? Boolean.parseBoolean(matcher.group(1)) : fallback;
    }

    /** Resolves a literal or a simple static variable expression without running Gradle code. */
    private Integer extractVersionCode(String content) {
        String source = stripComments(content);
        String defaultConfig = extractNamedBlock(source, "defaultConfig");
        String target = defaultConfig == null ? source : defaultConfig;
        Matcher matcher = P_VER_CODE.matcher(target);
        if (!matcher.find()) return null;
        String expression = matcher.group(1).trim();
        Map<String, String> variables = collectStaticIntegerVariables(source);
        Long value = evaluateIntegerExpression(expression, variables, new HashSet<>(), 0);
        if (value == null || value < 1 || value > Integer.MAX_VALUE) return null;
        return value.intValue();
    }

    private Map<String, String> collectStaticIntegerVariables(String source) {
        Map<String, String> variables = new HashMap<>();
        Pattern declaration = Pattern.compile("(?m)^\\s*(?:def|val|var|int|Integer|long|Long)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*(?::\\s*[A-Za-z_][A-Za-z0-9_<>?.]*\\s*)?=\\s*([^\\r\\n;]+)");
        Matcher declared = declaration.matcher(source);
        while (declared.find()) {
            String name = declared.group(1);
            // A typed top-level `def versionCode = ...` / `val versionCode = ...`
            // is a legitimate variable used by defaultConfig { versionCode ... }.
            // Do not confuse it with the untyped versionCode DSL property: the
            // declaration pattern above only matches an explicit variable declaration.
            variables.put(name, declared.group(2).trim());
        }

        Pattern qualified = Pattern.compile("(?m)^\\s*((?:rootProject\\.)?ext\\.([A-Za-z_][A-Za-z0-9_]*))\\s*=\\s*([^\\r\\n;]+)");
        Matcher ext = qualified.matcher(source);
        while (ext.find()) {
            String name = ext.group(2);
            String expression = ext.group(3).trim();
            variables.put(name, expression);
            variables.put("ext." + name, expression);
            variables.put("rootProject.ext." + name, expression);
            variables.put("project.ext." + name, expression);
        }

        String extBlock = extractNamedBlock(source, "ext");
        if (extBlock != null) {
            Pattern property = Pattern.compile("(?m)^\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*([^\\r\\n;{}]+)");
            Matcher properties = property.matcher(extBlock);
            while (properties.find()) {
                String name = properties.group(1);
                String expression = properties.group(2).trim();
                variables.put(name, expression);
                variables.put("ext." + name, expression);
                variables.put("rootProject.ext." + name, expression);
                variables.put("project.ext." + name, expression);
            }
        }
        return variables;
    }

    private Long evaluateIntegerExpression(String expression, Map<String, String> variables,
                                           Set<String> resolving, int depth) {
        if (expression == null || expression.trim().isEmpty() || depth > 16) return null;
        try {
            StaticIntegerExpression parser = new StaticIntegerExpression(expression, variables, resolving, depth);
            return parser.parse();
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Removes Gradle line/block comments while retaining quoted strings. */
    private static String stripComments(String source) {
        if (source == null || source.isEmpty()) return "";
        StringBuilder out = new StringBuilder(source.length());
        boolean single = false, doub = false, escaped = false, lineComment = false, blockComment = false;
        for (int i = 0; i < source.length(); i++) {
            char ch = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : '\0';
            if (lineComment) {
                if (ch == '\n') { lineComment = false; out.append(ch); }
                else out.append(' ');
                continue;
            }
            if (blockComment) {
                if (ch == '*' && next == '/') { out.append("  "); i++; blockComment = false; }
                else out.append(ch == '\n' ? '\n' : ' ');
                continue;
            }
            if (!single && !doub && ch == '/' && next == '/') { out.append("  "); i++; lineComment = true; continue; }
            if (!single && !doub && ch == '/' && next == '*') { out.append("  "); i++; blockComment = true; continue; }
            out.append(ch);
            if (escaped) { escaped = false; continue; }
            if ((single || doub) && ch == '\\') { escaped = true; continue; }
            if (!doub && ch == '\'') single = !single;
            else if (!single && ch == '"') doub = !doub;
        }
        return out.toString();
    }

    private final class StaticIntegerExpression {
        private final String expression;
        private final Map<String, String> variables;
        private final Set<String> resolving;
        private final int depth;
        private int index;

        StaticIntegerExpression(String expression, Map<String, String> variables, Set<String> resolving, int depth) {
            this.expression = expression;
            this.variables = variables;
            this.resolving = resolving;
            this.depth = depth;
        }

        Long parse() {
            long value = parseAdditive();
            skipSpaces();
            if (index != expression.length()) throw new IllegalArgumentException("Unexpected token");
            return value;
        }

        private long parseAdditive() {
            long value = parseMultiplicative();
            while (true) {
                skipSpaces();
                if (take('+')) value = Math.addExact(value, parseMultiplicative());
                else if (take('-')) value = Math.subtractExact(value, parseMultiplicative());
                else return value;
            }
        }

        private long parseMultiplicative() {
            long value = parseUnary();
            while (true) {
                skipSpaces();
                if (take('*')) value = Math.multiplyExact(value, parseUnary());
                else if (take('/')) {
                    long divisor = parseUnary();
                    if (divisor == 0) throw new ArithmeticException("Division by zero");
                    value /= divisor;
                } else if (take('%')) {
                    long divisor = parseUnary();
                    if (divisor == 0) throw new ArithmeticException("Division by zero");
                    value %= divisor;
                } else return value;
            }
        }

        private long parseUnary() {
            skipSpaces();
            if (take('+')) return parseUnary();
            if (take('-')) return Math.negateExact(parseUnary());
            return parsePrimary();
        }

        private long parsePrimary() {
            skipSpaces();
            if (take('(')) {
                long value = parseAdditive();
                skipSpaces();
                if (!take(')')) throw new IllegalArgumentException("Missing closing parenthesis");
                return value;
            }
            if (index < expression.length() && Character.isDigit(expression.charAt(index))) return parseNumber();
            String name = parseIdentifier();
            if (name.isEmpty()) throw new IllegalArgumentException("Expected number or variable");
            String variableExpression = variables.get(name);
            if (variableExpression == null) {
                int dot = name.lastIndexOf('.');
                if (dot >= 0) variableExpression = variables.get(name.substring(dot + 1));
            }
            if (variableExpression == null || !resolving.add(name)) throw new IllegalArgumentException("Unresolved variable");
            try {
                Long resolved = evaluateIntegerExpression(variableExpression, variables, resolving, depth + 1);
                if (resolved == null) throw new IllegalArgumentException("Unresolved variable expression");
                return resolved;
            } finally {
                resolving.remove(name);
            }
        }

        private long parseNumber() {
            int start = index;
            while (index < expression.length() && (Character.isLetterOrDigit(expression.charAt(index)) || expression.charAt(index) == '_')) index++;
            String token = expression.substring(start, index).replace("_", "");
            if (token.endsWith("L") || token.endsWith("l")) token = token.substring(0, token.length() - 1);
            if (token.startsWith("0x") || token.startsWith("0X")) return Long.parseLong(token.substring(2), 16);
            return Long.parseLong(token);
        }

        private String parseIdentifier() {
            skipSpaces();
            int start = index;
            if (index >= expression.length() || !(Character.isLetter(expression.charAt(index)) || expression.charAt(index) == '_')) return "";
            index++;
            while (index < expression.length()) {
                char ch = expression.charAt(index);
                if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '.') index++;
                else break;
            }
            return expression.substring(start, index);
        }

        private void skipSpaces() {
            while (index < expression.length() && Character.isWhitespace(expression.charAt(index))) index++;
        }

        private boolean take(char expected) {
            if (index < expression.length() && expression.charAt(index) == expected) { index++; return true; }
            return false;
        }
    }

    private static boolean isValidPackageName(String value) {
        return value != null && value.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+");
    }

    private static boolean isStaticString(String value) {
        return value != null && !value.trim().isEmpty() && !value.contains("$")
                && !value.contains("${") && !value.contains("\\$");
    }

    private static String normalizeJavaVersion(String raw) {
        if (raw == null) return null;
        String value = raw.replace('_', '.');
        if (value.equals("8")) return "1.8";
        return value;
    }

    private boolean isPresent(String content, Pattern p) {
        return p.matcher(content).find();
    }

    public void applyToProjectBuildSettings(ParsedGradle parsed, String sc_id) {
        ProjectSettings projectSettings = new ProjectSettings(sc_id);

        // Sketchware's in-app compiler uses project metadata for the source package,
        // manifest package and version values. Keep those in sync with explicit custom
        // Gradle values instead of only editing the Gradle text while compiling stale
        // project metadata. The app label remains controlled by my_app_name/strings.xml;
        // applicationId is not an Android app-label setting.
        boolean updateIdentity = parsed.explicitFields.contains(ParsedGradle.FIELD_APPLICATION_ID)
                || parsed.explicitFields.contains(ParsedGradle.FIELD_NAMESPACE)
                || parsed.explicitFields.contains(ParsedGradle.FIELD_VERSION_CODE)
                || parsed.explicitFields.contains(ParsedGradle.FIELD_VERSION_NAME)
                || parsed.explicitFields.contains(ParsedGradle.FIELD_APP_NAME);
        if (updateIdentity) {
            java.util.HashMap<String, Object> metadata = lC.b(sc_id);
            if (metadata != null) {
                if (parsed.explicitFields.contains(ParsedGradle.FIELD_APPLICATION_ID)) {
                    metadata.put("my_sc_pkg_name", parsed.applicationId);
                } else if (parsed.explicitFields.contains(ParsedGradle.FIELD_NAMESPACE)) {
                    metadata.put("my_sc_pkg_name", parsed.namespace);
                }
                if (parsed.explicitFields.contains(ParsedGradle.FIELD_VERSION_CODE)) {
                    metadata.put("sc_ver_code", String.valueOf(parsed.versionCode));
                }
                if (parsed.explicitFields.contains(ParsedGradle.FIELD_VERSION_NAME)) {
                    metadata.put("sc_ver_name", parsed.versionName);
                }
                if (parsed.explicitFields.contains(ParsedGradle.FIELD_APP_NAME)) {
                    metadata.put("my_app_name", parsed.appName);
                }
                lC.b(sc_id, metadata);
            }
        }

        if (parsed.explicitFields.contains(ParsedGradle.FIELD_MIN_SDK)) {
            projectSettings.setValue(ProjectSettings.SETTING_MINIMUM_SDK_VERSION, String.valueOf(parsed.minSdk));
        }
        if (parsed.explicitFields.contains(ParsedGradle.FIELD_TARGET_SDK)) {
            projectSettings.setValue(ProjectSettings.SETTING_TARGET_SDK_VERSION, String.valueOf(parsed.targetSdk));
        }
        if (parsed.explicitFields.contains(ParsedGradle.FIELD_COMPILE_SDK)) {
            projectSettings.setValue(ProjectSettings.SETTING_COMPILE_SDK_VERSION, String.valueOf(parsed.compileSdk));
        }
        if (parsed.explicitFields.contains(ParsedGradle.FIELD_VIEW_BINDING)) {
            projectSettings.setValue(ProjectSettings.SETTING_ENABLE_VIEWBINDING,
                    parsed.viewBindingEnabled ? ProjectSettings.SETTING_GENERIC_VALUE_TRUE : ProjectSettings.SETTING_GENERIC_VALUE_FALSE);
        }
        if (parsed.explicitFields.contains(ParsedGradle.FIELD_MULTIDEX)) {
            projectSettings.setValue("multidex",
                    parsed.multiDexEnabled ? ProjectSettings.SETTING_GENERIC_VALUE_TRUE : ProjectSettings.SETTING_GENERIC_VALUE_FALSE);
        }

        if (parsed.explicitFields.contains(ParsedGradle.FIELD_JAVA_VERSION)) {
            BuildSettings buildSettings = new BuildSettings(sc_id);
            buildSettings.setValue(BuildSettings.SETTING_JAVA_VERSION, parsed.javaVersion);
        }

        if (parsed.explicitFields.contains(ParsedGradle.FIELD_MINIFY_ENABLED)) {
            ProguardHandler proguardHandler = new ProguardHandler(sc_id);
            proguardHandler.setProguardEnabled(parsed.minifyEnabledInRelease);
            if (parsed.minifyEnabledInRelease && !parsed.explicitFields.contains(ParsedGradle.FIELD_R8_ENABLED)) {
                proguardHandler.setR8Enabled(true);
            }
        }
        if (parsed.explicitFields.contains(ParsedGradle.FIELD_R8_ENABLED)) {
            new ProguardHandler(sc_id).setR8Enabled(parsed.r8Enabled);
        }
        if (parsed.explicitFields.contains(ParsedGradle.FIELD_R8_FULL_MODE)) {
            new ProguardHandler(sc_id).setR8FullModeEnabled(parsed.r8FullModeEnabled);
        }
    }

    public void parsePropertiesInto(File propertiesFile, ParsedGradle result) {
        if (result == null) return;

        Properties props = new Properties();
        if (propertiesFile != null && propertiesFile.isFile()) {
            try (FileInputStream in = new FileInputStream(propertiesFile)) {
                props.load(in);
            } catch (IOException e) {
                Log.w(TAG, "Failed to read " + propertiesFile.getName(), e);
                return;
            }
        }

        String enableR8 = props.getProperty("android.enableR8");
        if (enableR8 != null) {
            result.r8Enabled = Boolean.parseBoolean(enableR8.trim());
            result.explicitFields.add(ParsedGradle.FIELD_R8_ENABLED);
        }

        // Apply only an explicitly configured full-mode value. The in-app compiler's
        // fallback is compatibility mode; CustomGradleBuildManager seeds that default
        // before this parser runs so removing the key does not leave a stale saved value.
        String fullMode = props.getProperty("android.enableR8.fullMode");
        if (fullMode != null) {
            result.r8FullModeEnabled = Boolean.parseBoolean(fullMode.trim());
            result.explicitFields.add(ParsedGradle.FIELD_R8_FULL_MODE);
        }
    }

    // ── Dependencies block extraction ─────────────────────────────────────────

    /**
     * Extracts the content of the outermost dependencies { } block.
     * Returns null if not found.
     */
    private String extractDependenciesBlock(String content) {
        return extractNamedBlock(content, "dependencies");
    }

    /**
     * Extracts the content of the first `name { ... }` block, using brace-depth
     * counting so it correctly handles nested blocks (e.g. buildTypes { release { ... } }).
     * Returns null if not found.
     */
    private String extractNamedBlock(String content, String name) {
        int start = content.indexOf(name);
        if (start < 0) return null;

        int braceStart = content.indexOf('{', start);
        if (braceStart < 0) return null;

        int depth = 0;
        int end   = braceStart;
        for (int i = braceStart; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) { end = i; break; }
            }
        }
        return content.substring(braceStart + 1, end);
    }

    // ── Dependency keyword scanning ───────────────────────────────────────────

    private void parseDependencies(String deps, ParsedGradle out) {

        // Firebase — any firebase dependency
        if (deps.contains("firebase")) {
            out.hasFirebase = true;
            Log.d(TAG, "Detected Firebase dependency.");
        }

        // AdMob
        if (deps.contains("play-services-ads")
                || deps.contains("google-mobile-ads")
                || deps.contains("admob")) {
            out.hasAdMob = true;
            Log.d(TAG, "Detected AdMob dependency.");
        }

        // Google Maps
        if (deps.contains("play-services-maps")
                || deps.contains("maps-sdk")
                || deps.contains("google-maps")) {
            out.hasGoogleMaps = true;
            Log.d(TAG, "Detected Google Maps dependency.");
        }
    }

    // ── Regex helpers ─────────────────────────────────────────────────────────

    private String extractString(String content, Pattern p, String fallback) {
        Matcher m = p.matcher(content);
        if (m.find()) {
            String val = m.group(1);
            // Reject if it looks like a variable reference (starts with $, or no dots/letters only)
            if (val.startsWith("$") || (!val.contains(".") && val.matches("[A-Z_]+"))) {
                Log.w(TAG, "Pattern " + p.pattern()
                        + " matched a variable ref '" + val + "', using default.");
                return fallback;
            }
            return val;
        }
        return fallback;
    }

    private String extractStringOrNull(String content, Pattern p) {
        Matcher m = p.matcher(content);
        if (m.find()) {
            String val = m.group(1);
            if (val.startsWith("$")) return null;
            return val;
        }
        return null;
    }

    /** Resolves a path from build.gradle relative to the module dir; null-safe. */
    private String resolveRelativePath(File appModuleDir, String relativePath) {
        if (relativePath == null) return null;
        File file = new File(appModuleDir, relativePath);
        return file.exists() ? file.getAbsolutePath() : null;
    }

    private int extractInt(String content, Pattern p, int fallback) {
        Matcher m = p.matcher(content);
        if (m.find()) {
            try { return Integer.parseInt(m.group(1)); }
            catch (NumberFormatException e) { /* fall through */ }
        }
        return fallback;
    }

    // ── File reader ───────────────────────────────────────────────────────────

    private String readFile(File f) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (IOException e) {
            Log.e(TAG, "Failed to read " + f.getAbsolutePath(), e);
            return null;
        }
    }
}
