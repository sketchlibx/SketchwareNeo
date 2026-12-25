package neo.sketchware.ai;

import android.util.Pair;

import com.besome.sketch.beans.BlockBean;
import com.besome.sketch.beans.EventBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import a.a.a.eC;
import a.a.a.jC;
import mod.sketchlibx.project.editor.BlocksConverter;

/**
 * Stores AI generated Java as Logic Editor data (onCreate blocks, variables and void More Blocks)
 * so it is visible and editable in Sketchware Neo without enabling Custom Java.
 */
public final class AiLogicInstaller {
    static final String ON_CREATE_EVENT = "onCreate_initializeLogic";
    private static final int CONVERTER_ID_BASE = 99_000_000;
    private static final Pattern FIELD = Pattern.compile(
            "^(?:@\\w+\\s*)*((?:(?:private|public|protected|static)\\s+)*)(int|double|float|boolean|String)\\s+([A-Za-z_]\\w*)\\s*(?:=\\s*([^;]+?))?\\s*;$",
            Pattern.DOTALL);
    private static final Pattern CLICK_LISTENER = Pattern.compile("(?<![\\w.])(?:binding\\.)?([A-Za-z_]\\w*)\\s*\\.\\s*setOnClickListener\\s*\\(");
    private static final Pattern ON_CLICK_METHOD = Pattern.compile(
            "(?:@Override\\s*)?(?:public\\s+)?void\\s+onClick\\s*\\(\\s*(?:final\\s+)?(?:android\\.view\\.)?View\\s+(\\w+)\\s*\\)\\s*\\{");
    private static final Pattern LAMBDA_HEAD = Pattern.compile("^\\(?\\s*(?:final\\s+)?(?:View\\s+)?(\\w*)\\s*\\)?\\s*->\\s*");
    private static final Pattern PARAM = Pattern.compile("^(?:final\\s+)?(String|int|long|short|byte|double|float|boolean|char)\\s+([A-Za-z_]\\w*)$");

    static final class Variable {
        final int type;
        final String name;

        Variable(int type, String name) {
            this.type = type;
            this.name = name;
        }
    }

    static final class MoreBlock {
        final String name;
        final String spec;
        final List<BlockBean> blocks;

        MoreBlock(String name, String spec, List<BlockBean> blocks) {
            this.name = name;
            this.spec = spec;
            this.blocks = blocks;
        }
    }

    static final class ViewEvent {
        final String viewId;
        final List<BlockBean> blocks;

        ViewEvent(String viewId, List<BlockBean> blocks) {
            this.viewId = viewId;
            this.blocks = blocks;
        }
    }

    static final class Plan {
        final List<ViewEvent> viewEvents = new ArrayList<>();
        final List<Variable> variables = new ArrayList<>();
        final List<MoreBlock> moreBlocks = new ArrayList<>();
        final List<String> leftover = new ArrayList<>();
        List<BlockBean> onCreateBlocks = new ArrayList<>();
        int nativeBlocks;
        int sourceBlocks;
        String error;

        boolean isComplete() {
            return error == null && leftover.isEmpty();
        }

        String describeProblem() {
            if (error != null) return error;
            if (!leftover.isEmpty()) {
                return "These members cannot be represented as blocks: " + shorten(String.join("\n", leftover), 160);
            }
            return "";
        }
    }

    static final class Outcome {
        int blockCount;
        int nativeBlocks;
        int sourceBlocks;
        final List<String> moreBlocks = new ArrayList<>();
        final List<String> variables = new ArrayList<>();
        final List<String> events = new ArrayList<>();
    }

    private AiLogicInstaller() {}

    static Plan plan(String onCreateCode, String helperMethods) {
        return plan(onCreateCode, helperMethods, null, new LinkedHashSet<>(), true);
    }

