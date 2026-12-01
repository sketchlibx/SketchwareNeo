package neo.sketchware.ai;

import android.content.Context;

import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

public final class CustomBlockGenTask {

    private static final String SYSTEM_PROMPT =
            "Create one Sketchware Neo custom palette block (not event logic). Return ONLY JSON keys: name,type,typeName,spec,spec2,color,imports,code. " +
            "type must be regular,c,e,s,b,d,v,a,f,l,p or h. regular=action; c=one inner stack; e=two stacks and spec2; " +
            "s/b/d=String/Boolean/Number result; v=variable; a=Map; f=terminator; l=List; p=component; h=header. " +
            "Prefer regular/s/b/d unless control flow is required. Spec sockets: %s string, %b boolean, %d number, %f decimal, %i integer, " +
            "%s.inputOnly text, or %m.<kind> using a supported exact Sketchware type (varMap,view,textview,edittext,imageview,listview,list,listMap,listStr,listInt,intent,color,activity,resource,customViews,layout,anim,drawable,ResString). " +
            "In code, use numbered %s placeholders (%1$s,%2$s,...) for every spec input in left-to-right order, including boolean/number/typed inputs. " +
            "Append one extra %s for type c or two for e; none for other types. Do not put formatter tokens inside Java string literals. " +
            "Use valid minimal Java, imports required by code, unique short camelCase name, and a hex color. No Markdown or explanation.";

    private CustomBlockGenTask() {}

    public static void generate(Context context, String existingBlockNames, String userPrompt, AiResponseCallback callback) {
        if (callback == null) return;
        if (userPrompt == null || userPrompt.trim().isEmpty()) {
            callback.onFailure("Describe the custom block to create first.");
            return;
        }
        StringBuilder fullPrompt = new StringBuilder(userPrompt.trim());
        if (existingBlockNames != null && !existingBlockNames.isEmpty()) {
            String namesForPrompt = existingBlockNames;
            AiProvider activeProvider = AiManager.getActiveProvider(context);
            int namesLimit = activeProvider != null && activeProvider.isLocal() ? 350 : 1800;
            if (namesForPrompt.length() > namesLimit) {
                namesForPrompt = namesForPrompt.substring(namesForPrompt.length() - namesLimit);
            }
            fullPrompt.append("\n\nExisting block names (do not reuse):\n").append(namesForPrompt);
        }

        AiManager.sendPrompt(context, SYSTEM_PROMPT, fullPrompt.toString(), AiManager.Feature.CUSTOM_BLOCKS, new AiResponseCallback() {
            @Override public void onSuccess(String responseText) {
                try {
                    String jsonText = responseText == null ? "" : responseText.trim();
                    int start = jsonText.indexOf('{');
                    int end = jsonText.lastIndexOf('}');
                    if (start < 0 || end < start) throw new org.json.JSONException("No JSON object was returned.");
                    JSONObject block = new JSONObject(jsonText.substring(start, end + 1));
                    Set<String> existing = new HashSet<>();
                    if (existingBlockNames != null) {
                        for (String name : existingBlockNames.split("[,\\s]+")) if (!name.trim().isEmpty()) existing.add(name.trim());
                    }
                    GeneratedBlockValidator.Result validation = GeneratedBlockValidator.validate(block, null, existing, new HashSet<String>());
                    if (!validation.ok) {
                        callback.onFailure("Generated block failed validation: " + validation.error + ". Try a simpler block request.");
                        return;
                    }
                    callback.onSuccess(block.toString());
                } catch (Exception e) {
                    callback.onFailure("AI returned an invalid block definition: " + (e.getMessage() == null ? "invalid JSON" : e.getMessage()));
                }
            }
            @Override public void onFailure(String errorMessage) { callback.onFailure(errorMessage); }
        });
    }
}
