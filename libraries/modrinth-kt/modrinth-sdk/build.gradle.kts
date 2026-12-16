plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    `maven-publish`
}

group = "dev.modrinthkt"
version = "1.0.0"

kotlin {
    // JDK 25 is the latest LTS release.
    jvmToolchain(25)
}

java {
    withSourcesJar()
}

dependencies {
    // Part of the public API surface (Flow, JsonElement, HttpClientEngine), so exposed as `api`.
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    api(libs.ktor.client.core)

    // The HTTP engine is an implementation detail.
    implementation(libs.ktor.client.cio)

    testImplementation(kotlin("test"))
    testImplementation(platform(libs.junit.bom))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "modrinth-kt"
            from(components["java"])
        }
    }
}
