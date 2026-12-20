package dem.dev.timeflame.feature.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon as Material3Icon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dem.dev.timeflame.R
import dem.dev.timeflame.feature.calendar.model.Month
import dem.dev.timeflame.feature.main.components.CalendarConnectionIndicator
import dem.dev.timeflame.feature.main.components.validatedInternet
import dem.dev.timeflame.data.repository.hasValidatedInternet
import dem.dev.timeflame.feature.main.components.EditTaskBottomSheet
import dem.dev.timeflame.feature.main.components.ProfilePopup
import dem.dev.timeflame.feature.main.components.TaskItem
import dem.dev.timeflame.feature.main.components.GenesisBottomBar
import dem.dev.timeflame.feature.main.components.RobotProgramsScreen
import dem.dev.timeflame.feature.main.components.GenesisTasksWorkspace
import dem.dev.timeflame.feature.main.components.GenesisServicesWorkspace
import dem.dev.timeflame.feature.main.components.GenesisReportsWorkspace
import dem.dev.timeflame.feature.main.state.CalendarViewState
import dem.dev.timeflame.feature.main.state.MainScreenState
import dem.dev.timeflame.feature.main.state.MainSection
import dem.dev.timeflame.feature.main.state.RecordingState
import dem.dev.timeflame.navigation.Screen
import dem.dev.timeflame.util.androidKoinViewModel
import dem.dev.timeflame.util.components.Calendar
import dem.dev.timeflame.util.components.GenesisButtonProgress
import dem.dev.timeflame.util.components.GenesisCalendarProgress
import dem.dev.timeflame.util.components.GenesisTaskSkeleton
import dem.dev.timeflame.util.components.GenesisVoiceListening
import dem.dev.timeflame.util.components.MessageDialog
import dem.dev.timeflame.util.components.MessageType
import dem.dev.timeflame.util.components.Screen
import dem.dev.timeflame.util.getMessage
import dem.dev.timeflame.util.getName
import dem.dev.timeflame.util.language.UiLanguageHelper
import dem.dev.timeflame.util.state.ResultType
import dem.dev.timeflame.util.state.ScreenState
import dem.dev.timeflame.util.state.UiMessageCodes
import dem.dev.timeflame.util.theme.AppTheme
import dem.dev.timeflame.util.theme.DarkModeHelper


