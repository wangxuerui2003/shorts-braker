package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class ExportJson {
    record Export(AppRule rule, Evidence evidence) {}

    private static final Set<String> ROOT_KEYS = Set.of("schema", "rule", "evidence");
    private static final Set<String> EVIDENCE_KEYS = Set.of("package", "version", "scrolled", "pages");
    private static final Set<String> PAGE_KEYS = Set.of("kind", "width", "height", "nodes");
    private static final Set<String> NODE_KEYS = Set.of("id", "class", "box", "seek", "scroll", "click", "paged");

    private ExportJson() {}

    static JSONObject write(AppRule rule, Evidence evidence) {
        try {
            JSONObject object = new JSONObject();
            object.put("schema", 1);
            if (rule != null) object.put("rule", RuleJson.write(rule));
            if (evidence != null) object.put("evidence", writeEvidence(evidence));
            return object;
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot write export JSON", e);
        }
    }

    static Export read(String text) throws RuleException {
        try {
            JSONObject object = new JSONObject(text);
            if (!object.has("evidence") && !object.has("rule"))
                return new Export(RuleJson.read(object), null);
            keys(object, ROOT_KEYS, "export");
            if (!object.has("schema")) throw error("schema", "schema is required");
            Object schema = object.get("schema");
            if (!(schema instanceof Number) || ((Number) schema).doubleValue() != 1)
                throw error("schema", "schema must be 1");
            if (!object.has("rule") || object.isNull("rule"))
                throw error("rule", "the lesson in this file did not succeed");
            Object ruleObject = object.get("rule");
            if (!(ruleObject instanceof JSONObject)) throw error("rule", "rule must be an object");
            AppRule rule = RuleJson.read((JSONObject) ruleObject);
            Evidence evidence = null;
            if (object.has("evidence") && !object.isNull("evidence")) {
                Object evidenceObject = object.get("evidence");
                if (!(evidenceObject instanceof JSONObject)) throw error("evidence", "evidence must be an object");
                evidence = readEvidence((JSONObject) evidenceObject);
                if (!rule.pkg().equals(evidence.pkg()))
                    throw error("evidence.package", "evidence package differs from the rule package");
            }
            return new Export(rule, evidence);
        } catch (RuleException e) {
            throw e;
        } catch (JSONException e) {
            throw new RuleException("Export JSON is malformed: " + e.getMessage(), e);
        }
    }

    static Evidence readEvidence(JSONObject object) throws RuleException {
        try {
            keys(object, EVIDENCE_KEYS, "evidence");
            String pkg = string(object, "package");
            String version = object.has("version") ? string(object, "version") : "";
            Set<String> scrolled = new LinkedHashSet<>();
            if (object.has("scrolled")) {
                JSONArray ids = array(object, "scrolled");
                for (int i = 0; i < ids.length(); i++) {
                    Object id = ids.get(i);
                    if (!(id instanceof String)) throw error("scrolled", "scrolled entries must be strings");
                    scrolled.add((String) id);
                }
            }
            JSONArray items = array(object, "pages");
            List<Page> pages = new ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                Object item = items.get(i);
                if (!(item instanceof JSONObject)) throw error("pages[" + i + "]", "page must be an object");
                pages.add(readPage((JSONObject) item, "pages[" + i + "]"));
            }
            return new Evidence(pkg, version, scrolled, pages);
        } catch (RuleException e) {
            throw e;
        } catch (JSONException e) {
            throw new RuleException("Evidence JSON has a wrong type: " + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new RuleException("Evidence is invalid: " + e.getMessage(), e);
        }
    }

    private static Page readPage(JSONObject object, String path) throws RuleException, JSONException {
        keys(object, PAGE_KEYS, path);
        String kindName = string(object, "kind");
        Page.Kind kind;
        try {
            kind = Page.Kind.valueOf(kindName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw error(path + ".kind", "unknown page kind " + kindName);
        }
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        JSONArray items = array(object, "nodes");
        for (int i = 0; i < items.length(); i++) {
            Object item = items.get(i);
            if (!(item instanceof JSONObject)) throw error(path + ".nodes[" + i + "]", "node must be an object");
            JSONObject value = (JSONObject) item;
            String nodePath = path + ".nodes[" + i + "]";
            keys(value, NODE_KEYS, nodePath);
            String id = string(value, "id");
            Box seek = value.has("seek") ? box(array(value, "seek"), nodePath + ".seek") : Box.EMPTY;
            boolean scroll = bool(value, "scroll", nodePath);
            boolean click = bool(value, "click", nodePath);
            Page.Node node = new Page.Node(id, string(value, "class"), box(array(value, "box"), nodePath + ".box"),
                    seek, scroll, click, bool(value, "paged", nodePath));
            nodes.put(id, node);
        }
        return new Page(kind, integer(object, "width", path), integer(object, "height", path), nodes);
    }

    static JSONObject writeEvidence(Evidence evidence) throws JSONException {
        JSONObject object = new JSONObject();
        object.put("package", evidence.pkg());
        if (!evidence.version().isEmpty()) object.put("version", evidence.version());
        if (!evidence.scrolled().isEmpty()) object.put("scrolled", new JSONArray(new ArrayList<>(evidence.scrolled())));
        JSONArray pages = new JSONArray();
        for (Page page : evidence.pages()) {
            JSONObject item = new JSONObject();
            item.put("kind", page.kind().name().toLowerCase(Locale.ROOT));
            item.put("width", page.width());
            item.put("height", page.height());
            JSONArray nodes = new JSONArray();
            for (Page.Node node : page.nodes().values()) {
                JSONObject value = new JSONObject();
                value.put("id", node.id());
                value.put("class", node.type());
                value.put("box", box(node.box()));
                if (node.seek().present()) value.put("seek", box(node.seek()));
                if (node.scroll()) value.put("scroll", true);
                if (node.click()) value.put("click", true);
                if (node.paged()) value.put("paged", true);
                nodes.put(value);
            }
            item.put("nodes", nodes);
            pages.put(item);
        }
        object.put("pages", pages);
        return object;
    }

    private static JSONArray box(Box box) {
        return new JSONArray().put(box.left()).put(box.top()).put(box.right()).put(box.bottom());
    }

    private static Box box(JSONArray array, String path) throws RuleException, JSONException {
        if (array.length() != 4) throw error(path, "box must have four numbers");
        for (int i = 0; i < 4; i++) if (!(array.get(i) instanceof Number))
            throw error(path, "box entries must be numbers");
        return new Box(array.getInt(0), array.getInt(1), array.getInt(2), array.getInt(3));
    }

    private static void keys(JSONObject object, Set<String> allowed, String path) throws RuleException {
        for (var keys = object.keys(); keys.hasNext();) {
            String key = keys.next();
            if (!allowed.contains(key)) throw error(path + "." + key, "unknown key " + key);
        }
    }

    private static boolean bool(JSONObject object, String key, String path) throws RuleException, JSONException {
        if (!object.has(key)) return false;
        Object value = object.get(key);
        if (!(value instanceof Boolean)) throw error(path + "." + key, key + " must be boolean");
        return (Boolean) value;
    }

    private static int integer(JSONObject object, String key, String path) throws RuleException, JSONException {
        Object value = object.get(key);
        if (!(value instanceof Number)) throw error(path + "." + key, key + " must be a number");
        return ((Number) value).intValue();
    }

    private static String string(JSONObject object, String key) throws RuleException, JSONException {
        if (!object.has(key)) throw error(key, key + " is required");
        Object value = object.get(key);
        if (!(value instanceof String)) throw error(key, key + " must be a string");
        return (String) value;
    }

    private static JSONArray array(JSONObject object, String key) throws RuleException, JSONException {
        if (!object.has(key)) throw error(key, key + " is required");
        Object value = object.get(key);
        if (!(value instanceof JSONArray)) throw error(key, key + " must be an array");
        return (JSONArray) value;
    }

    private static RuleException error(String field, String message) {
        return new RuleException(field + ": " + message);
    }
}
