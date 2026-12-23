package com.sighmon.spacextv.ui

import org.junit.Assert.*
import org.junit.Test

class LivePlaybackTest {
    @Test fun replaysNeverSeekEvenWhenThePlaylistHasALongDuration() {
        assertNull(PlaybackStart().initialSeekMs(false, true, 3_600_000, 0))
    }

    @Test fun firstSeekableLiveWindowStartsOnceAndUpdatesLeaveRewindsAlone() {
        val start = PlaybackStart()
        assertNull(start.initialSeekMs(true, false, -1, 0))
        assertEquals(54_000L, start.initialSeekMs(true, true, 60_000, 0))
        assertNull(start.initialSeekMs(true, true, 66_000, 0))
    }

    @Test fun normalLiveWindowUsesPlaylistPosition() {
        assertEquals(108_000L, liveStartMs(120_000, 108_000))
    }

    @Test fun longEventStartingAtZeroJoinsNearTheEdge() {
        assertEquals(3_594_000L, liveStartMs(3_600_000, 0))
    }

    @Test fun missingTimelineDoesNotInventASeek() {
        assertNull(liveStartMs(-1, 0))
        assertNull(liveStartMs(60_000, -1))
        assertFalse(canGoLive(0, null))
    }

    @Test fun goLiveOnlyAppearsBehindTheNormalPlaybackPoint() {
        assertFalse(canGoLive(96_000, 100_000))
        assertTrue(canGoLive(80_000, 100_000))
    }
}
