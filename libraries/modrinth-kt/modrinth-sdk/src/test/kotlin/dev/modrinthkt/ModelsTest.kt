package dev.modrinthkt

import dev.modrinthkt.internal.ModrinthJson
import dev.modrinthkt.model.DependencyType
import dev.modrinthkt.model.Environment
import dev.modrinthkt.model.SearchResults
import dev.modrinthkt.model.TeamMember
import dev.modrinthkt.model.TeamPermission
import dev.modrinthkt.model.User
import dev.modrinthkt.model.Version
import dev.modrinthkt.model.VersionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelsTest {
    @Test
    fun `decodes a version and survives unknown enum values and unknown fields`() {
        val json = """
            {
              "id": "IIJJKKLL", "project_id": "AABBCCDD", "author_id": "EEFFGGHH",
              "name": "1.0.0", "version_number": "1.0.0", "changelog": null,
              "dependencies": [{"project_id": "P7dR8mSH", "dependency_type": "required"},
                               {"project_id": "X", "dependency_type": "brand_new_kind"}],
              "game_versions": ["1.21.4"], "version_type": "release", "loaders": ["fabric"],
              "featured": true, "status": "listed",
              "date_published": "2024-05-01T12:30:00.123456Z", "downloads": 5000000000,
              "environment": "some_future_environment",
              "files": [{"hashes": {"sha512": "abc", "sha1": "def"}, "url": "https://cdn/x.jar",
                         "filename": "x.jar", "primary": true, "size": 1234, "file_type": null}],
              "some_future_field": 42
            }
        """.trimIndent()
        val version = ModrinthJson.decodeFromString<Version>(json)

        assertEquals(VersionType.RELEASE, version.versionType)
        assertEquals(DependencyType.REQUIRED, version.dependencies[0].dependencyType)
        assertEquals(DependencyType.UNKNOWN, version.dependencies[1].dependencyType)
        assertEquals(Environment.UNKNOWN, version.environment)
        assertEquals(5_000_000_000L, version.downloads)
        assertNull(version.changelog)
        assertEquals("abc", version.primaryFile?.hashes?.sha512)
    }

    @Test
    fun `decodes search results`() {
        val json = """
            {"hits":[{"project_id":"AABBCCDD","slug":"sodium","project_type":"mod","title":"Sodium",
              "description":"Fast","author":"jellysquid3","categories":["optimization"],
              "date_created":"2021-01-03T00:00:00Z","date_modified":"2024-01-01T00:00:00Z",
              "client_side":"required","server_side":"unsupported"}],
             "offset":0,"limit":10,"total_hits":1}
        """.trimIndent()
        val results = ModrinthJson.decodeFromString<SearchResults>(json)
        assertEquals("https://modrinth.com/mod/sodium", results.hits.single().webUrl)
        assertTrue(results.hits.single().versions.isEmpty())
    }

    @Test
    fun `team permission bitfield round-trips`() {
        val bits = TeamPermission.UPLOAD_VERSION.bit or TeamPermission.EDIT_BODY.bit
        assertEquals(9L, bits) // bit 0 (1) + bit 3 (8)

        val member = TeamMember(
            teamId = "AABBCCDD",
            user = User(id = "EEFFGGHH", username = "alice"),
            role = "Owner",
            permissions = bits,
        )
        assertEquals(
            setOf(TeamPermission.UPLOAD_VERSION, TeamPermission.EDIT_BODY),
            member.permissionSet,
        )
    }
}
