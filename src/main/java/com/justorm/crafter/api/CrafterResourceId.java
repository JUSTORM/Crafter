package com.justorm.crafter.api;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Stable namespaced identifier used by Crafter registries. */
public record CrafterResourceId(String namespace, String path) implements Comparable<CrafterResourceId> {
    private static final Pattern PART = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9/._-]+");

    public CrafterResourceId {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        namespace = namespace.toLowerCase(Locale.ROOT);
        path = path.toLowerCase(Locale.ROOT);
        if (!PART.matcher(namespace).matches() || !PATH.matcher(path).matches()
                || path.startsWith("/") || path.endsWith("/") || path.contains("//")) {
            throw new IllegalArgumentException("Invalid Crafter resource id: " + namespace + ":" + path);
        }
    }

    public static CrafterResourceId of(String namespace, String path) {
        return new CrafterResourceId(namespace, path);
    }

    public static CrafterResourceId parse(String value) {
        Objects.requireNonNull(value, "value");
        int separator = value.indexOf(':');
        if (separator <= 0 || separator == value.length() - 1 || value.indexOf(':', separator + 1) >= 0) {
            throw new IllegalArgumentException("Resource id must use namespace:path format: " + value);
        }
        return of(value.substring(0, separator), value.substring(separator + 1));
    }

    @Override
    public int compareTo(CrafterResourceId other) {
        return toString().compareTo(other.toString());
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