    /**
     * @param knownViewIds ids of the target layout, or null when unknown
     * @param existingEventKeys keys like "btn_login_onClick" that already exist and must not be overwritten
     */
    static Plan plan(String onCreateCode, String helperMethods, Set<String> knownViewIds,
                     Set<String> existingEventKeys, boolean viewBindingEnabled) {
        Plan plan = new Plan();
        onCreateCode = normalizeViewReferences(onCreateCode, viewBindingEnabled, knownViewIds);
        helperMethods = normalizeViewReferences(helperMethods, viewBindingEnabled, knownViewIds);
        List<String[]> methods = new ArrayList<>();
        Set<String> names = new LinkedHashSet<>();
        StringBuilder initializers = new StringBuilder();

        for (AiJavaFragments.Member member : AiJavaFragments.splitMembers(helperMethods)) {
            if (member.method) {
                String[] signature = parseVoidSignature(member);
                if (signature == null || names.contains(member.name)) {
                    plan.leftover.add(member.text);
                    continue;
                }
                names.add(member.name);
                methods.add(new String[]{member.name + signature[2], signature[0], signature[1], rewriteCharParameters(member.body, signature[3]), member.name});
            } else {
                if (isKnownViewField(member.text, knownViewIds)) continue;
                Matcher field = FIELD.matcher(member.text);
                if (!field.matches()) {
                    plan.leftover.add(member.text);
                    continue;
                }
                plan.variables.add(new Variable(variableType(field.group(2)), field.group(3)));
                if (field.group(4) != null) initializers.append(field.group(3)).append(" = ").append(field.group(4).trim()).append(";\n");
            }
        }

        for (String[] method : methods) {
            Map<String, String> argumentTypes = parseArgumentTypes(method[2]);
            String body = rewriteCalls(method[3], names);
            BlocksConverter.ConversionResult converted;
            try {
                converted = BlocksConverter.convert(body, argumentTypes);
            } catch (Throwable throwable) {
                plan.leftover.add("method " + method[0]);
                continue;
            }
            if (converted == null || converted.error != null || converted.blocks.isEmpty()) {
                plan.leftover.add("method " + method[0]);
                continue;
            }
            plan.nativeBlocks += converted.recognizedCount;
            plan.sourceBlocks += converted.fallbackCount;
            plan.moreBlocks.add(new MoreBlock(method[0], method[1], converted.blocks));
        }

        String rewrittenCreate = rewriteCalls(onCreateCode == null ? "" : onCreateCode, names);
        String create = initializers + extractClickListeners(rewrittenCreate, knownViewIds, existingEventKeys, plan);
        if (!create.trim().isEmpty()) {
            try {
                BlocksConverter.ConversionResult converted = BlocksConverter.convert(create);
                if (converted == null || converted.error != null) {
                    plan.error = "The onCreate code could not be converted: " + (converted == null ? "no result" : converted.error);
                } else {
                    plan.onCreateBlocks = converted.blocks;
                    plan.nativeBlocks += converted.recognizedCount;
                    plan.sourceBlocks += converted.fallbackCount;
                }
            } catch (Throwable throwable) {
                plan.error = "The onCreate code could not be converted: " + throwable.getMessage();
            }
        }
        return plan;
    }

    static Outcome install(String scId, ProjectFileBean file, Plan plan) throws Exception {
        if (!plan.isComplete()) throw new IllegalStateException(plan.describeProblem());
        eC data = jC.a(scId);
        if (data == null) throw new IllegalStateException("The project logic data could not be loaded.");
        String javaName = file.getJavaName();
        Outcome outcome = new Outcome();

        Set<String> existingVariables = new LinkedHashSet<>();
        Collection<Pair<Integer, String>> variables = data.k(javaName);
        if (variables != null) for (Pair<Integer, String> variable : variables) existingVariables.add(variable.second);
        for (Variable variable : plan.variables) {
            if (existingVariables.add(variable.name)) {
                data.c(javaName, variable.type, variable.name);
                outcome.variables.add(variable.name);
            }
        }

        Set<String> existingMoreBlocks = new LinkedHashSet<>();
        Collection<Pair<String, String>> moreBlockPairs = data.i(javaName);
        if (moreBlockPairs != null) for (Pair<String, String> pair : moreBlockPairs) existingMoreBlocks.add(pair.first);
        for (MoreBlock moreBlock : plan.moreBlocks) {
            if (existingMoreBlocks.contains(moreBlock.name)) {
                throw new IllegalStateException("A More Block named '" + moreBlock.name + "' already exists in " + file.fileName + ".");
            }
        }
        for (MoreBlock moreBlock : plan.moreBlocks) {
            data.a(javaName, moreBlock.name, moreBlock.spec);
            data.a(javaName, moreBlock.name + "_moreBlock", mergeBlocks(null, moreBlock.blocks));
            outcome.moreBlocks.add(moreBlock.name);
            outcome.blockCount += moreBlock.blocks.size();
        }

        for (ViewEvent event : plan.viewEvents) {
            ViewBean target = findView(data.d(file.getXmlName()), event.viewId);
            if (target == null) {
                throw new IllegalStateException("The view '" + event.viewId + "' was not found in " + file.fileName + ".");
            }
            ArrayList<EventBean> existingEvents = data.g(javaName);
            boolean eventExists = false;
            if (existingEvents != null) {
                for (EventBean existingEvent : existingEvents) {
                    if (existingEvent.eventType == EventBean.EVENT_TYPE_VIEW && event.viewId.equals(existingEvent.targetId)
                            && "onClick".equals(existingEvent.eventName)) {
                        eventExists = true;
                        break;
                    }
                }
            }
            if (!eventExists) data.a(javaName, new EventBean(EventBean.EVENT_TYPE_VIEW, target.type, event.viewId, "onClick"));
            String key = event.viewId + "_onClick";
            data.a(javaName, key, mergeBlocks(data.a(javaName, key), event.blocks));
            outcome.events.add(event.viewId + " onClick");
            outcome.blockCount += event.blocks.size();
        }

        if (!plan.onCreateBlocks.isEmpty()) {
            ArrayList<BlockBean> existing = data.a(javaName, ON_CREATE_EVENT);
            data.a(javaName, ON_CREATE_EVENT, mergeBlocks(existing, plan.onCreateBlocks));
            outcome.blockCount += plan.onCreateBlocks.size();
        }
        outcome.nativeBlocks = plan.nativeBlocks;
        outcome.sourceBlocks = plan.sourceBlocks;
        data.k();
        return outcome;
    }

