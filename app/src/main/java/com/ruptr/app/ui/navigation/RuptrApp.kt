package com.ruptr.app.ui.navigation

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ruptr.app.MainViewModel
import com.ruptr.app.SpaceType
import com.ruptr.app.data.OnboardingPreferences
import com.ruptr.app.data.RecoveryPreferences
import com.ruptr.app.data.SessionResult
import com.ruptr.app.ui.home.HomeRoute
import com.ruptr.app.ui.onboarding.OnboardingFlow
import com.ruptr.app.ui.onboarding.RuptrSplash
import com.ruptr.app.ui.overlay.ChallengeCatalog
import com.ruptr.app.ui.overlay.ChallengeScreen
import com.ruptr.app.ui.overlay.ResultScreen
import com.ruptr.app.ui.overlay.SecondInterventionCatalog
import com.ruptr.app.ui.overlay.SecondInterventionScreen
import com.ruptr.app.ui.overlay.OverlayActivity
import com.ruptr.app.ui.overlay.SpaceSelectorScreen
import com.ruptr.app.ui.overlay.StreakResetScreen
import com.ruptr.app.ui.overlay.InterventionScreen
import com.ruptr.app.ui.overlay.SupportEscalationScreen
import com.ruptr.app.ui.overlay.UrgeCheckInScreen
import com.ruptr.app.ui.settings.SettingsMenuScreen
import com.ruptr.app.ui.settings.SafeAppsScreen
import com.ruptr.app.ui.settings.RuptrUninstall
import com.ruptr.app.ui.settings.ProtectionSettingsScreen
import com.ruptr.app.ui.settings.FocusToolsScreen
import com.ruptr.app.ui.settings.SupportPlanScreen
import com.ruptr.app.ui.settings.DetectionPrivacyScreen
import com.ruptr.app.ui.settings.AppearanceSafetyScreen
import com.ruptr.app.ui.settings.UninstallReflectionScreen
import com.ruptr.app.widgets.RuptrPanicWidgetProvider
import com.ruptr.app.services.RuptrForegroundService
import com.ruptr.app.services.RuptrVpnService
import com.ruptr.app.services.DnsShieldConnectionState
import com.ruptr.app.services.DeviceIdleProtection
import com.ruptr.app.services.ProtectionPreferences
import kotlinx.coroutines.delay

object RuptrRoute {
    const val HOME = "home"
    const val SPACE_SELECTOR = "spaceselector"
    const val CHALLENGE = "challenge"
    const val RESULT = "result"
    const val STREAK_RESET = "streakreset"
    const val URGE_CHECK = "urgecheck"
    const val SECOND_INTERVENTION = "secondintervention"
    const val INTERVENTION = "intervention"
    const val SUPPORT_ESCALATION = "supportescalation"
    const val SETTINGS = "settings"
    const val SETTINGS_PROTECTION = "settings_protection"
    const val SETTINGS_FOCUS = "settings_focus"
    const val SETTINGS_SUPPORT = "settings_support"
    const val SETTINGS_DETECTION = "settings_detection"
    const val SETTINGS_SAFE_APPS = "settings_safe_apps"
    const val SETTINGS_APPEARANCE = "settings_appearance"
    const val UNINSTALL_REFLECTION = "uninstallreflection"
}

