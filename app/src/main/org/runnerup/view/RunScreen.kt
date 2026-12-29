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
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.workout.Intensity

class RunComposeHost(
    context: Context,
    state: StateFlow<RunUiState>,
    onNewLap: Runnable,
    onPauseResume: Runnable,
    onStop: Runnable,
    onLock: LockCallback,
    onScreenTap: LongTapCallback,
) {
    fun interface LongTapCallback {
        fun onDown(eventTimeMillis: Long)
    }

    fun interface LockCallback {
        fun onLock(locked: Boolean)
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
                    onLock = { onLock.onLock(it) },
                    onPointerDown = { eventTime -> onScreenTap.onDown(eventTime) },
                )
            }
        }
    }
}

internal val CardShape = RoundedCornerShape(7.dp)

/** The sizes that depend on the height of the screen. */
@Immutable
private data class RunSizes(
    val headerHeight: Dp,
    val stepAmount: Int,
    val nextHeight: Dp,
    val metricHeight: Dp,
    val metricValue: Int,
    val gap: Dp,
    val buttonHeight: Dp,
    val buttonPadding: PaddingValues,
)

private val RegularSizes = RunSizes(
    headerHeight = 52.dp,
    stepAmount = 57,
    nextHeight = 48.dp,
    metricHeight = 104.dp,
    metricValue = 45,
    gap = 10.dp,
    buttonHeight = 88.dp,
    buttonPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 24.dp),
)

private val CompactSizes = RunSizes(
    headerHeight = 44.dp,
    stepAmount = 40,
    nextHeight = 40.dp,
    metricHeight = 79.dp,
    metricValue = 36,
    gap = 8.dp,
    buttonHeight = 72.dp,
    buttonPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 14.dp),
)

/** The large figures follow the font size of the user up to this, as they are large already. */
private const val MAX_FIGURE_SCALE = 1.3f

@Composable
fun RunScreen(
    state: RunUiState,
    modifier: Modifier = Modifier,
    onNewLap: () -> Unit = {},
    onPauseResume: () -> Unit = {},
    onStop: () -> Unit = {},
    onLock: (Boolean) -> Unit = {},
    onPointerDown: (Long) -> Unit = {},
) {
    var showSteps by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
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
        val sizes = if (maxHeight < 720.dp) CompactSizes else RegularSizes
        Column(modifier = Modifier.fillMaxSize()) {
            RunHeader(
                title = if (state.isPaused) stringResource(CommonR.string.Paused) else state.sport,
                locked = state.buttonsLocked,
                onLock = onLock,
                modifier = Modifier.heightIn(min = sizes.headerHeight),
            )
            RunContent(
                state = state,
                sizes = sizes,
                onShowSteps = { showSteps = true },
                modifier = Modifier.weight(1f),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RunButtons(
                isPaused = state.isPaused,
                locked = state.buttonsLocked,
                sizes = sizes,
                onNewLap = onNewLap,
                onPauseResume = onPauseResume,
                onStop = onStop,
            )
        }
    }

    if (showSteps) {
        StepsDialog(
            rows = state.workoutRows,
            currentIndex = state.currentStepIndex,
            onDismiss = { showSteps = false },
        )
    }
}

