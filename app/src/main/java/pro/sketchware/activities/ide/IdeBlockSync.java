package pro.sketchware.activities.ide;

import com.besome.sketch.beans.BlockBean;
import com.besome.sketch.beans.EventBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import a.a.a.eC;
import a.a.a.jC;
import mod.sketchlibx.project.editor.BlocksConverter;
import neo.sketchware.ai.AiLogicInstaller;

public class IdeBlockSync {

    public static final String ON_CREATE_KEY = "onCreate_initializeLogic";
    private static final String CLICK_SUFFIX = "_onClick";
    private static final Pattern ON_CREATE = Pattern.compile("private\\s+void\\s+initializeLogic\\s*\\(\\s*\\)");
    private static final Pattern CLICK = Pattern.compile(
            "(?<![\\w.])(?:binding\\.)?([A-Za-z_]\\w*)\\.setOnClickListener\\s*\\(\\s*new\\s+(?:View\\.)?OnClickListener\\s*\\(\\s*\\)");

    private final String scId;
    private final ProjectFileBean screen;

    public IdeBlockSync(String scId, ProjectFileBean screen) {
        this.scId = scId;
        this.screen = screen;
    }

    public static class Body {
        public final int start;
        public final int end;
        public final String code;

        private Body(String source, int start, int end) {
            this.start = start;
            this.end = end;
            code = source.substring(start, end);
        }
    }

    public Map<String, Body> events(String source) {
        Map<String, Body> events = new LinkedHashMap<>();
        Matcher onCreate = ON_CREATE.matcher(source);
        if (onCreate.find()) {
            Body body = bodyAfter(source, onCreate.end());
            if (body != null) events.put(ON_CREATE_KEY, body);
        }
        Matcher click = CLICK.matcher(source);
        while (click.find()) {
            ViewBean view = findView(click.group(1));
            int method = source.indexOf("onClick(", click.end());
            if (view == null || method < 0) continue;
            Body body = bodyAfter(source, method);
            if (body != null) events.put(view.id + CLICK_SUFFIX, body);
        }
        return events;
    }

    public String title(String key) {
        if (ON_CREATE_KEY.equals(key)) return "onCreate";
        return key.substring(0, key.length() - CLICK_SUFFIX.length()) + " onClick";
    }

    public boolean sameCode(String first, String second) {
        return first.replaceAll("\\s+", "").equals(second.replaceAll("\\s+", ""));
    }

    public boolean changedOutsideEvents(String original, String edited) {
        return !sameCode(withoutBodies(original), withoutBodies(edited));
    }

    public BlocksConverter.ConversionResult convert(String code) {
        return BlocksConverter.convert(code);
    }

    public void apply(String key, List<BlockBean> blocks) {
        eC data = jC.a(scId);
        String javaName = screen.getJavaName();
        if (key.endsWith(CLICK_SUFFIX) && !ON_CREATE_KEY.equals(key)) {
            registerClick(data, javaName, key.substring(0, key.length() - CLICK_SUFFIX.length()));
        }
        data.a(javaName, key, AiLogicInstaller.mergeBlocks(null, blocks));
        data.k();
    }

    private void registerClick(eC data, String javaName, String viewId) {
        ArrayList<EventBean> events = data.g(javaName);
        if (events != null) {
            for (EventBean event : events) {
                if (event.eventType == EventBean.EVENT_TYPE_VIEW && viewId.equals(event.targetId)
                        && "onClick".equals(event.eventName)) {
                    return;
                }
            }
        }
        ViewBean view = findView(viewId);
        if (view != null) {
            data.a(javaName, new EventBean(EventBean.EVENT_TYPE_VIEW, view.type, viewId, "onClick"));
        }
    }

    private ViewBean findView(String name) {
        for (ViewBean view : jC.a(scId).d(screen.getXmlName())) {
            if (view.id.equals(name) || camelCase(view.id).equals(name)) return view;
        }
        return null;
    }

    private String camelCase(String id) {
        StringBuilder result = new StringBuilder();
        boolean upper = false;
        for (char character : id.toCharArray()) {
            if (character == '_') {
                upper = result.length() > 0;
            } else {
                result.append(upper ? Character.toUpperCase(character) : character);
                upper = false;
            }
        }
        return result.toString();
    }

    private String withoutBodies(String source) {
        List<Body> bodies = new ArrayList<>(events(source).values());
        bodies.sort((first, second) -> Integer.compare(second.start, first.start));
        StringBuilder result = new StringBuilder(source);
        for (Body body : bodies) {
            result.replace(body.start, body.end, "");
        }
        return result.toString();
    }

    private Body bodyAfter(String source, int from) {
        int open = source.indexOf('{', from);
        if (open < 0) return null;
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char current = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : 0;
            if (current == '/' && next == '/') {
                int end = source.indexOf('\n', i);
                i = end < 0 ? source.length() : end;
            } else if (current == '/' && next == '*') {
                int end = source.indexOf("*/", i + 2);
                i = end < 0 ? source.length() : end + 1;
            } else if (current == '"' || current == '\'') {
                for (i++; i < source.length() && source.charAt(i) != current; i++) {
                    if (source.charAt(i) == '\\') i++;
                }
            } else if (current == '{') {
                depth++;
            } else if (current == '}' && --depth == 0) {
                return new Body(source, open + 1, i);
            }
        }
        return null;
    }
}
