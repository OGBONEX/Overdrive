# Minecraft version support

## Launcher

The launcher reads Mojang's official version manifest at runtime. It discovers official releases from Minecraft 1.20 onward and checks Fabric Meta before offering Fabric installation. Discovery and Fabric installation do not by themselves mean the OverDrive client mod supports that game version.

## Version-specific OverDrive client builds

The repository now has separate Fabric Gradle targets for these obfuscated Minecraft releases:

| Minecraft | Java | Mappings | Fabric API | Gradle target |
|---|---:|---|---|---|
| 1.20.1 | 17 | Yarn 1.20.1+build.10 | 0.92.13+1.20.1 | client |
| 1.20.4 | 17 | Yarn 1.20.4+build.3 | 0.97.3+1.20.4 | client-1.20.4 |
| 1.20.5 | 21 | Yarn 1.20.5+build.1 | 0.97.8+1.20.5 | client-1.20.5 |
| 1.20.6 | 21 | Yarn 1.20.6+build.3 | 0.100.8+1.20.6 | client-1.20.6 |
| 1.21.1 | 21 | Yarn 1.21.1+build.3 | 0.116.19+1.21.1 | client-1.21.1 |
| 1.21.4 | 21 | Yarn 1.21.4+build.8 | 0.119.4+1.21.4 | client-1.21.4 |
| 1.21.5 | 21 | Yarn 1.21.5+build.1 | 0.128.2+1.21.5 | client-1.21.5 |
| 1.21.8 | 21 | Yarn 1.21.8+build.1 | 0.136.1+1.21.8 | client-1.21.8 |
| 1.21.11 | 21 | Yarn 1.21.11+build.4 | 0.141.7+1.21.11 | client-1.21.11 |

The 1.20.4+ targets use version-specific screen implementations where the Screen background-render API differs. The 1.21.11 target also uses its newer `SkinTextures`/asset-info API and a separate texture registration path; older player texture mixins are excluded from that target. Each JAR declares a strict Minecraft version dependency and is built as a separate artifact. Never install a JAR into a different game version.

**Build targets are not yet equivalent to verified gameplay support.** CI must pass for each target, then the client must be launched in the corresponding Minecraft version and the account/skin/cape flows smoke-tested before the target is promoted to supported.

| 26.4.1 | 25 | Mojang names (unobfuscated) | 0.169.3+26.4.1 | client-26.4.1 |

The 26.4.1 build is a **partial port**: it includes the title screen and OverDrive account sign-in, but the online skin/cape renderer and server identity bridge are not included yet. Do not treat it as feature-equivalent to the older builds.

## Remaining version family

Minecraft 1.21.11 is the final obfuscated release and has its own build target. Minecraft 26.1 and later are unobfuscated and require Mojang names, Java 25, the non-remapping Loom plugin, and a separate code migration. The initial 26.4.1 target is deliberately partial until the texture and server-payload systems are ported. Fabric no longer maintains Yarn mappings for 26.1+. Do not reuse pre-26.1 JARs on the 26.x line.

Official references:
- Fabric Loom plugin IDs and version split: https://docs.fabricmc.net/develop/loom/
- Fabric mapping migration: https://docs.fabricmc.net/develop/porting/mappings/
- Fabric 26.1 migration notes: https://www.fabricmc.net/2026/03/14/261.html
