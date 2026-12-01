package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.data.CallDirection
import com.example.data.MumuDatabase
import com.example.data.RecorderPreferences
import com.example.data.RecordingRepository
import com.example.firebase.FirestoreRecordingRepository
import com.example.firebase.authStateFlow
import com.example.firebase.signOutUser
import com.example.service.RecordingStateHolder
import com.example.ui.MumuViewModel
import com.example.ui.components.AudioPlayerBar
import com.example.ui.components.CallAiAnalysisDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.RecorderScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MumuKaydediciTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class MumuTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    RECORDER(
        route = "recorder",
        labelRes = R.string.nav_recorder,
        selectedIcon = Icons.Filled.Mic,
        unselectedIcon = Icons.Outlined.MicNone
    ),
    RECORDINGS(
        route = "recordings",
        labelRes = R.string.nav_recordings,
        selectedIcon = Icons.Filled.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
}

class MainActivity : ComponentActivity() {

    private val autoOpenSignal = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleIncomingCallIntent(intent)

        setContent {
            MumuKaydediciTheme {
                MumuRoot(
                    autoOpenSignal = autoOpenSignal.value,
                    onOpenSystemSettings = {
                        val settingsIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null)
                        )
                        startActivity(settingsIntent)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingCallIntent(intent)
    }

    private fun handleIncomingCallIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_RECORDER, false) == true) {
            val caller = intent.getStringExtra(EXTRA_INCOMING_CALLER).orEmpty()
            if (caller.isNotBlank() && !RecordingStateHolder.state.value.isActive) {
                RecordingStateHolder.onIncomingCallDetected(caller)
            }
            autoOpenSignal.value += 1
        }
    }

    companion object {
        const val EXTRA_OPEN_RECORDER = "extra_open_recorder"
        const val EXTRA_INCOMING_CALLER = "extra_incoming_caller"
    }
}

@Composable
private fun MumuRoot(
    autoOpenSignal: Int,
    onOpenSystemSettings: () -> Unit
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        // Unauthenticated session: render Google Sign-In UI only.
        // Feature screens and Firestore-observing ViewModels are NOT composed until signed in.
        AuthScreen()
    } else {
        // Key composition and ViewModel by user.uid so sign-out / account switch tears down cleanly.
        key(user.uid) {
            val viewModel: MumuViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        MumuViewModel(
                            appContext = app.applicationContext,
                            localRepository = RecordingRepository(
                                MumuDatabase.getInstance(app.applicationContext).callRecordingDao()
                            ),
                            preferences = RecorderPreferences(app.applicationContext),
                            cloudRepository = FirestoreRecordingRepository(firestore),
                            currentUserId = user.uid
                        )
                    }
                }
            )
            MumuApp(
                viewModel = viewModel,
                userDisplayName = user.displayName,
                userEmail = user.email,
                autoOpenSignal = autoOpenSignal,
                onOpenSystemSettings = onOpenSystemSettings
            )
        }
    }
}

