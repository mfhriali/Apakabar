package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.ApakabarRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.CreateStatusScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.NewGroupScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.StatusViewerScreen
import com.example.ui.theme.ApakabarTheme
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.ui.viewmodel.AppScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppContent()
        }
    }
}

@Composable
fun AppContent() {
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
        ApakabarTheme {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedApakabarApp(
                currentUserId = uid,
                onSignedOut = { currentUser = Firebase.auth.currentUser }
            )
        }
    }
}

@Composable
private fun AuthenticatedApakabarApp(
    currentUserId: String,
    onSignedOut: () -> Unit,
) {
    val viewModel: ApakabarViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ApakabarViewModel(
                    repository = ApakabarRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val privateProfileState by viewModel.privateProfileState.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = (privateProfileState as? UiState.Success)?.data?.darkModeEnabled ?: systemDark

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setPresence(online = true)
                Lifecycle.Event.ON_STOP -> viewModel.setPresence(online = false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ApakabarTheme(darkTheme = useDarkTheme) {
        Crossfade(targetState = currentScreen, label = "screen_transition") { screen ->
            when (screen) {
                is AppScreen.Home -> HomeScreen(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
                is AppScreen.ChatRoom -> ChatRoomScreen(
                    chatId = screen.chatId,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
                is AppScreen.NewChat -> NewChatScreen(viewModel = viewModel)
                is AppScreen.NewGroup -> NewGroupScreen(viewModel = viewModel)
                is AppScreen.StatusViewer -> StatusViewerScreen(
                    authorUid = screen.authorUid,
                    viewModel = viewModel
                )
                is AppScreen.CreateStatus -> CreateStatusScreen(viewModel = viewModel)
                is AppScreen.ActiveCall -> ActiveCallScreen(
                    callId = screen.callId,
                    peerName = screen.peerName,
                    callType = screen.callType,
                    viewModel = viewModel
                )
                is AppScreen.Settings -> ProfileSettingsScreen(
                    viewModel = viewModel,
                    onSignedOut = onSignedOut
                )
                is AppScreen.GroupInfo -> GroupInfoScreen(
                    chatId = screen.chatId,
                    viewModel = viewModel
                )
            }
        }
    }
}
