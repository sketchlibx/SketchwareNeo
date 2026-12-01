package neo.sketchware.ai;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import java.io.StringReader;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashSet;

public final class AiProjectGenerator {
    private static final int MAX_SCREENS = 6;
    private static final int MAX_LAYOUT_CHARS = 32000;
    private static final int MAX_CODE_CHARS = 9000;

    private static final String PLAN_SYSTEM =
            "Plan a native Sketchware Neo Android Java/XML MVP. Return only JSON: " +
            "{\"appName\":\"title\",\"summary\":\"short summary\",\"requirements\":[\"explicit requirement\"]," +
            "\"screens\":[{\"name\":\"home\",\"title\":\"Home\",\"purpose\":\"screen purpose\"}]}. " +
            "Follow the user's requested app type exactly. Never invent login, signup, credentials, database, payments, accounts or unrelated screens unless explicitly requested. " +
            "Only include requirements stated or necessarily implied by the requested feature; do not fill a generic template. " +
            "Use only named/supplied APIs; do not guess SDK versions, methods, endpoints, credentials or dependencies. " +
            "Never request/store Google or OAuth passwords; use only the configured identity SDK flow. " +
            "Avoid duplicate requirements, repeated conclusions and validation boilerplate. " +
            "Create 1-" + MAX_SCREENS + " screens; launch screen first; lowercase_underscore names. Preserve the exact requested app category and user goal. Plan only; no XML/Java. " +
            "Return syntactically valid JSON only: escape quotes/backslashes and do not place raw line breaks inside JSON strings.";

    private static final String SCREEN_SYSTEM =
            "Generate one native Sketchware Neo Activity screen. Return only JSON keys: name,title,layoutXml,onCreateCode,helperMethods,components,events. " +
            " Optional keys components and events let you use Sketchware components and events instead of only onCreate: components is an array of {type,id,param}, with type one of Intent, SharedPreferences, Calendar, Vibrator, Timer, Dialog, MediaPlayer, SoundPool, ObjectAnimator, RequestNetwork, TextToSpeech, ProgressDialog, DatePickerDialog, TimePickerDialog, Notification, Camera, FilePicker and an id that starts with a lower-case letter; events is an array of {targetType,targetId,eventName,code}, with targetType view, component or activity (for example component timer1 onTimer, view button1 onLongClick, activity onBackPressed) and code holding only the statements inside that event. Never put onCreate logic into events. helperMethods may also be private methods returning void, boolean, int, double or String with String, int, double, boolean or char parameters; they become More Blocks. " +
            "Use well-formed Android XML with xmlns:android, match_parent size and unique IDs; no SWB JSON. Root must be LinearLayout, FrameLayout, RelativeLayout or ScrollView. " +
            "Use parser-supported standard Android widgets only. No Compose, fragments, data binding, custom classes, undeclared resources or dependencies. " +
            "onCreateCode: Java statements after setContentView only; no imports, wrapper, method signature or setContentView call. " +
            "helperMethods: complete method declarations only, preferably small private void methods with String, int, double or boolean parameters and simple fields so the logic can be shown as Logic Editor blocks. Use only declared view IDs and Android/Java types already available to Sketchware Neo. " +
            "Do not use fully qualified class names; add each required import once in the project integration layer. Never invent SDK methods or credentials. " +
            "Do not add authentication, accounts, database or security screens unless the user explicitly asks for them. " +
            "Use real listeners/callbacks; never collect OAuth provider passwords or fake auth/database success. " +
            "Output only the requested JSON; no repeated brief, checklist or conclusion. " +
            "JSON must be syntactically valid: escape every quote and backslash inside strings, never include literal line breaks inside a string, and close all objects and arrays. " +
            "The layoutXml value must be a complete, well-formed XML document encoded as a JSON string. " +
            "Limits: XML " + MAX_LAYOUT_CHARS + " chars; each Java field " + MAX_CODE_CHARS + " chars.";

    private AiProjectGenerator() { }

    public static boolean isBasicCalculatorRequest(String brief) {
        if (TextUtils.isEmpty(brief)) return false;
        String value = brief.toLowerCase(Locale.ROOT);
        if (!value.contains("calculator")) return false;
        String[] excluded = {"scientific", "graphing", "bmi", "mortgage", "loan", "emi", "currency",
                "unit converter", "conversion calculator", "tip calculator", "tax calculator",
                "age calculator", "interest calculator", "programmer calculator", "history", "memory buttons",
                "parentheses", "brackets", "percentage", "widget", "voice input", "currency history"};
        for (String word : excluded) if (value.contains(word)) return false;
        return true;
    }

    private static JSONObject createBasicCalculatorSpecification() throws Exception {
        JSONObject specification = new JSONObject();
        specification.put("appName", "Calculator");
        specification.put("summary", "A native four-operation calculator with decimal input, clear, delete and arithmetic precedence.");
        JSONArray requirements = new JSONArray();
        requirements.put("Perform addition, subtraction, multiplication and division.");
        requirements.put("Support decimal numbers, clear and delete actions.");
        requirements.put("Apply multiplication and division before addition and subtraction.");
        requirements.put("Show a clear error for invalid expressions and division by zero.");
        specification.put("requirements", requirements);
        JSONArray screens = new JSONArray();
        JSONObject screen = new JSONObject();
        screen.put("name", "calculator");
        screen.put("title", "Calculator");
        screen.put("purpose", "Display and evaluate basic arithmetic expressions.");
        screen.put("layoutXml", calculatorLayoutXml());
        screen.put("onCreateCode", calculatorOnCreateCode());
        screen.put("helperMethods", calculatorHelperMethods());
        screens.put(screen);
        specification.put("screens", screens);
        return specification;
    }

