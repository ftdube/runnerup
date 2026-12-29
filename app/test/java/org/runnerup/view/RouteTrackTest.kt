package org.runnerup.view

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTrackTest {
    // About 1 m to the north
    private val meter = 1 / 111_195.0

    @Test
    fun noLineBeforeSecondPoint() {
        val track = RouteTrack()
        assertTrue(track.snapshot().isEmpty())
        track.add(45.0, -73.0)
        assertTrue(track.snapshot().isEmpty())
    }

    @Test
    fun positionsAreMetersFromStart() {
        val track = RouteTrack()
        track.add(60.0, 10.0)
        track.add(60.0 + 100 * meter, 10.0 + 100 * meter)
        val end = track.snapshot().single().last()
        assertEquals(100f, end.y, 0.5f)
        // A degree of longitude is half as long at 60 degrees north
        assertEquals(50f, end.x, 0.5f)
    }

    @Test
    fun latestPointIsAlwaysShown() {
        val track = RouteTrack()
        repeat(13) { track.add(45 + it * meter, 0.0) }
        assertEquals(listOf(0f, 5f, 10f, 12f), track.snapshot().single().map { Math.round(it.y).toFloat() })
    }

    @Test
    fun pauseBreaksTheLine() {
        val track = RouteTrack()
        track.add(45.0, 0.0)
        track.add(45 + 8 * meter, 0.0)
        track.add(45 + 9 * meter, 0.0)
        track.add(45 + 500 * meter, 0.0, startsSegment = true)
        assertEquals(1, track.snapshot().size)
        track.add(45 + 520 * meter, 0.0)

        val (before, after) = track.snapshot()
        assertEquals(9f, before.last().y, 0.1f)
        assertEquals(500f, after.first().y, 0.1f)
    }

    @Test
    fun longRunKeepsFewPoints() {
        val track = RouteTrack(maxPoints = 100)
        repeat(50_000) { track.add(45 + it * meter, 0.0) }
        val line = track.snapshot().single()
        assertTrue(line.size in 40..101)
        assertEquals(0f, line.first().y, 0.1f)
        assertEquals(49_999f, line.last().y, 1f)
    }

    @Test
    fun lineCrossesTheDateLine() {
        val track = RouteTrack()
        track.add(0.0, 180 - 50 * meter)
        track.add(0.0, -180 + 50 * meter)
        assertEquals(100f, track.snapshot().single().last().x, 0.5f)
    }
}
