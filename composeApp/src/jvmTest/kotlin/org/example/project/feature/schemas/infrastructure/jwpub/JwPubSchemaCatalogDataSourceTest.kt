package org.example.project.feature.schemas.infrastructure.jwpub

import arrow.core.Either
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.example.project.feature.schemas.application.RemoteSchemaCatalog
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Paths
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class JwPubSchemaCatalogDataSourceTest {

    @get:Rule val tempFolder = TemporaryFolder()

    @Test fun `November refresh imports the published January workbook and stops at the next missing issue`() = runBlocking {
        val engine = workbookServer(listOf("202601"))
        val catalog = fetchCatalog(engine, "2025-11-30T09:00:00Z")

        assertEquals(
            listOf("202511", "202601", "202603"),
            engine.requestHistory.mapNotNull { it.url.parameters["issue"] },
        )
        assertEquals(listOf("202601"), catalog.downloadedIssues)
        assertEquals("2026-01-05", catalog.weeks.first().weekStartDate)
        assertTrue(catalog.weeks.size >= 8, "Expected at least 8 weeks in bimester 202601")
        assertTrue(
            catalog.weeks.first().partTypeCodes.contains("LETTURA_DELLA_BIBBIA"),
            "Expected LETTURA_DELLA_BIBBIA in first week",
        )
    }

    @Test fun `refresh downloads every consecutive issue even beyond six published bimesters`() = runBlocking {
        val published = listOf("202611", "202701", "202703", "202705", "202707", "202709", "202711")
        val engine = workbookServer(published)

        val catalog = fetchCatalog(engine, "2026-11-30T09:00:00Z")

        assertEquals(published, catalog.downloadedIssues)
        assertEquals(published + "202801", engine.requestHistory.mapNotNull { it.url.parameters["issue"] })
    }

    @Test fun `refresh ends with an empty catalog if all six initial bimesters are missing`() = runBlocking {
        val expectedIssues = listOf("202611", "202701", "202703", "202705", "202707", "202709").iterator()
        val engine = MockEngine { request ->
            assertEquals(expectedIssues.next(), request.url.parameters["issue"])
            respondError(HttpStatusCode.NotFound)
        }

        val catalog = fetchCatalog(engine, "2026-11-30T09:00:00Z")

        assertFalse(expectedIssues.hasNext())
        assertTrue(catalog.weeks.isEmpty())
    }

    private fun workbookServer(publishedIssues: List<String>): MockEngine {
        val fixtureBytes = Files.readAllBytes(Paths.get("src/jvmTest/resources/fixtures/jwpub/mwb_I_202601.jwpub"))
        val fixtureUrl = "https://cfp2.jw-cdn.org/mwb_I_202601.jwpub"
        val mediaLinks = """
            {"files":{"I":{"JWPUB":[{"file":{
              "url":"$fixtureUrl",
              "modifiedDatetime":"2025-07-09 10:20:40",
              "checksum":"fixture-checksum"},
              "filesize":${fixtureBytes.size}}]}}}
        """.trimIndent()
        return MockEngine { request ->
            val issue = request.url.parameters["issue"]
            when {
                issue in publishedIssues -> respond(
                    ByteReadChannel(mediaLinks), HttpStatusCode.OK, headersOf("Content-Type", "application/json"),
                )
                issue != null -> respondError(HttpStatusCode.NotFound)
                request.url.toString() == fixtureUrl -> respond(ByteReadChannel(fixtureBytes), HttpStatusCode.OK)
                else -> respondError(HttpStatusCode.InternalServerError)
            }
        }
    }

    private suspend fun fetchCatalog(engine: MockEngine, instant: String): RemoteSchemaCatalog =
        HttpClient(engine).use { client ->
            val source = JwPubSchemaCatalogDataSource(
                httpClient = client,
                cacheDir = tempFolder.root.toPath(),
                clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC),
            )
            assertIs<Either.Right<RemoteSchemaCatalog>>(source.fetchCatalog()).value
        }
}
