package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.MafiaRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.lobby.LobbyScreen
import com.example.ui.lobby.LobbyViewModel
import com.example.ui.room.RoomScreen
import com.example.ui.room.RoomViewModel
import com.example.ui.theme.MafiaLiveTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_LOBBY = "lobby"
const val ROUTE_ROOM = "room/{roomId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MafiaLiveTheme {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedNavHost(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedNavHost(currentUserId: String) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_LOBBY
    ) {
        composable(ROUTE_LOBBY) {
            val lobbyViewModel: LobbyViewModel = viewModel(
                key = "lobby_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        LobbyViewModel(MafiaRepository(db), currentUserId)
                    }
                }
            )
            LobbyScreen(
                viewModel = lobbyViewModel,
                onNavigateToRoom = { roomId ->
                    navController.navigate("room/$roomId") {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = ROUTE_ROOM,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId") ?: return@composable
            val roomViewModel: RoomViewModel = viewModel(
                key = "room_${currentUserId}_$roomId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        RoomViewModel(app, MafiaRepository(db), roomId, currentUserId)
                    }
                }
            )
            RoomScreen(
                viewModel = roomViewModel,
                onLeaveCompleted = {
                    navController.popBackStack(ROUTE_LOBBY, inclusive = false)
                }
            )
        }
    }
}
