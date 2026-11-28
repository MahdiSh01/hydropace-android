package com.example.happybirthday

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment as GlanceAlignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize as glanceFillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding as glancePadding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text as GlanceText
import androidx.glance.text.TextStyle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("HydroPace installed! Long-press your home screen -> Widgets -> HydroPace to add it.")
                    }
                }
            }
        }
    }
}

object HydrationKeys {
    val CURRENT_ML = intPreferencesKey("current_ml")
    val GOAL_ML = intPreferencesKey("goal_ml")
    val CURRENT_STEPS = intPreferencesKey("current_steps")
    val STEP_GOAL = intPreferencesKey("step_goal")
    val QUICK_ADD_ML = intPreferencesKey("quick_add_ml")
    val LAST_ADDED_ML = intPreferencesKey("last_added_ml")
}

class AddHydrationCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                val add = this[HydrationKeys.QUICK_ADD_ML] ?: HydroPaceWidget.DEFAULT_QUICK_ADD_ML
                val current = this[HydrationKeys.CURRENT_ML] ?: 0
                this[HydrationKeys.CURRENT_ML] = current + add
                this[HydrationKeys.LAST_ADDED_ML] = add
            }
        }
        HydroPaceWidget().update(context, glanceId)
    }
}

class UndoHydrationCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                val last = this[HydrationKeys.LAST_ADDED_ML] ?: 0
                val current = this[HydrationKeys.CURRENT_ML] ?: 0
                this[HydrationKeys.CURRENT_ML] = (current - last).coerceAtLeast(0)
                this[HydrationKeys.LAST_ADDED_ML] = 0
            }
        }
        HydroPaceWidget().update(context, glanceId)
    }
}

class OpenGoalSettingsCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        // Cycles quick-add amount between 250 ml, 500 ml, and 800 ml on tap
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                val currentQuick = this[HydrationKeys.QUICK_ADD_ML] ?: HydroPaceWidget.DEFAULT_QUICK_ADD_ML
                this[HydrationKeys.QUICK_ADD_ML] = when (currentQuick) {
                    250 -> 500
                    500 -> 800
                    else -> 250
                }
            }
        }
        HydroPaceWidget().update(context, glanceId)
    }
}

class HydroPaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HydroPaceWidget()
}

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
                        hydrationMl, hydrationGoal, steps, stepGoal, quickAddMl
                    )
                    size.width < 220.dp -> SquareTileWidget(
                        hydrationMl, hydrationGoal, steps, stepGoal, quickAddMl
                    )
                    else -> StandardGlanceWidget(
                        hydrationMl, hydrationGoal, steps, stepGoal, quickAddMl, canUndo
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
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
            .glanceFillMaxSize()
            .cornerRadius(28.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .glancePadding(16.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = GlanceAlignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                GlanceText(
                    text = "Hydration",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                GlanceText(
                    text = "$hydrationMl / $hydrationGoal ml",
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

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = GlanceAlignment.CenterVertically
        ) {
            GlanceText(
                text = "Steps",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            GlanceText(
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

        Button(
            text = "+$quickAddMl ml",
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

@androidx.compose.runtime.Composable
private fun CompactBarWidget(
    hydrationMl: Int,
    hydrationGoal: Int,
    steps: Int,
    stepGoal: Int,
    quickAddMl: Int
) {
    val waterProgress = (hydrationMl.toFloat() / hydrationGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Row(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .cornerRadius(24.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .glancePadding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = GlanceAlignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            GlanceText(
                text = "$hydrationMl ml · ${"%,d".format(steps)} steps",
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
            text = "+$quickAddMl ml",
            onClick = actionRunCallback<AddHydrationCallback>(),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = GlanceTheme.colors.primary,
                contentColor = GlanceTheme.colors.onPrimary
            )
        )
    }
}

@androidx.compose.runtime.Composable
private fun SquareTileWidget(
    hydrationMl: Int,
    hydrationGoal: Int,
    steps: Int,
    stepGoal: Int,
    quickAddMl: Int
) {
    val waterProgress = (hydrationMl.toFloat() / hydrationGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = GlanceModifier
            .glanceFillMaxSize()
            .cornerRadius(28.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .glancePadding(14.dp)
    ) {
        GlanceText(
            text = "$hydrationMl ml",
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
        GlanceText(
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
            text = "+$quickAddMl ml",
            onClick = actionRunCallback<AddHydrationCallback>(),
            modifier = GlanceModifier.fillMaxWidth().height(40.dp).cornerRadius(20.dp),
            colors = ButtonDefaults.buttonColors(
                backgroundColor = GlanceTheme.colors.primary,
                contentColor = GlanceTheme.colors.onPrimary
            )
        )
    }
}
