package com.biobeat.run

import com.biobeat.run.data.AppRepository
import com.biobeat.run.data.BiobeatApi
import com.biobeat.run.domain.APP_VERSION_LABEL
import com.biobeat.run.domain.APP_VERSION_NAME
import com.biobeat.run.domain.isNewerVersion
import com.biobeat.run.domain.normalizeVersion
import com.biobeat.run.domain.shouldShowUpdateDialog
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VersionCheckTest {
    @Test
    fun normalizeTreatsLeadingVAndTrailingZeroTheSame() {
        assertEquals("1.19", normalizeVersion("v1.19"))
        assertEquals("1.19", normalizeVersion("1.19.0"))
        assertEquals("1.19", normalizeVersion(" V1.19.0 "))
        assertEquals("1.20", normalizeVersion("v1.20"))
        assertEquals("1.21", normalizeVersion(APP_VERSION_NAME))
        assertEquals("2", normalizeVersion("v2.0.0"))
        assertEquals("1.18.1", normalizeVersion("1.18.1"))
        assertEquals("", normalizeVersion(""))
        assertEquals("", normalizeVersion(null))
        assertEquals("", normalizeVersion("latest"))
        assertEquals("", normalizeVersion("1..2"))
    }

    @Test
    fun isNewerVersionComparesNumerically() {
        assertTrue(isNewerVersion("1.19", "1.18.0"))
        assertTrue(isNewerVersion("v1.19", "1.18.0"))
        assertTrue(isNewerVersion("1.10", "1.9"))
        assertTrue(isNewerVersion("2.0", "1.99"))
        assertTrue(isNewerVersion("1.18.1", "1.18"))
        assertFalse(isNewerVersion("v1.18", "1.18.0"))
        assertFalse(isNewerVersion("1.18.0", "1.18"))
        assertFalse(isNewerVersion("1.17", "1.18"))
        assertFalse(isNewerVersion("v1.9", "1.10.0"))
        assertFalse(isNewerVersion("", "1.18.0"))
        assertFalse(isNewerVersion("garbage", "1.18.0"))
        assertFalse(isNewerVersion(null, "1.18.0"))
        assertFalse(isNewerVersion("1.19", ""))
    }

    @Test
    fun versionLabelMatchesThisBuild() {
        assertEquals("1.21.0", APP_VERSION_NAME)
        assertEquals("v1.21", APP_VERSION_LABEL)
    }

    private fun repo(files: MutableMap<String, String>, api: BiobeatApi) = AppRepository(
        readFile = { files[it] },
        writeFile = { k, v -> files[k] = v },
        api = api,
    )

    private fun mockApi(status: HttpStatusCode, body: String, throwNetwork: Boolean = false): Pair<BiobeatApi, MutableList<String>> {
        val paths = mutableListOf<String>()
        val engine = MockEngine { request ->
            paths += request.url.encodedPath
            if (throwNetwork) throw RuntimeException("offline")
            if (status.value in 200..299) {
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respondError(status, body, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        val client = HttpClient(engine) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true; explicitNulls = false })
            }
        }
        return BiobeatApi(client) to paths
    }

    @Test
    fun updateDialogShowsOncePerVersionAndAgainForTheNextVersion(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        val current = "1.18.0"
        val (api, _) = mockApi(HttpStatusCode.OK, """{"ok":true,"latestVersion":"1.19.0","tag":"v1.19","url":"https://biobeat-run.vercel.app/"}""")
        val r1 = repo(files, api)

        // Old saved state without the new field still loads (backward compatible).
        assertNull(r1.state.value.dismissedUpdateVersion)

        val update = r1.checkForUpdate()
        assertEquals("1.19.0", update?.latestVersion)
        assertEquals("v1.19", update?.tag)
        assertTrue(shouldShowUpdateDialog(update!!.latestVersion, current, r1.state.value.dismissedUpdateVersion))

        // User closes it once -> remembered, even after restart.
        r1.dismissUpdateVersion("v1.19")
        assertEquals("1.19", r1.state.value.dismissedUpdateVersion)
        val r2 = repo(files, api)
        assertEquals("1.19", r2.state.value.dismissedUpdateVersion)
        assertFalse(shouldShowUpdateDialog("v1.19", current, r2.state.value.dismissedUpdateVersion))
        assertFalse(shouldShowUpdateDialog("1.19.0", current, r2.state.value.dismissedUpdateVersion))

        // A newer release arrives -> shows again.
        assertTrue(shouldShowUpdateDialog("v1.20", current, r2.state.value.dismissedUpdateVersion))
        r2.dismissUpdateVersion("1.20.0")
        assertFalse(shouldShowUpdateDialog("v1.20", current, r2.state.value.dismissedUpdateVersion))

        // After installing the new version, the same latest version never shows.
        assertFalse(shouldShowUpdateDialog("v1.20", "1.20.0", null))
    }

    @Test
    fun checkForUpdateIsSilentWhenOfflineOrServerFails(): Unit = runBlocking {
        val files = mutableMapOf<String, String>()
        val (offline, _) = mockApi(HttpStatusCode.OK, "", throwNetwork = true)
        assertNull(repo(files, offline).checkForUpdate())
        val (failing, _) = mockApi(HttpStatusCode.InternalServerError, """{"ok":false,"error":"internal error"}""")
        assertNull(repo(files, failing).checkForUpdate())
        val (unavailable, paths) = mockApi(HttpStatusCode.OK, """{"ok":false,"latestVersion":"","tag":null,"url":"https://biobeat-run.vercel.app/"}""")
        assertNull(repo(files, unavailable).checkForUpdate())
        assertEquals(listOf("/api/version"), paths)
    }
}