@Composable
fun RuptrApp(mainViewModel: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val state by mainViewModel.uiState.collectAsStateWithLifecycle()
    var launchSurfaceName by rememberSaveable { mutableStateOf(LaunchSurface.SPLASH.name) }
    var vpnPermissionCancelled by rememberSaveable { mutableStateOf(false) }
    val openAccessibilitySettings = {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
    // Battery-optimization exemption is helpful on aggressive OEM builds, but it is not an
    // Android protection permission. Vivo's similarly named Background Usage page controls a
    // different setting, so asking for it during first-run was redundant and confusing.
    val continueFirstRunSetup = openAccessibilitySettings
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vpnPermissionCancelled = false
            startApprovedProtection(context)
            continueFirstRunSetup()
        } else {
            vpnPermissionCancelled = true
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        val consentIntent = VpnService.prepare(context)
        if (consentIntent == null) {
            startApprovedProtection(context)
            continueFirstRunSetup()
        } else {
            vpnPermissionLauncher.launch(consentIntent)
        }
    }
    var selectedSpaceName by rememberSaveable { mutableStateOf(SpaceType.OPEN.name) }
    var selectedInterventionId by rememberSaveable { mutableStateOf("") }
    var isFollowUpCheckIn by rememberSaveable { mutableStateOf(false) }
    val selectedSpace = SpaceType.valueOf(selectedSpaceName)
    val toggleVpn = {
        if (state.protection.vpnStatus.state in setOf(
                DnsShieldConnectionState.STARTING,
                DnsShieldConnectionState.ACTIVE,
            )
        ) {
            ProtectionPreferences.setDnsShieldEnabled(context, false)
            RuptrVpnService.stop(context)
        } else {
            vpnPermissionCancelled = false
            val consentIntent = VpnService.prepare(context)
            if (consentIntent == null) {
                startApprovedProtection(context)
            } else {
                vpnPermissionLauncher.launch(consentIntent)
            }
        }
    }
    val beginProtectionSetup = {
        vpnPermissionCancelled = false
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val consentIntent = VpnService.prepare(context)
            if (consentIntent == null) {
                startApprovedProtection(context)
                continueFirstRunSetup()
            } else {
                vpnPermissionLauncher.launch(consentIntent)
            }
        }
    }

    LaunchedEffect(Unit) {
        // Only restore a shield the user explicitly turned on. Completing onboarding without a
        // VPN choice must not create a VPN later when the app is reopened.
        if (ProtectionPreferences.dnsShieldEnabled(context) && VpnService.prepare(context) == null) {
            startApprovedProtection(context)
        }
        // Keep a brief brand transition without making a ready dashboard wait behind a full splash.
        delay(220)
        launchSurfaceName = if (OnboardingPreferences.isComplete(context)) {
            LaunchSurface.APP.name
        } else {
            LaunchSurface.ONBOARDING.name
        }
    }

    when (LaunchSurface.valueOf(launchSurfaceName)) {
        LaunchSurface.SPLASH -> RuptrSplash()
        LaunchSurface.ONBOARDING -> OnboardingFlow(
            coordinatorActive = state.protection.coordinatorActive,
            accessibilityActive = state.protection.accessibilityActive,
            vpnActive = state.protection.vpnActive,
            dnsShieldReady = state.protection.vpnStatus.state == DnsShieldConnectionState.ACTIVE ||
                (
                    state.protection.vpnStatus.state == DnsShieldConnectionState.STARTING &&
                        state.protection.vpnStatus.resolverAddress != null
                    ),
            dnsShieldWaitingForNetwork =
                state.protection.vpnStatus.state == DnsShieldConnectionState.WAITING_FOR_NETWORK,
            vpnPermissionCancelled = vpnPermissionCancelled,
            onStartCoordinator = { RuptrForegroundService.start(context) },
            onOpenAccessibilitySettings = {
                openAccessibilitySettings()
            },
            onToggleVpn = toggleVpn,
            onBeginProtectionSetup = beginProtectionSetup,
            onSaveGoal = { goal ->
                val plan = RecoveryPreferences.supportPlan(context)
                RecoveryPreferences.saveSupportPlan(context, plan.copy(personalGoal = goal))
            },
            onComplete = {
                OnboardingPreferences.markComplete(context)
                launchSurfaceName = LaunchSurface.APP.name
            },
        )

        LaunchSurface.APP -> NavHost(navController = navController, startDestination = RuptrRoute.HOME) {
        composable(RuptrRoute.HOME) {
            HomeRoute(
                viewModel = mainViewModel,
                onOpenSettings = { navController.navigate(RuptrRoute.SETTINGS) },
                onTrigger = { context.startActivity(OverlayActivity.intent(context)) },
            )
        }
        composable(RuptrRoute.SPACE_SELECTOR) {
            SpaceSelectorScreen(personalGoal = RecoveryPreferences.supportPlan(context).personalGoal) { space ->
                selectedSpaceName = space.name
                navController.navigate(RuptrRoute.CHALLENGE)
            }
        }
        composable(RuptrRoute.CHALLENGE) {
            val task = ChallengeCatalog.taskFor(selectedSpace)
            ChallengeScreen(task = task) {
                isFollowUpCheckIn = false
                navController.navigate(RuptrRoute.URGE_CHECK) {
                    popUpTo(RuptrRoute.CHALLENGE) { inclusive = true }
                }
            }
        }
        composable(RuptrRoute.URGE_CHECK) {
            val task = ChallengeCatalog.taskFor(selectedSpace)
            UrgeCheckInScreen(
                plan = RecoveryPreferences.supportPlan(context),
                isFollowUp = isFollowUpCheckIn,
                onResolved = {
                    mainViewModel.recordResult(selectedSpace, task.id, SessionResult.WIN)
                    navController.navigate(RuptrRoute.HOME) {
                        popUpTo(RuptrRoute.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onStillStrong = {
                    navController.navigate(
                        if (isFollowUpCheckIn) RuptrRoute.SUPPORT_ESCALATION else RuptrRoute.SECOND_INTERVENTION,
                    )
                },
            )
        }
        composable(RuptrRoute.SECOND_INTERVENTION) {
            val plan = RecoveryPreferences.supportPlan(context)
            SecondInterventionScreen(plan = plan) { intervention ->
                selectedInterventionId = intervention.id
                navController.navigate(RuptrRoute.INTERVENTION)
            }
        }
        composable(RuptrRoute.INTERVENTION) {
            val plan = RecoveryPreferences.supportPlan(context)
            val intervention = SecondInterventionCatalog.available(plan)
                .firstOrNull { it.id == selectedInterventionId }
            if (intervention != null) {
                InterventionScreen(
                    intervention = intervention,
                    plan = plan,
                    onComplete = {
                        isFollowUpCheckIn = true
                        navController.navigate(RuptrRoute.URGE_CHECK) {
                            popUpTo(RuptrRoute.INTERVENTION) { inclusive = true }
                        }
                    },
                )
            }
        }
        composable(RuptrRoute.SUPPORT_ESCALATION) {
            SupportEscalationScreen(
                plan = RecoveryPreferences.supportPlan(context),
                onFinish = {
                    navController.navigate(RuptrRoute.HOME) {
                        popUpTo(RuptrRoute.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(RuptrRoute.RESULT) {
            val task = ChallengeCatalog.taskFor(selectedSpace)
            ResultScreen(
                onWin = {
                    mainViewModel.recordResult(selectedSpace, task.id, SessionResult.WIN)
                    navController.navigate(RuptrRoute.HOME) {
                        popUpTo(RuptrRoute.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onFail = {
                    mainViewModel.recordResult(selectedSpace, task.id, SessionResult.FAIL)
                    navController.navigate(RuptrRoute.STREAK_RESET) {
                        popUpTo(RuptrRoute.RESULT) { inclusive = true }
                    }
                },
            )
        }
        composable(RuptrRoute.STREAK_RESET) {
            StreakResetScreen(
                onStartAgain = {
                    navController.navigate(RuptrRoute.SPACE_SELECTOR) {
                        popUpTo(RuptrRoute.SPACE_SELECTOR) { inclusive = true }
                    }
                },
            )
        }
        composable(RuptrRoute.SETTINGS) {
            SettingsMenuScreen(
                accessibilityActive = state.protection.accessibilityActive,
                vpnActive = state.protection.vpnActive,
                safeSearchActive = state.protection.safeSearchActive,
                onBack = navController::popBackStack,
                onNavigateToProtection = { navController.navigate(RuptrRoute.SETTINGS_PROTECTION) },
                onNavigateToFocus = { navController.navigate(RuptrRoute.SETTINGS_FOCUS) },
                onNavigateToSupport = { navController.navigate(RuptrRoute.SETTINGS_SUPPORT) },
                onNavigateToDetection = { navController.navigate(RuptrRoute.SETTINGS_DETECTION) },
                onNavigateToSafeApps = { navController.navigate(RuptrRoute.SETTINGS_SAFE_APPS) },
                onNavigateToAppearance = { navController.navigate(RuptrRoute.SETTINGS_APPEARANCE) },
            )
        }
        composable(RuptrRoute.SETTINGS_PROTECTION) {
            ProtectionSettingsScreen(
                coordinatorActive = state.protection.coordinatorActive,
                accessibilityActive = state.protection.accessibilityActive,
                vpnActive = state.protection.vpnActive,
                safeSearchEnabled = state.protection.safeSearchEnabled,
                safeSearchActive = state.protection.safeSearchActive,
                dnsShieldStatus = state.protection.vpnStatus,
                idleProtectionActive = DeviceIdleProtection.isEnabled(context),
                onBack = navController::popBackStack,
                onStartCoordinator = { RuptrForegroundService.start(context) },
                onOpenAccessibilitySettings = openAccessibilitySettings,
                onRequestIdleProtection = { context.startActivity(DeviceIdleProtection.requestIntent(context)) },
                onOpenAlwaysOnVpnSettings = { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) },
                onToggleVpn = toggleVpn,
                onToggleSafeSearch = {
                    com.ruptr.app.services.ProtectionPreferences.setSafeSearchEnabled(
                        context,
                        !state.protection.safeSearchEnabled,
                    )
                },
            )
        }
        composable(RuptrRoute.SETTINGS_FOCUS) {
            FocusToolsScreen(
                accessibilityActive = state.protection.accessibilityActive,
                onBack = navController::popBackStack,
                onAddPanicWidget = { requestPanicWidget(context) },
                onOpenAccessibilitySettings = openAccessibilitySettings,
            )
        }
        composable(RuptrRoute.SETTINGS_SAFE_APPS) {
            SafeAppsScreen(onBack = navController::popBackStack)
        }
        composable(RuptrRoute.SETTINGS_SUPPORT) {
            SupportPlanScreen(onBack = navController::popBackStack)
        }
        composable(RuptrRoute.SETTINGS_DETECTION) {
            DetectionPrivacyScreen(onBack = navController::popBackStack)
        }
        composable(RuptrRoute.SETTINGS_APPEARANCE) {
            AppearanceSafetyScreen(
                onBack = navController::popBackStack,
                onOpenUninstallReflection = { navController.navigate(RuptrRoute.UNINSTALL_REFLECTION) }
            )
        }
        composable(RuptrRoute.UNINSTALL_REFLECTION) {
            UninstallReflectionScreen(
                plan = RecoveryPreferences.supportPlan(context),
                onUninstall = { RuptrUninstall.start(context) },
                onBack = navController::popBackStack,
            )
        }
    }
    }
}

private enum class LaunchSurface { SPLASH, ONBOARDING, APP }

/** Starts only after Android's VPN consent has been granted; the preference preserves that choice. */
private fun startApprovedProtection(context: android.content.Context) {
    ProtectionPreferences.setDnsShieldEnabled(context, true)
    RuptrForegroundService.start(context)
    RuptrVpnService.start(context)
}

/** Android requires a visible user confirmation before a launcher can pin a widget. */
private fun requestPanicWidget(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = context.getSystemService(AppWidgetManager::class.java)
    val provider = ComponentName(context, RuptrPanicWidgetProvider::class.java)
    return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(provider, null, null)
}
