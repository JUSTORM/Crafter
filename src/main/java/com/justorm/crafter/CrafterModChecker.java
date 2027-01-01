package com.justorm.crafter;

import com.justorm.crafter.runtime.ModDependencyResolver;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Read-only checks for duplicate IDs and missing/cyclic Crafter mod dependencies. */
public final class CrafterModChecker {
    private CrafterModChecker() {
    }

    public static List<Issue> check(Path gameDirectory) throws IOException {
        Path modsDirectory = gameDirectory.toAbsolutePath().normalize().resolve("mods");
        List<Issue> issues = new ArrayList<>();
        List<ModMetadata> nativeMods = ModDiscovery.discover(modsDirectory);
        Set<String> ids = new HashSet<>();
        for (ModMetadata mod : nativeMods) {
            if (!ids.add(mod.id())) {
                issues.add(new Issue(Severity.ERROR, mod.id(),
                        "Hay más de un mod Crafter con este ID."));
            }
        }

        ModDependencyResolver.Resolution resolution = ModDependencyResolver.resolve(nativeMods);
        for (ModMetadata blocked : resolution.blocked()) {
            String reason = resolution.reasons().getOrDefault(blocked.id(), "ID duplicado");
            issues.add(new Issue(Severity.ERROR, blocked.id(), reason));
        }

        List<FabricModActivationManager.Entry> fabricMods =
                FabricModActivationManager.open(gameDirectory).list("", ModListManager.Filter.TODOS);
        Set<String> allIds = new HashSet<>(ids);
        for (FabricModActivationManager.Entry mod : fabricMods) {
            if (!allIds.add(mod.id())) {
                issues.add(new Issue(Severity.WARNING, mod.id(),
                        "El ID aparece tanto en la lista de mods Crafter como en la de Fabric."));
            }
            for (String dependency : mod.depends()) {
                if (!dependency.equals("minecraft") && !dependency.equals("java")
                        && !dependency.equals("fabricloader") && !allIds.contains(dependency)
                        && fabricMods.stream().noneMatch(candidate -> candidate.id().equals(dependency))) {
                    issues.add(new Issue(Severity.WARNING, mod.id(),
                            "Dependencia Fabric no encontrada en la carpeta mods: " + dependency));
                }
            }
        }
        return List.copyOf(issues);
    }

    public enum Severity { WARNING, ERROR }

    public record Issue(Severity severity, String modId, String message) {
    }
}
