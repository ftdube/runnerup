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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import org.runnerup.R
import org.runnerup.common.R as CommonR
import org.runnerup.workout.Step

class EditWorkoutComposeHost(
    context: Context,
    state: StateFlow<EditWorkoutUiState>,
    actions: EditWorkoutScreenActions,
) {
    val composeView: ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val uiState by state.collectAsState()
            RunnerUpTheme {
                EditWorkoutScreen(uiState, actions)
            }
        }
    }
}

interface EditWorkoutScreenActions {
    fun onAddStep()

    fun onAddRepeat()

    fun onAddStepAfter(step: Step)

    fun onDeleteStep(step: Step)

    /** A step has other values. */
    fun onStepChanged()

    fun onSave()

    fun onDiscard()

    fun onRename()
}

@Composable
fun EditWorkoutScreen(state: EditWorkoutUiState, actions: EditWorkoutScreenActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        SettingRow(
            label = stringResource(CommonR.string.Workout),
            value = state.name,
            enabled = false,
            onClick = {},
        )
        LazyColumn(
            contentPadding = PaddingValues(top = 8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            itemsIndexed(
                items = state.steps,
                key = { index, _ -> "${state.version}_$index" },
            ) { _, entry ->
                val step = entry.step()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SignButton(
                        sign = stringResource(R.string._sign_minus),
                        style = ButtonStyle.DESTRUCTIVE,
                        onClick = { actions.onDeleteStep(step) },
                    )
                    StepRow(
                        step = step,
                        level = entry.level(),
                        onChanged = actions::onStepChanged,
                        modifier = Modifier.weight(1f),
                    )
                    SignButton(
                        sign = stringResource(R.string._sign_plus),
                        style = ButtonStyle.FILLED,
                        onClick = { actions.onAddStepAfter(step) },
                    )
                }
            }
        }
        Row {
            ActionButton(
                text = stringResource(CommonR.string.Add_step),
                style = ButtonStyle.TONAL,
                onClick = actions::onAddStep,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                text = stringResource(CommonR.string.Add_repeat),
                style = ButtonStyle.TONAL,
                onClick = actions::onAddRepeat,
                modifier = Modifier.weight(1f),
            )
        }
        Row {
            ActionButton(
                text = stringResource(CommonR.string.Save),
                style = ButtonStyle.FILLED,
                onClick = actions::onSave,
                modifier = Modifier.weight(1f),
            )
            if (state.isExisting) {
                ActionButton(
                    text = stringResource(CommonR.string.Rename),
                    style = ButtonStyle.TONAL,
                    onClick = actions::onRename,
                    modifier = Modifier.weight(1f),
                )
            } else {
                ActionButton(
                    text = stringResource(CommonR.string.Discard),
                    style = ButtonStyle.DESTRUCTIVE,
                    onClick = actions::onDiscard,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SignButton(sign: String, style: ButtonStyle, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(style.containerColor)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(
            text = sign,
            color = style.contentColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
