package com.sighmon.spacextv.data

import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BroadcastChecksTest {
    private val now = Instant.parse("2026-12-01T00:00:00Z")
    private val stream = "https://video.example/live.m3u8"
    private val live = ResolvedBroadcast(null, stream, isLive = true)
    private val checks = BroadcastChecks()

    @Test fun runningStateDistinguishesUnknownFromReplay() {
        assertNull(JSONObject().runningState())
        assertNull(JSONObject().put("state", JSONObject.NULL).runningState())
        assertEquals(true, JSONObject().put("state", "RUNNING").runningState())
        assertEquals(false, JSONObject().put("state", "ended").runningState())
    }

    @Test fun restoredDailyLiveCardIsRecheckedAfterFifteenMinutes() = runBlocking {
        checks.record("post", BroadcastCheck(stream, null, true, now, now.plusSeconds(900)))
        val replay = checks.lookup("post", null, now.plusSeconds(901)) { live.copy(isLive = false) }
        assertEquals(false, replay.live)
    }

    @Test fun storedStreamsPreserveLiveStatus() = runBlocking {
        for (state in listOf(true, false, null)) {
            val card = Broadcast(title = "Launch", subtitle = "", sourceUrl = "post",
                sourceKind = SourceKind.X_BROADCAST, streamUrl = stream, isLive = state)
            assertEquals(state, BroadcastResolver().resolve(card).isLive)
        }
    }

    @Test fun preLiveBecomesLiveThenReplay() = runBlocking {
        val upcoming = checks.lookup("post", null, now) { throw NotStartedException("Scheduled") }
        assertTrue(upcoming.upcoming)
        assertEquals(upcoming, checks.lookup("post", null, now.plusSeconds(899)) { error("too early") })
        val running = checks.lookup("post", null, now.plusSeconds(900)) { live }
        assertEquals(true, running.live)
        assertFalse(running.upcoming)
        val replay = checks.lookup("post", null, now.plusSeconds(1800)) { live.copy(isLive = false) }
        assertFalse(replay.upcoming)
        assertEquals(false, replay.live)
    }

    @Test fun unknownIsNotUpcomingAndFailuresDoNotExtendLiveChecks() = runBlocking {
        val unknown = checks.lookup("post", null, now) { throw IOException() }
        assertFalse(unknown.upcoming)
        assertNull(unknown.live)
        val running = checks.lookup("post", null, now) { live }
        val retry = now.plusSeconds(901)
        assertEquals(running, checks.lookup("post", null, retry) { throw IOException() })
        assertEquals(false, checks.lookup("post", null, retry) { live.copy(isLive = false) }.live)
    }

    @Test fun hostedStatusRequiresMatchingContentAndVersion() = runBlocking {
        val post = JSONObject("""{"id":"42","text":" Launch ","created_at":"1970-01-01T00:00:01Z"}""")
        val key = broadcastFingerprint(post, "link", emptyList(), emptyList())
        assertEquals("id:42|t:Launch|at:1|lnk:link", key)
        val cache = JSONObject("""
            {"version":5,"entries":{"post:42":{"fingerprint":"$key","hasUsableContent":true,
              "isLive":true,"streamURL":"$stream","lastChecked":"$now","expiresAt":"${now.plusSeconds(900)}"}}}
        """)
        val hosted = cache.hostedCheck("42", key)
        assertNotNull(hosted)
        assertEquals(true, checks.lookup(key, hosted, now) { throw AssertionError("unexpected probe") }.live)
        assertNull(cache.hostedCheck("42", "edited"))
        assertNull(cache.put("version", 4).hostedCheck("42", key))
    }
}
