package com.starrynight.app

import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.TimeUnit

class StreamingAiTest {
    @Test fun decoderHandlesCommentsMultilineAndTrailingEvent() {
        val events = mutableListOf<String>()
        val decoder = SseDecoder { events.add(it) }
        listOf(": keepalive", "data: first", "data:second", "", "event: message", "data: [DONE]").forEach(decoder::line)
        decoder.flush()
        assertEquals(listOf("first\nsecond", "[DONE]"), events)
    }
    @Test fun streamsIncrementalUtf8AndSetsStreamFlag() = runBlocking {
        val server = MockWebServer()
        try {
            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream; charset=utf-8")
                .setBody("data: {\"choices\":[{\"delta\":{\"content\":\"星\"}}]}\n\ndata: {\"choices\":[{\"delta\":{\"content\":\"夜\"}}]}\n\ndata: [DONE]\n\n")
                .throttleBody(3, 5, TimeUnit.MILLISECONDS))
            server.start()
            val chunks = withTimeout(5000) { streamCustomAi(server.url("/v1/chat/completions").toString(), "test", "model", "report").toList() }
            assertEquals(listOf("星", "夜"), chunks)
            assertTrue(server.takeRequest().body.readUtf8().contains("\"stream\":true"))
        } finally { server.shutdown() }
    }
    @Test fun firstChunkArrivesBeforeEndAndCancellationStopsCall() = runBlocking {
        val server = MockWebServer()
        try {
            val body = "data: {\"choices\":[{\"delta\":{\"content\":\"先\"}}]}\n\n" + ":" + "x".repeat(5000) + "\n\ndata: [DONE]\n\n"
            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(body).throttleBody(32, 100, TimeUnit.MILLISECONDS))
            server.start()
            val first = withTimeout(3000) { streamCustomAi(server.url("/").toString(), "test", "model", "report").first() }
            assertEquals("先", first)
        } finally { server.shutdown() }
    }
    @Test fun truncatedStreamKeepsPriorChunksAndReportsFailure() = runBlocking {
        val server = MockWebServer()
        try {
            server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody("data: {\"choices\":[{\"delta\":{\"content\":\"部分\"}}]}\n\n"))
            server.start()
            val received = mutableListOf<String>()
            val failure = runCatching { withTimeout(3000) { streamCustomAi(server.url("/").toString(), "test", "model", "report").collect { received.add(it) } } }.exceptionOrNull()
            assertEquals(listOf("部分"), received)
            assertNotNull(failure)
        } finally { server.shutdown() }
    }
    @Test fun rejectsNonStreamingResponse() = runBlocking {
        val server = MockWebServer()
        try {
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("{}"));server.start()
            val failure = runCatching { withTimeout(3000) { streamCustomAi(server.url("/").toString(), "test", "model", "report").toList() } }.exceptionOrNull()
            assertNotNull(failure)
        } finally { server.shutdown() }
    }

}
