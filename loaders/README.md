# Other loader ports

The Fabric client remains the primary implementation. Forge, NeoForge and Quilt require separate compatible ports; a Fabric jar is not automatically a Forge or NeoForge mod.

The build workflow discovers standalone Gradle projects at:

- loaders/forge/<minecraft-version>/build.gradle
- loaders/neoforge/<minecraft-version>/build.gradle
- loaders/quilt/<minecraft-version>/build.gradle

Each project must include its own settings.gradle, loader metadata, dependencies and source/resources. Configure its Gradle build to produce exactly one distributable jar in build/libs (sources, dev and javadoc jars are ignored). Use a toolchain compatible with the target Minecraft version. The workflow currently provisions Java 25 and Gradle 9.2.1; adjust per port if the loader requires older versions.

Successful builds are uploaded to the other-loader-distribution release as overdrive-<loader>-<minecraft-version>.jar. The launcher installer can resolve these assets by exact loader and game version. A successful build is not proof of in-game compatibility. No other-loader ports are included by this pipeline alone.
