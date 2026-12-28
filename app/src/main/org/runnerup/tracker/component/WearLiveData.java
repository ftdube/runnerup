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
package org.runnerup.tracker.component;

import android.os.Bundle;
import org.runnerup.common.util.Constants.Wear.RunInfo;
import org.runnerup.util.Formatter;
import org.runnerup.workout.Dimension;
import org.runnerup.workout.RepeatStep;
import org.runnerup.workout.Scope;
import org.runnerup.workout.Step;
import org.runnerup.workout.Workout;

/**
 * Writes the current step, heart rate and totals of a workout to the bundles sent to the watch.
 *
 * <p>Amounts are formatted here as the watch does not know the unit settings. Values that are not
 * available are left out, so the watch can tell them from zero.
 */
final class WearLiveData {

  private static final String[] LIVE_KEYS = {
    RunInfo.STEP_TYPE,
    RunInfo.STEP_REPEAT,
    RunInfo.STEP_REPEAT_COUNT,
    RunInfo.STEP_REMAINING,
    RunInfo.STEP_PROGRESS,
    RunInfo.NEXT_STEP_TYPE,
    RunInfo.NEXT_STEP_AMOUNT,
    RunInfo.HEART_RATE,
    RunInfo.CURRENT_PACE,
  };

  private WearLiveData() {}

  /**
   * Replace the live values in a workout event.
   *
   * @param b the event, may be a resent event with old values
   * @param workout the workout, null if there is none
   * @param formatter formatter with the user's units
   */
  static void update(Bundle b, Workout workout, Formatter formatter) {
    for (String key : LIVE_KEYS) {
      b.remove(key);
    }
    if (workout == null || formatter == null) return;

    putCurrentStep(b, workout, formatter);
    putNextStep(b, workout, formatter);

    long heartRate = Math.round(workout.getHeartRate(Scope.CURRENT));
    if (heartRate > 0) {
      b.putInt(RunInfo.HEART_RATE, (int) heartRate);
    }

    double pace = workout.getPace(Scope.CURRENT);
    if (pace > 0) {
      b.putString(
          RunInfo.CURRENT_PACE, formatter.format(Formatter.Format.TXT_SHORT, Dimension.PACE, pace));
    }
  }

  private static void putCurrentStep(Bundle b, Workout workout, Formatter formatter) {
    Step step = workout.getCurrentStep();
    if (step == null) return;

    b.putInt(RunInfo.STEP_TYPE, step.getIntensity().getValue());

    RepeatStep repeat = workout.getCurrentRepeatStep();
    if (repeat != null) {
      b.putInt(RunInfo.STEP_REPEAT, repeat.getCurrentRepeat() + 1);
      b.putInt(RunInfo.STEP_REPEAT_COUNT, repeat.getRepeatCount());
    }

    Dimension dim = step.getDurationType();
    if (dim == null) return;

    double remaining = workout.getRemaining(Scope.STEP, dim);
    b.putString(
        RunInfo.STEP_REMAINING,
        formatter.formatRemaining(Formatter.Format.TXT_SHORT, dim, remaining));

    double planned = step.getPlannedDuration();
    if (planned > 0) {
      double progress = 1 - remaining / planned;
      b.putFloat(RunInfo.STEP_PROGRESS, (float) Math.max(0, Math.min(1, progress)));
    }
  }

  private static void putNextStep(Bundle b, Workout workout, Formatter formatter) {
    Step next = workout.getNextStep();
    if (next == null) return;

    b.putInt(RunInfo.NEXT_STEP_TYPE, next.getIntensity().getValue());

    Dimension dim = next.getDurationType();
    if (dim != null) {
      b.putString(
          RunInfo.NEXT_STEP_AMOUNT,
          formatter.format(Formatter.Format.TXT_SHORT, dim, next.getPlannedDuration()));
    }
  }

  /** Add the total distance and time of the activity. */
  static void putTotals(Bundle b, Workout workout, Formatter formatter) {
    if (workout == null || formatter == null) return;

    b.putString(
        RunInfo.TOTAL_DISTANCE,
        formatter.format(
            Formatter.Format.TXT_SHORT, Dimension.DISTANCE, workout.getDistance(Scope.ACTIVITY)));
    b.putString(
        RunInfo.TOTAL_TIME,
        formatter.format(
            Formatter.Format.TXT_SHORT, Dimension.TIME, workout.getTime(Scope.ACTIVITY)));
  }
}
