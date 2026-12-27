package org.runnerup.workout;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;

import android.content.ContentValues;
import android.os.SystemClock;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.runnerup.tracker.Tracker;

public class WorkoutNextStepTest {

  private MockedConstruction<ContentValues> contentValues;
  private MockedStatic<SystemClock> clock;
  private final Workout workout = new Workout();

  @Before
  public void setUp() {
    contentValues = mockConstruction(ContentValues.class);
    clock = mockStatic(SystemClock.class);
    workout.setTracker(mock(Tracker.class));
  }

  @After
  public void tearDown() {
    clock.close();
    contentValues.close();
  }

  private static Step step(Intensity intensity) {
    Step step = new Step();
    step.setIntensity(intensity);
    return step;
  }

  private static RepeatStep repeat(int count, Step... steps) {
    RepeatStep repeat = new RepeatStep();
    repeat.setRepeatCount(count);
    for (Step s : steps) repeat.getSteps().add(s);
    return repeat;
  }

  private void start(Step... steps) {
    for (Step s : steps) workout.addStep(s);
    workout.onInit(workout);
    workout.onStart(Scope.ACTIVITY, workout);
  }

  /** The announced next step must be the one that then runs, through the whole workout. */
  private int assertNextStepMatchesUntilEnd() {
    int count = 1;
    Step next = workout.getNextStep();
    while (next != null) {
      workout.onNextStep();
      assertSame("step " + count, next, workout.getCurrentStep());
      next = workout.getNextStep();
      count++;
    }
    workout.onNextStep();
    assertNull(workout.getCurrentStep());
    return count;
  }

  @Test
  public void notStartedHasNoNextStep() {
    workout.addStep(step(Intensity.ACTIVE));
    assertNull(workout.getNextStep());
    assertNull(workout.getCurrentRepeatStep());
  }

  @Test
  public void intervalWorkout() {
    start(
        step(Intensity.WARMUP),
        repeat(3, step(Intensity.ACTIVE), step(Intensity.RESTING)),
        step(Intensity.COOLDOWN));
    assertEquals(8, assertNextStepMatchesUntilEnd());
  }

  @Test
  public void nestedRepeatIsAnnouncedFromItsFirstStepInEachRound() {
    start(
        repeat(
            2,
            step(Intensity.WARMUP),
            repeat(3, step(Intensity.ACTIVE), step(Intensity.RECOVERY)),
            step(Intensity.RESTING)));
    assertEquals(16, assertNextStepMatchesUntilEnd());
  }

  @Test
  public void emptyRepeatsAreSkipped() {
    Step last = step(Intensity.COOLDOWN);
    start(step(Intensity.WARMUP), repeat(0, step(Intensity.ACTIVE)), repeat(2), last);
    assertSame(last, workout.getNextStep());
  }

  @Test
  public void emptyRepeatAsFirstStepDoesNotAnnounceItsOwnSteps() {
    Step last = step(Intensity.COOLDOWN);
    start(repeat(0, step(Intensity.ACTIVE), step(Intensity.RESTING)), last);
    assertSame(last, workout.getNextStep());

    workout.onTick();
    assertSame(last, workout.getCurrentStep());
  }

  @Test
  public void currentRepeatStepIsTheInnermost() {
    RepeatStep inner = repeat(3, step(Intensity.ACTIVE));
    RepeatStep outer = repeat(2, step(Intensity.WARMUP), inner);
    start(outer, step(Intensity.COOLDOWN));

    assertSame(outer, workout.getCurrentRepeatStep());
    workout.onNextStep();
    assertSame(inner, workout.getCurrentRepeatStep());
    workout.onNextStep();
    assertEquals(1, workout.getCurrentRepeatStep().getCurrentRepeat());

    while (workout.getNextStep() != null) workout.onNextStep();
    assertNull(workout.getCurrentRepeatStep());
  }

  @Test
  public void plannedDurationIsKeptWhenPausedDuringRest() {
    PauseStep rest = new PauseStep();
    rest.setIntensity(Intensity.RESTING);
    rest.setDurationType(Dimension.TIME);
    rest.setDurationValue(60);
    start(rest);

    clock.when(SystemClock::elapsedRealtime).thenReturn(10_000L);
    workout.onPause(workout);

    assertEquals(70, rest.getDurationValue(), 0.001);
    assertEquals(60, rest.getPlannedDuration(), 0.001);
    assertEquals(60, workout.getRemaining(Scope.STEP, Dimension.TIME), 0.001);
  }
}
