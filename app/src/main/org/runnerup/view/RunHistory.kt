/*
 * Copyright (C) 2026 RunnerUp contributors
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.runnerup.view

import android.database.sqlite.SQLiteDatabase
import kotlin.math.cos
import kotlin.math.hypot
import org.runnerup.common.util.Constants.DB
import org.runnerup.workout.Intensity

private const val METERS_PER_DEGREE = 111_195.0

/**
 * The line of a run, in meters from its start.
 *
 * Points close to each other are left out. The distance between them grows with the run, so that
 * a long run does not need more memory or time to draw than a short one.
 */
internal class RouteTrack(private val maxPoints: Int = 1000) {
    private val segments = mutableListOf<MutableList<RoutePoint>>()
    private var spacing = 5.0
    private var last: RoutePoint? = null
    private var originLatitude = 0.0
    private var originLongitude = 0.0

    /** @param startsSegment true if there is no line from the point before, as after a pause */
    fun add(latitude: Double, longitude: Double, startsSegment: Boolean = false) {
        if (segments.isEmpty()) {
            originLatitude = latitude
            originLongitude = longitude
        }
        val point = RoutePoint(
            x = (
                degreesEast(originLongitude, longitude) *
                    cos(Math.toRadians(originLatitude)) * METERS_PER_DEGREE
                ).toFloat(),
            y = ((latitude - originLatitude) * METERS_PER_DEGREE).toFloat(),
        )
        if (segments.isEmpty() || startsSegment) {
            // The end of the segment before
            last?.let { if (segments.last().last() != it) segments.last().add(it) }
            segments.add(mutableListOf(point))
        } else if (distance(segments.last().last(), point) >= spacing) {
            segments.last().add(point)
        }
        last = point
        while (segments.sumOf { it.size } > maxPoints && segments.any { it.size > 2 }) {
            spacing *= 2
            segments.replaceAll { thin(it) }
        }
    }

    /** The line up to the latest point. Segments without a line are left out. */
    fun snapshot(): List<List<RoutePoint>> = segments.mapIndexed { index, segment ->
        val end = last
        if (index == segments.lastIndex && end != null && end != segment.last()) {
            segment + end
        } else {
            segment.toList()
        }
    }.filter { it.size > 1 }

    private fun thin(segment: List<RoutePoint>): MutableList<RoutePoint> {
        val kept = mutableListOf(segment.first())
        for (i in 1 until segment.lastIndex) {
            if (distance(kept.last(), segment[i]) >= spacing) kept.add(segment[i])
        }
        if (segment.size > 1) kept.add(segment.last())
        return kept
    }

    private fun distance(a: RoutePoint, b: RoutePoint) = hypot(a.x - b.x, a.y - b.y).toDouble()

    private fun degreesEast(from: Double, to: Double): Double {
        val degrees = to - from
        return when {
            degrees > 180 -> degrees - 360
            degrees < -180 -> degrees + 360
            else -> degrees
        }
    }
}

/** A completed lap as it is stored. */
internal data class RecordedLap(
    val id: Long,
    val intensity: Intensity,
    val seconds: Long,
    val meters: Double,
    val heartRate: Int,
)

/** The laps and the route of a run so far. */
internal data class RunHistory(
    /** The first lap is first. */
    val laps: List<RecordedLap>,
    val route: List<List<RoutePoint>>,
)

/**
 * Reads the laps and the route of the run from the database, where the tracker saves them, so they
 * are complete also when the screen is opened again.
 *
 * Each call reads only what was added after the call before.
 */
internal class RunHistoryReader {
    private var activityId = 0L
    private var laps = mutableListOf<RecordedLap>()
    private var track = RouteTrack()
    private var lastLapId = 0L
    private var lastLocationId = 0L

    /** @return null if there is nothing new */
    @Synchronized
    fun read(db: SQLiteDatabase, activityId: Long): RunHistory? {
        if (activityId != this.activityId) {
            this.activityId = activityId
            laps = mutableListOf()
            track = RouteTrack()
            lastLapId = 0
            lastLocationId = 0
        }
        val newLaps = readLaps(db)
        val newLocations = readLocations(db)
        return if (newLaps || newLocations) RunHistory(laps.toList(), track.snapshot()) else null
    }

    private fun readLaps(db: SQLiteDatabase): Boolean {
        val columns = arrayOf(
            "_id",
            DB.LAP.INTENSITY,
            DB.LAP.TIME,
            DB.LAP.DISTANCE,
            DB.LAP.AVG_HR,
        )
        val selection = "_id > ? AND ${DB.LAP.ACTIVITY} = ?"
        val arguments = arrayOf(lastLapId.toString(), activityId.toString())
        db.query(DB.LAP.TABLE, columns, selection, arguments, null, null, "_id").use { cursor ->
            // The last lap is the current one
            val completed = cursor.count - 1
            while (cursor.position + 1 < completed && cursor.moveToNext()) {
                lastLapId = cursor.getLong(0)
                laps.add(
                    RecordedLap(
                        id = lastLapId,
                        intensity = Intensity.entries.getOrElse(cursor.getInt(1)) { Intensity.ACTIVE },
                        seconds = cursor.getLong(2),
                        meters = cursor.getDouble(3),
                        heartRate = cursor.getInt(4),
                    ),
                )
            }
            return completed > 0
        }
    }

    private fun readLocations(db: SQLiteDatabase): Boolean {
        val columns = arrayOf(
            "_id",
            DB.LOCATION.LATITUDE,
            DB.LOCATION.LONGITUDE,
            DB.LOCATION.TYPE,
        )
        val selection = "_id > ? AND ${DB.LOCATION.ACTIVITY} = ?"
        val arguments = arrayOf(lastLocationId.toString(), activityId.toString())
        db.query(DB.LOCATION.TABLE, columns, selection, arguments, null, null, "_id").use { cursor ->
            while (cursor.moveToNext()) {
                lastLocationId = cursor.getLong(0)
                track.add(
                    latitude = cursor.getDouble(1),
                    longitude = cursor.getDouble(2),
                    startsSegment = cursor.getInt(3) == DB.LOCATION.TYPE_RESUME,
                )
            }
            return cursor.count > 0
        }
    }
}
