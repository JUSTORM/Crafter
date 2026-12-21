# Crafter

**A new Minecraft Java ModLoader**

Crafter is an experimental, version-aware mod-loading project. Its long-term goal is to provide one place for mods and compatibility layers across Minecraft Java mod-loader ecosystems.

## Current implementation

- Java 21 core and JAR mod discovery.
- Validation of Crafter mod metadata.
- Public Crafter API: `CrafterMod` and `CrafterContext`.
- Runtime initialization of Crafter API mods before the Minecraft client starts.
- Isolated class loader per mod, duplicate mod-ID detection, and per-mod error reporting.
- Graphical installer that creates a Crafter profile in the official Minecraft Launcher.
- Automated Gradle build and tests through GitHub Actions.

**Compatibility status:** this is the first executable Crafter mod runtime, not yet a complete in-game modding API. Crafter mods can currently run Java initialization code, but there are not yet Minecraft gameplay hooks, registries, event buses, rendering hooks, or mappings. Existing Fabric, Forge, NeoForge, and Quilt mods are not compatible yet; each ecosystem needs a dedicated adapter and version-specific integration.

## Requirements

- JDK 21
- Gradle 8.10.2 or compatible
- Minecraft Java installed through the official Minecraft Launcher

## Build and test

    gradle clean test build

The installer JAR is generated at `build/libs/Crafter-0.1.0.jar`. Run it with Java 21 (or open it if your operating system associates JAR files with Java). The installer creates a `crafter-<minecraft-version>` profile under the Minecraft game directory.

For development:

    gradle runInstaller
    gradle runCrafter

GitHub Actions builds and tests changes pushed to `main` and pull requests targeting `main`.

## Creating a Crafter mod

Create a JAR containing a root-level `crafter.mod.properties` file:

    id=examplemod
    name=Example Mod
    version=1.0.0
    entrypoint=com.example.ExampleMod

The entrypoint class must have a public no-argument constructor and implement `com.justorm.crafter.api.CrafterMod`:

    package com.example;

    import com.justorm.crafter.api.CrafterContext;
    import com.justorm.crafter.api.CrafterMod;

    public final class ExampleMod implements CrafterMod {
        @Override
        public void onInitialize(CrafterContext context) {
            context.logger().info("ExampleMod initialized!");
        }
    }

Put the JAR in the Minecraft `mods/` directory. Crafter will discover it, create its class loader, and call `onInitialize` before handing control to the Minecraft client. The current API exposes the Crafter version, mods directory, and logger through `CrafterContext`.

## Next engineering milestones

1. Add Minecraft-version-specific game hooks and a stable event/lifecycle API.
2. Add registries and safe client/server initialization phases.
3. Add version adapters and compatibility bridges for existing mod-loader APIs.
4. Add in-game configuration and diagnostics.

Crafter is experimental. Back up worlds before testing development builds.
