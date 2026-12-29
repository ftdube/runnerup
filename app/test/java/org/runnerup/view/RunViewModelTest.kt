package org.runnerup.view

import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyDouble
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.runnerup.common.R as CommonR
import org.runnerup.common.util.Constants
import org.runnerup.util.Formatter
import org.runnerup.workout.Dimension
import org.runnerup.workout.Intensity
import org.runnerup.workout.RepeatStep
import org.runnerup.workout.Scope
import org.runnerup.workout.Step
import org.runnerup.workout.Workout

class RunViewModelTest {
    private val formatter = mock(Formatter::class.java)
    private val resources = mock(Resources::class.java)
    private val workout = mock(Workout::class.java)
    private val viewModel = RunViewModel()

    @Before
    fun setUp() {
        `when`(formatter.formatElapsedTime(any(), anyLong())).thenReturn("time")
        `when`(formatter.format(any(), any(), anyDouble())).thenReturn("length")
        `when`(formatter.formatRemaining(any(), any(), anyDouble())).thenReturn("remaining")
        `when`(formatter.formatDistance(any(), anyLong())).thenReturn("distance")
        `when`(formatter.formatVelocityByPreferredUnit(any(), anyDouble())).thenReturn("pace")
        `when`(formatter.formatHeartRate(any(), anyDouble())).thenReturn("hr")
        `when`(resources.getString(anyInt())).thenReturn("text")
        `when`(workout.stepList).thenReturn(emptyList())
    }

    private fun update(showHr: Boolean = false) =
        viewModel.updateWorkout(workout, formatter, resources, showHr, null)

    private fun step(intensity: Intensity, type: Dimension? = null, value: Double = 0.0) = Step().apply {
        setIntensity(intensity)
        durationType = type
        durationValue = value
    }

    private fun repeat(count: Int, vararg children: Step) = RepeatStep().apply {
        repeatCount = count
        steps.addAll(children)
    }

    @Test
    fun lockSurvivesWorkoutUpdate() {
        viewModel.setVelocity("Pace", "/km")
        viewModel.setButtonsLocked(true)
        update()

        assertTrue(viewModel.uiState.value.buttonsLocked)
        assertEquals("Pace", viewModel.uiState.value.velocityLabel)
        assertEquals(MetricRowState("time", "distance", "pace", ""), viewModel.uiState.value.total)
    }

    @Test
    fun heartRateOnlyShownWhenConnected() {
        update(showHr = false)
        assertEquals("", viewModel.uiState.value.lap.hr)
        update(showHr = true)
        assertEquals("hr", viewModel.uiState.value.lap.hr)
    }

    @Test
    fun intervalRowHiddenForBasicWorkout() {
        val active = step(Intensity.ACTIVE)
        `when`(workout.currentStep).thenReturn(active)
        `when`(workout.workoutType).thenReturn(Constants.WORKOUT_TYPE.BASIC)
        update()
        assertFalse(viewModel.uiState.value.showInterval)

        `when`(workout.workoutType).thenReturn(Constants.WORKOUT_TYPE.INTERVAL)
        update()
        assertTrue(viewModel.uiState.value.showInterval)
    }

    @Test
    fun currentStepIsMarked() {
        val first = step(Intensity.WARMUP)
        val second = step(Intensity.ACTIVE)
        `when`(workout.stepList).thenReturn(
            listOf(Workout.StepListEntry(0, first, 0, null), Workout.StepListEntry(1, second, 1, null)),
        )
        `when`(workout.currentStep).thenReturn(second)
        update()

        val state = viewModel.uiState.value
        assertEquals(1, state.currentStepIndex)
        assertEquals(listOf(false, true), state.workoutRows.map { it.isCurrent })
        assertEquals(listOf(0, 1), state.workoutRows.map { it.level })
    }

    private fun showStep(step: Step, type: Int, parent: Step? = null) {
        `when`(workout.stepList).thenReturn(listOf(Workout.StepListEntry(0, step, 0, parent)))
        `when`(workout.steps).thenReturn(listOf(parent ?: step))
        `when`(workout.currentStep).thenReturn(step)
        `when`(workout.workoutType).thenReturn(type)
        update()
    }

