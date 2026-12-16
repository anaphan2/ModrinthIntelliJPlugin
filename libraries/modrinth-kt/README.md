# modrinth-kt

An asynchronous, DSL-driven Kotlin SDK for the [Modrinth API v2](https://docs.modrinth.com/api/)
(Labrinth `v2.7.0`). Every call is a `suspend` function on top of a Ktor client with the **CIO** engine.

> Unofficial community project, not affiliated with Modrinth.

| Component          | Version            |
|--------------------|--------------------|
| Kotlin             | 2.4.21             |
| JVM (latest LTS)   | JDK 25             |
| Ktor (client, CIO) | 3.6.0              |
| kotlinx.serialization | 1.11.0          |
| kotlinx.coroutines | 1.11.0             |
| Gradle (wrapper)   | 9.8.0              |

```kotlin
ModrinthClient {
    userAgent = "alice/my-launcher/1.0.0 (alice@example.com)"
}.use { client ->
    val hits = client.projects.search {
        query = "sodium"
        sortBy = SearchIndex.DOWNLOADS
        facets {
            projectType(ProjectType.MOD)
            loader("fabric", "quilt")     // fabric OR quilt
            version("1.21.4")             // AND 1.21.4
        }
    }
    hits.hits.forEach { println("${it.title}: ${it.downloads} downloads") }
}
```

---

## 1. Open and run the project in IntelliJ IDEA

### Prerequisites

* **IntelliJ IDEA** (Community or Ultimate), a recent version whose bundled Kotlin plugin supports
  Kotlin 2.4 (update the IDE if it complains, see Troubleshooting).
* **JDK 25.** You don't have to install it manually: the build uses a Gradle *toolchain* with the
  Foojay resolver, so Gradle downloads JDK 25 automatically on first build. If you prefer to
  install it yourself: *File ▸ Project Structure ▸ SDKs ▸ + ▸ Download JDK…*, choose version **25**
  (e.g. Temurin or Corretto).
* An internet connection (Gradle, JDK and libraries are downloaded on first import).

### Steps

1. Unzip `modrinth-kt.zip`.
2. In IntelliJ choose **File ▸ Open…** and select the **`modrinth-kt`** folder (the one containing
   `settings.gradle.kts`). Click **Trust Project** when asked.
3. Wait for the Gradle import to finish (progress bar at the bottom right). The first import downloads
   Gradle 9.8.0 through the wrapper.
4. Check the Gradle JVM: **Settings ▸ Build, Execution, Deployment ▸ Build Tools ▸ Gradle ▸ Gradle JVM**.
   Any JDK 17 or newer works for *running Gradle itself* (JDK 25 is fine too). The code is compiled with
   JDK 25 through the toolchain.
5. Set the project SDK: **File ▸ Project Structure ▸ Project ▸ SDK** → JDK 25 (download it there if the
   list is empty; after the first Gradle build the auto-provisioned JDK also shows up).

### Run the examples

Three shared run configurations are checked in under `.run/` and appear in the run-configuration
drop-down (top right) after import:

| Configuration                | What it does                                                       |
|------------------------------|--------------------------------------------------------------------|
| **Run examples**             | `:examples:run` – calls the live Modrinth API and prints results   |
| **Test SDK**                 | `:modrinth-sdk:test` – unit tests (no network needed)              |
| **Publish SDK to Maven Local** | `:modrinth-sdk:publishToMavenLocal` – see section 2              |

Alternatively open `examples/src/main/kotlin/dev/modrinthkt/examples/Main.kt` and click the green ▶ next
to `fun main()`.

Or from a terminal inside the project folder:

```bash
./gradlew :examples:run        # Windows: gradlew.bat :examples:run
./gradlew :modrinth-sdk:test
```

The examples are read-only and need no token. To also run the authenticated example, add an environment
variable `MODRINTH_TOKEN` to the run configuration (*Edit Configurations ▸ Environment variables*), using a
personal access token from <https://modrinth.com/settings/account>.

> **Before publishing anything of your own, change the `userAgent` string** in `Main.kt`.
> Modrinth blocks clients that don't identify themselves uniquely.

### Troubleshooting

* *"Unsupported class file major version 69"* or *"Cannot find a Java installation … languageVersion=25"*:
  the toolchain could not find or download JDK 25. Install JDK 25 as described above and re-sync Gradle
  (Gradle tool window ▸ ⟳).
* *Kotlin 2.4 not supported by the IDE*: update IntelliJ IDEA / its Kotlin plugin.
* *HTTP 403 or 429 from Modrinth*: a missing/generic user agent, or the rate limit (300 requests per minute).
  The client already waits out short rate limits automatically.

---

## 2. Use the SDK in a new IntelliJ IDEA project

The SDK is a regular Gradle library (`dev.modrinthkt:modrinth-kt:1.0.0`). Choose one of the following.

### Option A – install into Maven Local (recommended)

1. In the `modrinth-kt` project run the **Publish SDK to Maven Local** configuration (or
   `./gradlew :modrinth-sdk:publishToMavenLocal`). This installs the library into `~/.m2/repository`.
2. Create your project: **File ▸ New ▸ Project…** → **Kotlin** generator → build system **Gradle**,
   Gradle DSL **Kotlin**, JDK **25**.
3. Edit its `build.gradle.kts`:

   ```kotlin
   plugins {
       kotlin("jvm") version "2.4.21"
   }

   repositories {
       mavenLocal()        // where step 1 installed the SDK
       mavenCentral()
   }

   dependencies {
       implementation("dev.modrinthkt:modrinth-kt:1.0.0")
   }

   kotlin {
       jvmToolchain(25)
   }
   ```

   Ktor, CIO, kotlinx.serialization and coroutines arrive transitively; you don't need to declare them.
4. Click the Gradle **Sync** button (the elephant icon / ⟳) and write code (see below).

### Option B – composite build (edit the SDK and your app together)

Keep both folders side by side and add this to your new project's `settings.gradle.kts`:

```kotlin
includeBuild("../modrinth-kt") {
    dependencySubstitution {
        substitute(module("dev.modrinthkt:modrinth-kt")).using(project(":modrinth-sdk"))
    }
}
```

Then declare `implementation("dev.modrinthkt:modrinth-kt:1.0.0")` as above (no `mavenLocal()` needed).

### A first program

`src/main/kotlin/Main.kt`:

```kotlin
import dev.modrinthkt.ModrinthClient
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    ModrinthClient {
        userAgent = "your-github-name/your-app/1.0.0 (you@example.com)"   // required
    }.use { client ->
        val project = client.projects.get("sodium")
        println("${project.title} – ${project.downloads} downloads")

        val latest = client.versions.listForProject(project.id) {
            loaders("fabric")
            gameVersions("1.21.4")
            includeChangelog = false
        }.firstOrNull()
        println("Latest for Fabric 1.21.4: ${latest?.versionNumber}")
    }
}
```

Right-click `Main.kt` ▸ **Run 'MainKt'**.

---

## 3. The SDK at a glance

### Client

```kotlin
val client = ModrinthClient {
    userAgent = "alice/my-launcher/1.0.0 (alice@example.com)"  // required
    token = System.getenv("MODRINTH_TOKEN")                    // optional, for private/write calls
    server = Server.PRODUCTION                                 // or Server.STAGING
    requestTimeout = 30.seconds
    maxRetries = 2                                             // 429, plus network errors/5xx on GET/DELETE
}
```

The client is thread-safe: create one, share it, and `close()` it (or use `use { }`).
`client.rateLimit` exposes the latest `X-Ratelimit-*` values.

### API groups (mirroring the official docs' tags)

| Property             | Endpoints                                                                |
|----------------------|---------------------------------------------------------------------------|
| `client.projects`    | search, get/getMany/random, create, edit, bulkEdit, delete, icon, gallery, dependencies, follow, schedule |
| `client.versions`    | list for project, get, getMany, create (multipart upload), edit, addFiles, delete, schedule |
| `client.versionFiles`| by hash, latest by hash, bulk by hashes, delete file, `fromFile(path)`    |
| `client.users`       | get, current, getMany, edit, avatar, projects, follows, payouts           |
| `client.notifications`, `client.reports`, `client.threads`, `client.teams` | as in the official docs |
| `client.tags`        | categories, loaders, game versions, licenses, donation platforms, …       |
| `client.misc`        | API info, statistics, Forge update checker                                |

### The DSLs

**Search facets** – each call is an AND group, varargs inside a call are OR, `anyOf { }` ORs mixed kinds:

```kotlin
client.projects.search {
    query = "tech"
    limit = 20
    facets {
        projectType(ProjectType.MODPACK)
        anyOf { category("adventure"); category("magic") }
        filter("downloads", FacetOperator.GTE, 10_000)
        openSource()
    }
}
```

**Paging as a Flow** – pages are fetched lazily while collected:

```kotlin
client.projects.searchAll { facets { loader("fabric") } }
    .take(250)
    .collect { println(it.title) }
```

**Edits send only what you set** (and an explicit `null` clears a field):

```kotlin
client.projects.edit("my-mod") {
    title("My Mod")
    issuesUrl(null)
    donations { donation("patreon", "https://patreon.com/me") }
}
```

**Uploading a version:**

```kotlin
client.versions.create {
    projectId = "AABBCCDD"
    versionNumber = "1.2.0"
    changelog = "Fixed a crash"
    versionType = VersionType.RELEASE
    loaders("fabric")
    gameVersions("1.21.4")
    dependencies { required(projectId = "P7dR8mSH") }
    file(Path.of("build/libs/my-mod-1.2.0.jar")) { primary() }
}
```

**Update checker for installed files:**

```kotlin
val hash = FileHashes.of(Path.of("mods/sodium.jar"))          // SHA-512
val update = client.versionFiles.latestFromHash(hash) {
    loaders("fabric"); gameVersions("1.21.4"); versionTypes(VersionType.RELEASE)
}
```

Convention: *single values are properties* (`query = …`, `limit = …`), *collections and edits are functions*
(`loaders("fabric")`, `title("…")`).

### Errors

Everything thrown derives from `ModrinthException`:

* `ModrinthApiException` (sealed): `BadRequest`, `Unauthorized`, `Forbidden`, `NotFound`, `Gone`,
  `RateLimited`, `ServerError`, `Other` – each carries `status`, `error`, `description`, raw `body`.
* `ModrinthNetworkException` – no HTTP response was received.
* `ModrinthDecodingException` – the response body didn't match the model.

`getOrNull(...)` variants exist on projects, versions and users for the common "might not exist" case.

### Design notes

* **Forward compatible models.** Unknown JSON fields are ignored, and every response enum has an `UNKNOWN`
  entry, so new Modrinth values never crash a decode. Fields marked *required* in the OpenAPI spec have no
  default; optional ones are nullable or default to an empty collection.
* **Polite by default.** A user agent is mandatory, HTTP 429 is waited out (up to `maxRateLimitWait`), and
  transient failures are retried with backoff for idempotent requests only.
* **Structured concurrency friendly.** Nothing launches its own coroutines; cancel your scope and requests stop.
* **Testable.** Pass `engine = MockEngine { … }` in the builder to run the client without network.
* **Dependencies.** `kotlinx.serialization` is used for models and JSON bodies; HTTP goes through
  `Transport` (the only class that touches Ktor request APIs).

### Known limitations

* Projects are created as drafts without initial versions or gallery items (the API marks those parts as
  deprecated); upload versions and gallery images afterwards.
* File uploads are read fully into memory before sending (fine for mods; very large modpacks need more heap).
* The Forge update-checker endpoint is requested at the host root (`/updates/...`) exactly as documented,
  not under `/v2`.
* Endpoints that need authorization (`token`) are not checked client-side; the server's 401 is surfaced as
  `ModrinthApiException.Unauthorized`.

---

## 4. Project layout

```
modrinth-kt/
├── settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml   version catalog with all versions
├── gradlew, gradlew.bat, gradle/wrapper/                               Gradle 9.8.0 wrapper
├── .run/                                                               shared IntelliJ run configurations
├── modrinth-sdk/                                                       the library
│   └── src/main/kotlin/dev/modrinthkt/
│       ├── ModrinthClient.kt, ModrinthClientBuilder.kt                 entry point + configuration DSL
│       ├── api/        one class per API group (ProjectsApi, VersionsApi, …)
│       ├── dsl/        facets, search, filters, edit (PATCH) and create (multipart) builders
│       ├── model/      @Serializable data classes and enums
│       ├── error/      exception hierarchy
│       ├── internal/   Ktor transport, request model, JSON config
│       └── util/       FileHashes
└── examples/                                                           runnable demo (depends on :modrinth-sdk)
```