    private static String calculatorLayoutXml() {
        StringBuilder xml = new StringBuilder();
        xml.append("<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\" ")
                .append("android:layout_width=\"match_parent\" android:layout_height=\"match_parent\" ")
                .append("android:orientation=\"vertical\" android:padding=\"12dp\">");
        xml.append("<TextView android:id=\"@+id/calculator_display\" android:layout_width=\"match_parent\" ")
                .append("android:layout_height=\"0dp\" android:layout_weight=\"1\" android:gravity=\"end|center_vertical\" ")
                .append("android:minHeight=\"120dp\" android:padding=\"20dp\" android:text=\"0\" android:textSize=\"36sp\" ")
                .append("android:textIsSelectable=\"true\" />");
        appendCalculatorRow(xml, new String[][]{
                {"key_clear", "AC"}, {"key_delete", "DEL"}, {"key_divide", "÷"}, {"key_multiply", "×"}
        });
        appendCalculatorRow(xml, new String[][]{
                {"key_7", "7"}, {"key_8", "8"}, {"key_9", "9"}, {"key_subtract", "−"}
        });
        appendCalculatorRow(xml, new String[][]{
                {"key_4", "4"}, {"key_5", "5"}, {"key_6", "6"}, {"key_add", "+"}
        });
        appendCalculatorRow(xml, new String[][]{
                {"key_1", "1"}, {"key_2", "2"}, {"key_3", "3"}, {"key_equals", "="}
        });
        appendCalculatorRow(xml, new String[][]{
                {"key_0", "0"}, {"key_decimal", "."}
        });
        xml.append("</LinearLayout>");
        return xml.toString();
    }

    private static void appendCalculatorRow(StringBuilder xml, String[][] keys) {
        xml.append("<LinearLayout android:layout_width=\"match_parent\" android:layout_height=\"wrap_content\" ")
                .append("android:orientation=\"horizontal\" android:gravity=\"center\">");
        for (String[] key : keys) {
            xml.append("<Button android:id=\"@+id/").append(key[0]).append("\" ")
                    .append("android:layout_width=\"0dp\" android:layout_height=\"64dp\" android:layout_weight=\"1\" ")
                    .append("android:layout_margin=\"4dp\" android:text=\"").append(key[1]).append("\" ")
                    .append("android:textSize=\"20sp\" android:textAllCaps=\"false\" />");
        }
        xml.append("</LinearLayout>");
    }

    private static String calculatorOnCreateCode() {
        return "TextView calculatorDisplay = findViewById(R.id.calculator_display);\n" +
                "StringBuilder calculatorExpression = new StringBuilder();\n" +
                "boolean[] calculatorResultShown = new boolean[]{false};\n" +
                "int[] calculatorKeyIds = new int[]{R.id.key_7, R.id.key_8, R.id.key_9, R.id.key_subtract, R.id.key_4, R.id.key_5, R.id.key_6, R.id.key_add, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_0, R.id.key_decimal, R.id.key_divide, R.id.key_multiply};\n" +
                "String[] calculatorKeyValues = new String[]{\"7\", \"8\", \"9\", \"-\", \"4\", \"5\", \"6\", \"+\", \"1\", \"2\", \"3\", \"0\", \".\", \"/\", \"*\"};\n" +
                "for (int i = 0; i < calculatorKeyIds.length; i++) {\n" +
                "    final String keyValue = calculatorKeyValues[i];\n" +
                "    findViewById(calculatorKeyIds[i]).setOnClickListener(view -> {\n" +
                "        boolean numeric = keyValue.length() == 1 && (Character.isDigit(keyValue.charAt(0)) || keyValue.charAt(0) == '.');\n" +
                "        if (calculatorResultShown[0] && numeric) calculatorExpression.setLength(0);\n" +
                "        calculatorResultShown[0] = false;\n" +
                "        if (isCalculatorOperator(keyValue) && calculatorExpression.length() == 0 && !\"-\".equals(keyValue)) return;\n" +
                "        if (isCalculatorOperator(keyValue) && calculatorExpression.length() > 0) {\n" +
                "            char last = calculatorExpression.charAt(calculatorExpression.length() - 1);\n" +
                "            if (\"-\".equals(keyValue) && (last == '*' || last == '/')) calculatorExpression.append('-');\n" +
                "            else if (isCalculatorOperator(String.valueOf(last))) calculatorExpression.setCharAt(calculatorExpression.length() - 1, keyValue.charAt(0));\n" +
                "            else calculatorExpression.append(keyValue);\n" +
                "        } else {\n" +
                "            calculatorExpression.append(keyValue);\n" +
                "        }\n" +
                "        calculatorDisplay.setText(calculatorExpression.length() == 0 ? \"0\" : calculatorExpression.toString());\n" +
                "    });\n" +
                "}\n" +
                "findViewById(R.id.key_clear).setOnClickListener(view -> { calculatorExpression.setLength(0); calculatorResultShown[0] = false; calculatorDisplay.setText(\"0\"); });\n" +
                "findViewById(R.id.key_delete).setOnClickListener(view -> { if (calculatorExpression.length() > 0) calculatorExpression.deleteCharAt(calculatorExpression.length() - 1); calculatorResultShown[0] = false; calculatorDisplay.setText(calculatorExpression.length() == 0 ? \"0\" : calculatorExpression.toString()); });\n" +
                "findViewById(R.id.key_equals).setOnClickListener(view -> {\n" +
                "    try {\n" +
                "        double value = evaluateCalculatorExpression(calculatorExpression.toString());\n" +
                "        String formatted = formatCalculatorResult(value);\n" +
                "        calculatorExpression.setLength(0);\n" +
                "        calculatorExpression.append(formatted);\n" +
                "        calculatorDisplay.setText(formatted);\n" +
                "        calculatorResultShown[0] = true;\n" +
                "    } catch (RuntimeException error) {\n" +
                "        calculatorDisplay.setText(\"Error\");\n" +
                "        calculatorExpression.setLength(0);\n" +
                "        calculatorResultShown[0] = true;\n" +
                "    }\n" +
                "});";
    }

