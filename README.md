# Modrinth IntelliJ Plugin Sample

An IntelliJ Platform plugin scaffold based on
[JetBrains' IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template).

It embeds two independently buildable Kotlin libraries as **Gradle composite builds**:

- `libraries/modrinth-kt` — the `dev.modrinthkt:modrinth-kt` Modrinth API client.
- `libraries/remotezip` — the `dev.remotezip:remotezip` HTTP range-based ZIP reader.

Both libraries are kept as source projects (including their tests) rather than copied JARs.
Gradle substitutes their module coordinates with the included builds, so edits to either
library are picked up by the plugin without publishing to Maven Local.

## Requirements

- JDK 25 (the Gradle wrapper and Kotlin compiler toolchains are configured for JDK 25).
- IntelliJ IDEA 2026.2.5 or a compatible IntelliJ-based IDE.
- Internet access on the first build to resolve Gradle and IntelliJ Platform dependencies.

## Build and run

```bash
./gradlew build
./gradlew runIde
```

On Windows, use `gradlew.bat`.

In the sandbox IDE, open **Tools → Inspect Modrinth and Remote ZIP**. The sample fetches
the public Modrinth `fabric-api` project metadata and inspects the central directory of
a ZIP URL you provide. The ZIP server must support HTTP byte-range requests.

## Composite build wiring

`settings.gradle.kts` includes both helper projects. `modrinth-kt` has an explicit
dependency substitution because its published artifact ID (`modrinth-kt`) differs
from its Gradle subproject name (`modrinth-sdk`). `remotezip` uses Gradle's default
group/project-name substitution.

The plugin's `build.gradle.kts` declares the matching module coordinates as regular
`implementation` dependencies.

## Version configuration

- Kotlin Gradle Plugin: **2.5.0**
- Java/Kotlin toolchain and bytecode target: **25**
- Gradle wrapper: **9.9.4**
- IntelliJ Platform Gradle Plugin: **2.20.1**
- Target IDE: **IntelliJ IDEA 2026.2.5**

The included libraries retain their own Gradle builds and version catalogs. Their Kotlin
version catalogs already specify Kotlin 2.5.0 and their JVM toolchains target Java 25.