@Composable
fun MainScreen(
    offline: Boolean = false,
    onCalendarModeChange: (Boolean) -> Unit = {},
    navigateTo: (Screen) -> Unit,
    popBackStack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel = androidKoinViewModel<MainScreenViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    val speechController = remember(context, viewModel, offline) {
        TaskSpeechController(
            context = context,
            onProcessing = { viewModel.onEvent(MainScreenEvent.NewTaskRecordingProcessing) },
            onRecognized = { viewModel.onEvent(MainScreenEvent.NewTaskRecordingFinished(it)) },
            onFailure = { viewModel.onEvent(MainScreenEvent.NewTaskRecordingFailed(it, offerManualInput = offline)) }
        )
    }
    val networkFlow = remember(context) { validatedInternet(context.applicationContext) }
    val network by networkFlow.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(network, offline) {
        if (!offline && network == true) viewModel.onEvent(MainScreenEvent.RetryCalendarLoad)
    }
    val startInAppSpeech: () -> Unit = {
        // A permission result may arrive after the user cancelled or changed tab.
        if (viewModel.state.value.voiceInputState.recordingState == RecordingState.Recording) {
            speechController.start(UiLanguageHelper.getGoogleVoiceRecognitionLanguage(context), onDeviceOnly = offline)
        }
    }
    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (viewModel.state.value.voiceInputState.recordingState == RecordingState.Recording) {
            if (granted) startInAppSpeech()
            else viewModel.onEvent(MainScreenEvent.NewTaskRecordingFailed(UiMessageCodes.voicePermissionDenied, offerManualInput = offline))
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(speechController, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                speechController.cancel()
                val recording = viewModel.state.value.voiceInputState.recordingState
                if (recording == RecordingState.Recording || recording == RecordingState.Processing) {
                    viewModel.onEvent(MainScreenEvent.NewTaskRecordingDismissed)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            speechController.cancel()
        }
    }

    val notificationsPermissionRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    // ActivityResult launchers become registered after composition. Launching directly
    // from the composable body can crash on Android 13+ when Main is first shown.
    LaunchedEffect(offline) {
        if (!offline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationsPermissionRequestLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.voiceInputState.recordingState) {
        when (state.voiceInputState.recordingState) {
            RecordingState.Recording -> {
                if (!offline && !hasValidatedInternet(context)) {
                    viewModel.onEvent(MainScreenEvent.NewTaskRecordingFailed(
                        UiMessageCodes.voiceOfflineTypeTask, offerManualInput = true
                    ))
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED) {
                    startInAppSpeech()
                } else {
                    microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            RecordingState.Idle, RecordingState.RecordingFinished -> speechController.cancel()
            else -> Unit // Keep the recognizer alive while it processes captured audio.
        }
    }

    LaunchedEffect(state.logoutRequested) {
        if (state.logoutRequested) {
            popBackStack()
            navigateTo(Screen.Login)
        }
    }

    MainScreenView(
        state = state,
        offline = offline,
        onCalendarModeChange = onCalendarModeChange,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreenView(
    modifier: Modifier = Modifier,
    state: MainScreenState = MainScreenState(),
    offline: Boolean = false,
    onCalendarModeChange: (Boolean) -> Unit = {},
    onEvent: (MainScreenEvent) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState()
    val canSwitchMode = !state.isCreatingTask && !state.isSavingTask

    val isDarkModeEnabled = DarkModeHelper.isDarkModeEnabled()
    val isSystemInDarkMode = isSystemInDarkTheme()
    var darkModeEnabled by remember { mutableStateOf(isDarkModeEnabled ?: isSystemInDarkMode) }

    // Non-blocking progress is shown next to the calendar or within the Save button.
    (state.screenState as? ScreenState.Result)?.let {
        val messageType = when (it.resultType) {
            ResultType.SUCCESS -> MessageType.SUCCESS
            ResultType.FAILURE -> MessageType.ERROR
        }
        MessageDialog(
            dialog = MessageDialog(
                type = messageType,
                message = getMessage(it.messageCode)
            ),
            onDismiss = { onEvent(MainScreenEvent.MessageDialogDismissed )}
        )
    }

    AppTheme(darkTheme = darkModeEnabled) {
        Screen(modifier = modifier) {
            // A real bottom navigation area instead of an overlay over the calendar.
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .clickable(
                            onClick = { onEvent(MainScreenEvent.ProfileContextMenuDismissed) },
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(top = 10.dp),
                        verticalArrangement = Arrangement.Top,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (state.activeSection) {
                            MainSection.CALENDAR -> {
                                Header {
                                    CalendarConnectionIndicator(
                                        offline = offline,
                                        loading = state.isCalendarLoading,
                                        status = state.calendarLoadStatus,
                                        onRetry = { onEvent(MainScreenEvent.RetryCalendarLoad) }
                                    )
                                }
                                if (offline) {
                                    Text(stringResource(R.string.offline_calendar_label),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    androidx.compose.material.TextButton(
                                        onClick = { onCalendarModeChange(false) },
                                        enabled = canSwitchMode
                                    ) { Text(stringResource(R.string.calendar_open_account)) }
                                }
                                CalendarSection(
                                    modifier = Modifier.padding(top = 18.dp),
                                    state = state,
                                    onEvent = onEvent
                                )
                                TasksList(
                                    modifier = Modifier.weight(1f).padding(top = 14.dp),
                                    currentMonth = state.currentMonth,
                                    selectedDayIndex = state.selectedDayIndex,
                                    isInitialLoading = state.isCalendarLoading && !state.hasLoadedTasks,
                                    onEvent = onEvent
                                )
                            }
                            MainSection.TASKS -> GenesisTasksWorkspace(
                                state = state,
                                onEvent = onEvent,
                                modifier = Modifier.weight(1f)
                            )
                            MainSection.SERVICES -> GenesisServicesWorkspace(
                                modifier = Modifier.weight(1f)
                            )
                            MainSection.ROBOTS -> RobotProgramsScreen(
                                modifier = Modifier.weight(1f),
                                canOpenTaskDraft = canSwitchMode && state.selectedTaskToEdit == null &&
                                    state.voiceInputState.recordingState == RecordingState.Idle,
                                onOpenTaskDraft = { onEvent(MainScreenEvent.OpenRobotTaskDraft(it)) }
                            )
                            MainSection.GENESIS -> GenesisReportsWorkspace(
                                state = state,
                                onEvent = onEvent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Profile menu remains accessible in every tab.
                    Column(
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable { onEvent(MainScreenEvent.ProfileContextMenuClicked) },
                            contentAlignment = Alignment.Center
                        ) {
                            Material3Icon(
                                painter = painterResource(R.drawable.ic_genesis_mark),
                                contentDescription = stringResource(R.string.settings),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        if (state.profileContextMenuOpened && state.currentUser != null) {
                            ProfilePopup(
                                user = state.currentUser,
                                darkModeEnabled = darkModeEnabled,
                                onLogoutClicked = { onEvent(MainScreenEvent.LogoutBtnClicked) },
                                onOpenOffline = if (!offline && canSwitchMode) {
                                    { onCalendarModeChange(true) }
                                } else null,
                                onDarkModeSwitchClicked = { darkModeEnabled = it }
                            )
                        }
                    }

                    if (state.activeSection == MainSection.CALENDAR) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            NewTaskRecordSection(
                                modifier = Modifier.padding(bottom = 10.dp),
                                state = state,
                                onEvent = onEvent
                            )
                        }
                    }
                }

                if (!offline) GenesisBottomBar(
                    selected = state.activeSection,
                    onSelected = { onEvent(MainScreenEvent.MainSectionSelected(it)) }
                )
            }
        }

        // Shared task editor: available from Calendar and the new Tasks tab.
            state.selectedTaskToEdit?.let { task ->
                ModalBottomSheet(
                    sheetState = sheetState,
                    onDismissRequest = { onEvent(MainScreenEvent.EditTaskBottomSheetDismissed) }
                ) {
                    EditTaskBottomSheet(
                        task = task,
                        isSaving = state.isSavingTask,
                        onDismissRequest = { onEvent(MainScreenEvent.EditTaskBottomSheetDismissed) },
                        onTaskSave = { onEvent(MainScreenEvent.SaveUpdatedTaskBtnClicked(it)) }
                    )
                }
            }
    }
}

@Composable
private fun Header(
    modifier: Modifier = Modifier,
    connectionIndicator: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth(0.9f)
            .padding(top = 10.dp, end = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(
                    color = MaterialTheme.colorScheme.onTertiary,
                    fontSize = MaterialTheme.typography.titleLarge.fontSize
                )) {
                    append(stringResource(R.string.your))
                }
                append("  ")
                withStyle(SpanStyle(
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = MaterialTheme.typography.titleLarge.fontSize
                )) {
                    append(stringResource(R.string.tasks))
                }
            }
        )
        connectionIndicator()
    }
}

@Composable
private fun CalendarSection(
    modifier: Modifier = Modifier,
    state: MainScreenState = MainScreenState(),
    onEvent: (MainScreenEvent) -> Unit = {}
) {
    val calendarDays = when(state.calendarViewState) {
        CalendarViewState.WEEK -> state.currentMonth?.getWeekForDay(state.selectedDay)?.days
        CalendarViewState.MONTH -> state.currentMonth?.days
    } ?: emptyList()

    Column(
        modifier = modifier
            .fillMaxWidth(0.9f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Card(
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .size(44.dp)
                    .clickable { onEvent(MainScreenEvent.PreviousMonthBtnClicked) }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(
                        imageVector = Icons.Default.ArrowBackIosNew,
                        contentDescription = stringResource(R.string.previous_month),
                        modifier = Modifier.size(18.dp),
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
                    )
                }
            }

            Text(
                text = state.currentMonth?.getName()?: "",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onTertiary
            )

            Card(
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .size(44.dp)
                    .clickable { onEvent(MainScreenEvent.NextMonthBtnClicked) }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Image(
                        imageVector = Icons.Default.ArrowBackIosNew,
                        contentDescription = stringResource(R.string.next_month),
                        modifier = Modifier.size(18.dp).rotate(180f),
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
                    )
                }
            }
        }
        
        GenesisCalendarProgress(loading = state.isCalendarLoading)

        CalendarViewSwitcher(
            modifier = Modifier.padding(top = 16.dp),
            state = state,
            onEvent = onEvent
        )

        Calendar(
            modifier = Modifier
                .padding(top = 15.dp),
            calendarDays = calendarDays,
            selectedDayIndex = calendarDays.indexOfFirst {
                it.day.year == state.selectedDay.day.year &&
                    it.day.monthNumber == state.selectedDay.day.monthNumber &&
                    it.day.dayOfMonth == state.selectedDay.day.dayOfMonth
            }.coerceAtLeast(0),
            onDayClicked = { visibleIndex ->
                val clickedDay = calendarDays.getOrNull(visibleIndex)
                val monthIndex = state.currentMonth?.days?.indexOfFirst {
                    clickedDay != null && it.day.year == clickedDay.day.year &&
                        it.day.monthNumber == clickedDay.day.monthNumber &&
                        it.day.dayOfMonth == clickedDay.day.dayOfMonth
                } ?: -1
                if (monthIndex >= 0) {
                    onEvent(MainScreenEvent.CalendarDayClicked(monthIndex))
                }
            }
        )
    }
}

@Composable
private fun CalendarViewSwitcher(
    modifier: Modifier = Modifier,
    state: MainScreenState = MainScreenState(),
    onEvent: (MainScreenEvent) -> Unit = {}
) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(15.dp))
            .padding(horizontal = 15.dp, vertical = 3.dp)
            .clickable { onEvent(MainScreenEvent.CalendarViewSwitch) }
    ) {
        val iconRotation = when(state.calendarViewState) {
            CalendarViewState.MONTH -> 90f
            CalendarViewState.WEEK -> -90f
        }
        Image(
            imageVector = Icons.Default.ArrowBackIosNew,
            contentDescription = null,
            modifier = Modifier
                .size(24.dp)
                .rotate(iconRotation),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
        )
    }
}

