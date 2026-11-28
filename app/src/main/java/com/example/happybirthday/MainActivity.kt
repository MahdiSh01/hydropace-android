/*
 * Copyright (C) 2023 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.example.happybirthday

package com.hydropace.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle

class HydroPaceWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, SQUARE_SIZE, STANDARD_SIZE)
    )

    companion object {
        private val COMPACT_SIZE = DpSize(250.dp, 64.dp)
        private val SQUARE_SIZE = DpSize(160.dp, 160.dp)
        private val STANDARD_SIZE = DpSize(270.dp, 148.dp)

        const val DEFAULT_HYDRATION_GOAL_ML = 2400
        const val DEFAULT_STEP_GOAL = 8000
        const val DEFAULT_QUICK_ADD_ML = 800
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            // Inherits Android 12+ Material You Dynamic Color automatically
            // Fallback seed palette: Coastal Mist (#35699E)
            GlanceTheme {
                val prefs = currentState<Preferences>()
                val hydrationMl = prefs[HydrationKeys.CURRENT_ML] ?: 0
                val hydrationGoal = prefs[HydrationKeys.GOAL_ML] ?: DEFAULT_HYDRATION_GOAL_ML
                val steps = prefs[HydrationKeys.CURRENT_STEPS] ?: 0
                val stepGoal = prefs[HydrationKeys.STEP_GOAL] ?: DEFAULT_STEP_GOAL
                val quickAddMl = prefs[HydrationKeys.QUICK_ADD_ML] ?: DEFAULT_QUICK_ADD_ML
                val canUndo = (prefs[HydrationKeys.LAST_ADDED_ML] ?: 0) > 0

                val size = LocalSize.current
                when {
                    size.height < 100.dp -> CompactBarWidget(
                        hydrationMl, hydrationGoal, steps, stepGoal, quickAddMl, canUndo
                    )
                    size.width < 220.dp -> SquareTileWidget(
                        hydrationMl, hydrationGoal, steps, stepGoal, quickAddMl, canUndo
                    )
                    else -> StandardGlanceWidget(
                        hydrationMl, hydrationGoal, steps, stepGoal, quickAddMl, canUndo
                    )
                }
            }
        }
    }
}

@Composable
private fun StandardGlanceWidget(
    hydrationMl: Int,
    hydrationGoal: Int,
    steps: Int,
    stepGoal: Int,
    quickAddMl: Int,
    canUndo: Boolean
) {
    val waterProgress = (hydrationMl.toFloat() / hydrationGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(16.dp)
    ) {
        // Header: Today's Hydration + Undo + Goal Settings
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "Hydration",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Text(
                    text = "${hydrationMl} / ${hydrationGoal} ml",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (canUndo) {
                CircleIconButton(
                    imageProvider = ImageProvider(R.drawable.ic_undo_24),
                    contentDescription = "Undo last intake",
                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                    contentColor = GlanceTheme.colors.onSecondaryContainer,
                    onClick = actionRunCallback<UndoHydrationCallback>()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
            }

            CircleIconButton(
                imageProvider = ImageProvider(R.drawable.ic_tune_24),
                contentDescription = "Goal settings",
                backgroundColor = GlanceTheme.colors.secondaryContainer,
                contentColor = GlanceTheme.colors.onSecondaryContainer,
                onClick = actionRunCallback<OpenGoalSettingsCallback>()
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Hydration Progress Bar
        LinearProgressIndicator(
            progress = waterProgress,
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(8.dp)
                .cornerRadius(99.dp),
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.primaryContainer
        )

        Spacer(modifier = GlanceModifier.height(12.dp))

        // Daily Step Goal Row + Bar
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Steps",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "${"%,d".format(steps)} / ${"%,d".format(stepGoal)}",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        LinearProgressIndicator(
            progress = stepProgress,
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(6.dp)
                .cornerRadius(99.dp),
            color = GlanceTheme.colors.tertiary,
            backgroundColor = GlanceTheme.colors.tertiaryContainer
        )

        Spacer(modifier = GlanceModifier.defaultWeight())

        // Prominent Quick +800 ml Action
        Button(
            text = "+${quickAddMl} ml",
            onClick = actionRunCallback<AddHydrationCallback>(),
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(44.dp)
                .cornerRadius(22.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = GlanceTheme.colors.primary,
                contentColor = GlanceTheme.colors.onPrimary
            )
        )
    }
}

@Composable
private fun CompactBarWidget(
    hydrationMl: Int,
    hydrationGoal: Int,
    steps: Int,
    stepGoal: Int,
    quickAddMl: Int,
    canUndo: Boolean
) {
    val waterProgress = (hydrationMl.toFloat() / hydrationGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "${hydrationMl} ml · ${"%,d".format(steps)} steps",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            LinearProgressIndicator(
                progress = waterProgress,
                modifier = GlanceModifier.fillMaxWidth().height(5.dp).cornerRadius(99.dp),
                color = GlanceTheme.colors.primary,
                backgroundColor = GlanceTheme.colors.primaryContainer
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            LinearProgressIndicator(
                progress = stepProgress,
                modifier = GlanceModifier.fillMaxWidth().height(4.dp).cornerRadius(99.dp),
                color = GlanceTheme.colors.tertiary,
                backgroundColor = GlanceTheme.colors.tertiaryContainer
            )
        }
        Spacer(modifier = GlanceModifier.width(10.dp))
        Button(
            text = "+${quickAddMl} ml",
            onClick = actionRunCallback<AddHydrationCallback>(),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = GlanceTheme.colors.primary,
                contentColor = GlanceTheme.colors.onPrimary
            )
        )
    }
}

@Composable
private fun SquareTileWidget(
    hydrationMl: Int,
    hydrationGoal: Int,
    steps: Int,
    stepGoal: Int,
    quickAddMl: Int,
    canUndo: Boolean
) {
    val waterProgress = (hydrationMl.toFloat() / hydrationGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(14.dp)
    ) {
        Text(
            text = "${hydrationMl} ml",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        LinearProgressIndicator(
            progress = waterProgress,
            modifier = GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(99.dp),
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.primaryContainer
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = "${"%,d".format(steps)} / ${"%,d".format(stepGoal)} steps",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp)
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        LinearProgressIndicator(
            progress = stepProgress,
            modifier = GlanceModifier.fillMaxWidth().height(5.dp).cornerRadius(99.dp),
            color = GlanceTheme.colors.tertiary,
            backgroundColor = GlanceTheme.colors.tertiaryContainer
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Button(
            text = "+${quickAddMl} ml",
            onClick = actionRunCallback<AddHydrationCallback>(),
            modifier = GlanceModifier.fillMaxWidth().height(40.dp).cornerRadius(20.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = GlanceTheme.colors.primary,
                contentColor = GlanceTheme.colors.onPrimary
            )
        )
    }
}
