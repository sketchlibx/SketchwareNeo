package neo.sketchware.ai;

import android.content.Context;
import android.text.TextUtils;
import android.util.Pair;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import a.a.a.wq;
import a.a.a.jC;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;
import pro.sketchware.menu.ExtraMenuBean;
import java.util.Arrays;

/** AI error analysis with validated, multi-file patches and rollback-safe writes. */
public final class ErrorFixTask {

    private static final Pattern FILE_LINE_PATTERN = Pattern.compile(
            "([\\w./\\\\:-]+\\.(?:java|kt|xml|gradle|kts|pro|json|txt))(?:\\s*:\\s*(\\d+)|\\s*\\(at\\s+line\\s+(\\d+)\\))",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern UNRESOLVED_VARIABLE_PATTERN = Pattern.compile(
            "\\b([A-Za-z_$][A-Za-z0-9_$]*)\\s+cannot be resolved to a variable\\b");
    private static final int MAX_CONTEXT_FILES = 8;
    private static final int MAX_FILE_CHARS = 6000;
    private static final int MAX_CONTEXT_CHARS = 24000;
    private static final long MAX_PATCH_CHARS = 180000L;
    private static final String[] ALLOWED_DIRS = {
            "files/java", "files/resource", "files/assets", "custom_java", "custom_gradle",
            "Injection/androidmanifest", "java", "service", "broadcast"
    };
    private static final String[] ALLOWED_EXTENSIONS = {
            ".java", ".kt", ".xml", ".gradle", ".kts", ".pro", ".json", ".txt"
    };

    private static final String SYSTEM_PROMPT =
            "You are an expert Android/Java build-error fixer working inside Sketchware Neo. " +
            "The host supplies an error log and a bounded set of real project files identified by exact project-relative paths. " +
            "Return ONLY one JSON object (no Markdown) in this shape: " +
            "{\"summary\":\"one sentence\",\"explanation\":\"brief reason\",\"patches\":[{" +
            "\"filePath\":\"exact supplied relative path\",\"originalSnippet\":\"exact existing text or empty for addition\",\"fixedSnippet\":\"replacement or new text\"}]," +
            "\"needsManualEvent\":false,\"manualEventHint\":\"\",\"createActivityEventName\":\"\",\"createViewEventTargetId\":\"\",\"createViewEventName\":\"\"}. " +
            "Rules: choose filePath ONLY from the supplied Project files list. Never create a new file for a compiler error and never invent an Activity, " +
            "custom_java file or alternate path. Never use absolute paths or '..'. " +
            "For replacements, originalSnippet must be copied character-for-character from that exact file and be unique. " +
            "A pure addition uses an empty originalSnippet; fixedSnippet must contain the complete new content/lines. " +
            "Prefer minimal changes and include every file needed for the fix. Do not invent file contents that were not supplied. " +
            "If a real fix requires a view/custom event which cannot be created by changing source text alone, set needsManualEvent=true and give exact instructions. " +
            "Keep the response compact: summary at most 25 words, explanation at most 45 words, and only minimal exact changed snippets, never complete files. " +
            "Fix repeated diagnostics from one shared root cause once; do not duplicate patches or repeat the compiler log. Return no more than four patches unless more files are truly required. " +
            "Only request createActivityEventName for a standard Activity lifecycle event. " +
            "Only request createViewEventTargetId when that exact id is present in the supplied view list. " +
            "Do not claim that the project was built or verified.";

    private ErrorFixTask() { }

    private static final Map<String, ErrorFixResult> RESULT_CACHE = new LinkedHashMap<String, ErrorFixResult>(8, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, ErrorFixResult> eldest) {
            return size() > 12;
        }
    };

