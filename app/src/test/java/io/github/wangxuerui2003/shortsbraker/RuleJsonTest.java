package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public final class RuleJsonTest {
    private static JSONObject valid() throws Exception {
        JSONObject player = new JSONObject()
                .put("pager", "pager")
                .put("required", new JSONArray().put("player"));
        return new JSONObject()
                .put("schema", 1)
                .put("package", "com.example.video")
                .put("name", new JSONObject().put("en", "Example"))
                .put("players", new JSONArray().put(player));
    }

    private static JSONObject player(JSONObject rule) throws Exception {
        return rule.getJSONArray("players").getJSONObject(0);
    }

    private static void reject(JSONObject rule, String problem) {
        try {
            RuleJson.read(rule);
            fail("accepted rule with " + problem);
        } catch (RuleException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains(problem));
        }
    }

    @Test public void unknownKey() throws Exception {
        JSONObject rule = valid();
        rule.put("surprise", true);
        reject(rule, "surprise");
    }

    @Test public void wrongSchema() throws Exception {
        JSONObject rule = valid();
        rule.put("schema", 2);
        reject(rule, "schema");
    }

    @Test public void missingSchema() throws Exception {
        JSONObject rule = valid();
        rule.remove("schema");
        reject(rule, "schema");
    }

    @Test public void wrongTypesAreNotCoerced() throws Exception {
        JSONObject schema = valid();
        schema.put("schema", "1");
        reject(schema, "schema");
        JSONObject pager = valid();
        player(pager).put("pager", 42);
        reject(pager, "pager");
    }

    @Test public void missingPager() throws Exception {
        JSONObject rule = valid();
        player(rule).remove("pager");
        reject(rule, "pager");
    }

    @Test public void emptyRequired() throws Exception {
        JSONObject rule = valid();
        player(rule).put("required", new JSONArray());
        reject(rule, "required");
    }

    @Test public void badPackages() throws Exception {
        JSONObject relative = valid();
        relative.put("package", "../evil");
        reject(relative, "package");
        JSONObject slash = valid();
        slash.put("package", "a/b.c");
        reject(slash, "package");
    }

    @Test public void badId() throws Exception {
        JSONObject rule = valid();
        player(rule).put("pager", "bad/id");
        reject(rule, "invalid control id");
    }

    @Test public void tooManyPlayers() throws Exception {
        JSONObject rule = valid();
        JSONObject first = player(rule);
        JSONArray players = new JSONArray();
        for (int i = 0; i < 17; i++) players.put(new JSONObject(first.toString()));
        rule.put("players", players);
        reject(rule, "16");
    }

    @Test public void nameWithoutEnglish() throws Exception {
        JSONObject rule = valid();
        rule.put("name", new JSONObject().put("zh", "示例"));
        reject(rule, "en");
    }

    @Test public void eventFeedWithExcluded() throws Exception {
        JSONObject rule = valid();
        JSONObject player = player(rule);
        player.put("activities", new JSONArray().put("com.example.video.Feed"));
        player.put("excluded", new JSONArray().put("sheet"));
        player.put("eventFeed", new JSONObject()
                .put("panelClass", "androidx.recyclerview.widget.RecyclerView")
                .put("seekPosition", 0.905));
        reject(rule, "excluded");
    }
    @Test public void referencesAreValidatedPerField() throws Exception {
        JSONObject rule = valid();
        JSONObject player = player(rule);
        player.put("pager", "class:androidx.recyclerview.widget.RecyclerView");
        player.put("required", new JSONArray().put("tag:VideoTab").put("class:android.view.ViewGroup"));
        player.put("excluded", new JSONArray().put("over:android.widget.LinearLayout"));
        player.put("progress", "class:android.widget.SeekBar");
        RuleJson.read(rule);

        JSONObject overPager = valid();
        player(overPager).put("pager", "over:android.widget.FrameLayout");
        reject(overPager, "not allowed");
        JSONObject classExcluded = valid();
        player(classExcluded).put("excluded", new JSONArray().put("class:android.view.ViewGroup"));
        reject(classExcluded, "not allowed");
        JSONObject tagProgress = valid();
        player(tagProgress).put("progress", "tag:VideoTab");
        reject(tagProgress, "not allowed");
        JSONObject click = valid();
        player(click).put("clickTargets", new JSONArray().put("tag:VideoTab"));
        reject(click, "not allowed");
        JSONObject skip = valid();
        player(skip).put("skipButtons", new JSONArray().put("class:android.view.View"));
        reject(skip, "not allowed");

        JSONObject badTag = valid();
        player(badTag).put("pager", "tag:bad/tag");
        reject(badTag, "invalid tag reference");
        JSONObject badClass = valid();
        player(badClass).put("pager", "class:android..View");
        reject(badClass, "invalid class reference");
    }

}
