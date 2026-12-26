package io.github.wangxuerui2003.shortsbraker;

import java.util.regex.Pattern;

final class Refs {
    enum Kind { ID, TAG, CLASS, OVER }

    private static final Pattern TAG = Pattern.compile("[A-Za-z0-9_.-]{1,120}");
    private static final Pattern CLASS = Pattern.compile(
            "[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*");

    private Refs() {}

    static Kind kind(String ref) {
        if (ref == null) return Kind.ID;
        if (ref.startsWith("tag:")) return Kind.TAG;
        if (ref.startsWith("class:")) return Kind.CLASS;
        if (ref.startsWith("over:")) return Kind.OVER;
        return Kind.ID;
    }

    static boolean valid(String ref, Kind kind) {
        if (kind == Kind.ID) return RuleJson.validId(ref);
        if (ref == null) return false;
        String prefix = kind == Kind.TAG ? "tag:" : kind == Kind.CLASS ? "class:" : "over:";
        if (!ref.startsWith(prefix)) return false;
        String name = ref.substring(prefix.length());
        if (kind == Kind.TAG) return TAG.matcher(name).matches();
        return name.length() <= 200 && CLASS.matcher(name).matches();
    }

    static boolean reference(String ref) {
        return kind(ref) != Kind.ID;
    }
}
