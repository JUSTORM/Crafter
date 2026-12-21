package com.justorm.crafter.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.justorm.crafter.ModMetadata;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModDependencyResolverTest {
    @Test
    void loadsDependenciesBeforeDependentsAndKeepsStableOrder() {
        ModMetadata app = mod("app", "core");
        ModMetadata unrelated = mod("unrelated");
        ModMetadata core = mod("core");

        ModDependencyResolver.Resolution result =
                ModDependencyResolver.resolve(List.of(app, unrelated, core));

        assertEquals(List.of("unrelated", "core", "app"),
                result.ordered().stream().map(ModMetadata::id).toList());
        assertTrue(result.blocked().isEmpty());
    }

    @Test
    void blocksModsWithMissingDependenciesAndTheirDependents() {
        ModMetadata app = mod("app", "library");
        ModMetadata libraryUser = mod("library-user", "app");

        ModDependencyResolver.Resolution result =
                ModDependencyResolver.resolve(List.of(app, libraryUser));

        assertTrue(result.ordered().isEmpty());
        assertEquals(List.of("app", "library-user"),
                result.blocked().stream().map(ModMetadata::id).toList());
        assertTrue(result.reasons().get("app").contains("Missing dependency"));
    }

    @Test
    void detectsCyclesAndBlocksModsDependingOnThem() {
        ModMetadata first = mod("first", "second");
        ModMetadata second = mod("second", "first");
        ModMetadata dependent = mod("dependent", "first");

        ModDependencyResolver.Resolution result =
                ModDependencyResolver.resolve(List.of(first, second, dependent));

        assertTrue(result.ordered().isEmpty());
        assertEquals(List.of("first", "second", "dependent"),
                result.blocked().stream().map(ModMetadata::id).toList());
        assertTrue(result.reasons().get("first").contains("cycle"));
    }

    @Test
    void reportsDuplicateIdsWithoutRemovingFirstModFromOrder() {
        ModMetadata original = mod("shared");
        ModMetadata duplicate = mod("shared");

        ModDependencyResolver.Resolution result =
                ModDependencyResolver.resolve(List.of(original, duplicate));

        assertEquals(List.of(original), result.ordered());
        assertEquals(List.of(duplicate), result.blocked());
    }

    private static ModMetadata mod(String id, String... dependencies) {
        return new ModMetadata(id, id, "1.0", "example." + id,
                Path.of(id + ".jar"), List.of(dependencies));
    }
}
