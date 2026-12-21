# Crafter

**A new Minecraft Java ModLoader**

Crafter is an experimental, version-aware mod-loading project. Its long-term goal is to provide one place for mods and compatibility layers across Minecraft Java mod-loader ecosystems.

## Project status

This repository currently contains the first standalone foundation:

- Java-based Crafter core.
- Discovery and validation of `.jar` mod files.
- A small public mod API.
- Automated tests for mod discovery and metadata validation.
- A GitHub Actions workflow that builds the project and publishes the JAR artifact.

**Important:** this first milestone is not yet an in-game Minecraft loader. It does not inject into Minecraft, launch the game, or guarantee that Fabric, Forge, NeoForge, Quilt, or other mods can run unchanged. Those integrations require version-specific adapters and compatibility work.

## Requirements

- JDK 21
- Gradle 8.10.2 or compatible

## Build and test

    gradle clean test build

The library JAR is generated in `build/libs/`.

GitHub Actions runs the same build and test tasks whenever changes are pushed to `main` or a pull request targets `main`.

## Mod discovery

Crafter scans a `mods/` directory for JAR files. A Crafter mod JAR must contain a root-level `crafter.mod.properties` file:

    id=examplemod
    name=Example Mod
    version=1.0.0
    entrypoint=com.example.ExampleMod

The entrypoint is reserved for the upcoming runtime integration. The current milestone validates metadata and reports discovered mods.

## Compatibility roadmap

1. Core and mod metadata.
2. Runtime and lifecycle API.
3. Minecraft-version-specific launch integration.
4. Compatibility adapters for existing mod-loader APIs.
5. In-game configuration and diagnostics.

Crafter is experimental. Back up worlds before testing any future in-game builds.
