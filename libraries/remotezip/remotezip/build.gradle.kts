plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

group = "dev.remotezip"
version = "1.0.0"

kotlin {
    // Match the JDK 25 toolchain used by modrinth-kt.
    jvmToolchain(25)
}

java {
    withSourcesJar()
}

dependencies {
    // Ktor types and Flow appear in the public API, so they are exposed as api dependencies.
    api(libs.ktor.client.core)
    api(libs.kotlinx.coroutines.core)

    // Default HTTP engine used when callers do not supply their own Ktor client.
    implementation(libs.ktor.client.cio)

    testImplementation(kotlin("test"))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "remotezip"
            from(components["java"])
        }
    }
}
