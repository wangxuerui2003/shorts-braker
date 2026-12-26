package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

record Evidence(String pkg, String version, Set<String> scrolled, List<Page> pages) {
    Evidence {
        if (!AppRule.validPackage(pkg) || pages == null)
            throw new IllegalArgumentException("Evidence needs a valid package and pages");
        version = version == null ? "" : version;
        scrolled = scrolled == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(scrolled));
        pages = Collections.unmodifiableList(new ArrayList<>(pages));
    }
}