@Composable
private fun MumuApp(
    viewModel: MumuViewModel,
    userDisplayName: String?,
    userEmail: String?,
    autoOpenSignal: Int,
    onOpenSystemSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(MumuTab.RECORDER) }

    val liveState by viewModel.liveRecordingState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val aiAnalysisState by viewModel.aiAnalysisState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val cloudMessage by viewModel.cloudMessage.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allRecordings by viewModel.allRecordings.collectAsStateWithLifecycle()
    val filteredRecordings by viewModel.filteredRecordings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()

    val totalStorageBytes = remember(allRecordings) {
        allRecordings.sumOf { it.fileSizeBytes }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    // Refresh permissions whenever returning from system settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically switch to Recorder screen when opened by an incoming call
    LaunchedEffect(autoOpenSignal) {
        if (autoOpenSignal > 0) {
            currentTab = MumuTab.RECORDER
        }
    }

    // Show toast/snackbar when recording saves or errors occur
    val savedMessage = stringResource(R.string.toast_recording_saved)
    LaunchedEffect(liveState.lastSavedTimestamp) {
        if (liveState.lastSavedTimestamp > 0L) {
            snackbarHostState.showSnackbar(savedMessage)
        }
    }

    LaunchedEffect(liveState.errorMessage) {
        liveState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearRecordingError()
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(cloudMessage) {
        cloudMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearCloudMessage()
        }
    }

    // Handle back navigation on secondary tabs cleanly
    BackHandler(enabled = currentTab != MumuTab.RECORDER) {
        currentTab = MumuTab.RECORDER
    }

    val requestPermissionsAction = {
        permissionLauncher.launch(viewModel.requiredRuntimePermissions())
    }

    val shareChooserTitle = stringResource(R.string.share_chooser_title)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AnimatedVisibility(
                            visible = playbackState.activeRecordingId != null,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 }
                        ) {
                            AudioPlayerBar(
                                playbackState = playbackState,
                                onPlayPause = {
                                    allRecordings.firstOrNull { it.id == playbackState.activeRecordingId }?.let {
                                        viewModel.togglePlay(it)
                                    }
                                },
                                onSeek = viewModel::seekPlayback,
                                onRewind10 = { viewModel.skipPlayback(-10_000L) },
                                onForward10 = { viewModel.skipPlayback(10_000L) },
                                onCycleSpeed = viewModel::cyclePlaybackSpeed,
                                onClose = viewModel::stopPlayback,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }

                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            MumuTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(text = stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                color = MaterialTheme.colorScheme.background
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            MumuTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(text = stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_rail_${tab.route}")
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                when (currentTab) {
                                    MumuTab.RECORDER -> RecorderScreen(
                                        liveState = liveState,
                                        settings = settings,
                                        permissionStatus = permissionStatus,
                                        recordings = allRecordings,
                                        playbackState = playbackState,
                                        onRequestPermissions = requestPermissionsAction,
                                        onStartManualRecording = {
                                            viewModel.startRecording(direction = CallDirection.MANUAL)
                                        },
                                        onStartIncomingRecording = { caller ->
                                            viewModel.startRecording(
                                                direction = CallDirection.INCOMING,
                                                callerLabel = caller
                                            )
                                        },
                                        onDismissIncomingAlert = viewModel::dismissIncomingAlert,
                                        onPauseRecording = viewModel::pauseRecording,
                                        onResumeRecording = viewModel::resumeRecording,
                                        onStopRecording = viewModel::stopRecording,
                                        onToggleAutoOpen = viewModel::setAutoOpenOnCall,
                                        onToggleAutoRecordIncoming = viewModel::setAutoRecordIncoming,
                                        onTogglePlay = viewModel::togglePlay,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onAnalyzeRecording = viewModel::analyzeRecordingWithAi,
                                        onShareRecording = { rec ->
                                            viewModel.createShareIntent(rec)?.let { shareIntent ->
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, shareChooserTitle)
                                                )
                                            }
                                        },
                                        onDeleteRecording = viewModel::deleteRecording,
                                        onViewAllRecordings = { currentTab = MumuTab.RECORDINGS }
                                    )

                                    MumuTab.RECORDINGS -> RecordingsScreen(
                                        recordings = filteredRecordings,
                                        totalRecordingCount = allRecordings.size,
                                        totalStorageBytes = totalStorageBytes,
                                        searchQuery = searchQuery,
                                        selectedFilter = selectedFilter,
                                        playbackState = playbackState,
                                        onSearchQueryChange = viewModel::onSearchQueryChange,
                                        onFilterChange = viewModel::onFilterChange,
                                        onTogglePlay = viewModel::togglePlay,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onAnalyzeRecording = viewModel::analyzeRecordingWithAi,
                                        onUpdateMetadata = viewModel::updateRecordingMetadata,
                                        onShareRecording = { rec ->
                                            viewModel.createShareIntent(rec)?.let { shareIntent ->
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, shareChooserTitle)
                                                )
                                            }
                                        },
                                        onDeleteRecording = viewModel::deleteRecording,
                                        onGoToRecorder = { currentTab = MumuTab.RECORDER }
                                    )

                                    MumuTab.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        permissionStatus = permissionStatus,
                                        userDisplayName = userDisplayName,
                                        userEmail = userEmail,
                                        cloudSyncStatus = cloudSyncStatus,
                                        onSyncNow = viewModel::syncNow,
                                        onSignOut = {
                                            viewModel.stopPlayback()
                                            coroutineScope.launch {
                                                signOutUser(context)
                                            }
                                        },
                                        onToggleAutoOpen = viewModel::setAutoOpenOnCall,
                                        onToggleAutoRecordIncoming = viewModel::setAutoRecordIncoming,
                                        onToggleAutoRecordOutgoing = viewModel::setAutoRecordOutgoing,
                                        onSelectStartDelay = viewModel::setStartDelaySeconds,
                                        onSelectAudioSource = viewModel::setAudioSource,
                                        onSelectAudioQuality = viewModel::setAudioQuality,
                                        onSelectAutoDeleteDays = viewModel::setAutoDeleteDays,
                                        onRequestPermissions = requestPermissionsAction,
                                        onOpenSystemSettings = onOpenSystemSettings
                                    )
                                }
                            }

                            // Docked audio player on wide/tablet layouts
                            if (useNavRail) {
                                AnimatedVisibility(
                                    visible = playbackState.activeRecordingId != null,
                                    enter = fadeIn() + slideInVertically { it / 2 },
                                    exit = fadeOut() + slideOutVertically { it / 2 }
                                ) {
                                    AudioPlayerBar(
                                        playbackState = playbackState,
                                        onPlayPause = {
                                            allRecordings.firstOrNull { it.id == playbackState.activeRecordingId }?.let {
                                                viewModel.togglePlay(it)
                                            }
                                        },
                                        onSeek = viewModel::seekPlayback,
                                        onRewind10 = { viewModel.skipPlayback(-10_000L) },
                                        onForward10 = { viewModel.skipPlayback(10_000L) },
                                        onCycleSpeed = viewModel::cyclePlaybackSpeed,
                                        onClose = viewModel::stopPlayback,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val aiSavedMessage = stringResource(R.string.toast_ai_saved)
    CallAiAnalysisDialog(
        state = aiAnalysisState,
        onRetry = viewModel::analyzeRecordingWithAi,
        onSaveToNotes = {
            viewModel.saveAiAnalysisToNotes()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(aiSavedMessage)
            }
        },
        onDismiss = viewModel::dismissAiAnalysis
    )
}
