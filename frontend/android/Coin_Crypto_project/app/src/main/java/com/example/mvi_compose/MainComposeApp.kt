package com.example.mvi_compose

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.example.mvi_compose.auth.LoginState
import com.example.mvi_compose.ui.auth.AuthEvents
import com.example.mvi_compose.ui.auth.AuthScreen
import com.example.mvi_compose.ui.auth.AuthViewModel
import com.example.mvi_compose.ui.exchange_rates.ExchangeRatesScreen
import com.example.mvi_compose.ui.user_wallet_info.UserWalletInfoScreen
import com.example.mvi_compose.ui.users.UsersScreen

data class BottomNavigationBarItem(
    val title: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeAmount: Int? = null
)

@RequiresApi(Build.VERSION_CODES.S)
@Composable
fun MainComposeApp(
) {
    val appState = rememberMainAppState()

    val authViewModel: AuthViewModel = hiltViewModel()
    val loginState by authViewModel.loginState.collectAsStateWithLifecycle()

    val navBackStackEntry =
        appState.navController.currentBackStackEntryAsState() // navController.currentBackStackEntryAsState()


    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {

        Scaffold(
            topBar = {
                if (loginState != LoginState.LOGGED_OUT) {
                    LoggedInTopBar(
                        showExchangeRatesLink = navBackStackEntry.value?.destination?.route == MainDestinations.MY_WALLET,
                        onExchangeRatesClick = { appState.navigateToExchangeRates(MainDestinations.EXCHANGE_RATES) },
                        onLogoutClick = { authViewModel.onEvent(AuthEvents.Logout) }
                    )
                }
            }
        )
        { paddingValues ->
            NavHost(
                navController = appState.navController,
                // Changing the start destination also closes all open screens, so nothing of the
                // previous user stays open after logging out
                startDestination = when (loginState) {
                    LoginState.LOGGED_OUT -> MainDestinations.LOGIN
                    LoginState.USER -> MainDestinations.MY_WALLET
                    LoginState.ADMIN -> MainDestinations.HOME
                },
                modifier = Modifier.padding(paddingValues)
            ) {
                composable(MainDestinations.LOGIN) {
                    AuthScreen(viewModel = authViewModel)
                }
                mainNavGraph(
                    navBackStackEntry = navBackStackEntry,
                    goToExchangeRates = { route ->
                        appState.navigateToExchangeRates(route = route)
                    },
                    goToUserWalletInfo = { route, movieId ->
                        appState.navigateToUserWalletInfo(route = route, movieId = movieId)
                    },
                    navigateUp = {
                        appState.upPress()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoggedInTopBar(
    showExchangeRatesLink: Boolean,
    onExchangeRatesClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    TopAppBar(
        title = { Text("Coin crypto") },
        actions = {
            if (showExchangeRatesLink) {
                TextButton(onClick = onExchangeRatesClick) { Text("Exchange rates") }
            }
            TextButton(onClick = onLogoutClick) { Text("Log out") }
        }
    )
}

@RequiresApi(Build.VERSION_CODES.O)
fun NavGraphBuilder.mainNavGraph(
    navBackStackEntry: State<NavBackStackEntry?>,
    goToUserWalletInfo: (route: String, movieId: Long) -> Unit,
    goToExchangeRates: (route: String) -> Unit,
    navigateUp: () -> Unit
) {
    composable(MainDestinations.HOME) {
        UsersScreen(
            viewModel = hiltViewModel(),
            onExchangeRateClick = {
                goToExchangeRates(MainDestinations.EXCHANGE_RATES)
            },
            onUserClick = { userId ->
                if (navBackStackEntry.value?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                    goToUserWalletInfo(MainDestinations.USER_WALLET_INFO, userId)
                }
            })
    }

    composable(MainDestinations.MY_WALLET) {
        UserWalletInfoScreen(viewModel = hiltViewModel(), userId = null)
    }

    composable(MainDestinations.EXCHANGE_RATES) {
        ExchangeRatesScreen(viewModel = hiltViewModel())
    }

    composable(
        "${MainDestinations.USER_WALLET_INFO}/{${NavArguments.USER_ID}}",
        arguments = listOf(navArgument(NavArguments.USER_ID) {
            type = NavType.LongType
        })
    ) { backStackEntry ->
        val userId = backStackEntry.arguments?.getLong(NavArguments.USER_ID) ?: 0L
        UserWalletInfoScreen(
            viewModel = hiltViewModel(),
            userId = userId
//            navigateUp = {
//                navigateUp()
//            }
        )
    }

//    composable(
//        "${MainDestinations.MOVIE_DETAILS}/{${NavArguments.MOVIE_ID}}",
//        arguments = listOf(navArgument(NavArguments.MOVIE_ID) {
//            type = NavType.LongType
//        })
//    ) {
//        MovieDetailsScreen(
//            viewModel = hiltViewModel(),
//            navigateUp = {
//                navigateUp()
//            }
//        )
//    }


}


// ----------------------------------------
// This is a wrapper view that allows us to easily and cleanly
// reuse this component in any future project
@Composable
fun TabView(
    tabBarItems: List<BottomNavigationBarItem>,
    navBackStackEntry: State<NavBackStackEntry?>,
    goToNextScreen: (route: String) -> Unit
) {

    NavigationBar {
        // looping over each tab to generate the views and navigation for each item
        tabBarItems.forEachIndexed { _, tabBarItem ->
            NavigationBarItem(
                selected = tabBarItem.title == navBackStackEntry.value?.destination?.route, // selectedTabIndex == index,
                onClick = {
                    goToNextScreen(tabBarItem.title)
                },
                icon = {
                    TabBarIconView(
                        isSelected = tabBarItem.title == navBackStackEntry.value?.destination?.route, // selectedTabIndex == index,
                        selectedIcon = tabBarItem.selectedIcon,
                        unselectedIcon = tabBarItem.unselectedIcon,
                        title = tabBarItem.title,
                        badgeAmount = tabBarItem.badgeAmount
                    )
                },
                label = { Text(tabBarItem.title) })
        }
    }
}

// This component helps to clean up the API call from our TabView above,
// but could just as easily be added inside the TabView without creating this custom component
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabBarIconView(
    isSelected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    title: String,
    badgeAmount: Int? = null
) {
    BadgedBox(badge = {
        TabBarBadgeView(badgeAmount)
    }) {
        Icon(
            imageVector = if (isSelected) {
                selectedIcon
            } else {
                unselectedIcon
            },
            contentDescription = title
        )
    }
}

// This component helps to clean up the API call from our TabBarIconView above,
// but could just as easily be added inside the TabBarIconView without creating this custom component
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TabBarBadgeView(count: Int? = null) {
    if (count != null) {
        Badge {
            Text(count.toString())
        }
    }
}
// end of the reusable components that can be copied over to any new projects
// ----------------------------------------

