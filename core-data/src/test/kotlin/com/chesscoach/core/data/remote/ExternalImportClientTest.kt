package com.chesscoach.core.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExternalImportClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun importsLichessPgnSuccessfullyAndHandlesErrors() = runBlocking {
        val base = server.url("").toString().trimEnd('/')
        val client = ExternalImportClient(chessComBaseUrl = base, lichessBaseUrl = base)

        val validPgn = """
            [Event "Rated Blitz"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 Nc6 3. Bb5 1-0
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(validPgn))
        val ok = client.fetchLichessGames("alice", 5)
        assertTrue(ok is ImportResult.Success)
        assertEquals(1, (ok as ImportResult.Success).games.size)

        server.enqueue(MockResponse().setResponseCode(404))
        val notFound = client.fetchLichessGames("nobody", 5)
        assertTrue(notFound is ImportResult.Error)
        assertEquals(ImportErrorType.NOT_FOUND, (notFound as ImportResult.Error).type)

        server.enqueue(MockResponse().setResponseCode(429))
        val rateLimited = client.fetchChessComGames("alice", 5)
        assertTrue(rateLimited is ImportResult.Error)
        assertEquals(ImportErrorType.RATE_LIMITED, (rateLimited as ImportResult.Error).type)

        server.enqueue(MockResponse().setResponseCode(200).setBody("not valid json {{{"))
        val parseErr = client.fetchChessComGames("alice", 5)
        assertTrue(parseErr is ImportResult.Error)
        assertEquals(ImportErrorType.PARSE_ERROR, (parseErr as ImportResult.Error).type)
    }

    @Test
    fun importsChessComArchivePgns() = runBlocking {
        val base = server.url("").toString().trimEnd('/')
        val client = ExternalImportClient(chessComBaseUrl = base, lichessBaseUrl = base)

        val archivesJson = """{"archives":["$base/pub/player/alice/games/2026/12"]}"""
        val gamesJson = """{"games":[{"pgn":"[Event \"Live\"]\n[White \"Alice\"]\n[Black \"Bob\"]\n[Result \"*\"]\n\n1. d4 d5 2. c4 *"}]}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(archivesJson))
        server.enqueue(MockResponse().setResponseCode(200).setBody(gamesJson))

        val res = client.fetchChessComGames("alice", 5)
        assertTrue(res is ImportResult.Success)
        assertEquals(1, (res as ImportResult.Success).games.size)
        assertEquals("Chess.com", res.source)
    }
}
