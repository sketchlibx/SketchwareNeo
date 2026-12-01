package neo.sketchware.ai;

import com.besome.sketch.beans.BlockBean;
import com.besome.sketch.beans.ComponentBean;
import com.besome.sketch.beans.EventBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import a.a.a.eC;
import a.a.a.jC;
import a.a.a.oq;
import mod.sketchlibx.project.editor.BlocksConverter;

final class AiProjectOperations {
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z][A-Za-z0-9_]{0,30}");
    private static final Map<String, Integer> COMPONENT_TYPES = new LinkedHashMap<>();

    static {
        COMPONENT_TYPES.put("intent", ComponentBean.COMPONENT_TYPE_INTENT);
        COMPONENT_TYPES.put("sharedpreferences", ComponentBean.COMPONENT_TYPE_SHAREDPREF);
        COMPONENT_TYPES.put("calendar", ComponentBean.COMPONENT_TYPE_CALENDAR);
        COMPONENT_TYPES.put("vibrator", ComponentBean.COMPONENT_TYPE_VIBRATOR);
        COMPONENT_TYPES.put("timer", ComponentBean.COMPONENT_TYPE_TIMERTASK);
        COMPONENT_TYPES.put("dialog", ComponentBean.COMPONENT_TYPE_DIALOG);
        COMPONENT_TYPES.put("mediaplayer", ComponentBean.COMPONENT_TYPE_MEDIAPLAYER);
        COMPONENT_TYPES.put("soundpool", ComponentBean.COMPONENT_TYPE_SOUNDPOOL);
        COMPONENT_TYPES.put("objectanimator", ComponentBean.COMPONENT_TYPE_OBJECTANIMATOR);
        COMPONENT_TYPES.put("requestnetwork", ComponentBean.COMPONENT_TYPE_REQUEST_NETWORK);
        COMPONENT_TYPES.put("texttospeech", ComponentBean.COMPONENT_TYPE_TEXT_TO_SPEECH);
        COMPONENT_TYPES.put("progressdialog", ComponentBean.COMPONENT_TYPE_PROGRESS_DIALOG);
        COMPONENT_TYPES.put("datepickerdialog", ComponentBean.COMPONENT_TYPE_DATE_PICKER_DIALOG);
        COMPONENT_TYPES.put("timepickerdialog", ComponentBean.COMPONENT_TYPE_TIME_PICKER_DIALOG);
        COMPONENT_TYPES.put("notification", ComponentBean.COMPONENT_TYPE_NOTIFICATION);
        COMPONENT_TYPES.put("camera", ComponentBean.COMPONENT_TYPE_CAMERA);
        COMPONENT_TYPES.put("filepicker", ComponentBean.COMPONENT_TYPE_FILE_PICKER);
    }

    private AiProjectOperations() {
    }

    static boolean hasOperations(JSONObject screen) {
        JSONArray components = screen.optJSONArray("components");
        JSONArray events = screen.optJSONArray("events");
        return (components != null && components.length() > 0) || (events != null && events.length() > 0);
    }

    static String apply(String scId, ProjectFileBean file, JSONArray components, JSONArray events,
                        Set<String> viewIds, boolean viewBinding) throws Exception {
        eC data = jC.a(scId);
        if (data == null) throw new IllegalStateException("The project logic data could not be loaded.");
        String javaName = file.getJavaName();
        StringBuilder note = new StringBuilder();

        Set<String> taken = new HashSet<>();
        if (viewIds != null) taken.addAll(viewIds);
        ArrayList<ComponentBean> existingComponents = data.e(javaName);
        if (existingComponents != null) for (ComponentBean component : existingComponents) taken.add(component.componentId);

        List<Object[]> newComponents = new ArrayList<>();
        if (components != null) {
            for (int i = 0; i < components.length(); i++) {
                JSONObject item = components.optJSONObject(i);
                if (item == null) throw new IllegalArgumentException("components[" + i + "] must be an object.");
                String typeName = item.optString("type", "").replace(" ", "").toLowerCase(Locale.ROOT);
                Integer type = COMPONENT_TYPES.get(typeName);
                if (type == null) {
                    throw new IllegalArgumentException("Unsupported component type '" + item.optString("type") + "'. Supported: " + String.join(", ", COMPONENT_TYPES.keySet()) + ".");
                }
                String id = item.optString("id", "").trim();
                if (!IDENTIFIER.matcher(id).matches()) throw new IllegalArgumentException("Component id '" + id + "' is not a valid lower-case identifier.");
                if (!taken.add(id)) throw new IllegalArgumentException("The id '" + id + "' is already used by a view or component.");
                String parameter = item.optString("param", "").trim();
                if (type == ComponentBean.COMPONENT_TYPE_SHAREDPREF && parameter.isEmpty()) parameter = "data";
                newComponents.add(new Object[]{type, id, parameter});
            }
        }

        List<EventBean> newEvents = new ArrayList<>();
        List<ArrayList<BlockBean>> eventBlocks = new ArrayList<>();
        List<String> eventKeys = new ArrayList<>();
        if (events != null) {
            ArrayList<ViewBean> views = data.d(file.getXmlName());
            ArrayList<EventBean> existingEvents = data.g(javaName);
            Set<String> existingEventKeys = new HashSet<>();
            if (existingEvents != null) for (EventBean event : existingEvents) existingEventKeys.add(event.targetId + "_" + event.eventName);
            for (int i = 0; i < events.length(); i++) {
                JSONObject item = events.optJSONObject(i);
                if (item == null) throw new IllegalArgumentException("events[" + i + "] must be an object.");
                String targetType = item.optString("targetType", "").toLowerCase(Locale.ROOT);
                String targetId = item.optString("targetId", "").trim();
                String eventName = item.optString("eventName", "").trim();
                String code = item.optString("code", "");
                EventBean bean;
                String key;
                if ("component".equals(targetType)) {
                    ComponentBean component = findComponent(existingComponents, newComponents, targetId);
                    if (component == null) throw new IllegalArgumentException("Component '" + targetId + "' does not exist.");
                    if (!contains(oq.getComponentEventsForClass(component.getClassInfo()), eventName)) {
                        throw new IllegalArgumentException("Component '" + targetId + "' has no event '" + eventName + "'.");
                    }
                    bean = new EventBean(EventBean.EVENT_TYPE_COMPONENT, component.type, targetId, eventName);
                    key = targetId + "_" + eventName;
                } else if ("view".equals(targetType)) {
                    ViewBean view = null;
                    if (views != null) for (ViewBean candidate : views) if (candidate != null && targetId.equals(candidate.id)) view = candidate;
                    if (view == null) throw new IllegalArgumentException("View '" + targetId + "' was not found in " + file.fileName + ".");
                    if (!contains(oq.getEventsForClass(view.getClassInfo()), eventName)) {
                        throw new IllegalArgumentException("View '" + targetId + "' has no event '" + eventName + "'.");
                    }
                    bean = new EventBean(EventBean.EVENT_TYPE_VIEW, view.type, targetId, eventName);
                    key = targetId + "_" + eventName;
                } else if ("activity".equals(targetType)) {
                    if ("onCreate".equals(eventName)) throw new IllegalArgumentException("Put onCreate logic into onCreateCode.");
                    if (!contains(oq.getAllActivityEvents(), eventName)) throw new IllegalArgumentException("Unknown Activity event '" + eventName + "'.");
                    bean = new EventBean(EventBean.EVENT_TYPE_ACTIVITY, 0, eventName, eventName);
                    key = eventName + "_" + eventName;
                } else {
                    throw new IllegalArgumentException("events[" + i + "].targetType must be view, component or activity.");
                }
                if (code.trim().isEmpty()) throw new IllegalArgumentException("events[" + i + "] has no code.");
                Set<String> known = new HashSet<>(taken);
                String normalized = AiLogicInstaller.normalizeViewReferences(code, viewBinding, known);
                BlocksConverter.ConversionResult converted = BlocksConverter.convert(normalized);
                if (converted == null || converted.error != null || converted.blocks.isEmpty()) {
                    throw new IllegalArgumentException("The code for " + key + " could not be converted: " + (converted == null ? "no result" : converted.error));
                }
                if (!existingEventKeys.contains(key)) newEvents.add(bean);
                eventBlocks.add(converted.blocks);
                eventKeys.add(key);
            }
        }

        for (Object[] component : newComponents) {
            int type = (Integer) component[0];
            String id = (String) component[1];
            String parameter = (String) component[2];
            if (parameter.isEmpty()) data.a(javaName, type, id);
            else data.a(javaName, type, id, parameter);
            note.append("component ").append(id).append(", ");
        }
        for (EventBean bean : newEvents) data.a(javaName, bean);
        for (int i = 0; i < eventKeys.size(); i++) {
            String key = eventKeys.get(i);
            data.a(javaName, key, AiLogicInstaller.mergeBlocks(data.a(javaName, key), eventBlocks.get(i)));
            note.append("event ").append(key).append(", ");
        }
        data.k();
        return note.toString();
    }

    private static ComponentBean findComponent(List<ComponentBean> existing, List<Object[]> added, String id) {
        if (existing != null) for (ComponentBean component : existing) if (id.equals(component.componentId)) return component;
        for (Object[] item : added) {
            if (id.equals(item[1])) return new ComponentBean((Integer) item[0], id);
        }
        return null;
    }

    private static boolean contains(String[] values, String value) {
        if (values == null) return false;
        for (String candidate : values) if (candidate.equals(value)) return true;
        return false;
    }
}