    private static String calculatorHelperMethods() {
        return "private boolean isCalculatorOperator(String value) {\n" +
                "    return value != null && value.length() == 1 && \"+-*/\".indexOf(value.charAt(0)) >= 0;\n" +
                "}\n\n" +
                "private int calculatorPrecedence(char operator) {\n" +
                "    return operator == '*' || operator == '/' ? 2 : 1;\n" +
                "}\n\n" +
                "private void applyCalculatorOperator(ArrayDeque<Double> numbers, char operator) {\n" +
                "    if (numbers.size() < 2) throw new IllegalArgumentException(\"Incomplete expression\");\n" +
                "    double right = numbers.pop();\n" +
                "    double left = numbers.pop();\n" +
                "    double result;\n" +
                "    if (operator == '+') result = left + right;\n" +
                "    else if (operator == '-') result = left - right;\n" +
                "    else if (operator == '*') result = left * right;\n" +
                "    else { if (right == 0d) throw new ArithmeticException(\"Division by zero\"); result = left / right; }\n" +
                "    if (Double.isNaN(result) || Double.isInfinite(result)) throw new ArithmeticException(\"Invalid result\");\n" +
                "    numbers.push(result);\n" +
                "}\n\n" +
                "private double evaluateCalculatorExpression(String expression) {\n" +
                "    if (expression == null || expression.trim().isEmpty()) throw new IllegalArgumentException(\"Empty expression\");\n" +
                "    ArrayDeque<Double> numbers = new ArrayDeque<>();\n" +
                "    ArrayDeque<Character> operators = new ArrayDeque<>();\n" +
                "    int index = 0;\n" +
                "    boolean expectingNumber = true;\n" +
                "    while (index < expression.length()) {\n" +
                "        char current = expression.charAt(index);\n" +
                "        if (Character.isWhitespace(current)) { index++; continue; }\n" +
                "        if (Character.isDigit(current) || current == '.' || (current == '-' && expectingNumber)) {\n" +
                "            int start = index;\n" +
                "            if (current == '-') index++;\n" +
                "            boolean decimalSeen = false;\n" +
                "            boolean digitSeen = false;\n" +
                "            while (index < expression.length()) {\n" +
                "                char numberChar = expression.charAt(index);\n" +
                "                if (Character.isDigit(numberChar)) { digitSeen = true; index++; }\n" +
                "                else if (numberChar == '.' && !decimalSeen) { decimalSeen = true; index++; }\n" +
                "                else break;\n" +
                "            }\n" +
                "            if (!digitSeen) throw new IllegalArgumentException(\"Invalid number\");\n" +
                "            numbers.push(Double.parseDouble(expression.substring(start, index)));\n" +
                "            expectingNumber = false;\n" +
                "            continue;\n" +
                "        }\n" +
                "        if (\"+-*/\".indexOf(current) >= 0) {\n" +
                "            if (expectingNumber) throw new IllegalArgumentException(\"Missing number\");\n" +
                "            while (!operators.isEmpty() && calculatorPrecedence(operators.peek()) >= calculatorPrecedence(current)) applyCalculatorOperator(numbers, operators.pop());\n" +
                "            operators.push(current);\n" +
                "            expectingNumber = true;\n" +
                "            index++;\n" +
                "            continue;\n" +
                "        }\n" +
                "        throw new IllegalArgumentException(\"Unsupported character\");\n" +
                "    }\n" +
                "    if (expectingNumber) throw new IllegalArgumentException(\"Incomplete expression\");\n" +
                "    while (!operators.isEmpty()) applyCalculatorOperator(numbers, operators.pop());\n" +
                "    if (numbers.size() != 1) throw new IllegalArgumentException(\"Invalid expression\");\n" +
                "    return numbers.pop();\n" +
                "}\n\n" +
                "private String formatCalculatorResult(double value) {\n" +
                "    if (Double.isNaN(value) || Double.isInfinite(value)) throw new ArithmeticException(\"Invalid result\");\n" +
                "    DecimalFormat formatter = new DecimalFormat(\"0.##########\", DecimalFormatSymbols.getInstance(Locale.US));\n" +
                "    return formatter.format(value);\n" +
                "}";
    }

    public static void generate(Context context, String brief, AiResponseCallback callback) {
        generate(context, context == null ? null : AiManager.getActiveConfig(context), brief, callback);
    }

    public static void generate(Context context, AiModelConfig config, String brief, AiResponseCallback callback) {
        if (callback == null) return;
        if (context == null || TextUtils.isEmpty(brief) || brief.trim().isEmpty()) {
            callback.onFailure("Describe the app you want to create first.");
            return;
        }
        if (brief.length() > 24000) {
            callback.onFailure("Use 24,000 characters or fewer for the project brief.");
            return;
        }
        if (config == null) {
            callback.onFailure("Choose and test an AI agent before generating a project.");
            return;
        }
        if (isBasicCalculatorRequest(brief)) {
            try {
                callback.onSuccess(createBasicCalculatorSpecification().toString());
            } catch (Exception exception) {
                callback.onFailure("Could not prepare the native calculator project: " + safeMessage(exception));
            }
            return;
        }
        Context appContext = context.getApplicationContext();
        GenerationSession session = new GenerationSession(appContext != null ? appContext : context,
                config, brief.trim(), callback);
        session.plan();
    }

