<div align="center">

# CraftOS

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21--1.21.11-00AA00?style=for-the-badge&logo=minecraft)](https://minecraft.net)
[![Fabric](https://img.shields.io/badge/Fabric-0.18.3-CC6E3E?style=for-the-badge&logo=modrinth)](https://fabricmc.net)
[![Java](https://img.shields.io/badge/Java-21+-FF6B6B?style=for-the-badge&logo=openjdk)](https://openjdk.java.net)
[![License](https://img.shields.io/badge/License-See%20LICENSE-lightgrey?style=for-the-badge)](LICENSE.txt)

An in-game operating system for Minecraft.

</div>

## Vision

CraftOS is a unified in-game control center for Minecraft that brings mods, worlds, files, logs, diagnostics, performance monitoring, and automation into one cohesive interface.

The intended desktop mental model:
- dark gradient background
- desktop workspace
- app icons
- top bar labeled `CraftOS`
- openable windows

## Current Status

This repository currently contains the **project skeleton only**.
Core functionality and UI apps are not yet implemented.

## Quick Start

### Prerequisites
- **Minecraft**: 1.21-1.21.11
- **Fabric Loader**: 0.18.3 or higher
- **Java**: 21 or higher

### Development

```bash
./gradlew genSources
./gradlew runClient
```

### Build

```bash
./gradlew build
```

Build output will be in `build/libs/`.

## Version Information

| Component | Version |
|-----------|---------|
| **Mod Version** | 0.1.0 |
| **Minecraft Version** | 1.21-1.21.11 (default 1.21.11) |
| **Yarn Mappings** | Resolved per target |
| **Fabric Loader** | 0.18.3 |
| **Fabric API** | Resolved per target |

## License

See [`LICENSE.txt`](LICENSE.txt).