    /** Appends converter blocks to an event's block list with fresh, collision-free ids. */
    public static ArrayList<BlockBean> mergeBlocks(List<BlockBean> existing, List<BlockBean> added) {
        ArrayList<BlockBean> result = new ArrayList<>();
        int maxExisting = 0;
        Map<Integer, BlockBean> byId = new HashMap<>();
        if (existing != null) {
            for (BlockBean block : existing) {
                result.add(block);
                int id = parseId(block.id);
                if (id >= 0) {
                    byId.put(id, block);
                    maxExisting = Math.max(maxExisting, id);
                }
            }
        }
        int base = Math.max(maxExisting + 1, 100);
        Map<Integer, Integer> remap = new LinkedHashMap<>();
        for (BlockBean block : added) {
            int oldId = parseId(block.id);
            if (oldId >= 0) remap.put(oldId, base + remap.size());
        }
        List<BlockBean> remapped = new ArrayList<>();
        for (BlockBean block : added) {
            BlockBean copy = block.clone();
            int oldId = parseId(block.id);
            if (oldId >= 0) copy.id = String.valueOf(remap.get(oldId));
            copy.nextBlock = remapLink(copy.nextBlock, remap);
            copy.subStack1 = remapLink(copy.subStack1, remap);
            copy.subStack2 = remapLink(copy.subStack2, remap);
            for (int i = 0; i < copy.parameters.size(); i++) {
                String parameter = copy.parameters.get(i);
                if (parameter != null && parameter.length() > 1 && parameter.charAt(0) == '@') {
                    int referenced = parseId(parameter.substring(1));
                    if (referenced >= 0 && remap.containsKey(referenced)) {
                        copy.parameters.set(i, "@" + remap.get(referenced));
                    }
                }
            }
            remapped.add(copy);
        }
        if (!isEmptyList(existing) && !remapped.isEmpty()) {
            BlockBean tail = chainTail(existing, byId);
            if (tail != null) tail.nextBlock = parseId(remapped.get(0).id);
        }
        result.addAll(remapped);
        return result;
    }

    private static boolean isEmptyList(List<BlockBean> existing) {
        return existing == null || existing.isEmpty();
    }

    private static BlockBean chainTail(List<BlockBean> existing, Map<Integer, BlockBean> byId) {
        BlockBean current = existing.get(0);
        Set<Integer> seen = new LinkedHashSet<>();
        while (current != null && current.nextBlock >= 0 && seen.add(current.nextBlock)) {
            BlockBean next = byId.get(current.nextBlock);
            if (next == null) break;
            current = next;
        }
        return current;
    }

    private static int remapLink(int link, Map<Integer, Integer> remap) {
        if (link < 0) return link;
        Integer mapped = remap.get(link);
        return mapped == null ? link : mapped;
    }

