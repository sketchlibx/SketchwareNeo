package neo.sketchware.ai;

import android.content.Context;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LayoutGenTask {

    private static final String SYSTEM_PROMPT =
            "Generate Android layout XML for Sketchware Neo. Return only the complete, well-formed XML file; no fences or prose. " +
            "Apply the requested change to the supplied XML. Preserve every view, ID and attribute not explicitly changed. " +
            "Use standard Android views/attributes and unique IDs. Do not invent custom classes, resources or dependencies.";

    private static final Pattern VIEW_ID = Pattern.compile("android:id\\s*=\\s*\"@\\+?id/([A-Za-z_][A-Za-z0-9_]*)\"");

    private static final Pattern REMOVAL_REQUEST = Pattern.compile("(?i)\\b(remove|delete|replace|rename|drop|hata|hatao|hatado)\\b");

    private LayoutGenTask() {}

    public static void generate(Context context, String currentXml, String userPrompt, AiResponseCallback callback) {
        if (callback == null) return;
        if (userPrompt == null || userPrompt.trim().isEmpty()) {
            callback.onFailure("Describe the layout change to make first.");
            return;
        }
        String userMessage = "CURRENT XML:\n" + (currentXml == null ? "" : currentXml) +
                "\n\nCHANGE:\n" + (userPrompt == null ? "" : userPrompt.trim());

        boolean enforceIds = !REMOVAL_REQUEST.matcher(userPrompt).find();
        send(context, userMessage, enforceIds ? currentXml : null, true, callback);
    }

    private static void send(Context context, String userMessage, String currentXml, boolean allowRetry,
                             AiResponseCallback callback) {
        AiManager.sendPrompt(context, SYSTEM_PROMPT, userMessage, AiManager.Feature.LAYOUTS, new AiResponseCallback() {
            @Override
            public void onSuccess(String responseText) {
                String xml = null;
                String issue;
                try {
                    xml = AiProjectGenerator.normalizeLayoutXml(responseText);
                    issue = validateXml(xml);
                } catch (IllegalArgumentException e) {
                    issue = e.getMessage();
                }
                if (issue == null && currentXml != null) issue = findRemovedIds(currentXml, xml);
                if (issue != null) {
                    if (allowRetry) {
                        send(context, userMessage + "\n\nThe previous answer was rejected: " + issue +
                                " Return the complete corrected XML and keep every existing view ID.", currentXml, false, callback);
                    } else {
                        callback.onFailure("Generated layout was not applied: " + issue + " Please retry the request.");
                    }
                    return;
                }
                callback.onSuccess(xml);
            }

            @Override
            public void onFailure(String errorMessage) {
                callback.onFailure(errorMessage);
            }
        });
    }

    static boolean requestsRemoval(String prompt) {
        return prompt != null && REMOVAL_REQUEST.matcher(prompt).find();
    }

    static Set<String> collectViewIds(String xml) {
        Set<String> ids = new LinkedHashSet<>();
        if (xml == null) return ids;
        Matcher matcher = VIEW_ID.matcher(xml);
        while (matcher.find()) ids.add(matcher.group(1));
        return ids;
    }

    static String findRemovedIds(String currentXml, String newXml) {
        Set<String> removed = collectViewIds(currentXml);
        removed.removeAll(collectViewIds(newXml));
        if (removed.isEmpty()) return null;
        return "it removed or renamed existing view IDs that the project may reference: " + String.join(", ", removed) + ".";
    }

    private static String validateXml(String xml) {
        if (xml == null || xml.trim().isEmpty()) return "the response is empty";
        try {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(new StringReader(xml));
            String root = null;
            int event;
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && root == null) root = parser.getName();
            }
            if (root == null) return "no root element was found";
            return null;
        } catch (Exception e) {
            return e.getMessage() == null ? "XML parsing failed" : e.getMessage();
        }
    }
}
