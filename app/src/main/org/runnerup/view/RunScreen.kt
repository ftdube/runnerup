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

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.common.R as CommonR

class RunComposeHost(
    context: Context,
    state: StateFlow<RunUiState>,
    onNewLap: Runnable,
    onPauseResume: Runnable,
    onStop: Runnable,
    onScreenTap: LongTapCallback,
) {
    fun interface LongTapCallback {
        fun onDown(eventTimeMillis: Long)
    }

    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                RunScreen(
                    state = uiState,
                    onNewLap = { onNewLap.run() },
                    onPauseResume = { onPauseResume.run() },
                    onStop = { onStop.run() },
                    onPointerDown = { eventTime -> onScreenTap.onDown(eventTime) },
                )
            }
        }
    }
}

internal val CardShape = RoundedCornerShape(7.dp)

@Composable
fun RunScreen(
    state: RunUiState,
    modifier: Modifier = Modifier,
    onNewLap: () -> Unit = {},
    onPauseResume: () -> Unit = {},
    onStop: () -> Unit = {},
    onPointerDown: (Long) -> Unit = {},
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.currentStepIndex, state.workoutRows.size) {
        if (state.currentStepIndex in state.workoutRows.indices) {
            listState.animateScrollToItem(state.currentStepIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    onPointerDown(down.uptimeMillis.takeIf { it > 0L } ?: SystemClock.uptimeMillis())
                }
            },
    ) {
        // Metric header row
        Row(
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            RunHeaderText(
                text = stringResource(CommonR.string.time),
                modifier = Modifier.weight(1f),
            )
            RunHeaderText(
                text = stringResource(CommonR.string.distance),
                modifier = Modifier.weight(1f),
            )
            RunHeaderText(
                text = state.velocityLabel.ifEmpty { stringResource(CommonR.string.Pace) },
                modifier = Modifier.weight(1f),
            )
            if (state.showHr) {
                RunHeaderText(
                    text = stringResource(CommonR.string.metrics_heartrate),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 3.dp),
                )
            }
        }

        // Metric cards
        MetricRowCard(
            title = stringResource(CommonR.string.Total),
            rowState = state.total,
            showHr = state.showHr,
        )
        if (state.showInterval) {
            MetricRowCard(
                title = stringResource(CommonR.string.Interval),
                rowState = state.interval,
                showHr = state.showHr,
            )
        }
        MetricRowCard(
            title = stringResource(CommonR.string.Lap),
            rowState = state.lap,
            showHr = state.showHr,
        )
        MetricRowCard(
            title = stringResource(CommonR.string.Current),
            rowState = state.current,
            showHr = state.showHr,
            paceEndPadding = 3.dp,
        )

        // Countdown box. It always takes its space, so that the list below does not move
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .alpha(if (state.countdownVisible) 1f else 0f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = state.countdownText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(20.dp),
            )
        }

        // Workout steps list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            itemsIndexed(state.workoutRows) { index, row ->
                WorkoutStepRow(row = row)
                if (index < state.workoutRows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // Optional HR debug log
        if (state.hrDebugVisible) {
            Text(
                text = state.hrDebugText,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 120.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }

        // Bottom control buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
        ) {
            ActionButton(
                text = stringResource(CommonR.string.Lap),
                iconRes = CommonR.drawable.ic_av_newlap,
                style = ButtonStyle.TONAL,
                onClick = onNewLap,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                text = stringResource(
                    if (state.isPaused) CommonR.string.Resume else CommonR.string.Pause,
                ),
                iconRes = if (state.isPaused) {
                    CommonR.drawable.ic_av_play_arrow
                } else {
                    CommonR.drawable.ic_av_pause
                },
                style = if (state.isPaused) ButtonStyle.FILLED else ButtonStyle.TONAL,
                onClick = onPauseResume,
                modifier = Modifier.weight(1f),
            )
        }
        ActionButton(
            text = stringResource(CommonR.string.Stop),
            iconRes = CommonR.drawable.ic_av_stop,
            style = if (state.buttonsLocked) ButtonStyle.TONAL else ButtonStyle.DESTRUCTIVE,
            onClick = onStop,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RunHeaderText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 15.sp,
        fontStyle = FontStyle.Italic,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

@Composable
private fun MetricRowCard(
    title: String,
    rowState: MetricRowState,
    showHr: Boolean,
    paceEndPadding: Dp = 0.dp,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(start = 10.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetricValueText(rowState.time, Modifier.weight(1f))
            MetricValueText(rowState.distance, Modifier.weight(1f))
            MetricValueText(
                rowState.pace,
                Modifier
                    .weight(1f)
                    .padding(end = paceEndPadding),
            )
            if (showHr) {
                MetricValueText(
                    rowState.hr,
                    Modifier
                        .weight(1f)
                        .padding(end = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun MetricValueText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 20.sp,
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

@Composable
private fun WorkoutStepRow(row: RunWorkoutRowState) {
    val color = if (row.isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (row.isCurrent) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.background
                },
            ),
        horizontalArrangement = Arrangement.Start,
    ) {
        Text(
            text = row.intensity,
            color = color,
            modifier = Modifier
                .weight(1f)
                .padding(start = (row.level * 10).dp),
        )
        Text(
            text = row.durationType,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = row.durationValue,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = row.targetPace,
            color = color,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(name = "Run Screen (Dark)")
@Composable
fun RunScreenPreview() {
    RunnerUpTheme {
        RunScreen(
            state = RunUiState(
                velocityLabel = "min/km",
                showHr = true,
                showInterval = true,
                total = MetricRowState(time = "12:34", distance = "2.50", pace = "5:00", hr = "145"),
                interval = MetricRowState(time = "05:00", distance = "1.00", pace = "5:00", hr = "150"),
                lap = MetricRowState(time = "05:00", distance = "1.00", pace = "5:00", hr = "150"),
                current = MetricRowState(pace = "4:50", hr = "155"),
                workoutRows = listOf(
                    RunWorkoutRowState("Warm up", 0, "Time", "05:00", "", false),
                    RunWorkoutRowState("Active", 1, "Distance", "1.00 km", "4:45-5:15", true),
                    RunWorkoutRowState("Rest", 1, "Time", "01:00", "", false),
                ),
                currentStepIndex = 1,
            ),
        )
    }
}