    @Test
    fun basicWorkoutHasNoStepCard() {
        showStep(step(Intensity.ACTIVE), Constants.WORKOUT_TYPE.BASIC)
        assertNull(viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.nextStep)
    }

    @Test
    fun basicWorkoutShowsCountdownToStart() {
        val countdown = step(Intensity.RESTING, Dimension.TIME, 10.0)
        showStep(countdown, Constants.WORKOUT_TYPE.BASIC)
        assertEquals(Intensity.RESTING, viewModel.uiState.value.step?.intensity)
    }

    @Test
    fun stepShowsWhatRemains() {
        `when`(workout.getDuration(Scope.STEP, Dimension.DISTANCE)).thenReturn(800.0)
        `when`(workout.getRemaining(Scope.STEP, Dimension.DISTANCE)).thenReturn(200.0)
        showStep(step(Intensity.ACTIVE, Dimension.DISTANCE, 800.0), Constants.WORKOUT_TYPE.INTERVAL)

        val state = viewModel.uiState.value.step!!
        assertEquals("remaining", state.amount)
        assertEquals("length", state.planned)
        assertEquals("Text", state.title)
        assertEquals(0.75f, state.progress!!, 0.001f)
    }

    @Test
    fun stepUntilPressShowsElapsedTime() {
        showStep(step(Intensity.WARMUP), Constants.WORKOUT_TYPE.ADVANCED)
        val state = viewModel.uiState.value.step!!
        assertEquals("time", state.amount)
        assertEquals("text", state.planned)
        assertNull(state.progress)
    }

    @Test
    fun repeatedStepShowsItsRepetition() {
        `when`(resources.getString(CommonR.string.step_repetition, "Text", 1, 3)).thenReturn("Text, 1 of 3")
        val active = step(Intensity.ACTIVE)
        showStep(active, Constants.WORKOUT_TYPE.INTERVAL, repeat(3, active))
        assertEquals("Text, 1 of 3", viewModel.uiState.value.step?.title)
    }

    @Test
    fun nextStepFollowsRepeats() {
        val warmup = step(Intensity.WARMUP)
        val active = step(Intensity.ACTIVE)
        val recovery = step(Intensity.RECOVERY)
        val cooldown = step(Intensity.COOLDOWN)
        val twice = repeat(2, active, recovery)
        val steps = listOf(warmup, twice, repeat(0, step(Intensity.ACTIVE)), cooldown)

        assertSame(active, findNextStep(steps, warmup))
        assertSame(recovery, findNextStep(steps, active))
        assertSame(active, findNextStep(steps, recovery))
        // To the last repetition
        repeat(2) { twice.onNextStep(workout) }
        assertSame(recovery, findNextStep(steps, active))
        assertSame(cooldown, findNextStep(steps, recovery))
        assertNull(findNextStep(steps, cooldown))
        assertNull(findNextStep(steps, step(Intensity.ACTIVE)))
    }

    @Test
    fun nextStepFollowsNestedRepeats() {
        val active = step(Intensity.ACTIVE)
        val rest = step(Intensity.RESTING)
        val steps = listOf(repeat(2, repeat(1, active), rest))

        assertSame(rest, findNextStep(steps, active))
        assertSame(active, findNextStep(steps, rest))
    }

    @Test
    fun latestLapIsFirst() {
        val history = RunHistory(
            listOf(
                RecordedLap(1, Intensity.WARMUP, 60, 200.0, 0),
                RecordedLap(2, Intensity.ACTIVE, 0, 0.0, 150),
            ),
            emptyList(),
        )
        viewModel.setHistory(history, false, formatter, resources)
        val laps = viewModel.uiState.value.previousLaps
        assertEquals(listOf(2L, 1L), laps.map { it.id })
        assertEquals(listOf(Intensity.ACTIVE, Intensity.WARMUP), laps.map { it.intensity })
        assertEquals(listOf("hr", ""), laps.map { it.values.hr })

        // All laps of a basic workout are active, so they have numbers instead
        viewModel.setHistory(history, true, formatter, resources)
        assertEquals(listOf("text 2", "text 1"), viewModel.uiState.value.previousLaps.map { it.name })
        assertEquals(listOf(null, null), viewModel.uiState.value.previousLaps.map { it.intensity })
    }
}
