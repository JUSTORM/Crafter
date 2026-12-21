# Crafter

**A new Minecraft Java ModLoader**

Crafter is an experimental, version-aware mod-loading project. Its long-term goal is to provide one place for mods and compatibility layers across Minecraft Java mod-loader ecosystems.

## Project status

The current development milestone includes:

- Java-based Crafter core and JAR mod discovery.
- Validation of Crafter mod metadata.
- A graphical installer that detects the Minecraft Java game directory, lets the user choose an installed game version, and creates a Crafter profile in the official Minecraft Launcher.
- A launcher bootstrap that delegates to the normal Minecraft client entry point.
- Automated tests for mod discovery and metadata validation.

**Important:** the installer/profile is an early integration step, not a completed in-game mod loader. The profile currently starts Minecraft without loading mods. Fabric, Forge, NeoForge, Quilt, and other mod compatibility still require runtime injection and version-specific adapters. The installer itself is a Java application, but its goal is to install a profile so the game is started from the Minecraft Launcher rather than requiring the user to launch the game through a separate Java command.

## Requirements

- JDK 21
- Gradle 8.10.2 or compatible
- Minecraft Java installed through the official Minecraft Launcher

## Build and test

    gradle clean test build

The installer JAR is generated at build/libs/Crafter-0.1.0.jar. Run it with Java 21 (or open it if your operating system associates JAR files with Java). The graphical installer creates a crafter-<minecraft-version> profile under the Minecraft game directory.

For development, run:

    gradle runInstaller

The mod-discovery command-line entry point remains available with:

    gradle runCrafter

GitHub Actions runs the build and tests whenever changes are pushed to main or a pull request targets main.

## Mod discovery

Crafter scans a mods/ directory for JAR files. A Crafter mod JAR must contain a root-level crafter.mod.properties file:

    id=examplemod
    name=Example Mod
    version=1.0.0
    entrypoint=com.example.ExampleMod

The entrypoint is reserved for the upcoming runtime integration. The current milestone validates metadata and reports discovered mods.

## Compatibility roadmap

1. Core and mod metadata.
2. Runtime and lifecycle API.
3. Minecraft-version-specific launch integration and actual mod loading.
4. Compatibility adapters for existing mod-loader APIs.
5. In-game configuration and diagnostics.

Crafter is experimental. Back up worlds before testing any future in-game builds.
