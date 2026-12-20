package dem.dev.timeflame.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dem.dev.timeflame.data.manager.OfflineSession
import org.koin.compose.currentKoinScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dem.dev.timeflame.feature.login.LoginScreen
import dem.dev.timeflame.feature.main.MainScreen
import dem.dev.timeflame.feature.register.RegisterScreen
import dem.dev.timeflame.feature.resetPassword.presentation.ResetPasswordScreen

@Composable
fun MainNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val offlineSession = currentKoinScope().get<OfflineSession>()
    val initialScreen = remember { if (offlineSession.active) Screen.Main else Screen.Login }
    NavHost(
        modifier = modifier,
        navController = navController,
        startDestination = initialScreen
    ) {
        composable<Screen.Login> {
            LoginScreen(
                modifier = Modifier,
                navigateTo = {
                    navController.navigate(it)
                },
                onContinueOffline = {
                    offlineSession.enter()
                    navController.navigate(Screen.Main) {
                        popUpTo<Screen.Login> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                clearBackStack = {
                    navController.popBackStack()
                }
            )
        }
        composable<Screen.ResetPassword> {
            ResetPasswordScreen(
                modifier = Modifier,
                navigateTo = {
                    navController.navigate(it)
                }
            )
        }
        composable<Screen.Register> {
            RegisterScreen(
                modifier = Modifier,
                navigateTo = {
                    navController.navigate(it)
                }
            )
        }
        composable<Screen.Main> {
            MainScreen(
                offline = offlineSession.active,
                navigateTo = {
                    navController.navigate(it)
                },
                popBackStack = {
                    navController.popBackStack()
                }
            )
        }
    }
}