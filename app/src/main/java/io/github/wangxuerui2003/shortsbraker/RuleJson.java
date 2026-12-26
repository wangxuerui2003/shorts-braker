package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class RuleJson {
    private static final Pattern ID = Pattern.compile("([A-Za-z][A-Za-z0-9_.]*:id/)?[A-Za-z0-9_.$-]+");
    private static final Set<String> ROOT_KEYS = Set.of(
            "schema", "package", "name", "scope", "testedVersions", "players");
    private static final Set<String> PLAYER_KEYS = Set.of(
            "activities", "pager", "required", "excluded", "progress", "clickTargets",
            "skipButtons", "openingActivity", "eventFeed");
    private static final Set<String> FEED_KEYS = Set.of("panelClass", "seekPosition");

    private RuleJson() {}

    static boolean validId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    static AppRule parse(String json) throws RuleException {
        try {
            return read(new JSONObject(json));
        } catch (JSONException e) {
            throw new RuleException("Rule JSON is malformed: " + e.getMessage(), e);
        }
    }

    static AppRule read(JSONObject object) throws RuleException {
        try {
            requireKeys(object, ROOT_KEYS, "rule");
            if (!object.has("schema")) throw error("schema", "schema is required");
            Object schema = object.get("schema");
            if (!(schema instanceof Number) || ((Number) schema).doubleValue() != 1)
                throw error("schema", "schema must be the number 1");
            String pkg = requiredString(object, "package");
            Map<String, String> name = languageMap(object, "name", true);
            Map<String, String> scope = object.has("scope") ? languageMap(object, "scope", true) : Map.of();
            List<String> versions = object.has("testedVersions")
                    ? stringList(array(object, "testedVersions"), "testedVersions", false) : List.of();
            if (!object.has("players")) throw error("players", "players is required");
            JSONArray array = array(object, "players");
            if (array.length() == 0) throw error("players", "players must not be empty");
            if (array.length() > 16) throw error("players", "players must contain at most 16 entries");
            List<Player> players = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                Object item = array.get(i);
                if (!(item instanceof JSONObject)) throw error("players[" + i + "]", "player must be an object");
                players.add(player((JSONObject) item, "players[" + i + "]"));
            }
            return new AppRule(pkg, name, scope, versions, players);
        } catch (RuleException e) {
            throw e;
        } catch (JSONException e) {
            throw new RuleException("Rule JSON has a wrong type: " + e.getMessage(), e);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new RuleException("Rule is invalid: " + e.getMessage(), e);
        }
    }

    private static Player player(JSONObject object, String path) throws RuleException, JSONException {
        requireKeys(object, PLAYER_KEYS, path);
        if (!object.has("pager")) throw error(path + ".pager", "pager is required");
        if (!object.has("required")) throw error(path + ".required", "required is required");
        String pager = checkedRef(requiredString(object, "pager"), path + ".pager",
                Refs.Kind.ID, Refs.Kind.TAG, Refs.Kind.CLASS);
        List<String> required = checkedRefs(stringList(array(object, "required"), path + ".required", true),
                path + ".required", Refs.Kind.ID, Refs.Kind.TAG, Refs.Kind.CLASS);
        if (required.isEmpty()) throw error(path + ".required", "required must not be empty");
        List<String> activities = object.has("activities")
                ? stringList(array(object, "activities"), path + ".activities", false) : List.of();
        List<String> excluded = object.has("excluded")
                ? checkedRefs(stringList(array(object, "excluded"), path + ".excluded", true), path + ".excluded",
                        Refs.Kind.ID, Refs.Kind.TAG, Refs.Kind.OVER)
                : List.of();
        String progress = null;
        if (object.has("progress")) {
            if (object.isNull("progress")) throw error(path + ".progress", "progress must be a string");
            progress = checkedRef(string(object, "progress"), path + ".progress", Refs.Kind.ID, Refs.Kind.CLASS);
        }
        List<String> clicks = object.has("clickTargets")
                ? checkedRefs(stringList(array(object, "clickTargets"), path + ".clickTargets", true),
                        path + ".clickTargets", Refs.Kind.ID)
                : List.of();
        List<String> skips = object.has("skipButtons")
                ? checkedRefs(stringList(array(object, "skipButtons"), path + ".skipButtons", true),
                        path + ".skipButtons", Refs.Kind.ID)
                : List.of();
        String opening = null;
        if (object.has("openingActivity")) {
            if (object.isNull("openingActivity")) throw error(path + ".openingActivity", "openingActivity must be a string");
            opening = string(object, "openingActivity");
        }
        EventFeed feed = null;
        if (object.has("eventFeed")) {
            if (object.isNull("eventFeed")) throw error(path + ".eventFeed", "eventFeed must be an object");
            JSONObject event = object(object, "eventFeed");
            requireKeys(event, FEED_KEYS, path + ".eventFeed");
            if (!event.has("panelClass")) throw error(path + ".eventFeed.panelClass", "panelClass is required");
            if (!event.has("seekPosition")) throw error(path + ".eventFeed.seekPosition", "seekPosition is required");
            Object position = event.get("seekPosition");
            if (!(position instanceof Number)) throw error(path + ".eventFeed.seekPosition", "seekPosition must be a number");
            feed = new EventFeed(string(event, "panelClass"), ((Number) position).doubleValue());
        }
        if (feed != null) {
            if (activities.isEmpty()) throw error(path + ".activities", "event feeds require an activity");
            if (required.size() != 1) throw error(path + ".required", "event feeds require exactly one child id");
            if (!excluded.isEmpty()) throw error(path + ".excluded", "event feeds cannot have excluded controls");
            if (progress != null) throw error(path + ".progress", "event feeds cannot have a progress control");
            if (opening != null) throw error(path + ".openingActivity", "event feeds cannot have an opening activity");
            if (Refs.reference(pager)) throw error(path + ".pager", "event feed players only allow plain control ids");
            for (String id : required) if (Refs.reference(id))
                throw error(path + ".required", "event feed players only allow plain control ids");
        }
        return new Player(Set.copyOf(activities), pager, required, excluded, progress, clicks, skips, opening, feed);
    }

    private static void requireKeys(JSONObject object, Set<String> allowed, String path) throws RuleException {
        for (var keys = object.keys(); keys.hasNext();) {
            String key = keys.next();
            if (!allowed.contains(key)) throw error(path + "." + key, "unknown key " + key);
        }
    }

    private static String requiredString(JSONObject object, String key) throws RuleException, JSONException {
        if (!object.has(key)) throw error(key, key + " is required");
        String value = string(object, key);
        if (value.isBlank()) throw error(key, key + " must not be blank");
        return value;
    }

    private static Map<String, String> languageMap(JSONObject object, String key, boolean needsEnglish)
            throws RuleException, JSONException {
        if (!object.has(key)) throw error(key, key + " is required");
        JSONObject values = object(object, key);
        Map<String, String> result = new LinkedHashMap<>();
        for (var keys = values.keys(); keys.hasNext();) {
            String language = keys.next();
            String text = string(values, language);
            if (language.isBlank() || text.isBlank()) throw error(key, key + " contains blank text");
            result.put(language, text);
        }
        if (needsEnglish && !result.containsKey("en")) throw error(key, key + " needs an en entry");
        if (result.isEmpty()) throw error(key, key + " must not be empty");
        return result;
    }

    private static List<String> stringList(JSONArray array, String path, boolean controlIds)
            throws RuleException, JSONException {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            Object item = array.get(i);
            if (!(item instanceof String)) throw error(path + "[" + i + "]", path + " entries must be strings");
            String value = (String) item;
            if (value.isBlank()) throw error(path + "[" + i + "]", path + " contains a blank string");
            result.add(value);
        }
        return result;
    }

    private static String string(JSONObject object, String key) throws RuleException, JSONException {
        Object value = object.get(key);
        if (!(value instanceof String)) throw error(key, key + " must be a string");
        return (String) value;
    }

    private static JSONArray array(JSONObject object, String key) throws RuleException, JSONException {
        Object value = object.get(key);
        if (!(value instanceof JSONArray)) throw error(key, key + " must be an array");
        return (JSONArray) value;
    }

    private static JSONObject object(JSONObject object, String key) throws RuleException, JSONException {
        Object value = object.get(key);
        if (!(value instanceof JSONObject)) throw error(key, key + " must be an object");
        return (JSONObject) value;
    }

    private static List<String> checkedRefs(List<String> refs, String path, Refs.Kind... allowed)
            throws RuleException {
        for (int i = 0; i < refs.size(); i++) checkedRef(refs.get(i), path + "[" + i + "]", allowed);
        return refs;
    }

    private static String checkedRef(String ref, String path, Refs.Kind... allowed) throws RuleException {
        Refs.Kind kind = Refs.kind(ref);
        boolean permitted = false;
        for (Refs.Kind candidate : allowed) if (candidate == kind) permitted = true;
        if (!permitted)
            throw error(path, kind.name().toLowerCase(java.util.Locale.ROOT) + " references are not allowed here");
        if (!Refs.valid(ref, kind)) {
            String what = switch (kind) {
                case ID -> "invalid control id ";
                case TAG -> "invalid tag reference ";
                case CLASS, OVER -> "invalid class reference ";
            };
            throw error(path, what + ref);
        }
        return ref;
    }

    private static RuleException error(String field, String message) {
        return new RuleException(field + ": " + message);
    }

    static JSONObject write(AppRule rule) {
        try {
            return writeChecked(rule);
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot write a valid rule", e);
        }
    }

    private static JSONObject writeChecked(AppRule rule) throws JSONException {
        JSONObject object = new JSONObject();
        object.put("schema", 1);
        object.put("package", rule.pkg());
        object.put("name", new JSONObject(rule.name()));
        if (!rule.scope().isEmpty()) object.put("scope", new JSONObject(rule.scope()));
        if (!rule.testedVersions().isEmpty()) object.put("testedVersions", new JSONArray(rule.testedVersions()));
        JSONArray players = new JSONArray();
        for (Player player : rule.players()) {
            JSONObject item = new JSONObject();
            if (!player.activities().isEmpty()) item.put("activities", sortedArray(player.activities()));
            item.put("pager", player.pager());
            item.put("required", new JSONArray(player.required()));
            if (!player.excluded().isEmpty()) item.put("excluded", new JSONArray(player.excluded()));
            if (player.progress() != null) item.put("progress", player.progress());
            if (!player.clickTargets().isEmpty()) item.put("clickTargets", new JSONArray(player.clickTargets()));
            if (!player.skipButtons().isEmpty()) item.put("skipButtons", new JSONArray(player.skipButtons()));
            if (player.openingActivity() != null) item.put("openingActivity", player.openingActivity());
            if (player.events() != null) {
                item.put("eventFeed", new JSONObject()
                        .put("panelClass", player.events().panelClass())
                        .put("seekPosition", player.events().seekPosition()));
            }
            players.put(item);
        }
        object.put("players", players);
        return object;
    }

    private static JSONArray sortedArray(Set<String> values) {
        List<String> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return new JSONArray(sorted);
    }
}
