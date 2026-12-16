# remotezip

An asynchronous Kotlin/JVM library for inspecting and reading ZIP archives over HTTP(S). It uses HTTP `Range` requests to fetch only the archive metadata and entry data that you request, with Ktor and Kotlin coroutines.

| Component | Version |
|---|---:|
| Kotlin | 2.4.21 |
| JVM toolchain | JDK 25 |
| Ktor | 3.6.0 |
| kotlinx.coroutines | 1.11.0 |
| Gradle wrapper | 9.8.0 |

## Quick start

```kotlin
import dev.remotezip.RemoteZip
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    RemoteZip.open("https://example.com/archive.zip").use { zip ->
        zip.entries.forEach { println("${it.name} (${it.size} bytes)") }

        val readme = zip.readText("README.txt")
        println(readme)
    }
}
```

`RemoteZip.open` is a suspending function. The server must support byte-range requests (`206 Partial Content`). The library owns and closes the HTTP client it creates; if you provide your own client in the configuration block, its lifecycle remains yours.

## Open and run the project in IntelliJ IDEA

### Prerequisites

- IntelliJ IDEA with a Kotlin plugin that supports Kotlin 2.4.
- JDK 25. The Gradle Foojay toolchain resolver can download it automatically if it is not installed.
- An internet connection for the initial Gradle/JDK/dependency downloads and for the live examples.

Open the extracted `remotezip` directory (the one containing `settings.gradle.kts`) in IntelliJ and allow Gradle to import the project. The Gradle wrapper downloads Gradle 9.8.0.

### Run examples

Shared run configurations are included in `.run/`:

| Configuration | Task |
|---|---|
| **Run examples** | `:examples:run` |
| **Test RemoteZip** | `:remotezip:test` |
| **Publish RemoteZip to Maven Local** | `:remotezip:publishToMavenLocal` |

The examples use a small public GitHub ZIP archive and demonstrate listing metadata, reading an entry, and streaming an entry in chunks.

From a terminal in the project directory:

```bash
./gradlew :examples:run
./gradlew :remotezip:test
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

## Use the library in another Gradle project

The library coordinates are `dev.remotezip:remotezip:1.0.0`.

### Option A — Maven Local

Run:

```bash
./gradlew :remotezip:publishToMavenLocal
```

Then add Maven Local and the dependency to the consuming project's `build.gradle.kts`:

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("dev.remotezip:remotezip:1.0.0")
}
```

### Option B — composite build

If the `remotezip` project is next to your application project, add this to the application's `settings.gradle.kts`:

```kotlin
includeBuild("../remotezip") {
    dependencySubstitution {
        substitute(module("dev.remotezip:remotezip")).using(project(":remotezip"))
    }
}
```

Then declare `implementation("dev.remotezip:remotezip:1.0.0")` as usual.

## API overview

- `RemoteZip.open(url) { ... }` opens the archive and reads its central directory.
- `zip.entries`, `zip.names`, `zip.comment`, and `zip.archiveSize` expose archive metadata.
- `zip.entry(name)` and `zip[name]` look up entries by exact path.
- `zip.read(name)` and `zip.readText(name)` download an entry into memory.
- `zip.stream(name)` returns a cold `Flow<ByteArray>` for chunked processing without holding the entire uncompressed entry in memory.
- `zip.readEach { entry, bytes -> ... }` reads entries one by one, skipping directories.
- The configuration DSL supports custom headers, bearer/basic authentication, request customization, and HTTP client configuration.

The library targets JVM 25 and uses Kotlin's official code style. The implementation and public API are kept unchanged from the supplied RemoteZip source; this update focuses on build structure, dependency/toolchain versions, tests, examples, run configurations, and project documentation.
