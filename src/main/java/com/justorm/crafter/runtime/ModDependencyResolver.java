package com.justorm.crafter.runtime;

import com.justorm.crafter.ModMetadata;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Resolves mod dependencies while preserving discovery order where possible. */
public final class ModDependencyResolver {
    private ModDependencyResolver() {
    }

    public static Resolution resolve(List<ModMetadata> discovered) {
        Map<String, ModMetadata> byId = new LinkedHashMap<>();
        List<ModMetadata> duplicates = new ArrayList<>();
        for (ModMetadata mod : discovered) {
            if (byId.putIfAbsent(mod.id(), mod) != null) {
                duplicates.add(mod);
            }
        }

        Map<String, String> rejected = new LinkedHashMap<>();
        for (ModMetadata mod : byId.values()) {
            for (String dependency : mod.depends()) {
                if (!byId.containsKey(dependency)) {
                    rejected.put(mod.id(), "Missing dependency '" + dependency + "'");
                    break;
                }
            }
        }

        propagateRejected(byId, rejected);

        Map<String, Integer> remaining = new HashMap<>();
        Map<String, List<String>> dependents = new HashMap<>();
        for (ModMetadata mod : byId.values()) {
            if (rejected.containsKey(mod.id())) {
                continue;
            }
            remaining.put(mod.id(), mod.depends().size());
            for (String dependency : mod.depends()) {
                dependents.computeIfAbsent(dependency, ignored -> new ArrayList<>()).add(mod.id());
            }
        }

        List<ModMetadata> ordered = new ArrayList<>();
        Set<String> emitted = new HashSet<>();
        boolean progressed;
        do {
            progressed = false;
            for (ModMetadata mod : byId.values()) {
                if (remaining.getOrDefault(mod.id(), -1) == 0 && emitted.add(mod.id())) {
                    ordered.add(mod);
                    remaining.put(mod.id(), -1);
                    for (String dependent : dependents.getOrDefault(mod.id(), List.of())) {
                        remaining.computeIfPresent(dependent, (id, count) -> count - 1);
                    }
                    progressed = true;
                }
            }
        } while (progressed);

        for (ModMetadata mod : byId.values()) {
            if (!emitted.contains(mod.id()) && !rejected.containsKey(mod.id())) {
                rejected.put(mod.id(), "Dependency cycle detected or dependency is part of a cycle");
            }
        }
        propagateRejected(byId, rejected);

        List<ModMetadata> blocked = new ArrayList<>();
        for (ModMetadata mod : byId.values()) {
            if (rejected.containsKey(mod.id())) {
                blocked.add(mod);
            }
        }
        blocked.addAll(duplicates);

        return new Resolution(List.copyOf(ordered), List.copyOf(blocked), Map.copyOf(rejected));
    }

    private static void propagateRejected(
            Map<String, ModMetadata> mods, Map<String, String> rejected) {
        boolean changed;
        do {
            changed = false;
            for (ModMetadata mod : mods.values()) {
                if (rejected.containsKey(mod.id())) {
                    continue;
                }
                for (String dependency : mod.depends()) {
                    if (rejected.containsKey(dependency)) {
                        rejected.put(mod.id(), "Dependency '" + dependency + "' is unavailable");
                        changed = true;
                        break;
                    }
                }
            }
        } while (changed);
    }

    public record Resolution(
            List<ModMetadata> ordered, List<ModMetadata> blocked, Map<String, String> reasons) {
    }
}
