package com.realtimeweather.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.realtimeweather.app.ui.cities.CitiesRoute
import com.realtimeweather.app.ui.main.MainRoute
import com.realtimeweather.app.ui.onboarding.OnboardingRoute
import com.realtimeweather.app.ui.settings.SettingsRoute

private object Routes {
    const val ONBOARDING = "onboarding"
    const val SETUP_AGAIN = "setup"
    const val MAIN = "main"
    const val CITIES = "cities"
    const val SETTINGS = "settings"
}

private const val KEY_SELECT_CITY = "select_city"

@Composable
fun AppNavHost(startWithOnboarding: Boolean) {
    val nav = rememberNavController()
    NavHost(
        navController = nav,
        startDestination = if (startWithOnboarding) Routes.ONBOARDING else Routes.MAIN,
        enterTransition = { fadeIn(tween(250)) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(250)) },
        popExitTransition = { fadeOut(tween(200)) },
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingRoute(onDone = {
                nav.navigate(Routes.MAIN) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.SETUP_AGAIN) {
            OnboardingRoute(onDone = { nav.popBackStack() })
        }
        composable(Routes.MAIN) { entry ->
            val selected by entry.savedStateHandle.getStateFlow<Long?>(KEY_SELECT_CITY, null).collectAsStateWithLifecycle()
            MainRoute(
                selectCityId = selected,
                onSelectionConsumed = { entry.savedStateHandle[KEY_SELECT_CITY] = null },
                onOpenCities = { nav.navigate(Routes.CITIES) { launchSingleTop = true } },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
            )
        }
        composable(Routes.CITIES) {
            CitiesRoute(
                onBack = { nav.popBackStack() },
                onCitySelected = { id ->
                    nav.previousBackStackEntry?.savedStateHandle?.set(KEY_SELECT_CITY, id)
                    nav.popBackStack()
                },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(
                onBack = { nav.popBackStack() },
                onShowSetup = { nav.navigate(Routes.SETUP_AGAIN) { launchSingleTop = true } },
            )
        }
    }
}
