package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class RulebookTest {
    private static AppRule rule(String pkg, String label) {
        Player player = new Player(Set.of(), "pager", List.of("player"), List.of(), null,
                List.of(), List.of(), null, null);
        return new AppRule(pkg, Map.of("en", label), Map.of(), List.of(), List.of(player));
    }

    @Test public void userRuleReplacesBuiltIn() {
        AppRule builtIn = rule("com.example.video", "built in");
        AppRule user = rule("com.example.video", "user");
        Rulebook book = new Rulebook(List.of(builtIn), List.of(user));
        assertSame(user, book.find("com.example.video"));
        assertSame(builtIn, book.builtIn("com.example.video"));
        assertTrue(book.isCustom("com.example.video"));
    }

    @Test public void removalRestoresBuiltIn() {
        AppRule builtIn = rule("com.example.video", "built in");
        AppRule user = rule("com.example.video", "user");
        Rulebook withUser = new Rulebook(List.of(builtIn), List.of(user));
        assertSame(user, withUser.find("com.example.video"));
        Rulebook withoutUser = new Rulebook(List.of(builtIn), List.of());
        assertSame(builtIn, withoutUser.find("com.example.video"));
        assertFalse(withoutUser.isCustom("com.example.video"));
    }

    @Test public void prefixPackagesDoNotMatch() {
        AppRule rule = rule("com.example.video", "built in");
        Rulebook book = new Rulebook(List.of(rule), List.of());
        assertSame(rule, book.find("com.example.video"));
        assertNull(book.find("com.example"));
        assertNull(book.find("com.example.video.extra"));
    }

    @Test public void stableOrderPlacesUserOnlyRulesAfterBuiltInsSorted() {
        AppRule first = rule("com.example.one", "one");
        AppRule second = rule("com.example.two", "two");
        AppRule extraZ = rule("com.example.zzz", "zzz");
        AppRule extraA = rule("com.example.aaa", "aaa");
        Rulebook book = new Rulebook(List.of(first, second), List.of(extraZ, extraA));
        assertEquals(List.of(first, second, extraA, extraZ), book.all());
        assertEquals(Set.of(first.pkg(), second.pkg(), extraA.pkg(), extraZ.pkg()), book.packages());
    }
}
