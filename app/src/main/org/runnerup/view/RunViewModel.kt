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

import android.content.res.Resources
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants
import org.runnerup.util.Formatter
import org.runnerup.workout.Dimension
import org.runnerup.workout.Intensity
import org.runnerup.workout.RepeatStep
import org.runnerup.workout.Scope
import org.runnerup.workout.Step
import org.runnerup.workout.Workout

class RunViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RunUiState())
    val uiState: StateFlow<RunUiState> = _uiState.asStateFlow()

    private val historyReader = RunHistoryReader()
    private var historyJob: Job? = null

    fun setSport(name: String) {
        _uiState.update { it.copy(sport = name) }
    }

    fun setVelocity(label: String, unit: String) {
        _uiState.update { it.copy(velocityLabel = label, velocityUnit = unit) }
    }

    fun setButtonsLocked(locked: Boolean) {
        _uiState.update { it.copy(buttonsLocked = locked) }
    }

    /**
     * Shows the current values of the workout.
     *
     * @param showHr true if a heart rate sensor is connected
     * @param hrDebug heart rate debug log, null if it is not shown
     */
    fun updateWorkout(
        workout: Workout,
        formatter: Formatter,
        resources: Resources,
        showHr: Boolean,
        hrDebug: String?,
    ) {
        val currentStep: Step? = workout.currentStep
        val isBasic = workout.workoutType == Constants.WORKOUT_TYPE.BASIC
        val showInterval = currentStep != null &&
            !isBasic &&
            currentStep.intensity == Intensity.ACTIVE
        // A basic workout has a step with an end only while it counts down to the start
        val showStep = currentStep != null && (!isBasic || currentStep.hasLength)
        val steps = workout.stepList

        _uiState.update {
            it.copy(
                showHr = showHr,
                showInterval = showInterval,
                total = metricRow(workout, formatter, Scope.ACTIVITY, showHr),
                interval = if (showInterval) {
                    metricRow(workout, formatter, Scope.STEP, showHr)
                } else {
                    MetricRowState()
                },
                lap = metricRow(workout, formatter, Scope.LAP, showHr),
                current = MetricRowState(
                    pace = formatPace(workout, formatter, Scope.CURRENT),
                    hr = formatHr(workout, formatter, Scope.CURRENT, showHr),
                ),
                step = if (showStep) stepState(workout, currentStep, formatter, resources) else null,
                nextStep = if (showStep) {
                    findNextStep(workout.steps, currentStep)?.let { next ->
                        nextStepState(next, formatter, resources)
                    }
                } else {
                    null
                },
                workoutRows = steps.map { entry ->
                    stepRow(entry.step(), entry.level(), entry.step() === currentStep, formatter, resources)
                },
                currentStepIndex = steps.indexOfFirst { entry -> entry.step() === currentStep }.coerceAtLeast(0),
                hrDebugVisible = hrDebug != null,
                hrDebugText = hrDebug.orEmpty(),
                isPaused = workout.isPaused,
            )
        }
    }

    /** Shows the laps and the route that the tracker saved since the last call. */
    fun updateHistory(
        db: SQLiteDatabase,
        activityId: Long,
        isBasic: Boolean,
        formatter: Formatter,
        resources: Resources,
    ) {
        if (historyJob?.isActive == true) {
            return
        }
        historyJob = viewModelScope.launch {
            val history = withContext(Dispatchers.IO) {
                try {
                    historyReader.read(db, activityId)
                } catch (e: SQLException) {
                    // The recording goes on without them
                    Log.w("RunViewModel", "Laps and route not read", e)
                    null
                }
            }
            if (history != null) {
                setHistory(history, isBasic, formatter, resources)
            }
        }
    }

    internal fun setHistory(
        history: RunHistory,
        isBasic: Boolean,
        formatter: Formatter,
        resources: Resources,
    ) {
        val laps = history.laps.mapIndexed { index, lap ->
            RunLapState(
                id = lap.id,
                name = if (isBasic) {
                    String.format(Locale.getDefault(), "%s %d", resources.getString(CommonR.string.Lap), index + 1)
                } else {
                    intensityName(lap.intensity, resources)
                },
                intensity = if (isBasic) null else lap.intensity,
                values = MetricRowState(
                    time = formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, lap.seconds),
                    distance = formatter.formatDistance(Formatter.Format.TXT_SHORT, Math.round(lap.meters)),
                    pace = formatter.formatVelocityByPreferredUnit(
                        Formatter.Format.TXT_SHORT,
                        if (lap.seconds > 0) lap.meters / lap.seconds else 0.0,
                    ),
                    hr = if (lap.heartRate > 0) {
                        formatter.formatHeartRate(Formatter.Format.TXT_SHORT, lap.heartRate.toDouble())
                    } else {
                        ""
                    },
                ),
            )
        }
        _uiState.update { it.copy(previousLaps = laps.asReversed(), route = history.route) }
    }

    private fun metricRow(
        workout: Workout,
        formatter: Formatter,
        scope: Scope,
        showHr: Boolean,
    ) = MetricRowState(
        time = formatter.formatElapsedTime(Formatter.Format.TXT_SHORT, Math.round(workout.getTime(scope))),
        distance = formatter.formatDistance(
            Formatter.Format.TXT_SHORT,
            Math.round(workout.getDistance(scope)),
        ),
        pace = formatPace(workout, formatter, scope),
        hr = formatHr(workout, formatter, scope, showHr),
    )

    private fun formatPace(workout: Workout, formatter: Formatter, scope: Scope): String =
        formatter.formatVelocityByPreferredUnit(Formatter.Format.TXT_SHORT, workout.getSpeed(scope))

    private fun formatHr(workout: Workout, formatter: Formatter, scope: Scope, showHr: Boolean): String =
        if (showHr) formatter.formatHeartRate(Formatter.Format.TXT_SHORT, workout.getHeartRate(scope)) else ""

    private val Step.hasLength: Boolean
        get() = durationType == Dimension.TIME || durationType == Dimension.DISTANCE

    private fun stepState(
        workout: Workout,
        step: Step,
        formatter: Formatter,
        resources: Resources,
    ): RunStepState {
        val name = intensityName(step.intensity, resources)
        val repeat = workout.stepList.firstOrNull { it.step() === step }?.parent()
        val title = if (repeat != null && repeat.repeatCount > 1) {
            resources.getString(
                CommonR.string.step_repetition,
                name,
                (repeat.currentRepeat + 1).coerceAtMost(repeat.repeatCount),
                repeat.repeatCount,
            )
        } else {
            name
        }
        if (!step.hasLength) {
            return RunStepState(
                intensity = step.intensity,
                title = title,
                planned = resources.getString(CommonR.string.Until_press),
                amount = formatter.formatElapsedTime(
                    Formatter.Format.TXT_SHORT,
                    Math.round(workout.getTime(Scope.STEP)),
                ),
                target = formatTarget(step, formatter),
            )
        }
        val type = step.durationType
        val duration = workout.getDuration(Scope.STEP, type)
        val remaining = workout.getRemaining(Scope.STEP, type)
        return RunStepState(
            intensity = step.intensity,
            title = title,
            planned = formatLength(step, formatter),
            amount = formatter.formatRemaining(Formatter.Format.TXT_SHORT, type, remaining),
            target = formatTarget(step, formatter),
            progress = if (duration > 0) (1 - remaining / duration).toFloat().coerceIn(0f, 1f) else 0f,
        )
    }

    private fun nextStepState(step: Step, formatter: Formatter, resources: Resources): RunNextStepState {
        val name = intensityName(step.intensity, resources)
        return RunNextStepState(
            intensity = step.intensity,
            text = if (step.hasLength) "$name, ${formatLength(step, formatter)}" else name,
        )
    }

    private fun stepRow(
        step: Step,
        level: Int,
        isCurrent: Boolean,
        formatter: Formatter,
        resources: Resources,
    ) = RunWorkoutRowState(
        intensity = step.intensity,
        name = intensityName(step.intensity, resources),
        level = level,
        amount = when {
            step.intensity == Intensity.REPEAT && step.currentRepeat >= step.repeatCount ->
                resources.getString(CommonR.string.Finished)

            step.intensity == Intensity.REPEAT ->
                String.format(Locale.getDefault(), "%d/%d", step.currentRepeat + 1, step.repeatCount)

            step.hasLength -> formatLength(step, formatter)

            else -> resources.getString(CommonR.string.Until_press)
        },
        target = formatTarget(step, formatter),
        isCurrent = isCurrent,
    )

    private fun formatLength(step: Step, formatter: Formatter): String =
        formatter.format(Formatter.Format.TXT_SHORT, step.durationType, step.durationValue)

    /** The names are for use in a sentence. */
    private fun intensityName(intensity: Intensity, resources: Resources): String =
        resources.getString(intensity.textId).replaceFirstChar { it.titlecase(Locale.getDefault()) }

    private fun formatTarget(step: Step, formatter: Formatter): String {
        val type = step.targetType ?: return ""
        val range = step.targetValue
        val min = formatter.format(Formatter.Format.TXT_SHORT, type, range.minValue)
        if (range.minValue == range.maxValue) {
            return min
        }
        val max = formatter.format(Formatter.Format.TXT_SHORT, type, range.maxValue)
        return String.format(Locale.getDefault(), "%s-%s", min, max)
    }
}

/**
 * The step after [current], also when that is a repetition.
 *
 * @return null after the last step
 */
internal fun findNextStep(steps: List<Step>, current: Step): Step? {
    // The repeats around the current step, the outermost first
    fun repeatsAround(list: List<Step>): List<RepeatStep>? {
        if (list.any { it === current }) return emptyList()
        return list.filterIsInstance<RepeatStep>().firstNotNullOfOrNull { repeat ->
            repeatsAround(repeat.steps)?.let { listOf(repeat) + it }
        }
    }

    fun firstStep(list: List<Step>): Step? = list.firstNotNullOfOrNull { step ->
        when {
            step !is RepeatStep -> step
            step.repeatCount > 0 -> firstStep(step.steps)
            else -> null
        }
    }

    var child = current
    for (repeat in repeatsAround(steps)?.asReversed() ?: return null) {
        firstStep(repeat.steps.dropWhile { it !== child }.drop(1))?.let { return it }
        if (repeat.currentRepeat + 1 < repeat.repeatCount) {
            return firstStep(repeat.steps)
        }
        child = repeat
    }
    return firstStep(steps.dropWhile { it !== child }.drop(1))
}
