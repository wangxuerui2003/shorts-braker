package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class BundledRulesTest {
    @Test public void everyAssetParsesAndUsesPackageFileName() throws Exception {
        assertTrue(!RuleAssets.files().isEmpty());
        for (var file : RuleAssets.files()) {
            AppRule rule = RuleJson.parse(new String(java.nio.file.Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(rule.pkg() + ".json", file.getFileName().toString());
        }
    }

    @Test public void everyAssetHasEnglishName() throws Exception {
        for (AppRule rule : RuleAssets.all()) assertNotNull(rule.name().get("en"));
    }

    @Test public void writeParseRoundTripsToEqualRule() throws Exception {
        for (AppRule rule : RuleAssets.all())
            assertEquals(rule, RuleJson.parse(RuleJson.write(rule).toString()));
    }
}