@Composable
private fun RunHeader(
    title: String,
    locked: Boolean,
    onLock: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
    ) {
        Text(
            text = title,
            fontSize = 22.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        // Locks with a press, but opens only when held, so that rain or a sleeve does not open it
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .clip(CircleShape)
                .combinedClickable(
                    onLongClickLabel = if (locked) stringResource(CommonR.string.Unlock) else null,
                    onLongClick = if (locked) {
                        { onLock(false) }
                    } else {
                        null
                    },
                    onClick = { if (!locked) onLock(true) },
                )
                .heightIn(min = 44.dp)
                .padding(horizontal = 12.dp),
        ) {
            Icon(
                painter = painterResource(if (locked) R.drawable.ic_lock_24dp else R.drawable.ic_lock_open_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(if (locked) CommonR.string.Hold_to_unlock else CommonR.string.Lock),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/**
 * The step and the totals stay in place and the rest scrolls below them.
 *
 * Without enough height for that, as with a large font on a small phone, all of it scrolls.
 */
@Composable
private fun RunContent(
    state: RunUiState,
    sizes: RunSizes,
    onShowSteps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val stepHeight = if (state.step != null) sizes.stepAmount.dp + 80.dp else 0.dp
        val nextHeight = if (state.nextStep != null) sizes.nextHeight + sizes.gap else 0.dp
        val pinnedHeight = (stepHeight + nextHeight + sizes.metricHeight * 2) * fontScale
        val isPinned = maxHeight - pinnedHeight >= 96.dp

        val summary = @Composable {
            Column(
                verticalArrangement = Arrangement.spacedBy(sizes.gap),
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                state.step?.let { StepCard(it, sizes, onShowSteps) }
                state.nextStep?.let { NextStepCard(it, sizes, onShowSteps) }
                TotalGrid(state, sizes)
            }
        }

        Column {
            if (isPinned) summary()
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!isPinned) {
                    item(key = "summary") { summary() }
                }
                item(key = "table") { ValueTable(state) }
                if (state.route.isNotEmpty()) {
                    item(key = "route") { RouteSection(state.route) }
                }
                if (state.previousLaps.isNotEmpty()) {
                    item(key = "laps") { SectionTitle(stringResource(CommonR.string.Previous_laps)) }
                    items(state.previousLaps, key = { it.id }) { lap ->
                        LapRow(lap, state.showHr)
                    }
                }
                if (state.hrDebugVisible) {
                    item(key = "debug") {
                        Text(
                            text = state.hrDebugText,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                                .heightIn(max = 120.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepCard(step: RunStepState, sizes: RunSizes, onClick: () -> Unit) {
    val content = colorResource(getOnContainerColor(step.intensity))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(colorResource(getContainerColor(step.intensity)))
            .clickable(onClickLabel = stringResource(CommonR.string.Show_all_steps), onClick = onClick)
            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepIcon(step.intensity, tint = content)
            Text(
                text = step.title,
                color = content,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (step.target.isEmpty()) step.planned else "${step.planned}, ${step.target}",
                color = content,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
            )
        }
        Row {
            FigureText(
                value = step.amount,
                size = sizes.stepAmount,
                color = content,
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline(),
            )
            if (step.progress != null) {
                Text(
                    text = stringResource(CommonR.string.to_go),
                    color = content,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .alignByBaseline(),
                )
            }
        }
        if (step.progress != null) {
            LinearProgressIndicator(
                progress = { step.progress },
                color = content,
                trackColor = colorResource(getColor(step.intensity)).copy(alpha = 0.35f),
                strokeCap = StrokeCap.Round,
                gapSize = 4.dp,
                drawStopIndicator = {},
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(8.dp),
            )
        }
    }
}

@Composable
private fun NextStepCard(step: RunNextStepState, sizes: RunSizes, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = stringResource(CommonR.string.Show_all_steps), onClick = onClick)
            .heightIn(min = sizes.nextHeight)
            .padding(horizontal = 18.dp),
    ) {
        Text(
            text = stringResource(CommonR.string.Next_step),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
        )
        StepIcon(step.intensity)
        Text(
            text = step.text,
            fontSize = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right_24dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TotalGrid(state: RunUiState, sizes: RunSizes) {
    val distance = splitUnit(state.total.distance)
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.clip(RoundedCornerShape(28.dp)),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TotalCell(stringResource(CommonR.string.Time), state.total.time, "", sizes)
            TotalCell(stringResource(CommonR.string.Distance), distance.first, distance.second, sizes)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TotalCell(state.velocityLabel, state.total.pace, state.velocityUnit, sizes)
            if (state.showHr) {
                TotalCell(
                    stringResource(CommonR.string.metrics_heartrate),
                    state.total.hr,
                    stringResource(CommonR.string.metrics_heartrate_unit),
                    sizes,
                )
            }
        }
    }
}

@Composable
private fun RowScope.TotalCell(
    label: String,
    value: String,
    unit: String,
    sizes: RunSizes,
) {
    // From the font size and not the text, which can be smaller, so that the cells of a row are equal
    val density = LocalDensity.current
    val textHeight = with(density) {
        20.sp.toDp() + (sizes.metricValue * min(fontScale, MAX_FIGURE_SCALE) * 1.3f).dp + 14.dp
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .heightIn(min = maxOf(sizes.metricHeight, textHeight))
            .semantics(mergeDescendants = true) {}
            .padding(start = 16.dp, top = if (sizes == CompactSizes) 5.dp else 10.dp, end = 8.dp, bottom = 4.dp),
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FigureText(
            value = value,
            unit = unit,
            size = sizes.metricValue,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** A large figure on one line. It gets smaller if it does not fit. */
@Composable
private fun FigureText(
    value: String,
    size: Int,
    color: Color,
    modifier: Modifier = Modifier,
    unit: String = "",
) {
    val density = LocalDensity.current
    val fontSize = with(density) { (size * min(fontScale, MAX_FIGURE_SCALE)).dp.toSp() }
    val unitColor = MaterialTheme.colorScheme.onSurfaceVariant
    BasicText(
        text = buildAnnotatedString {
            append(value)
            if (unit.isNotEmpty()) {
                withStyle(SpanStyle(color = unitColor, fontSize = 0.36.em, fontWeight = FontWeight.Normal)) {
                    append(" $unit")
                }
            }
        },
        style = figureStyle(color, fontSize).copy(fontWeight = FontWeight.Medium),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = fontSize, stepSize = 1.sp),
        modifier = modifier,
    )
}

/** Digits of the same width, so that the text does not move when they change. */
@Composable
private fun figureStyle(color: Color, fontSize: TextUnit): TextStyle = LocalTextStyle.current.copy(
    color = color,
    fontSize = fontSize,
    fontFeatureSettings = "tnum",
)

@Composable
private fun ValueTable(state: RunUiState) {
    Column(modifier = Modifier.padding(top = 10.dp)) {
        TableRow(
            values = MetricRowState(
                time = stringResource(CommonR.string.Time),
                distance = stringResource(CommonR.string.Distance),
                pace = state.velocityLabel,
                hr = stringResource(CommonR.string.metrics_heartrate),
            ),
            showHr = state.showHr,
            minHeight = 26.dp,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {}
        if (state.showInterval) {
            TableDivider()
            TableRow(state.interval, state.showHr) { RowLabel(stringResource(CommonR.string.Interval)) }
        }
        TableDivider()
        TableRow(state.lap, state.showHr) { RowLabel(stringResource(CommonR.string.Lap)) }
        TableDivider()
        TableRow(state.current, state.showHr) { RowLabel(stringResource(CommonR.string.Current)) }
    }
}

@Composable
private fun RowLabel(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text = text,
        color = color,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun TableDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}

@Composable
private fun TableRow(
    values: MetricRowState,
    showHr: Boolean,
    minHeight: Dp = 38.dp,
    fontSize: TextUnit = 17.sp,
    color: Color = MaterialTheme.colorScheme.onSurface,
    label: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 24.dp),
    ) {
        Box(modifier = Modifier.weight(28f)) { label() }
        TableValue(values.time, 17f, fontSize, color)
        TableValue(values.distance, 22f, fontSize, color)
        TableValue(values.pace, 17f, fontSize, color)
        if (showHr) {
            TableValue(values.hr, 12f, fontSize, color)
        }
    }
}

@Composable
private fun RowScope.TableValue(
    text: String,
    weight: Float,
    fontSize: TextUnit,
    color: Color,
) {
    BasicText(
        text = text,
        style = figureStyle(color, fontSize).copy(textAlign = TextAlign.End),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = fontSize, stepSize = 0.5.sp),
        modifier = Modifier.weight(weight),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun LapRow(lap: RunLapState, showHr: Boolean) {
    TableDivider()
    TableRow(lap.values, showHr) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            lap.intensity?.let { StepIcon(it) }
            RowLabel(lap.name, MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** The line of the run without a map, so it needs no network and shows nothing to a map service. */
@Composable
private fun RouteSection(route: List<List<RoutePoint>>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val startColor = colorResource(R.color.stepRecovery)
    val ringColor = MaterialTheme.colorScheme.primaryContainer
    Column {
        SectionTitle(stringResource(CommonR.string.Route))
        Canvas(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(16.dp),
        ) {
            val points = route.flatten()
            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }
            // Not below 100 m across, as the first steps would fill the card
            val scale = min(
                size.width / (maxX - minX).coerceAtLeast(100f),
                size.height / (maxY - minY).coerceAtLeast(100f),
            )
            fun place(point: RoutePoint) = Offset(
                center.x + (point.x - (minX + maxX) / 2) * scale,
                center.y - (point.y - (minY + maxY) / 2) * scale,
            )

            val path = Path()
            for (segment in route) {
                segment.forEachIndexed { index, point ->
                    val position = place(point)
                    if (index == 0) path.moveTo(position.x, position.y) else path.lineTo(position.x, position.y)
                }
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(startColor, radius = 6.dp.toPx(), center = place(points.first()))
            drawCircle(ringColor, radius = 8.dp.toPx(), center = place(points.last()))
            drawCircle(Color.White, radius = 5.dp.toPx(), center = place(points.last()))
        }
    }
}

/** Lap and Pause while running, Stop and Resume in a pause, so that a run needs a pause to end. */
@Composable
private fun RunButtons(
    isPaused: Boolean,
    locked: Boolean,
    sizes: RunSizes,
    onNewLap: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
) {
    // The buttons change places, the key keeps a press on one from showing on the other
    key(isPaused) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(sizes.buttonPadding),
        ) {
            if (isPaused) {
                RunButton(
                    icon = R.drawable.ic_run_stop_24dp,
                    description = stringResource(CommonR.string.Stop),
                    style = ButtonStyle.DESTRUCTIVE,
                    enabled = !locked,
                    onClick = onStop,
                    modifier = Modifier.weight(1f).height(sizes.buttonHeight),
                )
            } else {
                RunButton(
                    icon = R.drawable.ic_run_lap_24dp,
                    description = stringResource(CommonR.string.Lap),
                    style = ButtonStyle.TONAL,
                    enabled = true,
                    onClick = onNewLap,
                    modifier = Modifier.weight(1f).height(sizes.buttonHeight),
                )
            }
            RunButton(
                icon = if (isPaused) R.drawable.ic_run_resume_24dp else R.drawable.ic_run_pause_24dp,
                description = stringResource(if (isPaused) CommonR.string.Resume else CommonR.string.Pause),
                style = ButtonStyle.FILLED,
                enabled = !locked,
                onClick = onPauseResume,
                modifier = Modifier.weight(1f).height(sizes.buttonHeight),
            )
        }
    }
}

@Composable
private fun RunButton(
    @DrawableRes icon: Int,
    description: String,
    style: ButtonStyle,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = style.containerColor,
            contentColor = style.contentColor,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            modifier = Modifier.size(36.dp),
        )
    }
}

@Composable
private fun StepIcon(intensity: Intensity, tint: Color = Color.Unspecified) {
    if (tint == Color.Unspecified) {
        Image(painter = painterResource(getIcon(intensity)), contentDescription = null)
    } else {
        Icon(painter = painterResource(getIcon(intensity)), contentDescription = null, tint = tint)
    }
}

private fun getContainerColor(intensity: Intensity): Int = when (intensity) {
    Intensity.ACTIVE, Intensity.REPEAT -> R.color.stepActiveContainer
    Intensity.RESTING -> R.color.stepRestingContainer
    Intensity.WARMUP -> R.color.stepWarmupContainer
    Intensity.COOLDOWN -> R.color.stepCooldownContainer
    Intensity.RECOVERY -> R.color.stepRecoveryContainer
}

private fun getOnContainerColor(intensity: Intensity): Int = when (intensity) {
    Intensity.ACTIVE, Intensity.REPEAT -> R.color.stepOnActiveContainer
    Intensity.RESTING -> R.color.stepOnRestingContainer
    Intensity.WARMUP -> R.color.stepOnWarmupContainer
    Intensity.COOLDOWN -> R.color.stepOnCooldownContainer
    Intensity.RECOVERY -> R.color.stepOnRecoveryContainer
}

/** "2.43 km" as the figure and its unit. */
private fun splitUnit(text: String): Pair<String, String> =
    text.substringBeforeLast(' ') to text.substringAfterLast(' ', "")

@Composable
private fun StepsDialog(
    rows: List<RunWorkoutRowState>,
    currentIndex: Int,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(CommonR.string.Workout_steps)) },
        text = {
            LazyColumn(state = rememberLazyListState((currentIndex - 1).coerceAtLeast(0))) {
                items(rows) { row -> StepListRow(row) }
            }
        },
        confirmButton = {
            DialogButton(text = stringResource(CommonR.string.OK), onClick = onDismiss)
        },
    )
}

@Composable
private fun StepListRow(row: RunWorkoutRowState) {
    val color = if (row.isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (row.isCurrent) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .heightIn(min = 44.dp)
            .semantics(mergeDescendants = true) {}
            .padding(start = (8 + row.level * 16).dp, end = 8.dp),
    ) {
        StepIcon(row.intensity)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = row.name, color = color, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(text = row.amount, color = color, fontWeight = FontWeight.Medium)
            if (row.target.isNotEmpty()) {
                Text(text = row.target, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Preview(name = "Run Screen (Dark)")
@Composable
fun RunScreenPreview() {
    RunnerUpTheme {
        RunScreen(
            state = RunUiState(
                sport = "Running",
                velocityLabel = "Pace",
                velocityUnit = "/km",
                showHr = true,
                showInterval = true,
                total = MetricRowState(time = "13:18", distance = "2.43 km", pace = "5:28", hr = "149"),
                interval = MetricRowState(time = "2:00", distance = "430 m", pace = "4:39", hr = "164"),
                lap = MetricRowState(time = "2:00", distance = "430 m", pace = "4:39", hr = "164"),
                current = MetricRowState(pace = "4:36", hr = "167"),
                step = RunStepState(
                    intensity = Intensity.ACTIVE,
                    title = "Active, 2 of 3",
                    planned = "800 m",
                    amount = "370 m",
                    progress = 0.54f,
                ),
                nextStep = RunNextStepState(Intensity.RECOVERY, "Recovery, 200 m"),
            ),
        )
    }
}
