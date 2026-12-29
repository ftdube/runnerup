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

import org.runnerup.workout.Intensity

/** The values of a row in the table, already formatted. */
data class MetricRowState(
    val time: String = "",
    val distance: String = "",
    val pace: String = "",
    val hr: String = "",
)

/** The step that is running. */
data class RunStepState(
    val intensity: Intensity,
    /** The name, with the repetition if the step is repeated. */
    val title: String,
    /** The planned time or distance, or that the step ends with a press. */
    val planned: String,
    /** What remains of the step, or the elapsed time if the step ends with a press. */
    val amount: String,
    val target: String = "",
    /** From 0 to 1, null if the step ends with a press. */
    val progress: Float? = null,
)

data class RunNextStepState(
    val intensity: Intensity,
    val text: String,
)

/** A step in the list of all steps. */
data class RunWorkoutRowState(
    val intensity: Intensity,
    val name: String,
    val level: Int,
    val amount: String,
    val target: String,
    val isCurrent: Boolean,
)

/** A completed lap. */
data class RunLapState(
    val id: Long,
    val name: String,
    /** Null if the workout has no steps to tell apart. */
    val intensity: Intensity?,
    val values: MetricRowState,
)

/** A position in meters from the start, x to the east and y to the north. */
data class RoutePoint(val x: Float, val y: Float)

data class RunUiState(
    val sport: String = "",
    val velocityLabel: String = "",
    val velocityUnit: String = "",
    val showHr: Boolean = false,
    val showInterval: Boolean = false,
    val total: MetricRowState = MetricRowState(),
    val interval: MetricRowState = MetricRowState(),
    val lap: MetricRowState = MetricRowState(),
    val current: MetricRowState = MetricRowState(),
    /** Null for a basic workout, which has nothing to show. */
    val step: RunStepState? = null,
    val nextStep: RunNextStepState? = null,
    val workoutRows: List<RunWorkoutRowState> = emptyList(),
    val currentStepIndex: Int = 0,
    /** The latest lap is first. */
    val previousLaps: List<RunLapState> = emptyList(),
    /** One line for each part of the run between pauses. */
    val route: List<List<RoutePoint>> = emptyList(),
    val hrDebugVisible: Boolean = false,
    val hrDebugText: String = "",
    val isPaused: Boolean = false,
    val buttonsLocked: Boolean = false,
)