@Composable
private fun TasksList(
    modifier: Modifier = Modifier,
    currentMonth: Month?,
    selectedDayIndex: Int,
    isInitialLoading: Boolean = false,
    onEvent: (MainScreenEvent) -> Unit = {}
) {
    if (isInitialLoading) {
        GenesisTaskSkeleton(modifier = modifier.fillMaxWidth(0.9f))
        return
    }
    if (currentMonth?.days?.isNotEmpty() == true && currentMonth.days.size >= selectedDayIndex+1) {
        LazyColumn(
            modifier = modifier.fillMaxWidth(0.9f),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(currentMonth.days[selectedDayIndex].tasks, key = { it.id }) { task ->
                TaskItem(
                    modifier = Modifier,
                    task = task,
                    onEditClicked = { onEvent(MainScreenEvent.EditTaskClicked(task)) },
                    onDeleteClicked = { onEvent(MainScreenEvent.DeleteTaskClicked(task)) },
                    onStatusChangeClicked = { onEvent(MainScreenEvent.TaskStatusChangeClicked(task)) }
                )
            }
        }
    }
}

@Composable
private fun NewTaskRecordSection(
    modifier: Modifier = Modifier,
    state: MainScreenState = MainScreenState(),
    onEvent: (MainScreenEvent) -> Unit = {}
) {
    when(state.voiceInputState.recordingState) {
        RecordingState.Idle -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 50.dp, end = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material.TextButton(onClick = { onEvent(MainScreenEvent.TypeNewTaskClicked) }) {
                    Text(stringResource(R.string.type_task), color = MaterialTheme.colorScheme.primary)
                }
                FloatingActionButton(
                    onClick = { onEvent(MainScreenEvent.RecordNewTaskBtnClicked) },
                    backgroundColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = stringResource(R.string.dictate_your_task),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
        RecordingState.Recording, RecordingState.Processing -> {
            GenesisVoiceListening(
                modifier = modifier.fillMaxWidth(0.9f).padding(bottom = 20.dp),
                isProcessing = state.voiceInputState.recordingState == RecordingState.Processing,
                onCancel = { onEvent(MainScreenEvent.NewTaskRecordingDismissed) }
            )
        }
        RecordingState.RecordingFinished -> {
            Card(
                modifier = modifier
                    .fillMaxWidth(0.9f)
                    .padding(bottom = 20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surface
                ),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(
                            when {
                                state.isCreatingTask -> R.string.voice_saving
                                state.voiceInputState.manual -> R.string.type_task
                                else -> R.string.voice_review_title
                            }
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val fallbackMessage = state.voiceInputState.fallbackMessage
                    if (fallbackMessage != null) Text(
                        text = getMessage(fallbackMessage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ) else if (!state.voiceInputState.manual) Text(
                        text = stringResource(R.string.voice_review_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = state.voiceInputState.currentRecognizedText,
                        onValueChange = { onEvent(MainScreenEvent.RecognizedTaskTextEdited(it)) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isCreatingTask,
                        shape = RoundedCornerShape(12.dp),
                        colors = androidx.compose.material.TextFieldDefaults.outlinedTextFieldColors(
                            backgroundColor = MaterialTheme.colorScheme.surface,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Button(
                        onClick = { onEvent(MainScreenEvent.CreateNewTaskClicked) },
                        enabled = !state.isCreatingTask && state.voiceInputState.currentRecognizedText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = MaterialTheme.colorScheme.primary,
                            disabledBackgroundColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 14.dp)
                    ) {
                        if (state.isCreatingTask) {
                            GenesisButtonProgress()
                        } else {
                            Text(
                                text = stringResource(R.string.voice_create_task),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    androidx.compose.material.TextButton(
                        onClick = { onEvent(MainScreenEvent.NewTaskRecordingDismissed) },
                        enabled = !state.isCreatingTask
                    ) { Text(stringResource(android.R.string.cancel), color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    }
}

@Preview
@Composable
fun CalendarViewSwitcherPreview() {
    AppTheme {
        CalendarViewSwitcher()
    }
}

@Preview
@Composable
fun MainScreenPreview() {
    AppTheme {
        MainScreenView()
    }
}