    private static String cacheKey(String scId, String rawError) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(ErrorCleaner.clean(rawError).getBytes(StandardCharsets.UTF_8));
            StringBuilder key = new StringBuilder(scId).append(':');
            for (byte value : hash) key.append(String.format(Locale.ROOT, "%02x", value));
            return key.toString();
        } catch (Exception e) {
            return scId + ":" + rawError.hashCode();
        }
    }

    public static synchronized void clearCachedAnalysis(String scId) {
        if (scId == null) return;
        RESULT_CACHE.keySet().removeIf(key -> key.startsWith(scId + ":"));
    }

    public static synchronized ErrorFixResult getCachedAnalysis(String scId, String rawError) {
        if (TextUtils.isEmpty(scId) || TextUtils.isEmpty(rawError)) return null;
        return RESULT_CACHE.get(cacheKey(scId, rawError));
    }

    public static void analyze(Context context, String scId, String rawError, ErrorFixCallback callback) {
        analyze(context, scId, rawError, false, callback);
    }

    public static void analyze(Context context, String scId, String rawError, boolean forceRefresh, ErrorFixCallback callback) {
        if (callback == null) return;
        if (!TextUtils.isEmpty(scId) && !TextUtils.isEmpty(rawError)) {
            final String key = cacheKey(scId, rawError);
            if (!forceRefresh) {
                ErrorFixResult cached;
                synchronized (ErrorFixTask.class) { cached = RESULT_CACHE.get(key); }
                if (cached != null) {
                    callback.onResult(cached);
                    return;
                }
            }
            final ErrorFixCallback target = callback;
            callback = new ErrorFixCallback() {
                @Override public void onResult(ErrorFixResult result) {
                    if (result != null) synchronized (ErrorFixTask.class) { RESULT_CACHE.put(key, result); }
                    target.onResult(result);
                }
                @Override public void onError(String message) { target.onError(message); }
            };
        }
        if (context == null || TextUtils.isEmpty(scId) || TextUtils.isEmpty(rawError)) {
            callback.onError("A project and build error log are required.");
            return;
        }

        File projectRoot;
        try {
            projectRoot = new File(wq.b(scId)).getCanonicalFile();
        } catch (Exception e) {
            callback.onError("Could not resolve the project's data folder.");
            return;
        }

        List<File> projectFiles = collectProjectFiles(projectRoot);
        String primaryPath = resolvePrimaryPath(projectRoot, projectFiles, rawError);
        GeneratedSource generatedSource = findGeneratedSource(rawError);
        ErrorFixResult missingVariable = createMissingVariableResult(scId, rawError, generatedSource);
        if (missingVariable != null) {
            callback.onResult(missingVariable);
            return;
        }
        if (containsUnmappedCompilerJavaPath(rawError) && primaryPath == null && generatedSource == null) {
            callback.onError("The compiler source path is not available in the current project or build output. " +
                    "No file was changed. Build the project again and run analysis against the latest log.");
            return;
        }
        LinkedHashMap<String, File> contextFiles = chooseContextFiles(projectRoot, projectFiles, rawError, primaryPath);
        String viewContext = buildViewContext(scId, javaNameFromFilePath(
                primaryPath != null ? primaryPath : generatedSource == null ? null : generatedSource.file.getAbsolutePath()));
        StringBuilder userPrompt = new StringBuilder(16000);
        userPrompt.append("Build error log:\n").append(ErrorCleaner.clean(rawError));
        if (!viewContext.isEmpty()) {
            userPrompt.append("\n\nCurrent layout view ids (id: type). Only use these for createViewEventTargetId:\n")
                    .append(viewContext);
        }
        if (primaryPath != null) {
            userPrompt.append("\n\nPRIMARY EDITABLE COMPILER SOURCE (highest priority): ")
                    .append(relativePath(projectRoot, new File(primaryPath)))
                    .append("\nThe error log maps to this existing project source. Inspect its declarations and surrounding lines. " +
                            "Patch this file unless another listed file is demonstrably the true cause. " +
                            "Do not create a replacement Activity or move the fix into custom_java.\n");
        } else if (generatedSource != null) {
            userPrompt.append("\n\nPRIMARY COMPILER SOURCE (READ-ONLY GENERATED BUILD OUTPUT): ")
                    .append(generatedSource.file.getAbsolutePath())
                    .append("\nCompiler line: ").append(generatedSource.lineNumber)
                    .append("\nThis file is generated by Sketchware and is not an editable project file. Use it only to locate the real cause. " +
                            "Patch only an exact existing file from the supplied project file list, or return needsManualEvent=true with precise instructions. " +
                            "Never create an invented custom_java Activity and never patch generated build output.\n")
                    .append(readSourceExcerpt(generatedSource.file, generatedSource.lineNumber, 36));
        }
        userPrompt.append("\n\nProject files (paths are relative to the project data folder; only these existing files may be edited):\n");
        for (Map.Entry<String, File> entry : contextFiles.entrySet()) {
            userPrompt.append("- ").append(entry.getKey()).append('\n');
        }
        int remaining = MAX_CONTEXT_CHARS;
        for (Map.Entry<String, File> entry : contextFiles.entrySet()) {
            if (remaining <= 0) break;
            String content = readUtf8(entry.getValue());
            if (content == null) continue;
            if (content.length() > MAX_FILE_CHARS) content = content.substring(0, MAX_FILE_CHARS) + "\n[File content truncated for analysis]";
            if (content.length() > remaining) content = content.substring(0, remaining) + "\n[Context limit reached]";
            userPrompt.append("\n--- FILE: ").append(entry.getKey()).append(" ---\n")
                    .append(content).append('\n');
            remaining -= content.length();
        }
        if (contextFiles.isEmpty()) {
            userPrompt.append("\nNo editable project source files were found. Do not propose file patches. Explain the issue and return exact manual steps if it can be corrected in the Logic Editor or Activity settings.");
        }

        requestFix(context, scId, userPrompt.toString(), projectRoot, primaryPath, contextFiles, true, callback);
    }

    private static final String JSON_RETRY_NOTE = "\n\nYour previous reply was not valid JSON (%s). Reply again with ONE compact JSON object and nothing else. "
            + "Keys: summary, explanation, patches (array of {filePath, originalSnippet, fixedSnippet}), needsManualEvent, manualEventHint, "
            + "createActivityEventName, createViewEventTargetId, createViewEventName. Escape every double quote and newline inside strings. "
            + "originalSnippet must be copied exactly from a listed file; use an empty patches array when no listed file needs a change.";

    private static void requestFix(Context context, String scId, String userPrompt, File projectRoot, String primaryPath,
                                   LinkedHashMap<String, File> contextFiles, boolean allowRetry, ErrorFixCallback callback) {
        AiManager.sendPrompt(context, SYSTEM_PROMPT, userPrompt, AiManager.Feature.ERROR_FIX, new AiResponseCallback() {
            @Override public void onSuccess(String responseText) {
                JSONObject json;
                try {
                    json = new JSONObject(extractJsonObject(responseText));
                } catch (Exception parseError) {
                    if (allowRetry) {
                        requestFix(context, scId, userPrompt + String.format(JSON_RETRY_NOTE, safeMessage(parseError)),
                                projectRoot, primaryPath, contextFiles, false, callback);
                    } else {
                        callback.onError("The AI answered with malformed JSON twice (" + safeMessage(parseError)
                                + "). Nothing was changed. Try again or choose a larger model for Error Fix.");
                    }
                    return;
                }
                ErrorFixResult result;
                try {
                    result = buildResult(scId, json, projectRoot, primaryPath, contextFiles);
                } catch (Exception e) {
                    callback.onError("Could not process the AI's proposed changes: " + safeMessage(e));
                    return;
                }
                if (!result.patchable && allowRetry && !result.needsManualEvent && !result.patches.isEmpty()) {
                    StringBuilder mismatch = new StringBuilder("\n\nThe previous patch was rejected because one or more targets or snippets did not match the supplied files.");
                    mismatch.append("\nThe only valid primary file is: ")
                            .append(primaryPath == null ? "(none; use only another exact listed file)" : relativePath(projectRoot, new File(primaryPath)));
                    mismatch.append("\nReturn a new minimal patch using the exact filePath and originalSnippet from the supplied project file list. Do not propose custom_java/AiCalculatorActivity.java or any missing file.");
                    requestFix(context, scId, userPrompt + mismatch, projectRoot, primaryPath, contextFiles, false, callback);
                    return;
                }
                callback.onResult(result);
            }

            @Override public void onFailure(String errorMessage) { callback.onError(errorMessage); }
        });
    }

    private static ErrorFixResult buildResult(String scId, JSONObject json, File projectRoot, String primaryPath,
                                              LinkedHashMap<String, File> contextFiles) throws Exception {
        ErrorFixResult result = new ErrorFixResult();
        result.summary = json.optString("summary", "").trim();
        result.explanation = json.optString("explanation", "").trim();
        result.filePath = primaryPath;
        result.projectRootPath = projectRoot.getCanonicalPath();
        result.projectId = scId;
        result.needsManualEvent = json.optBoolean("needsManualEvent", false);
        result.manualEventHint = json.optString("manualEventHint", "").trim();
        result.createActivityEventName = json.optString("createActivityEventName", "").trim();
        result.createViewEventTargetId = json.optString("createViewEventTargetId", "").trim();
        result.createViewEventName = json.optString("createViewEventName", "").trim();

        JSONArray patches = json.optJSONArray("patches");
        boolean allApplicable = patches != null && patches.length() > 0;
        long totalPatchChars = 0;
        for (int i = 0; patches != null && i < patches.length(); i++) {
            JSONObject rawPatch = patches.optJSONObject(i);
            if (rawPatch == null) { allApplicable = false; continue; }
            ErrorFixResult.Patch patch = new ErrorFixResult.Patch();
            String aiPath = rawPatch.optString("filePath", "").trim();
            if (aiPath.isEmpty()) aiPath = primaryPath == null ? "" : relativePath(projectRoot, new File(primaryPath));
            File target = resolvePatchTarget(projectRoot, contextFiles, aiPath);
            patch.filePath = target == null ? null : target.getAbsolutePath();
            patch.originalSnippet = rawPatch.optString("originalSnippet", "");
            patch.fixedSnippet = rawPatch.optString("fixedSnippet", "");
            totalPatchChars += (patch.originalSnippet == null ? 0 : patch.originalSnippet.length());
            totalPatchChars += (patch.fixedSnippet == null ? 0 : patch.fixedSnippet.length());

            String current = target == null ? null : (target.isFile() ? readUtf8(target) : null);
            boolean isNewFile = target != null && !target.exists();
            if (patch.filePath == null || patch.fixedSnippet == null || patch.fixedSnippet.isEmpty()) {
                patch.applicable = false;
            } else if (isNewFile) {
                patch.applicable = patch.originalSnippet == null || patch.originalSnippet.isEmpty();
            } else if (current == null) {
                patch.applicable = false;
            } else if (patch.originalSnippet == null || patch.originalSnippet.isEmpty()) {
                patch.applicable = true;
            } else {
                patch.applicable = countOccurrences(current, patch.originalSnippet) == 1;
            }
            if (!patch.applicable) allApplicable = false;
            result.patches.add(patch);
        }
        if (totalPatchChars > MAX_PATCH_CHARS || result.patches.isEmpty()) allApplicable = false;
        result.patchable = allApplicable;
        return result;
    }

    /** Applies every patch or restores all files if any commit fails. */
    public static boolean applyFix(ErrorFixResult result) {
        boolean applied = applyFixInternal(result);
        if (applied && result != null) clearCachedAnalysis(result.projectId);
        return applied;
    }

    public static String verifyApplied(ErrorFixResult result) {
        if (result == null || result.patches == null || result.patches.isEmpty()) return "Nothing to verify.";
        int checked = 0;
        for (ErrorFixResult.Patch patch : result.patches) {
            if (patch == null || TextUtils.isEmpty(patch.filePath)) return "A patched file path was missing.";
            String content = readUtf8(new File(patch.filePath));
            if (content == null) return "Could not read " + new File(patch.filePath).getName() + " after saving.";
            String fixed = patch.fixedSnippet == null ? "" : patch.fixedSnippet;
            String old = patch.originalSnippet == null ? "" : patch.originalSnippet;
            if (!fixed.isEmpty() && !content.contains(fixed)) return new File(patch.filePath).getName() + " does not contain the saved fix.";
            if (!old.isEmpty() && !old.equals(fixed) && !fixed.contains(old) && content.contains(old)) {
                return new File(patch.filePath).getName() + " still contains the replaced code.";
            }
            checked++;
        }
        return checked > 0 ? null : "Nothing to verify.";
    }

    private static boolean applyFixInternal(ErrorFixResult result) {
        if (result == null || !result.patchable || result.patches == null || result.patches.isEmpty()) return false;
        LinkedHashMap<File, List<ErrorFixResult.Patch>> byFile = new LinkedHashMap<>();
        final File projectRoot;
        try {
            if (TextUtils.isEmpty(result.projectRootPath)) return false;
            projectRoot = new File(result.projectRootPath).getCanonicalFile();
            if (!projectRoot.isDirectory()) return false;
        } catch (Exception e) { return false; }
        for (ErrorFixResult.Patch patch : result.patches) {
            if (patch == null || !patch.applicable || TextUtils.isEmpty(patch.filePath)) return false;
            try {
                File target = new File(patch.filePath).getCanonicalFile();
                if (!isSupportedTargetFile(projectRoot, target) || !isInside(target, projectRoot)
                        || !isAllowedWriteTarget(projectRoot, target)) return false;
                if (Files.isSymbolicLink(target.toPath())) return false;
                if (!target.exists() && (patch.originalSnippet != null && !patch.originalSnippet.isEmpty())) return false;
                List<ErrorFixResult.Patch> list = byFile.get(target);
                if (list == null) { list = new ArrayList<>(); byFile.put(target, list); }
                list.add(patch);
            } catch (Exception e) { return false; }
        }

        LinkedHashMap<File, String> before = new LinkedHashMap<>();
        LinkedHashMap<File, String> after = new LinkedHashMap<>();
        long total = 0;
        try {
            for (Map.Entry<File, List<ErrorFixResult.Patch>> entry : byFile.entrySet()) {
                File target = entry.getKey();
                if (target.exists() && (!target.isFile() || Files.isSymbolicLink(target.toPath()))) return false;
                File parent = target.getParentFile();
                if (parent == null || !isInside(parent.getCanonicalFile(), projectRoot)
                        || !isAllowedWriteTarget(projectRoot, target)) return false;
                String original = target.exists() ? readUtf8(target) : "";
                if (original == null) return false;
                before.put(target, original);
                String updated = original;
                for (ErrorFixResult.Patch patch : entry.getValue()) {
                    String old = patch.originalSnippet == null ? "" : patch.originalSnippet;
                    String replacement = patch.fixedSnippet == null ? "" : patch.fixedSnippet;
                    if (old.isEmpty()) {
                        if (!updated.isEmpty() && !updated.endsWith("\n") && !replacement.startsWith("\n")) updated += "\n";
                        if (target.exists() || !updated.isEmpty()) updated += replacement;
                        else updated = replacement;
                    } else {
                        if (countOccurrences(updated, old) != 1) return false;
                        updated = updated.replace(old, replacement);
                    }
                }
                total += updated.length();
                if (total > MAX_PATCH_CHARS) return false;
                after.put(target, updated);
            }
        } catch (Exception e) { return false; }

        LinkedHashMap<File, File> temps = new LinkedHashMap<>();
        LinkedHashMap<File, File> backups = new LinkedHashMap<>();
        List<File> committed = new ArrayList<>();
        try {
            for (Map.Entry<File, String> entry : after.entrySet()) {
                File target = entry.getKey();
                File parent = target.getParentFile();
                if (!parent.exists() && !parent.mkdirs() && !parent.isDirectory()) throw new IllegalStateException("Cannot create target folder");
                File temp = new File(parent, target.getName() + ".autofix.tmp");
                File backup = new File(parent, target.getName() + ".autofix.bak");
                if (temp.exists() && !temp.delete()) throw new IllegalStateException("Cannot clear temporary file");
                if (backup.exists() && !backup.delete()) throw new IllegalStateException("Cannot clear previous backup");
                try (FileOutputStream stream = new FileOutputStream(temp)) {
                    stream.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                    stream.flush();
                    stream.getFD().sync();
                }
                temps.put(target, temp);
                if (target.exists()) backups.put(target, backup);
            }
            for (File target : after.keySet()) {
                File backup = backups.get(target);
                if (backup != null) move(target, backup, false);
                try {
                    move(temps.get(target), target, false);
                    committed.add(target);
                } catch (Exception installError) {
                    if (backup != null && backup.exists()) move(backup, target, false);
                    throw installError;
                }
            }
            for (File backup : backups.values()) if (backup.exists()) backup.delete();
            return true;
        } catch (Exception e) {
            Collections.reverse(committed);
            for (File target : committed) {
                try { if (target.exists() && !target.delete()) continue; } catch (Exception ignored) { }
                File backup = backups.get(target);
                try { if (backup != null && backup.exists()) move(backup, target, false); } catch (Exception ignored) { }
            }
            // Also restore a target moved to backup immediately before an install failure.
            for (Map.Entry<File, File> entry : backups.entrySet()) {
                if (!entry.getKey().exists() && entry.getValue().exists()) {
                    try { move(entry.getValue(), entry.getKey(), false); } catch (Exception ignored) { }
                }
            }
            for (File temp : temps.values()) if (temp.exists()) temp.delete();
            return false;
        } finally {
            for (File temp : temps.values()) if (temp.exists()) temp.delete();
            // Successful commits remove backups; after a rollback, any leftover backup is kept
            // rather than deleting the only surviving copy of a source file.
        }
    }

    public static String javaNameFromFilePath(String filePath) {
        if (filePath == null) return null;
        String fileName = filePath.substring(Math.max(filePath.lastIndexOf('/'), filePath.lastIndexOf('\\')) + 1);
        return fileName.endsWith(".java") ? fileName.substring(0, fileName.length() - 5) : fileName;
    }

    private static String buildViewContext(String scId, String javaName) {
        if (TextUtils.isEmpty(scId) || TextUtils.isEmpty(javaName) || !javaName.endsWith("Activity")) return "";
        try {
            ProjectFileBean projectFile = jC.b(scId).a(javaName);
            if (projectFile == null) return "";
            ArrayList<ViewBean> views = jC.a(scId).d(projectFile.getXmlName());
            if (views == null) return "";
            StringBuilder sb = new StringBuilder();
            for (ViewBean view : views) {
                if (view.id == null || view.id.isEmpty()) continue;
                sb.append(view.id).append(": ").append(ViewBean.getViewTypeName(view.type)).append('\n');
            }
            return sb.toString();
        } catch (Exception ignored) { return ""; }
    }

    private static ErrorFixResult createMissingVariableResult(String scId, String log, GeneratedSource source) {
        if (TextUtils.isEmpty(scId) || log == null || source == null || source.lineNumber <= 0) return null;
        Matcher errorMatcher = UNRESOLVED_VARIABLE_PATTERN.matcher(log);
        if (!errorMatcher.find()) return null;

        String variableName = errorMatcher.group(1);
        if (!isSafeVariableName(variableName)) return null;
        String javaName = javaNameFromFilePath(source.file.getName());
        if (TextUtils.isEmpty(javaName) || !javaName.endsWith("Activity")) return null;

        String[] lines;
        String sourceText = readUtf8(source.file);
        if (sourceText == null) return null;
        lines = sourceText.split("\\r?\\n", -1);
        int lineIndex = source.lineNumber - 1;
        if (lineIndex < 0 || lineIndex >= lines.length) return null;

        Pattern assignmentPattern = Pattern.compile("\\b" + Pattern.quote(variableName)
                + "\\s*=\\s*\\(\\s*(int|double|float|boolean|String|Map)\\s*\\)");
        String castType = null;
        int start = Math.max(0, lineIndex - 2);
        int end = Math.min(lines.length, lineIndex + 3);
        for (int i = start; i < end && castType == null; i++) {
            Matcher assignment = assignmentPattern.matcher(lines[i]);
            if (assignment.find()) castType = assignment.group(1);
        }
        if (castType == null) return null;

        int variableType;
        switch (castType.toLowerCase(Locale.ROOT)) {
            case "int":
                variableType = ExtraMenuBean.VARIABLE_TYPE_INT_NUM;
                break;
            case "double":
                variableType = ExtraMenuBean.VARIABLE_TYPE_NUMBER;
                break;
            case "float":
                variableType = ExtraMenuBean.VARIABLE_TYPE_FLOAT;
                break;
            case "boolean":
                variableType = ExtraMenuBean.VARIABLE_TYPE_BOOLEAN;
                break;
            case "string":
                variableType = ExtraMenuBean.VARIABLE_TYPE_STRING;
                break;
            case "map":
                variableType = ExtraMenuBean.VARIABLE_TYPE_MAP;
                break;
            default:
                return null;
        }

        try {
            if (jC.b(scId).a(javaName) == null) return null;
            ArrayList<Pair<Integer, String>> variables = jC.a(scId).k(javaName);
            if (variables != null) {
                for (Pair<Integer, String> variable : variables) {
                    if (variable != null && variableName.equals(variable.second)) return null;
                }
            }
            for (int extraType : new int[]{ExtraMenuBean.VARIABLE_TYPE_FLOAT, ExtraMenuBean.VARIABLE_TYPE_INT_NUM}) {
                ArrayList<String> extraVariables = jC.a(scId).e(javaName, extraType);
                if (extraVariables != null && extraVariables.contains(variableName)) return null;
            }
        } catch (Exception ignored) {
            return null;
        }

        ErrorFixResult result = new ErrorFixResult();
        result.projectId = scId;
        result.filePath = source.file.getAbsolutePath();
        result.createVariableJavaName = javaName;
        result.createVariableName = variableName;
        result.createVariableType = variableType;
        result.summary = "Missing Sketchware variable detected: " + variableName;
        String typeLabel = variableType == ExtraMenuBean.VARIABLE_TYPE_NUMBER ? "Number"
                : variableType == ExtraMenuBean.VARIABLE_TYPE_FLOAT ? "Float"
                : variableType == ExtraMenuBean.VARIABLE_TYPE_BOOLEAN ? "Boolean"
                : variableType == ExtraMenuBean.VARIABLE_TYPE_STRING ? "String" : "Map";
        result.explanation = "The compiler reports that '" + variableName + "' is not declared in generated "
                + javaName + ".java. The failing source line explicitly casts its initial value to "
                + castType + ", and no variable with this name is registered for this Activity. "
                + "Create a " + typeLabel + " variable named '" + variableName + "' in " + javaName
                + " using Sketchware's project variable registry, then rebuild. No generated Java file or unrelated Activity will be edited.";
        return result;
    }

    private static boolean isSafeVariableName(String name) {
        if (name == null || !name.matches("[A-Za-z_$][A-Za-z0-9_$]{0,63}")) return false;
        String[] keywords = {"abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
                "class", "const", "continue", "default", "do", "double", "else", "enum", "extends",
                "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof",
                "int", "interface", "long", "native", "new", "package", "private", "protected", "public",
                "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw",
                "throws", "transient", "try", "void", "volatile", "while", "true", "false", "null"};
        for (String keyword : keywords) if (keyword.equals(name)) return false;
        return true;
    }

    private static final class GeneratedSource {
        final File file;
        final int lineNumber;
        GeneratedSource(File file, int lineNumber) {
            this.file = file;
            this.lineNumber = lineNumber;
        }
    }

    private static GeneratedSource findGeneratedSource(String log) {
        if (log == null) return null;
        Matcher matcher = FILE_LINE_PATTERN.matcher(log);
        while (matcher.find()) {
            String token = matcher.group(1);
            if (!token.toLowerCase(Locale.ROOT).endsWith(".java")) continue;
            try {
                File candidate = new File(token);
                if (!candidate.isAbsolute() || !candidate.isFile() || candidate.length() > 512 * 1024) continue;
                int line = 0;
                String lineValue = matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
                if (!TextUtils.isEmpty(lineValue)) line = Integer.parseInt(lineValue);
                return new GeneratedSource(candidate.getCanonicalFile(), line);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static String readSourceExcerpt(File file, int targetLine, int radius) {
        String content = readUtf8(file);
        if (content == null) return "[The generated source file could not be read.]\n";
        String[] lines = content.split("\\r?\\n", -1);
        int start = targetLine > 0 ? Math.max(0, targetLine - radius - 1) : 0;
        int end = targetLine > 0 ? Math.min(lines.length, targetLine + radius) : Math.min(lines.length, 120);
        StringBuilder excerpt = new StringBuilder();
        for (int i = start; i < end; i++) {
            excerpt.append(i + 1).append(": ").append(lines[i]).append('\n');
        }
        return excerpt.toString();
    }

    private static List<File> collectProjectFiles(File root) {
        ArrayList<File> files = new ArrayList<>();
        if (root == null || !root.isDirectory()) return files;
        for (String relative : ALLOWED_DIRS) collectRecursively(new File(root, relative), root, files, 500);
        String[] topLevel = {"custom_manifest.xml", "proguard-rules.pro", "build_config", "project_config"};
        for (String relative : topLevel) {
            File file = new File(root, relative);
            if (file.isFile() && isSupportedTargetFile(root, file)) files.add(file);
        }
        files.sort(Comparator.comparing(File::getAbsolutePath));
        return files;
    }

    private static void collectRecursively(File dir, File root, List<File> out, int maxFiles) {
        if (dir == null || !dir.isDirectory() || Files.isSymbolicLink(dir.toPath()) || out.size() >= maxFiles) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        Arrays.sort(children, Comparator.comparing(File::getName));
        for (File child : children) {
            if (out.size() >= maxFiles) return;
            try {
                if (!isInside(child.getCanonicalFile(), root.getCanonicalFile()) || Files.isSymbolicLink(child.toPath())) continue;
                if (child.isDirectory()) collectRecursively(child, root, out, maxFiles);
                else if (child.isFile() && hasAllowedExtension(child.getName()) && child.length() <= 512 * 1024) out.add(child);
            } catch (Exception ignored) { }
        }
    }

    private static LinkedHashMap<String, File> chooseContextFiles(File root, List<File> files, String log, String primary) {
        LinkedHashMap<String, File> result = new LinkedHashMap<>();
        ArrayList<File> ordered = new ArrayList<>();
        if (primary != null) {
            File file = new File(primary);
            for (File candidate : files) if (sameFile(candidate, file)) { ordered.add(candidate); break; }
        }
        String lowerLog = log == null ? "" : log.toLowerCase(Locale.ROOT);
        for (File file : files) {
            if (ordered.contains(file)) continue;
            String relative = relativePath(root, file);
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (lowerLog.contains(name) || lowerLog.contains(relative.toLowerCase(Locale.ROOT))) ordered.add(file);
        }
        for (File file : files) {
            if (ordered.contains(file)) continue;
            String relative = relativePath(root, file).toLowerCase(Locale.ROOT);
            if (relative.contains("/java/") || relative.contains("custom_java/") || relative.contains("/layout/") || relative.contains("/values/") || relative.contains("custom_manifest")) ordered.add(file);
        }
        for (File file : files) {
            if (ordered.size() >= MAX_CONTEXT_FILES) break;
            if (!ordered.contains(file)) ordered.add(file);
        }
        int count = 0;
        for (File file : ordered) {
            if (count >= MAX_CONTEXT_FILES) break;
            String rel = relativePath(root, file);
            if (!rel.isEmpty()) { result.put(rel, file); count++; }
        }
        return result;
    }

    private static String resolvePrimaryPath(File root, List<File> files, String log) {
        if (log == null) return null;
        Matcher matcher = FILE_LINE_PATTERN.matcher(log);
        while (matcher.find()) {
            String token = matcher.group(1);
            try {
                File candidate = new File(token);
                if (!candidate.isAbsolute()) candidate = new File(root, token);
                if (candidate.isFile() && isInside(candidate.getCanonicalFile(), root.getCanonicalFile())) return candidate.getCanonicalPath();
                String generatedMatch = resolveGeneratedJavaPath(root, files, token);
                if (generatedMatch != null) return generatedMatch;
                String basename = new File(token.replace('\\', '/')).getName();
                ArrayList<File> matches = new ArrayList<>();
                for (File file : files) if (file.getName().equalsIgnoreCase(basename)) matches.add(file);
                if (matches.size() == 1) return matches.get(0).getCanonicalPath();
                String normalized = token.replace('\\', '/').toLowerCase(Locale.ROOT);
                for (File file : matches) {
                    String rel = relativePath(root, file).toLowerCase(Locale.ROOT);
                    if (normalized.endsWith(rel)) return file.getCanonicalPath();
                }
            } catch (Exception ignored) { }
        }
        return null;
    }

    private static File resolvePatchTarget(File root, Map<String, File> knownFiles, String aiPath) {
        if (TextUtils.isEmpty(aiPath) || aiPath.startsWith("/") || aiPath.contains("\\")
                || aiPath.contains(":") || aiPath.contains("..")) return null;
        String normalized = aiPath.replaceFirst("^\\./", "");
        File known = knownFiles.get(normalized);
        if (known == null) return null;
        try {
            File canonical = known.getCanonicalFile();
            if (!isInside(canonical, root.getCanonicalFile()) || !canonical.isFile()
                    || !hasAllowedExtension(canonical.getName())) return null;
            return canonical;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String resolveGeneratedJavaPath(File root, List<File> files, String token) {
        if (root == null || files == null || token == null) return null;
        String normalized = token.replace('\\', '/');
        String marker = "/app/src/main/java/";
        int markerIndex = normalized.toLowerCase(Locale.ROOT).lastIndexOf(marker);
        if (markerIndex < 0) return null;
        String generatedRelative = normalized.substring(markerIndex + marker.length());
        int slash = generatedRelative.lastIndexOf('/');
        if (slash < 0) return null;
        String expectedPackage = generatedRelative.substring(0, slash).replace('/', '.');
        String expectedName = generatedRelative.substring(slash + 1);
        Pattern packagePattern = Pattern.compile("(?m)^\\s*package\\s+([A-Za-z_$][A-Za-z0-9_$.]*)\\s*;");
        ArrayList<File> matches = new ArrayList<>();
        for (File file : files) {
            String relative = relativePath(root, file).replace('\\', '/');
            if (!(relative.startsWith("files/java/") || relative.startsWith("custom_java/")
                    || relative.startsWith("java/"))) continue;
            if (!file.getName().equals(expectedName)) continue;
            String source = readUtf8(file);
            if (source == null) continue;
            Matcher packageMatcher = packagePattern.matcher(source);
            if (packageMatcher.find() && expectedPackage.equals(packageMatcher.group(1))) {
                matches.add(file);
            }
        }
        return matches.size() == 1 ? matches.get(0).getAbsolutePath() : null;
    }

    private static boolean containsUnmappedCompilerJavaPath(String log) {
        if (log == null) return false;
        Matcher matcher = FILE_LINE_PATTERN.matcher(log);
        while (matcher.find()) {
            String token = matcher.group(1).replace('\\', '/').toLowerCase(Locale.ROOT);
            if (token.contains("/app/src/main/java/") && token.endsWith(".java")) {
                String name = token.substring(token.lastIndexOf('/') + 1);
                if (!"R.java".equals(name) && !"BuildConfig.java".equals(name) && !"Manifest.java".equals(name)) return true;
            }
        }
        return false;
    }

    private static boolean isAllowedWriteTarget(File root, File target) {
        if (root == null || target == null) return false;
        if (isAllowedWriteDirectory(root, target.getParentFile())) return true;
        try {
            String relative = relativePath(root, target).replace('\\', '/');
            return relative.indexOf('/') < 0 && ("custom_manifest.xml".equals(relative)
                    || "proguard-rules.pro".equals(relative) || "build_config".equals(relative)
                    || "project_config".equals(relative));
        } catch (Exception ignored) { return false; }
    }

    private static boolean isAllowedWriteDirectory(File root, File parent) {
        if (root == null || parent == null) return false;
        try {
            String rel = relativePath(root, parent).replace('\\', '/');
            for (String allowed : ALLOWED_DIRS) if (rel.equals(allowed) || rel.startsWith(allowed + "/")) return true;
            return false;
        } catch (Exception ignored) { return false; }
    }


    private static boolean isSupportedTargetFile(File root, File target) {
        if (target == null) return false;
        if (hasAllowedExtension(target.getName())) return true;
        try {
            String relative = relativePath(root, target).replace('\\', '/');
            return relative.indexOf('/') < 0 && ("build_config".equals(relative) || "project_config".equals(relative));
        } catch (Exception ignored) { return false; }
    }

    private static boolean hasAllowedExtension(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : ALLOWED_EXTENSIONS) if (lower.endsWith(extension)) return true;
        return false;
    }

    private static String relativePath(File root, File file) {
        try {
            String rel = root.getCanonicalFile().toPath().relativize(file.getCanonicalFile().toPath()).toString();
            return rel.replace(File.separatorChar, '/');
        } catch (Exception ignored) { return ""; }
    }

    private static boolean isInside(File child, File parent) {
        try {
            String root = parent.getCanonicalPath();
            String path = child.getCanonicalPath();
            return path.equals(root) || path.startsWith(root + File.separator);
        } catch (Exception ignored) { return false; }
    }

    private static boolean sameFile(File left, File right) {
        try { return left.getCanonicalFile().equals(right.getCanonicalFile()); } catch (Exception ignored) { return false; }
    }

    private static String readUtf8(File file) {
        if (file == null || !file.isFile() || file.length() > 1024 * 1024) return null;
        try { return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8); }
        catch (Exception ignored) { return null; }
    }

    private static void move(File source, File target, boolean replace) throws Exception {
        if (replace) Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        else {
            try { Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException ignored) { Files.move(source.toPath(), target.toPath()); }
        }
    }

    private static int countOccurrences(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty()) return 0;
        int count = 0, index = 0;
        while ((index = haystack.indexOf(needle, index)) != -1) { count++; index += needle.length(); }
        return count;
    }

    private static String extractJsonObject(String text) {
        return AiJsonRepair.extractObject(text);
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return TextUtils.isEmpty(message) ? e.getClass().getSimpleName() : message;
    }
}