    public static void generateActivity(Context context, AiModelConfig config, String brief,
                                        String currentActivity, AiResponseCallback callback) {
        if (callback == null) return;
        if (context == null || TextUtils.isEmpty(brief) || brief.trim().isEmpty()) {
            callback.onFailure("Describe the Activity you want to add first.");
            return;
        }
        if (config == null) {
            callback.onFailure("Choose an AI agent before generating an Activity.");
            return;
        }
        if (isBasicCalculatorRequest(brief)) {
            try {
                callback.onSuccess(createBasicCalculatorSpecification().toString());
            } catch (Exception exception) {
                callback.onFailure("Could not prepare the calculator Activity: " + safeMessage(exception));
            }
            return;
        }
        AiProvider provider = AiProviderRegistry.get(config.providerId);
        boolean local = provider != null && provider.requiresLocalModelSelection();
        int maxBrief = local ? Math.max(256, AiPromptOptimizer.maxLocalUserChars(AiManager.Feature.PROJECT_SCREEN) - 560) : 8000;
        if (brief.trim().length() > maxBrief) {
            callback.onFailure("The Activity brief is too large for the selected model. Keep it under " + maxBrief + " characters or select a model with a larger context.");
            return;
        }
        String activityName = TextUtils.isEmpty(currentActivity) ? "the current Activity" : currentActivity.trim();
        if (activityName.length() > 100) activityName = activityName.substring(0, 100);
        String userPrompt = "CURRENT PROJECT: Add one new Activity to the existing Sketchware Neo project. Do not create a project, modify the current Activity, or change the launcher.\n" +
                "CURRENT EDITOR ACTIVITY: " + activityName + "\n" +
                "USER REQUEST (authoritative):\n" + brief.trim() + "\n\n" +
                "Return exactly one JSON object with name,title,layoutXml,onCreateCode,helperMethods and optionally components and events. " +
                " Optional keys components and events let you use Sketchware components and events instead of only onCreate: components is an array of {type,id,param}, with type one of Intent, SharedPreferences, Calendar, Vibrator, Timer, Dialog, MediaPlayer, SoundPool, ObjectAnimator, RequestNetwork, TextToSpeech, ProgressDialog, DatePickerDialog, TimePickerDialog, Notification, Camera, FilePicker and an id that starts with a lower-case letter; events is an array of {targetType,targetId,eventName,code}, with targetType view, component or activity (for example component timer1 onTimer, view button1 onLongClick, activity onBackPressed) and code holding only the statements inside that event. Never put onCreate logic into events. helperMethods may also be private methods returning void, boolean, int, double or String with String, int, double, boolean or char parameters; they become More Blocks. " +
                "Create a complete functional Activity and matching XML layout. Keep names unique and use native Sketchware Neo supported widgets. " +
                "Do not include Markdown fences, project plans, or any second screen. layoutXml must hold the complete XML markup starting with the root element, never a file name. onCreateCode is only the statements that run inside onCreate: no imports, no class, no setContentView. Put all logic in onCreateCode; helperMethods may only hold small private void methods with String, int, double or boolean parameters and simple fields, so the logic can be shown as Logic Editor blocks.";
        requestActivityScreen(context, config, userPrompt, true, callback);
    }

    private static final String MODIFY_SYSTEM =
            "You modify one existing native Sketchware Neo Activity. Return only one JSON object with keys: layoutXml,onCreateCode,helperMethods,components,events. " +
            " Optional keys components and events let you use Sketchware components and events instead of only onCreate: components is an array of {type,id,param}, with type one of Intent, SharedPreferences, Calendar, Vibrator, Timer, Dialog, MediaPlayer, SoundPool, ObjectAnimator, RequestNetwork, TextToSpeech, ProgressDialog, DatePickerDialog, TimePickerDialog, Notification, Camera, FilePicker and an id that starts with a lower-case letter; events is an array of {targetType,targetId,eventName,code}, with targetType view, component or activity (for example component timer1 onTimer, view button1 onLongClick, activity onBackPressed) and code holding only the statements inside that event. Never put onCreate logic into events. helperMethods may also be private methods returning void, boolean, int, double or String with String, int, double, boolean or char parameters; they become More Blocks. " +
            "layoutXml: the COMPLETE updated layout XML (well-formed, xmlns:android, root element first, never a file name) that keeps every existing android:id and every untouched view and attribute exactly as given; use an empty string when no layout change is needed. " +
            "onCreateCode: ONLY the additional Java statements to append to onCreate; no imports, class, setContentView or existing logic. " +
            "helperMethods: only small private void methods with String, int, double or boolean parameters and simple fields, so the logic can be shown as Logic Editor blocks. " +
            "Use only view IDs present in the final layout. Use standard Android widgets only. No Markdown fences, no explanations, no credentials.";

    public static void modifyActivity(Context context, AiModelConfig config, String userPrompt, String activityName,
                                      String currentXml, AiResponseCallback callback) {
        String xml = currentXml == null ? "" : currentXml;
        if (xml.length() > MAX_LAYOUT_CHARS - 6000) {
            requestLargeActivityChange(context, config, userPrompt, activityName, xml, true, callback);
            return;
        }
        String message = "Activity: " + activityName + "\nRequest: " + userPrompt + "\n\nCurrent layout XML:\n" + xml;
        boolean enforceIds = !LayoutGenTask.requestsRemoval(userPrompt);
        requestActivityChange(context, config, message, enforceIds ? currentXml : null, true, callback);
    }

    private static final String LARGE_MODIFY_SYSTEM =
            "You extend one existing, large native Sketchware Neo Activity. Return only one JSON object with keys: layoutAdditions,onCreateCode,helperMethods. " +
            "layoutAdditions: complete well-formed XML elements for NEW views only, to be appended inside the existing root container; never repeat or modify existing views, never include the root element or a file name; use an empty string when no new view is needed. New android:id values must not collide with the listed existing IDs. " +
            "onCreateCode: ONLY the additional Java statements to append to onCreate; no imports, class, setContentView or existing logic. " +
            "helperMethods: only small private void methods with String, int, double or boolean parameters and simple fields, so the logic can be shown as Logic Editor blocks. " +
            "Use only view IDs from the existing list or from layoutAdditions. Standard Android widgets only. No Markdown fences, no explanations, no credentials.";

    private static void copyOperations(JSONObject from, JSONObject to) throws org.json.JSONException {
        JSONArray components = from.optJSONArray("components");
        JSONArray events = from.optJSONArray("events");
        if (components != null && components.length() > 0 && components.length() <= 40) to.put("components", components);
        if (events != null && events.length() > 0 && events.length() <= 60) to.put("events", events);
    }

