package dev.ironvault.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * A crafting plan as a tree for the preview: the request at the top, under each crafted thing the ingredients its
 * pattern takes for the amount needed there, down to what comes from storage or is missing. Flattened in reading order
 * with each node's depth, so the window can fold branches away.
 * <p>
 * Big plans are pruned: a crafted item already shown is shown again only as a reference (its branch isn't repeated),
 * the tree stops at {@link #MAX_DEPTH} levels and {@link #MAX_NODES} nodes (the last node then says so).
 */
public final class PlanTree {
    public static final int MAX_NODES = 1000;
    public static final int MAX_DEPTH = 24;

    /** Crafted here, with its ingredients under it. */
    public static final int CRAFTED = 0;
    /** Taken from storage. */
    public static final int STORAGE = 1;
    /** Not enough in storage, and nothing to craft it from. */
    public static final int MISSING = 2;
    /** Crafted, and its branch is shown further up. */
    public static final int SHOWN_ABOVE = 3;
    /** The tree was cut short here (too deep, or too many nodes). */
    public static final int CUT = 4;

    public record Node(Resource resource, long amount, int depth, int kind) {
    }

    private PlanTree() {
    }

    public static List<Node> build(CraftingPlan plan, Resource target, long amount) {
        Map<Resource, PatternData> makes = new HashMap<>();
        for (CraftingPlan.Step step : plan.steps) makes.putIfAbsent(step.pattern().mainOutput(), step.pattern());
        List<Node> nodes = new ArrayList<>();
        visit(nodes, makes, plan.missing, new HashSet<>(), target, amount, 0);
        return nodes;
    }

    private static void visit(List<Node> nodes, Map<Resource, PatternData> makes, Map<Resource, Long> missing, Set<Resource> shown,
                              Resource resource, long amount, int depth) {
        if (nodes.size() >= MAX_NODES) return;
        if (nodes.size() == MAX_NODES - 1) {
            nodes.add(new Node(resource, amount, depth, CUT));
            return;
        }
        PatternData pattern = makes.get(resource);
        if (pattern == null) {
            nodes.add(new Node(resource, amount, depth, missing.containsKey(resource) ? MISSING : STORAGE));
            return;
        }
        if (!shown.add(resource)) {
            nodes.add(new Node(resource, amount, depth, SHOWN_ABOVE));
            return;
        }
        if (depth >= MAX_DEPTH) {
            nodes.add(new Node(resource, amount, depth, CUT));
            return;
        }
        nodes.add(new Node(resource, amount, depth, CRAFTED));
        long per = Math.max(1, pattern.mainAmount());
        long crafts = (amount + per - 1) / per;
        for (Map.Entry<Resource, Long> e : pattern.ingredients().entrySet()) {
            visit(nodes, makes, missing, shown, e.getKey(), e.getValue() * crafts, depth + 1);
        }
    }
}
