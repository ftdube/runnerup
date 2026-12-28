package org.runnerup.workout;

/*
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import android.content.ContentValues;
import android.content.Context;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.runnerup.tracker.Tracker;
import org.runnerup.workout.feedback.RUTextToSpeech;

/** Runs real workouts against a fake tracker, range 130 to 150 and grace period 10 s */
public class TargetTriggerHeartRateTest {
  private static final int GRACE_SECONDS = 10;
  private static final int INSIDE = 145;
  private static final int ABOVE = 153;

  private MockedStatic<Log> log;
  private MockedConstruction<ContentValues> contentValues;

  /** Activity times (s) of the cues, and the values they report */
  private final List<Double> cueTimes = new ArrayList<>();

  private final List<Double> cueValues = new ArrayList<>();
  private double now;

  @Before
  public void setUp() {
    log = mockStatic(Log.class);
    contentValues = mockConstruction(ContentValues.class);
  }

  @After
  public void tearDown() {
    contentValues.close();
    log.close();
  }

  private Step step(Intensity intensity, double seconds) {
    Step step = new Step();
    step.setIntensity(intensity);
    if (seconds > 0) {
      step.setDurationType(Dimension.TIME);
      step.setDurationValue(seconds);
    }
    return step;
  }

  private Step targetStep(double seconds) {
    Step step = step(Intensity.ACTIVE, seconds);
    TargetTrigger trigger = new TargetTrigger(Dimension.HR, 20, GRACE_SECONDS);
    trigger.range = new Range(130, 150);
    trigger.triggerAction.add(
        new Feedback() {
          @Override
          public boolean equals(Feedback other) {
            return this == other;
          }

          @Override
          public void emit(Workout s, Context ctx) {
            cueTimes.add(now);
            cueValues.add(trigger.getValue());
          }
        });
    step.triggers.add(trigger);
    return step;
  }

  /** The step time changes with the GPS updates, the workout ticks twice for each */
  private void run(int seconds, double gpsInterval, IntUnaryOperator heartRate, Step... steps) {
    Tracker tracker = mock(Tracker.class);
    when(tracker.isComponentConnected(any())).thenReturn(true);
    when(tracker.getTimeMs()).thenAnswer(i -> Math.round(now * 1000));
    when(tracker.getCurrentHRValue()).thenAnswer(i -> heartRate.applyAsInt((int) Math.round(now)));

    Workout workout = new Workout();
    workout.setTracker(tracker);
    workout.steps.addAll(List.of(steps));
    // Needed for the workout to accept the same feedback again
    workout.onBind(workout, new HashMap<>(Map.of(Workout.KEY_TTS, mock(RUTextToSpeech.class))));
    now = 0;
    workout.onStart(Scope.ACTIVITY, workout);
    for (int i = 0; i * gpsInterval <= seconds; i++) {
      now = i * gpsInterval;
      workout.onTick();
      workout.onTick();
    }
  }

  private void assertCueWithinGracePeriod(int leftRangeAt) {
    assertFalse("No cue", cueTimes.isEmpty());
    double delay = cueTimes.get(0) - leftRangeAt;
    assertTrue("Cue after " + delay + " s", delay > 0 && delay <= GRACE_SECONDS);
  }

  @Test
  public void basicWorkout() {
    run(120, 1, t -> t < 63 ? INSIDE : ABOVE, targetStep(0));
    assertCueWithinGracePeriod(63);
  }

  @Test
  public void intervalWorkout() {
    RepeatStep repeat = new RepeatStep();
    repeat.setRepeatCount(2);
    repeat.steps.add(targetStep(60));
    repeat.steps.add(step(Intensity.RECOVERY, 30));
    // Second repetition is from 160 to 220 s
    run(
        250,
        1,
        t -> t < 183 ? INSIDE : ABOVE,
        step(Intensity.WARMUP, 70),
        repeat,
        step(Intensity.COOLDOWN, 0));
    assertCueWithinGracePeriod(183);
  }

  @Test
  public void advancedWorkout() {
    run(200, 1, t -> t < 95 ? INSIDE : ABOVE, targetStep(70), targetStep(100));
    assertCueWithinGracePeriod(95);
  }

  @Test
  public void belowRange() {
    run(120, 1, t -> t < 63 ? 135 : 127, targetStep(0));
    assertCueWithinGracePeriod(63);
  }

  @Test
  public void gpsUpdatesJustBelowOneSecondApart() {
    run(120, 0.998, t -> t < 63 ? INSIDE : ABOVE, targetStep(0));
    assertCueWithinGracePeriod(63);
  }

  @Test
  public void cueReportsValueOutsideRange() {
    run(75, 1, t -> t < 63 ? INSIDE : ABOVE, targetStep(0));
    assertEquals(List.of((double) ABOVE), cueValues);
  }

  @Test
  public void cueRepeatsWithGracePeriod() {
    run(300, 1, t -> ABOVE, targetStep(0));
    for (int i = 1; i < cueTimes.size(); i++) {
      assertEquals(GRACE_SECONDS, cueTimes.get(i) - cueTimes.get(i - 1), 0.01);
    }
    assertEquals(30, cueTimes.size());
  }

  @Test
  public void shortExcursionsGiveNoCue() {
    run(600, 1, t -> t % 60 < 5 ? ABOVE : 140, targetStep(0));
    assertEquals(List.of(), cueTimes);
  }

  @Test
  public void missingReadingsDoNotCountAsBelowRange() {
    run(75, 1, t -> t < 63 ? INSIDE : 0, targetStep(0));
    assertFalse(cueValues.contains(0d));
  }
}