    private static int parseId(String id) {
        if (id == null || id.isEmpty()) return -1;
        try {
            return Integer.parseInt(id.trim());
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private static int variableType(String javaType) {
        switch (javaType) {
            case "boolean": return 0;
            case "double": return 1;
            case "String": return 2;
            case "float": return 4;
            default: return 7;
        }
    }

    /** Returns {spec, "name:type;..."} for a void method with simple parameters, or null. */
    private static String[] parseVoidSignature(AiJavaFragments.Member member) {
        if (member.name.isEmpty() || member.returnType == null) return null;
        String suffix;
        switch (member.returnType) {
            case "void": suffix = ""; break;
            case "boolean": suffix = "[boolean]"; break;
            case "String": suffix = "[String]"; break;
            case "int": case "long": case "short": case "byte": case "float": case "double": suffix = "[double]"; break;
            default: return null;
        }
        StringBuilder spec = new StringBuilder(member.name);
        StringBuilder types = new StringBuilder();
        StringBuilder chars = new StringBuilder();
        String params = member.params.trim();
        if (!params.isEmpty()) {
            for (String raw : params.split(",")) {
                Matcher parameter = PARAM.matcher(raw.trim());
                if (!parameter.matches()) return null;
                String token = tokenFor(parameter.group(1));
                spec.append(" %").append(token).append('.').append(parameter.group(2));
                types.append(parameter.group(2)).append(':').append(token).append(';');
                if ("char".equals(parameter.group(1))) chars.append(parameter.group(2)).append(',');
            }
        }
        return new String[]{spec.toString(), types.toString(), suffix, chars.toString()};
    }

    private static boolean isKnownViewField(String text, Set<String> knownViewIds) {
        if (knownViewIds == null || knownViewIds.isEmpty() || text == null) return false;
        Matcher matcher = Pattern.compile("^(?:@\\w+\\s*)*(?:(?:private|public|protected|static|final)\\s+)*[A-Z][\\w.<>]*\\s+([A-Za-z_]\\w*)\\s*;$", Pattern.DOTALL).matcher(text.trim());
        return matcher.matches() && knownViewIds.contains(matcher.group(1));
    }

    private static String rewriteCharParameters(String body, String charParameters) {
        if (body == null || charParameters == null || charParameters.isEmpty()) return body;
        String result = body;
        for (String name : charParameters.split(",")) {
            if (name.isEmpty()) continue;
            String quoted = Pattern.quote(name);
            result = result.replaceAll("\\b" + quoted + "\\s*==\\s*'(.)'", name + ".equals(\"$1\")");
            result = result.replaceAll("\\b" + quoted + "\\s*!=\\s*'(.)'", "!" + name + ".equals(\"$1\")");
            result = result.replaceAll("String\\.valueOf\\(\\s*" + quoted + "\\s*\\)", name);
        }
        return result;
    }

    private static String tokenFor(String javaType) {
        if ("String".equals(javaType)) return "s";
        if ("boolean".equals(javaType)) return "b";
        return "d";
    }

    private static Map<String, String> parseArgumentTypes(String encoded) {
        Map<String, String> types = new LinkedHashMap<>();
        for (String entry : encoded.split(";")) {
            int colon = entry.indexOf(':');
            if (colon > 0) types.put(entry.substring(0, colon), entry.substring(colon + 1));
        }
        return types;
    }

    /** Sketchware generates More Blocks as _name(...); rewrites plain calls outside string literals. */
    static String rewriteCalls(String code, Set<String> moreBlockNames) {
        if (code == null || code.isEmpty() || moreBlockNames.isEmpty()) return code == null ? "" : code;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < code.length() && code.charAt(j) != c) {
                    if (code.charAt(j) == '\\') j++;
                    j++;
                }
                out.append(code, i, Math.min(j + 1, code.length()));
                i = j + 1;
                continue;
            }
            if (Character.isJavaIdentifierStart(c)) {
                int j = i + 1;
                while (j < code.length() && Character.isJavaIdentifierPart(code.charAt(j))) j++;
                String word = code.substring(i, j);
                int k = j;
                while (k < code.length() && Character.isWhitespace(code.charAt(k))) k++;
                boolean call = k < code.length() && code.charAt(k) == '(';
                char previous = out.length() == 0 ? ' ' : out.charAt(out.length() - 1);
                if (call && moreBlockNames.contains(word) && previous != '.' && !word.startsWith("_")) {
                    out.append('_');
                }
                out.append(word);
                i = j;
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static ViewBean findView(ArrayList<ViewBean> views, String id) {
        if (views == null) return null;
        for (ViewBean view : views) {
            if (view != null && id.equals(view.id)) return view;
        }
        return null;
    }

    /** Without View Binding the generated class has no "binding" field, so "binding.id" must become "id". */
    public static String normalizeViewReferences(String code, boolean viewBindingEnabled, Set<String> knownViewIds) {
        if (code == null) return "";
        if (viewBindingEnabled || code.indexOf("binding.") < 0) return code;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < code.length() && code.charAt(j) != c) {
                    if (code.charAt(j) == '\\') j++;
                    j++;
                }
                out.append(code, i, Math.min(j + 1, code.length()));
                i = j + 1;
                continue;
            }
            if (code.startsWith("binding.", i) && (i == 0 || !Character.isJavaIdentifierPart(code.charAt(i - 1)) && code.charAt(i - 1) != '.')) {
                int nameStart = i + "binding.".length();
                int nameEnd = nameStart;
                while (nameEnd < code.length() && Character.isJavaIdentifierPart(code.charAt(nameEnd))) nameEnd++;
                String name = code.substring(nameStart, nameEnd);
                if (!name.isEmpty() && !"getRoot".equals(name) && (knownViewIds == null || knownViewIds.contains(name))) {
                    out.append(name);
                    i = nameEnd;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /** Moves view.setOnClickListener(...) bodies into real onClick events; unsupported shapes stay as source. */
    static String extractClickListeners(String code, Set<String> knownViewIds, Set<String> existingEventKeys, Plan plan) {
        StringBuilder out = new StringBuilder();
        Set<String> claimed = new LinkedHashSet<>();
        int cursor = 0;
        Matcher matcher = CLICK_LISTENER.matcher(code);
        int searchFrom = 0;
        while (searchFrom <= code.length() && matcher.find(searchFrom)) {
            String viewId = matcher.group(1);
            int open = matcher.end() - 1;
            int close = AiJavaFragments.matchParen(code, open);
            searchFrom = matcher.end();
            if (close < 0) continue;
            int end = close + 1;
            while (end < code.length() && Character.isWhitespace(code.charAt(end))) end++;
            if (end >= code.length() || code.charAt(end) != ';') continue;
            boolean known = knownViewIds == null || knownViewIds.contains(viewId);
            String key = viewId + "_onClick";
            if (!known || claimed.contains(viewId) || existingEventKeys.contains(key)) continue;
            String body = clickBody(code.substring(open + 1, close).trim());
            if (body == null) continue;
            BlocksConverter.ConversionResult converted;
            try {
                converted = BlocksConverter.convert(body);
            } catch (Throwable throwable) {
                continue;
            }
            if (converted == null || converted.error != null || converted.blocks.isEmpty()) continue;
            plan.viewEvents.add(new ViewEvent(viewId, converted.blocks));
            plan.nativeBlocks += converted.recognizedCount;
            plan.sourceBlocks += converted.fallbackCount;
            claimed.add(viewId);
            int statementStart = matcher.start();
            out.append(code, cursor, statementStart);
            cursor = end + 1;
            searchFrom = cursor;
        }
        out.append(code, Math.min(cursor, code.length()), code.length());
        return out.toString();
    }

    /** Returns the statements of an onClick handler, or null when the argument is not a simple click handler. */
    private static String clickBody(String argument) {
        String parameter;
        String body;
        Matcher method = ON_CLICK_METHOD.matcher(argument);
        if (argument.startsWith("new") && method.find()) {
            int open = method.end() - 1;
            int close = AiJavaFragments.matchBrace(argument, open);
            if (close < 0) return null;
            parameter = method.group(1);
            body = argument.substring(open + 1, close);
        } else {
            Matcher lambda = LAMBDA_HEAD.matcher(argument);
            if (!lambda.find()) return null;
            parameter = lambda.group(1);
            String rest = argument.substring(lambda.end()).trim();
            if (rest.startsWith("{")) {
                int close = AiJavaFragments.matchBrace(rest, 0);
                if (close != rest.length() - 1) return null;
                body = rest.substring(1, close);
            } else {
                body = rest.endsWith(";") ? rest : rest + ";";
            }
        }
        if (body.trim().isEmpty()) return null;
        if (parameter != null && !parameter.isEmpty()
                && Pattern.compile("(?<![\\w.])" + Pattern.quote(parameter) + "(?!\\w)").matcher(body).find()) return null;
        return body.trim();
    }

    private static String shorten(String text, int max) {
        String single = text.replace('\n', ' ').trim();
        return single.length() <= max ? single : single.substring(0, max) + "…";
    }
}
