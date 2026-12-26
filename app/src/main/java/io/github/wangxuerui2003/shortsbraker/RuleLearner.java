package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class RuleLearner {
    private static final Set<String> GENERIC = Set.of("statusBarBackground", "navigationBarBackground",
            "action_bar_root", "content", "decor_content_parent", "0_resource_name_obfuscated");
    private static final String SEEKBAR = "android.widget.SeekBar";

    record Result(Player player, Problem problem) {
        static Result success(Player player) { return new Result(player, null); }
        static Result failure(Problem problem) { return new Result(null, problem); }
    }

    private RuleLearner() {}

    static Result learn(Evidence evidence) {
        List<Page> videos = pages(evidence, Page.Kind.VIDEO);
        List<Page> comments = pages(evidence, Page.Kind.COMMENTS);
        List<Page> others = pages(evidence, Page.Kind.OTHER);
        if (videos.isEmpty()) return Result.failure(Problem.NO_STRUCTURE);
        for (Page video : videos) {
            Problem structure = structureProblem(video);
            if (structure != null) return Result.failure(structure);
        }

        List<String> shared = sharedIds(videos);
        List<String> pagers = new ArrayList<>();
        for (String id : shared) {
            boolean fills = true;
            for (Page video : videos) fills &= video.visible(id).fills(video.width(), video.height());
            if (!fills) continue;
            if (Refs.kind(id) == Refs.Kind.CLASS
                    && (!pagedInAll(id, videos) || !evidence.scrolled().contains(id))) continue;
            pagers.add(id);
        }
        if (pagers.isEmpty() || shared.size() < 2) {
            if (unscrolledPagedClass(evidence, videos)) return Result.failure(Problem.NO_SWIPE);
            return Result.failure(Problem.VIDEOS_DIFFER);
        }
        pagers.sort(pagerOrder(evidence, videos, others));

        Problem firstProblem = null;
        for (String pager : pagers) {
            Player player = candidate(evidence, videos, comments, others, shared, pager);
            if (player == null) {
                if (firstProblem == null) firstProblem = Problem.COMMENTS_LOOK_LIKE_VIDEO;
                continue;
            }
            Problem problem = check(player, videos, comments, others);
            if (problem == null) return Result.success(player);
            if (firstProblem == null) firstProblem = problem;
        }
        if (unscrolledPagedClass(evidence, videos)) return Result.failure(Problem.NO_SWIPE);
        return Result.failure(firstProblem == null ? Problem.VIDEOS_DIFFER : firstProblem);
    }

    private static boolean pagedInAll(String id, List<Page> videos) {
        for (Page page : videos) {
            Page.Node node = page.nodes().get(id);
            if (node == null || !node.paged()) return false;
        }
        return true;
    }

    private static boolean unscrolledPagedClass(Evidence evidence, List<Page> videos) {
        Set<String> common = new LinkedHashSet<>(videos.get(0).nodes().keySet());
        for (int i = 1; i < videos.size(); i++) common.retainAll(videos.get(i).nodes().keySet());
        for (String id : common) {
            if (Refs.kind(id) != Refs.Kind.CLASS || evidence.scrolled().contains(id) || !pagedInAll(id, videos))
                continue;
            boolean fills = true;
            for (Page video : videos) fills &= video.visible(id).fills(video.width(), video.height());
            if (fills) return true;
        }
        return false;
    }

    static Problem structureProblem(Page video) {
        if (video.height() <= video.width()) return Problem.VIDEOS_DIFFER;
        int count = 0;
        boolean fills = false;
        for (Page.Node node : video.nodes().values()) {
            if (generic(node.id())) continue;
            count++;
            if (node.box().fills(video.width(), video.height())) fills = true;
        }
        return !fills || count < 2 ? Problem.NO_STRUCTURE : null;
    }

    private static Player candidate(Evidence evidence, List<Page> videos, List<Page> comments,
            List<Page> others, List<String> shared, String pager) {
        Page first = videos.get(0);
        String progress = progress(videos);
        List<String> required = new ArrayList<>();
        boolean idsAvailable = false;
        for (String id : shared) if (!id.equals(pager) && Refs.kind(id) == Refs.Kind.ID) idsAvailable = true;
        boolean idsOnly = Refs.kind(pager) == Refs.Kind.ID && idsAvailable;
        List<String> preferred = new ArrayList<>();
        for (String id : shared) {
            if (id.equals(pager) || idsOnly && Refs.kind(id) != Refs.Kind.ID) continue;
            boolean absent = true;
            for (Page other : others) if (other.visible(id).present()) absent = false;
            if (absent) preferred.add(id);
        }
        preferred.sort(areaOrder(first));
        for (String id : preferred) {
            if (required.size() < 3 && largeInEveryVideo(id, videos)) required.add(id);
        }
        if (required.isEmpty()) {
            String choice = null;
            for (String id : preferred) {
                if (!id.equals(progress) && !clicksInAnyVideo(id, videos)) {
                    choice = id;
                    break;
                }
            }
            if (choice == null && !preferred.isEmpty()) choice = preferred.get(0);
            if (choice != null) required.add(choice);
        }
        if (required.isEmpty()) {
            List<String> rest = new ArrayList<>(shared);
            rest.remove(pager);
            if (idsOnly) rest.removeIf(id -> Refs.kind(id) != Refs.Kind.ID);
            rest.sort(areaOrder(first));
            if (!rest.isEmpty()) required.add(rest.get(0));
        }
        if (required.isEmpty()) return null;

        List<String> excluded = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (Page page : comments) {
            List<String> ids = new ArrayList<>();
            for (Page.Node node : page.nodes().values()) {
                String id = node.id();
                if (generic(id) || Refs.kind(id) == Refs.Kind.CLASS || presentInAny(videos, id) || used.contains(id))
                    continue;
                if (node.box().width() >= page.width() * .8 && node.box().height() >= page.height() * .2)
                    ids.add(id);
            }
            ids.sort(areaOrder(page));
            for (int i = 0; i < ids.size() && i < 2 && excluded.size() < 4; i++) {
                excluded.add(ids.get(i));
                used.add(ids.get(i));
            }
        }

        List<String> skips = skipButtons(videos);
        Player player = new Player(Set.of(), pager, required, excluded, progress,
                List.of(), skips, null, null);
        for (Page page : comments) {
            if (player.match(null, page.width(), page.height(), page) == null) continue;
            String addition = null;
            List<String> absent = new ArrayList<>();
            for (String id : shared) {
                if (!id.equals(pager) && !required.contains(id) && !page.visible(id).present()
                        && (!idsOnly || Refs.kind(id) == Refs.Kind.ID)) absent.add(id);
            }
            absent.sort(areaOrder(first));
            if (!absent.isEmpty()) addition = absent.get(0);
            if (addition == null) return null;
            required.add(addition);
            player = new Player(Set.of(), pager, required, excluded, progress, List.of(), skips, null, null);
        }
        return player;
    }

    private static Problem check(Player player, List<Page> videos, List<Page> comments, List<Page> others) {
        for (Page page : videos)
            if (player.match(null, page.width(), page.height(), page) == null) return Problem.VIDEOS_DIFFER;
        for (Page page : comments)
            if (player.match(null, page.width(), page.height(), page) != null) return Problem.COMMENTS_LOOK_LIKE_VIDEO;
        for (Page page : others)
            if (player.match(null, page.width(), page.height(), page) != null) return Problem.OTHER_LOOKS_LIKE_VIDEO;
        return null;
    }

    private static List<Page> pages(Evidence evidence, Page.Kind kind) {
        List<Page> result = new ArrayList<>();
        for (Page page : evidence.pages()) if (page.kind() == kind) result.add(page);
        return result;
    }

    private static List<String> sharedIds(List<Page> videos) {
        Set<String> ids = new LinkedHashSet<>(videos.get(0).nodes().keySet());
        for (int i = 1; i < videos.size(); i++) ids.retainAll(videos.get(i).nodes().keySet());
        List<String> result = new ArrayList<>();
        for (String id : ids) {
            if (generic(id)) continue;
            boolean present = true;
            for (Page video : videos) present &= video.visible(id).present();
            if (present) result.add(id);
        }
        return result;
    }

    private static Comparator<String> pagerOrder(Evidence evidence, List<Page> videos, List<Page> others) {
        List<String> order = new ArrayList<>(videos.get(0).nodes().keySet());
        return Comparator.<String, Boolean>comparing(id -> !evidence.scrolled().contains(id))
                .thenComparing(id -> !scrollsInAll(id, videos))
                .thenComparing(id -> fillsInOther(id, others))
                .thenComparingInt(id -> refRank(id))
                .thenComparingInt(order::indexOf);
    }

    private static boolean scrollsInAll(String id, List<Page> videos) {
        for (Page page : videos) {
            Page.Node node = page.nodes().get(id);
            if (node == null || !node.scroll()) return false;
        }
        return true;
    }

    private static boolean fillsInOther(String id, List<Page> others) {
        for (Page other : others) {
            Page.Node node = other.nodes().get(id);
            if (node != null && node.box().fills(other.width(), other.height())) return true;
        }
        return false;
    }

    private static boolean largeInEveryVideo(String id, List<Page> videos) {
        for (Page page : videos) {
            Box box = page.visible(id);
            if (box.width() * box.height() < page.width() * page.height() * .2) return false;
        }
        return true;
    }

    private static boolean clicksInAnyVideo(String id, List<Page> videos) {
        for (Page page : videos) {
            Page.Node node = page.nodes().get(id);
            if (node != null && node.click()) return true;
        }
        return false;
    }

    private static Comparator<String> areaOrder(Page page) {
        List<String> order = new ArrayList<>(page.nodes().keySet());
        return Comparator.<String>comparingInt(id -> {
            Box box = page.visible(id);
            return box.width() * box.height();
        }).reversed().thenComparingInt(id -> refRank(id)).thenComparingInt(order::indexOf);
    }

    private static int refRank(String id) {
        return switch (Refs.kind(id)) {
            case ID -> 0;
            case TAG -> 1;
            case CLASS -> 2;
            case OVER -> 3;
        };
    }

    private static boolean presentInAny(List<Page> pages, String id) {
        for (Page page : pages) if (page.visible(id).present()) return true;
        return false;
    }

    private static String progress(List<Page> videos) {
        List<String> seekBars = new ArrayList<>();
        List<String> named = new ArrayList<>();
        for (Page page : videos) {
            for (Page.Node node : page.nodes().values()) {
                String id = node.id();
                if (generic(id) || Refs.kind(id) == Refs.Kind.TAG || Refs.kind(id) == Refs.Kind.OVER
                        || !Player.isBar(page.seekable(id), page.width(), page.height())) continue;
                String lower = id.toLowerCase(Locale.ROOT);
                boolean namedSeek = lower.contains("seek") || lower.contains("scrub")
                        || lower.contains("time_bar") || lower.contains("timebar");
                if (node.seek().present() || SEEKBAR.equals(node.type())) {
                    if (!seekBars.contains(id)) seekBars.add(id);
                } else if (namedSeek && !named.contains(id)) named.add(id);
            }
        }
        if (!seekBars.isEmpty()) return seekBars.get(0);
        return named.isEmpty() ? null : named.get(0);
    }

    private static List<String> skipButtons(List<Page> videos) {
        List<String> result = new ArrayList<>();
        for (Page page : videos) {
            for (Page.Node node : page.nodes().values()) {
                if (!node.click() || Refs.kind(node.id()) != Refs.Kind.ID || result.contains(node.id())
                        || result.size() == 6) continue;
                String name = node.id();
                int slash = name.indexOf(":id/");
                if (slash >= 0) name = name.substring(slash + 4);
                for (String part : name.toLowerCase(Locale.ROOT).split("_")) {
                    if (part.equals("next") || part.equals("prev") || part.equals("previous")) {
                        result.add(node.id());
                        break;
                    }
                }
            }
        }
        return result;
    }

    static boolean generic(String id) {
        return id.startsWith("android:id/") || GENERIC.contains(id);
    }
}