    private static String rootTagName(String xml) {
        Matcher matcher = Pattern.compile("<([A-Za-z_][\\w.]*)").matcher(xml);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static void requestLargeActivityChange(Context context, AiModelConfig config, String userPrompt, String activityName,
                                                   String currentXml, boolean allowRetry, AiResponseCallback callback) {
        String root = rootTagName(currentXml);
        boolean appendable = "LinearLayout".equals(root) || "FrameLayout".equals(root) || "RelativeLayout".equals(root);
        if (!appendable) {
            callback.onFailure("The layout of " + activityName + " is too large to send in full and its root (" + root
                    + ") cannot take appended views. Ask for logic-only changes or split the screen.");
            return;
        }
        String message = "Activity: " + activityName + "\nRequest: " + userPrompt + "\nRoot element: " + root
                + "\nExisting view IDs: " + String.join(", ", LayoutGenTask.collectViewIds(currentXml));
        AiManager.sendPrompt(context, config, LARGE_MODIFY_SYSTEM, message, AiManager.Feature.PROJECT_SCREEN, new AiResponseCallback() {
            @Override public void onSuccess(String responseText) {
                String result;
                try {
                    JSONObject screen = new JSONObject(extractJsonObject(responseText));
                    String additions = screen.optString("layoutAdditions", "").trim();
                    String xml = "";
                    if (!additions.isEmpty()) {
                        int close = currentXml.lastIndexOf("</" + root + ">");
                        if (close < 0) throw new IllegalArgumentException("The root element of the current layout could not be located.");
                        xml = normalizeLayoutXml(currentXml.substring(0, close) + additions + "\n" + currentXml.substring(close));
                    }
                    String[] fragments = AiJavaFragments.normalize(screen.optString("onCreateCode", ""), screen.optString("helperMethods", ""));
                    if (fragments[0].length() > MAX_CODE_CHARS || fragments[1].length() > MAX_CODE_CHARS) {
                        throw new IllegalArgumentException("The generated Java logic exceeds the supported size.");
                    }
                    if (xml.isEmpty() && fragments[0].isEmpty() && fragments[1].isEmpty()) {
                        throw new IllegalArgumentException("The AI proposed no layout or logic change.");
                    }
                    JSONObject change = new JSONObject();
                    change.put("name", "existing_activity");
                    change.put("title", "Existing Activity");
                    change.put("layoutXml", xml);
                    change.put("onCreateCode", fragments[0]);
                    change.put("helperMethods", fragments[1]);
                    copyOperations(screen, change);
                    JSONObject specification = new JSONObject();
                    specification.put("appName", "Activity update");
                    specification.put("summary", "Changes applied to an existing Activity.");
                    specification.put("screens", new JSONArray().put(change));
                    result = specification.toString();
                } catch (Exception exception) {
                    if (allowRetry) {
                        requestLargeActivityChange(context, config, userPrompt + "\n\nThe previous answer was rejected: "
                                + safeMessage(exception) + " Return one complete valid JSON object.", activityName, currentXml, false, callback);
                    } else {
                        callback.onFailure("The Activity change could not be validated: " + safeMessage(exception));
                    }
                    return;
                }
                callback.onSuccess(result);
            }

            @Override public void onFailure(String errorMessage) {
                callback.onFailure(errorMessage);
            }
        });
    }

    private static void requestActivityChange(Context context, AiModelConfig config, String message, String originalXml,
                                              boolean allowRetry, AiResponseCallback callback) {
        AiManager.sendPrompt(context, config, MODIFY_SYSTEM, message, AiManager.Feature.PROJECT_SCREEN, new AiResponseCallback() {
            @Override public void onSuccess(String responseText) {
                String result;
                try {
                    JSONObject screen = new JSONObject(extractJsonObject(responseText));
                    String suppliedXml = screen.optString("layoutXml", "").trim();
                    String xml = suppliedXml.isEmpty() ? "" : normalizeLayoutXml(suppliedXml);
                    if (xml.length() > MAX_LAYOUT_CHARS) throw new IllegalArgumentException("The updated layout exceeds the supported size.");
                    if (!xml.isEmpty() && originalXml != null) {
                        String removed = LayoutGenTask.findRemovedIds(originalXml, xml);
                        if (removed != null) throw new IllegalArgumentException(removed);
                    }
                    String[] fragments = AiJavaFragments.normalize(screen.optString("onCreateCode", ""), screen.optString("helperMethods", ""));
                    if (fragments[0].length() > MAX_CODE_CHARS || fragments[1].length() > MAX_CODE_CHARS) {
                        throw new IllegalArgumentException("The generated Java logic exceeds the supported size.");
                    }
                    if (xml.isEmpty() && fragments[0].isEmpty() && fragments[1].isEmpty()) {
                        throw new IllegalArgumentException("The AI proposed no layout or logic change.");
                    }
                    JSONObject change = new JSONObject();
                    change.put("name", "existing_activity");
                    change.put("title", "Existing Activity");
                    change.put("layoutXml", xml);
                    change.put("onCreateCode", fragments[0]);
                    change.put("helperMethods", fragments[1]);
                    copyOperations(screen, change);
                    JSONObject specification = new JSONObject();
                    specification.put("appName", "Activity update");
                    specification.put("summary", "Changes applied to an existing Activity.");
                    specification.put("screens", new JSONArray().put(change));
                    result = specification.toString();
                } catch (Exception exception) {
                    if (allowRetry) {
                        requestActivityChange(context, config, message + "\n\nThe previous answer was rejected: " + safeMessage(exception)
                                + " Return one complete valid JSON object and keep every existing view ID.", originalXml, false, callback);
                    } else {
                        callback.onFailure("The Activity change could not be validated: " + safeMessage(exception));
                    }
                    return;
                }
                callback.onSuccess(result);
            }

            @Override public void onFailure(String errorMessage) {
                callback.onFailure(errorMessage);
            }
        });
    }

    private static void requestActivityScreen(Context context, AiModelConfig config, String userPrompt,
                                              boolean allowRetry, AiResponseCallback callback) {
        AiManager.sendPrompt(context, config, SCREEN_SYSTEM, userPrompt, AiManager.Feature.PROJECT_SCREEN, new AiResponseCallback() {
            @Override public void onSuccess(String responseText) {
                String result;
                try {
                    JSONObject screen = new JSONObject(extractJsonObject(responseText));
                    String xml = normalizeLayoutXml(screen.optString("layoutXml", ""));
                    String[] fragments = AiJavaFragments.normalize(screen.optString("onCreateCode", ""), screen.optString("helperMethods", ""));
                    String code = fragments[0];
                    String methods = fragments[1];
                    if (xml.length() > MAX_LAYOUT_CHARS) {
                        throw new IllegalArgumentException("The generated Activity layout exceeds the supported size.");
                    }
                    if (code.length() > MAX_CODE_CHARS || methods.length() > MAX_CODE_CHARS) {
                        throw new IllegalArgumentException("The generated Activity Java code exceeds the supported size.");
                    }
                    screen.put("layoutXml", xml);
                    screen.put("onCreateCode", code);
                    screen.put("helperMethods", methods);
                    screen.put("name", shortValue(screen.optString("name", "new_activity"), "new_activity", 80));
                    screen.put("title", shortValue(screen.optString("title", "New Activity"), "New Activity", 80));
                    JSONObject specification = new JSONObject();
                    specification.put("appName", "Activity update");
                    specification.put("summary", "One new Activity added to the existing project.");
                    JSONArray screens = new JSONArray();
                    screens.put(screen);
                    specification.put("screens", screens);
                    result = specification.toString();
                } catch (Exception exception) {
                    if (allowRetry) {
                        requestActivityScreen(context, config, userPrompt + "\n\nThe previous answer was rejected: " + safeMessage(exception) +
                                " Return one complete valid JSON object. layoutXml must contain the full XML markup beginning with the root element, for example <LinearLayout ...>...</LinearLayout>, and never a file name.", false, callback);
                    } else {
                        callback.onFailure("The Activity response could not be validated: " + safeMessage(exception));
                    }
                    return;
                }
                callback.onSuccess(result);
            }

            @Override public void onFailure(String errorMessage) {
                callback.onFailure(errorMessage);
            }
        });
    }

    static String normalizeLayoutXml(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.startsWith("```")) {
            int newline = value.indexOf('\n');
            if (newline >= 0) value = value.substring(newline + 1);
            int fence = value.lastIndexOf("```");
            if (fence >= 0) value = value.substring(0, fence);
            value = value.trim();
        }
        int start = value.indexOf('<');
        int end = value.lastIndexOf('>');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("The AI returned \"" + shortValue(value, "nothing", 60) + "\" instead of XML layout markup.");
        }
        value = value.substring(start, end + 1).trim();
        if (value.startsWith("<?xml")) {
            int close = value.indexOf("?>");
            if (close >= 0) value = value.substring(close + 2).trim();
        }
        if (!value.startsWith("<")) {
            throw new IllegalArgumentException("The AI layout does not start with an XML element.");
        }
        value = value.replace("http://schemas .android.com/apk/res/android", "http://schemas.android.com/apk/res/android")
                .replace("http://schemas.android .com/apk/res/android", "http://schemas.android.com/apk/res/android");
        validateLayoutXml(value);
        return value;
    }


    private static void validateLayoutXml(String xml) {
        if (xml == null || xml.trim().isEmpty()) {
            throw new IllegalArgumentException("The generated layout XML is empty.");
        }
        try {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(new StringReader(xml));
            int depth = 0;
            int roots = 0;
            int event;
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    if (depth == 0) roots++;
                    depth++;
                } else if (event == XmlPullParser.END_TAG) {
                    depth--;
                    if (depth < 0) throw new IllegalArgumentException("The XML contains an unexpected closing element.");
                }
            }
            if (roots != 1 || depth != 0) {
                throw new IllegalArgumentException("The layout must contain exactly one complete XML root element.");
            }
            if (!xml.contains("xmlns:android=\"http://schemas.android.com/apk/res/android\"")
                    && !xml.contains("xmlns:android='http://schemas.android.com/apk/res/android'")) {
                throw new IllegalArgumentException("The XML layout must declare the Android namespace.");
            }
            Matcher ids = Pattern.compile("android:id\\s*=\\s*['\"]@\\+?id/([^'\"]+)['\"]").matcher(xml);
            HashSet<String> seenIds = new HashSet<>();
            while (ids.find()) {
                String id = ids.group(1);
                if (!id.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                    throw new IllegalArgumentException("The layout contains an invalid Android view ID: " + id);
                }
                if (!seenIds.add(id)) {
                    throw new IllegalArgumentException("The layout contains a duplicate Android view ID: " + id);
                }
            }
        } catch (Exception exception) {
            if (exception instanceof IllegalArgumentException) throw (IllegalArgumentException) exception;
            throw new IllegalArgumentException("The AI returned malformed Android XML: " + safeMessage(exception), exception);
        }
    }

    private static final class GenerationSession {
        private final Context context;
        private final AiModelConfig config;
        private final String brief;
        private final AiResponseCallback callback;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final JSONObject output = new JSONObject();
        private JSONArray plannedScreens;
        private int index;
        private long lastGeminiRequestAt;
        private boolean finished;

        GenerationSession(Context context, AiModelConfig config, String brief, AiResponseCallback callback) {
            this.context = context;
            this.config = config;
            this.brief = brief;
            this.callback = callback;
        }

        void plan() {
            requestPlan(0, "");
        }

        private void requestPlan(int retryCount, String validationError) {
            if (finished) return;
            if (isGemini()) lastGeminiRequestAt = System.currentTimeMillis();
            String userPrompt = "Create a native Sketchware Neo MVP plan for this exact user request.\n" +
                    "USER REQUEST (authoritative; preserve its product domain and purpose):\n" + brief +
                    "\n\nReturn exactly one valid JSON object with appName, summary, requirements and screens. " +
                    "Do not substitute a different app category or add generic account/finance features. " +
                    "JSON requirements: escape every double quote and backslash inside strings; never put raw line breaks inside a JSON string; " +
                    "use valid JSON arrays/objects and close every bracket. No Markdown fences or text outside JSON.";
            if (!TextUtils.isEmpty(validationError)) {
                userPrompt += "\n\nYour previous JSON was rejected because: " + validationError +
                        ". Correct that exact issue and return a complete valid object. Do not change the requested app domain.";
            }
            AiManager.sendPrompt(context, config, PLAN_SYSTEM, userPrompt, AiManager.Feature.PROJECT, new AiResponseCallback() {
                @Override public void onSuccess(String responseText) {
                    try {
                        JSONObject plan = new JSONObject(extractJsonObject(responseText));
                        JSONArray screens = plan.optJSONArray("screens");
                        if (screens == null || screens.length() == 0 || screens.length() > MAX_SCREENS) {
                            throw new IllegalArgumentException("The project plan must contain 1–" + MAX_SCREENS + " screens.");
                        }
                        for (int i = 0; i < screens.length(); i++) {
                            JSONObject screen = screens.optJSONObject(i);
                            if (screen == null || TextUtils.isEmpty(screen.optString("name").trim())
                                    || TextUtils.isEmpty(screen.optString("title").trim())) {
                                throw new IllegalArgumentException("Every planned screen needs a name and title.");
                            }
                        }
                        validatePlanIntent(brief, plan);
                        plannedScreens = screens;
                        output.put("appName", shortValue(plan.optString("appName"), "AI Generated App", 80));
                        String summary = AiPromptOptimizer.compact(plan.optString("summary", ""));
                        if (summary.isEmpty()) summary = AiPromptOptimizer.compact(brief);
                        output.put("summary", shortValue(summary, "", 260));
                        JSONArray requirements = plan.optJSONArray("requirements");
                        JSONArray compactRequirements = new JSONArray();
                        if (requirements != null) {
                            for (int i = 0; i < requirements.length() && compactRequirements.length() < 8; i++) {
                                String item = shortValue(AiPromptOptimizer.compact(requirements.optString(i, "")), "", 180);
                                if (!item.isEmpty() && !containsIgnoreCase(compactRequirements, item)) compactRequirements.put(item);
                            }
                        }
                        output.put("requirements", compactRequirements);
                        if (plan.has("values") && plan.opt("values") instanceof JSONObject) output.put("values", plan.getJSONObject("values"));
                        output.put("screens", new JSONArray());
                        index = 0;
                        generateNextScreen();
                    } catch (Exception error) {
                        if (retryCount < 2) {
                            requestPlan(retryCount + 1, safeMessage(error));
                        } else {
                            fail("The AI project plan could not be validated after 3 attempts: " + safeMessage(error) +
                                    ". No project files were created. Review the request or use a model with stronger JSON output.");
                        }
                    }
                }

                @Override public void onFailure(String errorMessage) {
                    if (retryCount < 2 && isRetryableGenerationError(errorMessage)) {
                        handler.postDelayed(() -> requestPlan(retryCount + 1,
                                "The previous planning request failed: " + errorMessage), 1800L);
                    } else {
                        fail("Project planning failed: " + errorMessage);
                    }
                }
            });
        }

        private void generateNextScreen() {
            if (finished) return;
            if (index >= plannedScreens.length()) {
                finished = true;
                callback.onSuccess(output.toString());
                return;
            }
            if (isGemini()) {
                long remaining = 13000L - (System.currentTimeMillis() - lastGeminiRequestAt);
                if (remaining > 0L) {
                    handler.postDelayed(this::startScreenRequest, remaining);
                    return;
                }
            }
            startScreenRequest();
        }

        private void startScreenRequest() {
            if (finished) return;
            if (index >= plannedScreens.length()) {
                generateNextScreen();
                return;
            }
            if (isGemini()) lastGeminiRequestAt = System.currentTimeMillis();
            JSONObject planned = plannedScreens.optJSONObject(index);
            if (planned == null) {
                fail("Screen " + (index + 1) + " in the plan was not a valid object.");
                return;
            }
            String name = shortValue(nonEmpty(planned.optString("name"), "screen_" + (index + 1)), "screen_" + (index + 1), 80);
            String title = shortValue(nonEmpty(planned.optString("title"), name), name, 80);
            String purpose = shortValue(AiPromptOptimizer.compact(planned.optString("purpose", "Implement the screen's main purpose.")),
                    "Implement the screen's main purpose.", 260);
            String userPrompt = "App: " + output.optString("appName", "AI Generated App") +
                    "\nSummary: " + output.optString("summary", "") +
                    "\nGlobal requirements: " + output.optJSONArray("requirements") +
                    "\nScreen " + (index + 1) + "/" + plannedScreens.length() +
                    "\nName: " + name + "\nTitle: " + title + "\nPurpose: " + purpose +
                    "\nKeep shared navigation, naming and visual style consistent. Implement only this screen. Return its JSON object.";
            requestScreen(userPrompt, name, title, index + 1, 0);
        }

        private void requestScreen(String userPrompt, String name, String title, int screenNumber, int retryCount) {
            AiModelConfig requestConfig = createScreenRequestConfig(retryCount);
            AiManager.sendPrompt(context, requestConfig, SCREEN_SYSTEM, userPrompt, AiManager.Feature.PROJECT_SCREEN, new AiResponseCallback() {
                @Override public void onSuccess(String responseText) {
                    try {
                        JSONObject screen = new JSONObject(extractJsonObject(responseText));
                        String xml = normalizeLayoutXml(screen.optString("layoutXml", ""));
                        String[] fragments = AiJavaFragments.normalize(screen.optString("onCreateCode", ""), screen.optString("helperMethods", ""));
                        String code = fragments[0];
                        String helpers = fragments[1];
                        if (xml.isEmpty() || xml.length() > MAX_LAYOUT_CHARS) throw new IllegalArgumentException("Layout XML is empty or exceeds the per-screen size limit.");
                        if (code.length() > MAX_CODE_CHARS || helpers.length() > MAX_CODE_CHARS) throw new IllegalArgumentException("Java output exceeds the per-screen size limit.");
                        screen.put("name", nonEmpty(screen.optString("name"), name));
                        screen.put("title", nonEmpty(screen.optString("title"), title));
                        screen.put("layoutXml", xml);
                        screen.put("onCreateCode", code);
                        screen.put("helperMethods", helpers);
                        output.getJSONArray("screens").put(screen);
                    } catch (Exception e) {
                        if (retryCount < 2) {
                            requestScreen(userPrompt + "\n\nYour previous response was rejected: " + safeMessage(e) +
                                    ". Return one complete valid JSON object. Escape all JSON string quotes and backslashes, do not use raw line breaks inside JSON strings, " +
                                    "and put the complete well-formed Android XML in layoutXml. Do not change this screen's purpose.",
                                    name, title, screenNumber, retryCount + 1);
                        } else {
                            fail("Screen " + screenNumber + " could not be validated after 3 attempts: " + safeMessage(e) +
                                    ". No invalid screen data was applied.");
                        }
                        return;
                    }
                    index++;
                    generateNextScreen();
                }

                @Override public void onFailure(String errorMessage) {
                    if (retryCount < 2 && isRetryableGenerationError(errorMessage)) {
                        handler.postDelayed(() -> requestScreen(userPrompt, name, title, screenNumber,
                                retryCount + 1), 1800L);
                    } else {
                        fail("Screen " + screenNumber + " generation failed: " + errorMessage);
                    }
                }
            });
        }

        private AiModelConfig createScreenRequestConfig(int retryCount) {
            AiModelConfig copy = new AiModelConfig();
            copy.id = config.id;
            copy.providerId = config.providerId;
            copy.displayName = config.displayName;
            copy.apiKey = config.apiKey;
            copy.modelName = config.modelName;
            copy.customEndpoint = config.customEndpoint;
            copy.isActive = config.isActive;
            copy.temperature = config.temperature;
            copy.threads = config.threads;
            copy.topP = config.topP;
            copy.enableChat = config.enableChat;
            copy.enableBlocks = config.enableBlocks;
            copy.enableLogic = config.enableLogic;
            copy.enableLayouts = config.enableLayouts;
            copy.enableCustomBlocks = config.enableCustomBlocks;
            copy.enableErrorFix = config.enableErrorFix;
            copy.systemPrompt = config.systemPrompt;
            int baseTokens = Math.max(8192, config.maxTokens);
            int multiplier = retryCount == 0 ? 1 : retryCount == 1 ? 2 : 3;
            copy.maxTokens = Math.min(32768, baseTokens * multiplier);
            return copy;
        }

        private boolean isRetryableGenerationError(String message) {
            String value = message == null ? "" : message.toLowerCase(Locale.ROOT);
            return value.contains("timed out") || value.contains("timeout")
                    || value.contains("token limit") || value.contains("output limit")
                    || value.contains("incomplete") || value.contains("http 5")
                    || value.contains("temporarily unavailable") || value.contains("connection reset");
        }

        private boolean isGemini() {
            return config != null && "gemini".equalsIgnoreCase(config.providerId);
        }

        private void fail(String message) {
            if (finished) return;
            finished = true;
            handler.removeCallbacksAndMessages(null);
            callback.onFailure(message);
        }
    }

    private static String extractJsonObject(String text) {
        return AiJsonRepair.extractObject(text);
    }

    private static String nonEmpty(String value, String fallback) {
        return TextUtils.isEmpty(value) || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static String shortValue(String value, String fallback, int maxChars) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) return fallback;
        return text.length() > maxChars ? text.substring(0, maxChars).trim() : text;
    }

    private static void validatePlanIntent(String brief, JSONObject plan) {
        String request = brief == null ? "" : brief.toLowerCase(Locale.ROOT);
        StringBuilder candidate = new StringBuilder();
        candidate.append(plan.optString("appName", "")).append(' ')
                .append(plan.optString("summary", ""));
        JSONArray requirements = plan.optJSONArray("requirements");
        if (requirements != null) {
            for (int i = 0; i < requirements.length(); i++) candidate.append(' ').append(requirements.optString(i, ""));
        }
        JSONArray screens = plan.optJSONArray("screens");
        if (screens != null) {
            for (int i = 0; i < screens.length(); i++) {
                JSONObject screen = screens.optJSONObject(i);
                if (screen != null) candidate.append(' ').append(screen.optString("title", ""))
                        .append(' ').append(screen.optString("purpose", ""));
            }
        }
        String generated = candidate.toString().toLowerCase(Locale.ROOT);
        if (request.matches("(?s).*\\b(earn|earning|income)\\b.*")
                && !generated.matches("(?s).*(earn|earning|income|reward|wallet|payout|cashback|offer|task|coin|point).*")) {
            throw new IllegalArgumentException("The plan changed the requested earning-app domain to an unrelated product. Keep earning, rewards, income, tasks or wallet functionality in the plan.");
        }
        if (request.matches("(?s).*\\b(calculator)\\b.*")
                && !generated.contains("calculator")) {
            throw new IllegalArgumentException("The plan did not preserve the requested calculator app type.");
        }
        if (request.matches("(?s).*\\b(notes|notepad)\\b.*")
                && !generated.matches("(?s).*(note|notepad|memo|document).*")) {
            throw new IllegalArgumentException("The plan did not preserve the requested notes app type.");
        }
    }

    private static boolean containsIgnoreCase(JSONArray values, String value) {
        for (int i = 0; i < values.length(); i++) {
            if (value.equalsIgnoreCase(values.optString(i, ""))) return true;
        }
        return false;
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return TextUtils.isEmpty(message) ? exception.getClass().getSimpleName() : message;
    }
}
