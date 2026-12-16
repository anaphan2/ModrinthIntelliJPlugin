package dev.modrinthkt

import dev.modrinthkt.dsl.ProjectEditBuilder
import dev.modrinthkt.dsl.VersionCreateBuilder
import dev.modrinthkt.model.FileType
import dev.modrinthkt.model.ProjectStatus
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BuildersTest {
    @Test
    fun `edit sends only touched fields and explicit nulls`() {
        val body = ProjectEditBuilder().apply {
            title("New title")
            issuesUrl(null)
            status(ProjectStatus.DRAFT)
            donations { donation("patreon", "https://patreon.com/me") }
        }.toPayload().text
        assertEquals(
            """{"title":"New title","issues_url":null,"status":"draft","donation_urls":[{"id":"patreon","platform":"patreon","url":"https://patreon.com/me"}]}""",
            body,
        )
    }

    @Test
    fun `an empty edit is rejected`() {
        assertFailsWith<IllegalArgumentException> { ProjectEditBuilder().toPayload() }
    }

    @Test
    fun `version creation builds a multipart payload`() = runBlocking {
        val payload = VersionCreateBuilder().apply {
            projectId = "AABBCCDD"
            versionNumber = "1.0.0"
            loaders("fabric")
            gameVersions("1.21.4")
            file("mod.jar", byteArrayOf(1, 2, 3)) { primary() }
            file("mod-sources.jar", byteArrayOf(4)) { type(FileType.SOURCES_JAR) }
        }.toPayload()

        assertEquals(listOf("data", "file0", "file1"), payload.parts.map { it.name })
        val data = payload.parts.first().content.decodeToString()
        assertTrue("\"file_parts\":[\"file0\",\"file1\"]" in data)
        assertTrue("\"primary_file\":\"file0\"" in data)
        assertTrue("\"file_types\":{\"file1\":\"sources-jar\"}" in data)
    }

    @Test
    fun `version creation validates required fields`() {
        assertFailsWith<IllegalArgumentException> { runBlocking { VersionCreateBuilder().toPayload() } }
    }

    @Test
    fun `client requires a user agent`() {
        assertFailsWith<IllegalArgumentException> { ModrinthClient { } }
    }
}
