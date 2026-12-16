package dev.remotezip

import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.flow.fold
import kotlinx.coroutines.test.runTest
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.*

/**
 * The fixture was produced with Python's zipfile:
 *   hello.txt        STORED    "hello remote zip\n"
 *   dir/             directory
 *   dir/repeat.txt   DEFLATED  "abcdefghij" * 10000          (long back-references, window wrap-around)
 *   dir/words.txt    DEFLATED  " ".join("word{i % 97}" for i in range(2000))   (dynamic Huffman)
 */
@OptIn(ExperimentalEncodingApi::class)
class RemoteZipTest {
    private val archive = Base64.decode(FIXTURE)
    private val requestedRanges = mutableListOf<String>()

    private fun serverClient(): HttpClient = HttpClient(MockEngine { request ->
        if (request.method == HttpMethod.Head) {
            respond(ByteArray(0), HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, archive.size.toString()))
        } else {
            val spec = request.headers[HttpHeaders.Range]!!.removePrefix("bytes=")
            requestedRanges += spec
            val first: Int
            val last: Int
            if (spec.startsWith("-")) {
                first = maxOf(0, archive.size - spec.drop(1).toInt())
                last = archive.size - 1
            } else {
                first = spec.substringBefore('-').toInt()
                last = minOf(spec.substringAfter('-').toInt(), archive.size - 1)
            }
            respond(
                archive.copyOfRange(first, last + 1),
                HttpStatusCode.PartialContent,
                headersOf(HttpHeaders.ContentRange, "bytes $first-$last/${archive.size}"),
            )
        }
    })

    private suspend fun open(configure: RemoteZipConfig.() -> Unit = {}) =
        RemoteZip.open("https://example.test/fixture.zip") {
            client = serverClient()
            configure()
        }

    @Test
    fun `lists entries`() = runTest {
        val zip = open()
        assertEquals(listOf("hello.txt", "dir/", "dir/repeat.txt", "dir/words.txt"), zip.names)
        assertEquals(archive.size.toLong(), zip.archiveSize)
        assertTrue(zip.entry("dir/").isDirectory)
        assertEquals(100_000L, zip.entry("dir/repeat.txt").size)
        assertEquals(DosDateTime(2024, 1, 2, 3, 4, 6), zip["hello.txt"]!!.lastModified)
        assertEquals(1, requestedRanges.size, "opening should need a single request")
    }

    @Test
    fun `reads a stored entry`() = runTest {
        assertEquals("hello remote zip\n", open().readText("hello.txt"))
    }

    @Test
    fun `reads a deflated entry with long matches`() = runTest {
        val expected = "abcdefghij".repeat(10_000).encodeToByteArray()
        assertContentEquals(expected, open().read("dir/repeat.txt"))
    }

    @Test
    fun `reads a dynamic Huffman entry`() = runTest {
        val expected = (0 until 2000).joinToString(" ") { "word${it % 97}" }
        assertEquals(expected, open().readText("dir/words.txt"))
    }

    @Test
    fun `streams entries in chunks`() = runTest {
        val zip = open()
        var chunks = 0
        val total = zip.stream("dir/repeat.txt").fold(0L) { acc, c -> chunks++; acc + c.size }
        assertEquals(100_000L, total)
        assertTrue(chunks >= 3, "100 000 bytes should arrive in several 32 KiB chunks")
    }

    @Test
    fun `readEach skips directories`() = runTest {
        val seen = mutableListOf<String>()
        open().readEach { entry, data -> seen += entry.name; assertEquals(entry.size, data.size.toLong()) }
        assertEquals(setOf("hello.txt", "dir/repeat.txt", "dir/words.txt"), seen.toSet())
    }

    @Test
    fun `throws for a missing entry`() = runTest {
        assertFailsWith<EntryNotFoundException> { open().read("nope.txt") }
    }

    @Test
    fun `works without suffix range support`() = runTest {
        val zip = open { supportsSuffixRange = false }
        assertTrue(requestedRanges.none { it.startsWith("-") })
        assertEquals("hello remote zip\n", zip.readText("hello.txt"))
    }

    @Test
    fun `reports servers without range support`() = runTest {
        val plain = HttpClient(MockEngine { respond(archive, HttpStatusCode.OK) })
        assertFailsWith<RangeNotSupportedException> {
            RemoteZip.open("https://example.test/x.zip") { client = plain }
        }
    }

    private companion object {
        const val FIXTURE = "UEsDBBQAAAAAAIMYIlikCoW3EQAAABEAAAAJAAAAaGVsbG8udHh0aGVsbG8gcmVtb3RlIHppcApQSwMEFAAAAAAAgxgiWAAAAAAAAAAAAAAAAAQAAABkaXIvUEsDBBQAAAAIAIMYIlgrGwf73gAAAKCGAQAOAAAAZGlyL3JlcGVhdC50eHTtxkkBACAIALCseCDaP4A1eGyvxZhr56n7wszMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMzMya7QNQSwMEFAAAAAgAgxgiWNbhGD0VAQAA3TUAAA0AAABkaXIvd29yZHMudHh07dK7jUMxDAXRVlyCJUoi1Y9zA07c/i40qsKY5GY8eJ/5vj+v5+P7v+1sPxtnx9l5dp3Ns3V2c3WPuW6cN+4bQENoEA2jgTSUjtLvM6B0lI7SUTpKR+koHSVQAiXuq6AESqAESqAESqAMlIEyUMb9IigDZaAMlIEyUCbKRJkoE2XeD4syUSbKRJkoC2WhLJSFslDW/T8oC2WhLJRESZRESZRESZS8vxklURKlUAqlUAqlUAqlUOrWglIoG2WjbJSNslE2ykYxTuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuM0TuP81Tj/AFBLAQIUAxQAAAAAAIMYIlikCoW3EQAAABEAAAAJAAAAAAAAAAAAAACAAQAAAABoZWxsby50eHRQSwECFAMUAAAAAACDGCJYAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAgAE4AAAAZGlyL1BLAQIUAxQAAAAIAIMYIlgrGwf73gAAAKCGAQAOAAAAAAAAAAAAAACAAVoAAABkaXIvcmVwZWF0LnR4dFBLAQIUAxQAAAAIAIMYIljW4Rg9FQEAAN01AAANAAAAAAAAAAAAAACAAWQBAABkaXIvd29yZHMudHh0UEsFBgAAAAAEAAQA4AAAAKQCAAAAAA=="
    }
}
