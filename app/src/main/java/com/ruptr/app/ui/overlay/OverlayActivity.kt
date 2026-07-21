package com.ruptr.app.ui.overlay

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ruptr.app.MainViewModel
import com.ruptr.app.SpaceType
import com.ruptr.app.data.RecoveryPreferences
import com.ruptr.app.data.SessionResult
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.ui.theme.RuptrTheme

class OverlayActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Recovery goals, reminders, and trusted-contact details are sensitive. Do not wake or
        // cover the lock screen, and keep this short-lived intervention out of screenshots/recents.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        val triggerLayer = intent
            ?.getStringExtra(EXTRA_TRIGGER_LAYER)
            .orEmpty()
            .ifBlank { TRIGGER_LAYER_MANUAL }
        when (triggerLayer) {
            TRIGGER_LAYER_PANIC -> DailyReflectionPreferences.markPanicUsed(applicationContext)
            TRIGGER_LAYER_MANUAL, TRIGGER_LAYER_DNS -> Unit
            else -> DailyReflectionPreferences.markExplicitIntervention(applicationContext)
        }
        setContent {
            RuptrTheme {
                OverlayFlow(
                    viewModel = viewModel,
                    triggerLayer = triggerLayer,
                    onComplete = ::finishAndRemoveTask,
                )
            }
        }
    }

    companion object {
        const val EXTRA_TRIGGER_LAYER = "com.ruptr.app.extra.TRIGGER_LAYER"
        const val TRIGGER_LAYER_MANUAL = "manual"
        const val TRIGGER_LAYER_PANIC = "panic"
        /** Defensive compatibility for installations that used the old DNS-trigger behavior. */
        const val TRIGGER_LAYER_DNS = "dns"

        fun intent(
            context: Context,
            triggerLayer: String = TRIGGER_LAYER_MANUAL,
        ): Intent = Intent(context, OverlayActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            .putExtra(EXTRA_TRIGGER_LAYER, triggerLayer)
    }
}

private object OverlayRoute {
    const val SPACE = "space"
    const val CHALLENGE = "challenge"
    const val URGE_CHECK = "urgecheck"
    const val SECOND_INTERVENTION = "secondintervention"
    const val INTERVENTION = "intervention"
    const val SUPPORT_ESCALATION = "supportescalation"
}

@Composable
private fun OverlayFlow(
    viewModel: MainViewModel,
    triggerLayer: String,
    onComplete: () -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current.applicationContext
    var selectedSpaceName by rememberSaveable { mutableStateOf(SpaceType.OPEN.name) }
    var selectedInterventionId by rememberSaveable { mutableStateOf("") }
    var isFollowUpCheckIn by rememberSaveable { mutableStateOf(false) }
    val selectedSpace = SpaceType.valueOf(selectedSpaceName)

    NavHost(navController = navController, startDestination = OverlayRoute.SPACE) {
        composable(OverlayRoute.SPACE) {
            SpaceSelectorScreen(personalGoal = RecoveryPreferences.supportPlan(context).personalGoal) { space ->
                selectedSpaceName = space.name
                navController.navigate(OverlayRoute.CHALLENGE)
            }
        }
        composable(OverlayRoute.CHALLENGE) {
            val task = ChallengeCatalog.taskFor(selectedSpace)
            ChallengeScreen(task = task) {
                isFollowUpCheckIn = false
                navController.navigate(OverlayRoute.URGE_CHECK) {
                    popUpTo(OverlayRoute.CHALLENGE) { inclusive = true }
                }
            }
        }
        composable(OverlayRoute.URGE_CHECK) {
            val task = ChallengeCatalog.taskFor(selectedSpace)
            UrgeCheckInScreen(
                plan = RecoveryPreferences.supportPlan(context),
                isFollowUp = isFollowUpCheckIn,
                onResolved = {
                    viewModel.recordResult(selectedSpace, task.id, SessionResult.WIN, triggerLayer)
                    onComplete()
                },
                onStillStrong = {
                    navController.navigate(
                        if (isFollowUpCheckIn) OverlayRoute.SUPPORT_ESCALATION else OverlayRoute.SECOND_INTERVENTION,
                    )
                },
            )
        }
        composable(OverlayRoute.SECOND_INTERVENTION) {
            val plan = RecoveryPreferences.supportPlan(context)
            SecondInterventionScreen(plan = plan) { intervention ->
                selectedInterventionId = intervention.id
                navController.navigate(OverlayRoute.INTERVENTION)
            }
        }
        composable(OverlayRoute.INTERVENTION) {
            val plan = RecoveryPreferences.supportPlan(context)
            val intervention = SecondInterventionCatalog.available(plan)
                .firstOrNull { it.id == selectedInterventionId }
            if (intervention != null) {
                InterventionScreen(
                    intervention = intervention,
                    plan = plan,
                    onComplete = {
                        isFollowUpCheckIn = true
                        navController.navigate(OverlayRoute.URGE_CHECK) {
                            popUpTo(OverlayRoute.INTERVENTION) { inclusive = true }
                        }
                    },
                )
            }
        }
        composable(OverlayRoute.SUPPORT_ESCALATION) {
            SupportEscalationScreen(
                plan = RecoveryPreferences.supportPlan(context),
                onFinish = onComplete,
            )
        }
    }
}
