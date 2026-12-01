package neo.sketchware.ai;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class BlockPlanEntry {
    public String name;
    public String role; // init | action | listener_wrapper | callback | other
    public String purpose;
    public String category;
    public String parentListener; // non-null only for role == callback
    public String exposesValueName;    // non-null if this callback exposes a value
    public String exposesValueTypeName;

    public static class Plan {
        public String objectKind; // nullable
        public List<BlockPlanEntry> entries = new ArrayList<>();
    }

    public static Plan parse(String planJson) throws JSONException {
        String trimmed = planJson == null ? "" : planJson.trim();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start == -1 || end == -1 || end < start) {
            throw new JSONException("No JSON object found in plan response");
        }
        JSONObject root = new JSONObject(trimmed.substring(start, end + 1));
        Plan plan = new Plan();
        plan.objectKind = root.isNull("objectKind") ? null : root.optString("objectKind", null);
        JSONArray arr = root.getJSONArray("blocks");
        if (arr.length() > 32) throw new JSONException("The plan contains " + arr.length() + " blocks; split this request into a smaller integration (maximum 32 per run to avoid rate limits).");
        Set<String> seenNames = new HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            BlockPlanEntry e = new BlockPlanEntry();
            e.name = o.optString("name", "");
            e.purpose = o.optString("purpose", "");
            e.role = normalizeRole(o.optString("role", "other"), e.name, e.purpose);
            e.category = o.optString("category", "General");
            e.parentListener = o.isNull("parentListener") ? null : o.optString("parentListener", null);
            JSONObject exposes = o.optJSONObject("exposesValue");
            if (exposes != null) {
                e.exposesValueName = exposes.optString("name", null);
                e.exposesValueTypeName = exposes.optString("typeName", "String");
            }
            if (e.name == null || !e.name.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                throw new JSONException("Block " + (i + 1) + " has an invalid internal name.");
            }
            if (!seenNames.add(e.name)) throw new JSONException("Duplicate planned block name: " + e.name);
            if (e.name.length() > 80) throw new JSONException("Block name is too long: " + e.name);
            plan.entries.add(e);
        }
        for (BlockPlanEntry e : plan.entries) {
            if ("callback".equals(e.role)) {
                BlockPlanEntry onlyWrapper = null;
                boolean foundParent = false;
                int wrapperCount = 0;
                for (BlockPlanEntry parent : plan.entries) {
                    if (!"listener_wrapper".equals(parent.role)) continue;
                    wrapperCount++;
                    onlyWrapper = parent;
                    if (e.parentListener != null && e.parentListener.equals(parent.name)) foundParent = true;
                }
                if (!foundParent && wrapperCount == 1) {
                    e.parentListener = onlyWrapper.name;
                    foundParent = true;
                }
                if (!foundParent) {
                    throw new JSONException("Callback " + e.name + " must reference one of the planned listener_wrapper blocks in parentListener.");
                }
            }
            if (e.exposesValueName != null && !e.exposesValueName.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                throw new JSONException("Callback " + e.name + " has an invalid exposed value name.");
            }
        }
        return plan;
    }
    static String normalizeRole(String supplied, String blockName, String purpose) {
        String value = supplied == null ? "" : supplied.trim().toLowerCase(Locale.ROOT);
        value = value.replace('-', '_').replace(' ', '_');
        while (value.contains("__")) value = value.replace("__", "_");
        String direct = canonicalRole(value);
        if (direct != null) return direct;

        String hints = ((blockName == null ? "" : blockName) + " " + (purpose == null ? "" : purpose))
                .toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        String hinted = inferRoleFromHints(hints);
        if (hinted != null) return hinted;

        String[] suppliedParts = value.split("[^a-z_]+");
        Set<String> suppliedRoles = new HashSet<>();
        for (String part : suppliedParts) {
            String role = canonicalRole(part);
            if (role != null) suppliedRoles.add(role);
        }
        return suppliedRoles.size() == 1 ? suppliedRoles.iterator().next() : "other";
    }

    private static String canonicalRole(String value) {
        if ("init".equals(value) || "initialize".equals(value) || "initializer".equals(value)
                || "initialization".equals(value) || "setup".equals(value)) return "init";
        if ("action".equals(value) || "actions".equals(value) || "operation".equals(value)
                || "task".equals(value) || "method".equals(value)) return "action";
        if ("listener_wrapper".equals(value) || "listenerwrapper".equals(value)
                || "listener".equals(value) || "listeners".equals(value)
                || "event_listener".equals(value) || "listenerwrappers".equals(value)) return "listener_wrapper";
        if ("callback".equals(value) || "callbacks".equals(value)
                || "event_handler".equals(value) || "event_handlers".equals(value)) return "callback";
        if ("other".equals(value) || "others".equals(value) || "misc".equals(value)) return "other";
        return null;
    }

    private static String inferRoleFromHints(String hints) {
        if (hints.contains("listener") && (hints.contains("wrapper") || hints.contains("register")
                || hints.contains("set_listener"))) return "listener_wrapper";
        if (hints.contains("callback") || hints.contains("event_handler") || hints.contains("on_click")
                || hints.contains("on_result") || hints.contains("on_success") || hints.contains("on_error")) return "callback";
        if (hints.contains("init") || hints.contains("initialize") || hints.contains("setup")
                || hints.contains("create_object") || hints.contains("constructor")) return "init";
        if (hints.contains("action") || hints.contains("execute") || hints.contains("invoke")
                || hints.contains("set_") || hints.contains("get_")) return "action";
        return null;
    }

}
