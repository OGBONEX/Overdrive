# Minecraft version support

## Launcher

The launcher reads Mojang's official version manifest at runtime. It discovers official releases from Minecraft 1.20 onward and checks Fabric Meta before offering Fabric installation. Discovery and Fabric installation do not by themselves mean the OverDrive client mod supports that game version.

## Version-specific OverDrive client build targets

Separate Fabric Gradle targets are configured for the following releases:

| Minecraft | Java | Mappings | Fabric API | Gradle target |
|---|---:|---|---|---|
| 1.20 | 17 | Yarn 1.20+build.1 | 0.83.0+1.20 | client-1.20 |
| 1.20.1 | 17 | Yarn 1.20.1+build.10 | 0.92.13+1.20.1 | client |
| 1.20.2 | 17 | Yarn 1.20.2+build.1 | 0.91.6+1.20.2 | client-1.20.2 |
| 1.20.3 | 17 | Yarn 1.20.3+build.1 | 0.91.1+1.20.3 | client-1.20.3 |
| 1.20.4 | 17 | Yarn 1.20.4+build.3 | 0.97.3+1.20.4 | client-1.20.4 |
| 1.20.5 | 21 | Yarn 1.20.5+build.1 | 0.97.8+1.20.5 | client-1.20.5 |
| 1.20.6 | 21 | Yarn 1.20.6+build.3 | 0.100.8+1.20.6 | client-1.20.6 |
| 1.21 | 21 | Yarn 1.21+build.2 | 0.102.0+1.21 | client-1.21 |
| 1.21.1 | 21 | Yarn 1.21.1+build.3 | 0.116.19+1.21.1 | client-1.21.1 |
| 1.21.2 | 21 | Yarn 1.21.2+build.1 | 0.106.1+1.21.2 | client-1.21.2 |
| 1.21.3 | 21 | Yarn 1.21.3+build.1 | 0.114.1+1.21.3 | client-1.21.3 |
| 1.21.4 | 21 | Yarn 1.21.4+build.8 | 0.119.4+1.21.4 | client-1.21.4 |
| 1.21.5 | 21 | Yarn 1.21.5+build.1 | 0.128.2+1.21.5 | client-1.21.5 |
| 1.21.6 | 21 | Yarn 1.21.6+build.1 | 0.128.2+1.21.6 | client-1.21.6 |
| 1.21.7 | 21 | Yarn 1.21.7+build.1 | 0.129.0+1.21.7 | client-1.21.7 |
| 1.21.8 | 21 | Yarn 1.21.8+build.1 | 0.136.1+1.21.8 | client-1.21.8 |
| 1.21.9 | 21 | Yarn 1.21.9+build.1 | 0.134.1+1.21.9 | client-1.21.9 |
| 1.21.10 | 21 | Yarn 1.21.10+build.2 | 0.138.4+1.21.10 | client-1.21.10 |
| 1.21.11 | 21 | Yarn 1.21.11+build.4 | 0.141.7+1.21.11 | client-1.21.11 |
| 26.1.2 | 25 | Mojang names | 0.155.3+26.1.2 | client-26.1.2 |
| 26.2 | 25 | Mojang names | 0.160.0+26.2 | client-26.2 |
| 26.3 | 25 | Mojang names | 0.166.2+26.3 | client-26.3 |
| 26.4.1 | 25 | Mojang names | 0.169.3+26.4.1 | client-26.4.1 |

The 1.20.4+ targets use version-specific screen implementations where the Screen background-render API differs. The identity bridge uses legacy channel buffers through 1.20.4 and registered custom payload codecs from 1.20.5 onward, with matching wire-format fields for the Paper companion. The 1.21.2/1.21.3 targets use the earlier player texture API; 1.21.5 through 1.21.8 use the later `SkinTextures` API; 1.21.9+ use the asset-info player texture API. Each JAR declares a strict Minecraft version dependency and is built as a separate artifact. Never install a JAR into a different game version.

**Configured build targets are not verified gameplay support.** CI must pass for each target, then the client must be launched in the corresponding Minecraft version and the account/skin/cape flows smoke-tested before the target is promoted to supported. The current GitHub Actions jobs have been failing before a runner starts, so no successful build artifact is available yet.

## Minecraft 26.x feature parity

The 26.1.2, 26.2, 26.3 and 26.4.1 targets are partial ports. They include the title screen and OverDrive account sign-in, but do not yet include the online skin/cape renderer or Paper server identity bridge. They are not feature-equivalent to the 1.20.x/1.21.x targets.

## Mapping and toolchain split

Minecraft 1.21.11 is the final obfuscated release. Minecraft 26.1 and later are unobfuscated and require Mojang names, Java 25, and the non-remapping Loom plugin. Fabric no longer maintains Yarn mappings for 26.1+. Do not reuse pre-26.1 JARs on the 26.x line.

Official references:
- Fabric Loom plugin IDs and version split: https://docs.fabricmc.net/develop/loom/
- Fabric mapping migration: https://docs.fabricmc.net/develop/porting/mappings/
- Fabric for Minecraft 1.21.9/1.21.10: https://www.fabricmc.net/2025/09/23/1219.html
- Fabric 26.1 migration notes: https://www.fabricmc.net/2026/03/14/261.html
