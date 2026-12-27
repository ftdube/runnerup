package org.runnerup.tracker.component;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import android.content.ContentValues;
import android.os.Bundle;
import java.util.HashMap;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.stubbing.Answer;
import org.runnerup.common.util.Constants.DB.INTENSITY;
import org.runnerup.common.util.Constants.Wear.RunInfo;
import org.runnerup.tracker.Tracker;
import org.runnerup.util.Formatter;
import org.runnerup.workout.Dimension;
import org.runnerup.workout.Intensity;
import org.runnerup.workout.RepeatStep;
import org.runnerup.workout.Scope;
import org.runnerup.workout.Step;
import org.runnerup.workout.Workout;

public class WearLiveDataTest {

  private MockedConstruction<ContentValues> contentValues;
  private final Tracker tracker = mock(Tracker.class);
  private final Workout workout = new Workout();
  private final Formatter formatter = mock(Formatter.class);

  /** What the mocked bundle holds */
  private final Map<String, Object> sent = new HashMap<>();

  private final Bundle bundle = mock(Bundle.class);

  @Before
  public void setUp() {
    contentValues = mockConstruction(ContentValues.class);
    workout.setTracker(tracker);
    when(tracker.getCurrentHRValue()).thenReturn(null);
    when(tracker.getCurrentSpeed()).thenReturn(null);

    Answer<String> format = i -> i.getArgument(1) + " " + Math.round((double) i.getArgument(2));
    when(formatter.format(any(), any(), anyDouble())).thenAnswer(format);
    when(formatter.formatRemaining(any(), any(), anyDouble())).thenAnswer(format);

    Answer<Void> put =
        i -> {
          sent.put(i.getArgument(0), i.getArgument(1));
          return null;
        };
    doAnswer(put).when(bundle).putInt(anyString(), anyInt());
    doAnswer(put).when(bundle).putFloat(anyString(), anyFloat());
    doAnswer(put).when(bundle).putString(anyString(), any());
    doAnswer(i -> sent.remove((String) i.getArgument(0))).when(bundle).remove(anyString());
  }

  @After
  public void tearDown() {
    contentValues.close();
  }

  private static Step step(Intensity intensity, Dimension dim, double duration) {
    Step step = new Step();
    step.setIntensity(intensity);
    step.setDurationType(dim);
    step.setDurationValue(duration);
    return step;
  }

  private void start(Step... steps) {
    for (Step s : steps) workout.addStep(s);
    workout.onInit(workout);
    workout.onStart(Scope.ACTIVITY, workout);
  }

  private void update() {
    WearLiveData.update(bundle, workout, formatter);
  }

  @Test
  public void intervalStep() {
    RepeatStep repeat = new RepeatStep();
    repeat.setRepeatCount(3);
    repeat.getSteps().add(step(Intensity.ACTIVE, Dimension.DISTANCE, 800));
    repeat.getSteps().add(step(Intensity.RECOVERY, Dimension.TIME, 90));
    start(repeat);
    workout.onNextStep();
    workout.onNextStep();
    when(tracker.getDistance()).thenReturn(200.0);
    when(tracker.getCurrentHRValue()).thenReturn(164);
    when(tracker.getCurrentSpeed()).thenReturn(0.25);

    update();

    Map<String, Object> expected = new HashMap<>();
    expected.put(RunInfo.STEP_TYPE, INTENSITY.ACTIVE);
    expected.put(RunInfo.STEP_REPEAT, 2);
    expected.put(RunInfo.STEP_REPEAT_COUNT, 3);
    expected.put(RunInfo.STEP_REMAINING, "DISTANCE 600");
    expected.put(RunInfo.STEP_PROGRESS, 0.25f);
    expected.put(RunInfo.NEXT_STEP_TYPE, INTENSITY.RECOVERY);
    expected.put(RunInfo.NEXT_STEP_AMOUNT, "TIME 90");
    expected.put(RunInfo.HEART_RATE, 164);
    expected.put(RunInfo.CURRENT_PACE, "PACE 4");
    assertEquals(expected, sent);
  }

  @Test
  public void untilPressSendsNoAmounts() {
    start(step(Intensity.WARMUP, null, 0), step(Intensity.ACTIVE, null, 0));

    update();

    // No heart rate, pace, repeat or amounts either
    assertEquals(
        Map.of(RunInfo.STEP_TYPE, INTENSITY.WARMUP, RunInfo.NEXT_STEP_TYPE, INTENSITY.ACTIVE),
        sent);
  }

  @Test
  public void zeroHeartRateIsAbsent() {
    start(step(Intensity.ACTIVE, null, 0));
    when(tracker.getCurrentHRValue()).thenReturn(0);
    update();
    assertFalse(sent.containsKey(RunInfo.HEART_RATE));
  }

  @Test
  public void resentEventDropsValuesThatAreGone() {
    start(step(Intensity.ACTIVE, Dimension.DISTANCE, 800), step(Intensity.COOLDOWN, null, 0));
    when(tracker.getCurrentHRValue()).thenReturn(150);
    sent.put(RunInfo.DATA + "0.0", "kept");
    update();
    assertEquals(150, sent.get(RunInfo.HEART_RATE));

    when(tracker.getCurrentHRValue()).thenReturn(null);
    workout.onNextStep();
    update();

    assertEquals(Map.of(RunInfo.DATA + "0.0", "kept", RunInfo.STEP_TYPE, INTENSITY.COOLDOWN), sent);
  }

  @Test
  public void progressStaysInRangeWhenStepOverruns() {
    start(step(Intensity.ACTIVE, Dimension.DISTANCE, 800));
    when(tracker.getDistance()).thenReturn(805.0);
    update();
    assertEquals(1f, sent.get(RunInfo.STEP_PROGRESS));
    assertEquals("DISTANCE 0", sent.get(RunInfo.STEP_REMAINING));
  }

  @Test
  public void totalsAreAvailableAfterTheLastStep() {
    start(step(Intensity.ACTIVE, null, 0));
    when(tracker.getDistance()).thenReturn(5010.0);
    when(tracker.getTimeMs()).thenReturn(1_640_000L);
    workout.onNextStep();
    assertNull(workout.getCurrentStep());

    WearLiveData.putTotals(bundle, workout, formatter);

    assertEquals(
        Map.of(RunInfo.TOTAL_DISTANCE, "DISTANCE 5010", RunInfo.TOTAL_TIME, "TIME 1640"), sent);
  }

  @Test
  public void noWorkoutSendsNothing() {
    WearLiveData.update(bundle, null, formatter);
    WearLiveData.putTotals(bundle, null, formatter);
    assertEquals(Map.of(), sent);
  }
}
