package com.snk.app.data.auth

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import java.net.Proxy

class AnonymousSessionRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: AnonymousSessionRepository
    private lateinit var store: FakeInstallationIdStore
    private var pendingDrafts = false

    @Before
    fun setUp() {
        server = MockWebServer()
        store = FakeInstallationIdStore("installation-1")
        repository = AnonymousSessionRepository(
            api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .client(
                    OkHttpClient.Builder()
                        .proxy(Proxy.NO_PROXY)
                        .build(),
                )
                .addConverterFactory(
                    Json {
                        ignoreUnknownKeys = true
                        explicitNulls = false
                    }.asConverterFactory("application/json".toMediaType()),
                )
                .build()
                .create(AnonymousAuthApi::class.java),
            installationIdStore = store,
            hasPendingDrafts = { pendingDrafts },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `ensureSession saves remote session when server succeeds`() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "userId": 42,
                      "authProvider": "anonymous",
                      "installationId": "installation-1",
                      "newlyCreated": true,
                      "createdAt": "2026-06-13T10:00:00Z",
                      "lastSeenAt": "2026-06-13T10:00:00Z"
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.ensureSession()

        assertTrue(result.toString(), result is AnonymousSessionResult.Remote)
        val session = (result as AnonymousSessionResult.Remote).session
        assertEquals(42L, session.userId)
        assertEquals(42L, store.cachedSession?.userId)
    }

    @Test
    fun `ensureSession falls back to cached session when network fails`() = runTest {
        store.cachedSession = AnonymousSession(
            userId = 99L,
            authProvider = "anonymous",
            installationId = "installation-1",
            newlyCreated = false,
            createdAt = "2026-06-13T10:00:00Z",
            lastSeenAt = "2026-06-13T10:10:00Z",
        )

        server.enqueue(
            MockResponse()
                .setSocketPolicy(SocketPolicy.DISCONNECT_AT_START),
        )

        val result = repository.ensureSession()

        assertTrue(result.toString(), result is AnonymousSessionResult.Cached)
        assertEquals(99L, (result as AnonymousSessionResult.Cached).session.userId)
    }

    @Test
    fun `issuing a recovery code uses the current installation and handles rejected ownership`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        val result = repository.getOrCreateRecoveryCode(42L)

        val request = server.takeRequest()
        assertEquals("/api/auth/recovery-code", request.path)
        assertEquals("Bearer installation-1", request.getHeader("Authorization"))
        assertTrue((result as RecoveryCodeResult.Failure).message.contains("验证"))
    }

    @Test
    fun `conflicting recovery keeps the current session`() = runTest {
        val original = AnonymousSession(42L, "anonymous", "installation-1", false, "", "")
        store.cachedSession = original
        server.enqueue(MockResponse().setResponseCode(409))

        val result = repository.recoverAccountByCode("ABCD-EFGH")

        assertTrue((result as AnonymousSessionResult.Failure).reason.contains("已有数据"))
        assertEquals(original, repository.getCachedSessionFast())
        assertEquals(null, server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `recovery with outstanding local uploads keeps the session without contacting server`() = runTest {
        val original = AnonymousSession(42L, "anonymous", "installation-1", false, "", "")
        store.cachedSession = original
        pendingDrafts = true

        val result = repository.recoverAccountByCode("ABCD-EFGH")

        assertTrue((result as AnonymousSessionResult.Failure).reason.contains("先在草稿中完成同步"))
        assertEquals(0, server.requestCount)
        assertEquals(original, repository.getCachedSessionFast())
    }

    private class FakeInstallationIdStore(
        private val installationId: String,
    ) : InstallationIdStoreContract {
        var cachedSession: AnonymousSession? = null

        override suspend fun getOrCreateInstallationId(): String = installationId

        override suspend fun saveSession(session: AnonymousSession) {
            cachedSession = session
        }

        override suspend fun getCachedSession(): AnonymousSession? = cachedSession
    }
}
