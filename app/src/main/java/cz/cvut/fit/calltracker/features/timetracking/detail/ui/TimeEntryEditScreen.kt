package cz.cvut.fit.calltracker.features.timetracking.detail.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.TextButton
import androidx.wear.compose.material3.TextButtonDefaults
import cz.cvut.fit.calltracker.core.ui.components.TimesmithOfflineBanner
import cz.cvut.fit.calltracker.core.ui.components.TimesmithProjectSelectionSection
import cz.cvut.fit.calltracker.core.ui.components.TimesmithTagSelectionSection
import cz.cvut.fit.calltracker.core.ui.theme.JetBrainsMono
import cz.cvut.fit.calltracker.features.timetracking.detail.presentation.TimeEntryEditUiState
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

private const val DESCRIPTION_MAX_LENGTH = 120

private enum class DurationSegment {
    HOURS,
    MINUTES,
    SECONDS
}

private enum class DurationDirection {
    FORWARD,
    BACKWARD
}

private data class DurationHms(
    val hours: Int,
    val minutes: Int,
    val seconds: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeEntryEditScreen(
    state: TimeEntryEditUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onStartTimeChanged: (String) -> Unit,
    onEndTimeChanged: (String) -> Unit,
    onProjectSelected: (String?) -> Unit,
    onTagToggled: (String) -> Unit,
    onBillableChanged: (Boolean) -> Unit,
    onSaveClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()

    val actionButtonColors = ButtonDefaults.buttonColors(
        containerColor = if (darkTheme) Color.White else Color.Black,
        contentColor = if (darkTheme) Color.Black else Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    var showStartTimePicker by rememberSaveable { mutableStateOf(false) }
    var showEndTimePicker by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    val startInstant = remember(state.startTime) { parseInstant(state.startTime) }
    val endInstant = remember(state.endTime) { parseInstant(state.endTime) }

    if (showStartTimePicker) {
        ComposeTimePickerDialog(
            title = "Start time",
            initialInstant = startInstant ?: Instant.now(),
            onDismiss = { showStartTimePicker = false },
            onConfirm = { hour, minute ->
                updateInstantLocalTime(
                    original = state.startTime,
                    hour = hour,
                    minute = minute
                )?.let(onStartTimeChanged)
                showStartTimePicker = false
            }
        )
    }

    if (showEndTimePicker) {
        ComposeTimePickerDialog(
            title = "End time",
            initialInstant = endInstant ?: startInstant ?: Instant.now(),
            onDismiss = { showEndTimePicker = false },
            onConfirm = { hour, minute ->
                updateInstantLocalTime(
                    original = state.endTime,
                    hour = hour,
                    minute = minute
                )?.let(onEndTimeChanged)
                showEndTimePicker = false
            }
        )
    }

    if (showDatePicker) {
        ComposeDatePickerDialog(
            title = "Date",
            initialInstant = startInstant ?: Instant.now(),
            onDismiss = { showDatePicker = false },
            onConfirm = { year, month, dayOfMonth ->
                updateInstantLocalDate(
                    original = state.startTime,
                    year = year,
                    month = month,
                    dayOfMonth = dayOfMonth
                )?.let(onStartTimeChanged)

                updateInstantLocalDate(
                    original = state.endTime,
                    year = year,
                    month = month,
                    dayOfMonth = dayOfMonth
                )?.let(onEndTimeChanged)

                showDatePicker = false
            }
        )
    }

    if (showDeleteDialog) {
        DeleteTimeEntryDialog(
            isGroupEdit = state.isGroupEdit,
            groupItemCount = state.groupItemCount,
            isDeleting = state.isSaving,
            onDismiss = { showDeleteDialog = false },
            onConfirmDelete = {
                showDeleteDialog = false
                onDeleteClick()
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(),
                title = { Text(if (state.isGroupEdit) "Tracked call group" else "Time entry detail") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        contentWindowInsets = WindowInsets.navigationBars
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isOffline) {
                TimesmithOfflineBanner()
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.entryId.isBlank() -> {
                    ErrorState(
                        title = "Time entry was not found",
                        description = "Missing item id.",
                        onRetryClick = onRetryClick
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        EntryMainInfoCard(
                            title = state.displayTitle,
                            itemCount = state.groupItemCount,
                            canEditMainFields = state.canEditMainFields,
                            startTime = if (state.isGroupEdit) state.groupStartTime else state.startTime,
                            endTime = if (state.isGroupEdit) state.groupEndTime else state.endTime,
                            durationSeconds = if (state.isGroupEdit) {
                                state.groupDurationSeconds
                            } else {
                                calculateDurationSeconds(state.startTime, state.endTime)
                            },
                            onDescriptionChanged = onDescriptionChanged,
                            onDurationChanged = { durationSeconds ->
                                calculateEndTimeFromDuration(
                                    startTime = state.startTime,
                                    durationSeconds = durationSeconds
                                )?.let(onEndTimeChanged)
                            },
                            onEditStartClick = if (state.canEditMainFields) {
                                { showStartTimePicker = true }
                            } else {
                                null
                            },
                            onEditEndClick = if (state.canEditMainFields) {
                                { showEndTimePicker = true }
                            } else {
                                null
                            },
                            onEditDateClick = if (state.canEditMainFields) {
                                { showDatePicker = true }
                            } else {
                                null
                            },
                            onDeleteClick = { showDeleteDialog = true },
                            deleteEnabled = !state.isSaving
                        )

                        BillableSection(
                            billable = state.billable,
                            onBillableChanged = onBillableChanged
                        )

                        TimesmithProjectSelectionSection(
                            selectedProjectId = state.selectedProjectId,
                            projects = state.projects,
                            onProjectSelected = onProjectSelected
                        )

                        TimesmithTagSelectionSection(
                            selectedTagIds = state.selectedTagIds,
                            tags = state.tags,
                            onTagToggled = onTagToggled,
                            requiredTagId = state.requiredTagId,
                            requiredTagName = state.requiredTagName,
                            requiredTagHelpText = state.requiredTagHelpText
                        )

                        SaveSection(
                            isSaving = state.isSaving,
                            isGroupEdit = state.isGroupEdit,
                            onSaveClick = onSaveClick,
                            colors = actionButtonColors
                        )

                        Spacer(modifier = Modifier.size(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryMainInfoCard(
    title: String,
    itemCount: Int,
    canEditMainFields: Boolean,
    startTime: String,
    endTime: String,
    durationSeconds: Long,
    onDescriptionChanged: (String) -> Unit,
    onDurationChanged: (Long) -> Unit,
    onEditStartClick: (() -> Unit)?,
    onEditEndClick: (() -> Unit)?,
    onEditDateClick: (() -> Unit)?,
    onDeleteClick: () -> Unit,
    deleteEnabled: Boolean
) {
    var editSession by rememberSaveable { mutableIntStateOf(0) }

    fun closeInlineEditors() {
        editSession++
    }

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (canEditMainFields) {
                    InlineEditableTitle(
                        value = title,
                        editSession = editSession,
                        onStartEditing = { closeInlineEditors() },
                        onValueChange = {
                            onDescriptionChanged(
                                it.replace("\n", " ").take(DESCRIPTION_MAX_LENGTH)
                            )
                        }
                    )

                    InlineEditableDuration(
                        durationSeconds = durationSeconds,
                        editSession = editSession,
                        onStartEditing = { closeInlineEditors() },
                        onApply = onDurationChanged
                    )
                } else {
                    StaticTitleRow(
                        value = title,
                        supportingText = if (itemCount > 1) "$itemCount tracked calls" else null
                    )

                    StaticDurationRow(
                        durationSeconds = durationSeconds
                    )
                }

                HorizontalDivider()

                PickerInfoRow(
                    icon = Icons.Default.Schedule,
                    label = if (canEditMainFields) "Start time" else "First start",
                    value = formatClockLabel(startTime),
                    onEditClick = onEditStartClick?.let {
                        {
                            closeInlineEditors()
                            it()
                        }
                    }
                )

                PickerInfoRow(
                    icon = Icons.Default.AccessTime,
                    label = if (canEditMainFields) "End time" else "Last end",
                    value = formatClockLabel(endTime),
                    onEditClick = onEditEndClick?.let {
                        {
                            closeInlineEditors()
                            it()
                        }
                    }
                )

                PickerInfoRow(
                    icon = Icons.Default.CalendarToday,
                    label = "Date",
                    value = formatDateLabel(startTime),
                    onEditClick = onEditDateClick?.let {
                        {
                            closeInlineEditors()
                            it()
                        }
                    }
                )
            }
        }

        DeleteEntryButton(
            enabled = deleteEnabled,
            onClick = {
                closeInlineEditors()
                onDeleteClick()
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 14.dp, end = 14.dp)
        )
    }
}

@Composable
private fun DeleteTimeEntryDialog(
    isGroupEdit: Boolean,
    groupItemCount: Int,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val title = if (isGroupEdit) {
        "Delete tracked call group?"
    } else {
        "Delete time entry?"
    }

    val message = if (isGroupEdit) {
        "This will permanently remove ${groupItemCount.coerceAtLeast(1)} time entries from Timesmith."
    } else {
        "This will permanently remove this time entry from Timesmith."
    }

    AlertDialog(
        onDismissRequest = {
            if (!isDeleting) {
                onDismiss()
            }
        },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isDeleting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(if (isDeleting) "Deleting..." else "Delete")
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(
                onClick = onDismiss,
                enabled = !isDeleting
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun DeleteEntryButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (enabled) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = "Delete time entry",
            tint = MaterialTheme.colorScheme.onError
        )
    }
}

@Composable
private fun StaticTitleRow(
    value: String,
    supportingText: String?
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value.ifBlank { "Untitled activity" },
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )

        supportingText
            ?.takeIf { it.isNotBlank() }
            ?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
    }
}

@Composable
private fun StaticDurationRow(
    durationSeconds: Long
) {
    Text(
        text = formatDurationHms(durationSeconds),
        style = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 28.sp
        ),
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun InlineEditableTitle(
    value: String,
    editSession: Int,
    onStartEditing: () -> Unit,
    onValueChange: (String) -> Unit
) {
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var startedInSession by rememberSaveable { mutableIntStateOf(-1) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    var textFieldValue by remember(value) {
        mutableStateOf(
            TextFieldValue(
                text = value,
                selection = TextRange(value.length)
            )
        )
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            delay(50)
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(editSession) {
        if (isEditing && startedInSession != editSession) {
            focusManager.clearFocus(force = true)
            isEditing = false
            keyboardController?.hide()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = { updated ->
                val sanitized = updated.text
                    .replace("\n", " ")
                    .take(DESCRIPTION_MAX_LENGTH)

                textFieldValue = updated.copy(
                    text = sanitized,
                    selection = TextRange(
                        updated.selection.end.coerceAtMost(sanitized.length)
                    )
                )

                onValueChange(sanitized)
            },
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .heightIn(min = 30.dp)
                .onFocusChanged { focusState ->
                    if (!focusState.isFocused && isEditing) {
                        isEditing = false
                        keyboardController?.hide()
                    }
                },
            enabled = isEditing,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus(force = true)
                    isEditing = false
                    keyboardController?.hide()
                }
            ),
            decorationBox = { innerTextField ->
                if (textFieldValue.text.isBlank() && !isEditing) {
                    Text(
                        text = "Untitled activity",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    innerTextField()
                }
            }
        )

        IconButton(
            onClick = {
                if (isEditing) {
                    focusManager.clearFocus(force = true)
                    isEditing = false
                    keyboardController?.hide()
                } else {
                    onStartEditing()
                    textFieldValue = TextFieldValue(
                        text = textFieldValue.text,
                        selection = TextRange(textFieldValue.text.length)
                    )
                    startedInSession = editSession + 1
                    isEditing = true
                }
            }
        ) {
            Icon(
                imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                contentDescription = if (isEditing) "Save name" else "Edit name"
            )
        }
    }
}

@Composable
private fun InlineEditableDuration(
    durationSeconds: Long,
    editSession: Int,
    onStartEditing: () -> Unit,
    onApply: (Long) -> Unit
) {
    var suppressBlurClose by rememberSaveable { mutableStateOf(false) }
    var pendingFocusTarget by rememberSaveable { mutableStateOf<DurationSegment?>(null) }

    var isEditing by rememberSaveable { mutableStateOf(false) }
    var startedInSession by rememberSaveable { mutableIntStateOf(-1) }

    var activeSegment by rememberSaveable { mutableStateOf(DurationSegment.SECONDS) }
    var direction by rememberSaveable { mutableStateOf(DurationDirection.BACKWARD) }

    var committedHours by rememberSaveable { mutableStateOf(0) }
    var committedMinutes by rememberSaveable { mutableStateOf(0) }
    var committedSeconds by rememberSaveable { mutableStateOf(0) }

    var hourValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var minuteValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var secondValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }

    var hourFocused by rememberSaveable { mutableStateOf(false) }
    var minuteFocused by rememberSaveable { mutableStateOf(false) }
    var secondFocused by rememberSaveable { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val hourFocusRequester = remember { FocusRequester() }
    val minuteFocusRequester = remember { FocusRequester() }
    val secondFocusRequester = remember { FocusRequester() }

    fun loadCommittedFromDuration() {
        val hms = secondsToHms(durationSeconds)
        committedHours = hms.hours
        committedMinutes = hms.minutes
        committedSeconds = hms.seconds
    }

    fun textFieldFor(segment: DurationSegment): TextFieldValue {
        return when (segment) {
            DurationSegment.HOURS -> hourValue
            DurationSegment.MINUTES -> minuteValue
            DurationSegment.SECONDS -> secondValue
        }
    }

    fun setTextFieldFor(segment: DurationSegment, value: TextFieldValue) {
        when (segment) {
            DurationSegment.HOURS -> hourValue = value
            DurationSegment.MINUTES -> minuteValue = value
            DurationSegment.SECONDS -> secondValue = value
        }
    }

    fun setCommittedFor(segment: DurationSegment, value: Int) {
        when (segment) {
            DurationSegment.HOURS -> committedHours = value.coerceIn(0, 99)
            DurationSegment.MINUTES -> committedMinutes = value.coerceIn(0, 59)
            DurationSegment.SECONDS -> committedSeconds = value.coerceIn(0, 59)
        }
    }

    fun maxValueFor(segment: DurationSegment): Int {
        return when (segment) {
            DurationSegment.HOURS -> 99
            DurationSegment.MINUTES -> 59
            DurationSegment.SECONDS -> 59
        }
    }

    fun putCursorToEnd(segment: DurationSegment) {
        val current = textFieldFor(segment)
        setTextFieldFor(
            segment,
            current.copy(selection = TextRange(current.text.length))
        )
    }

    fun resetFieldForFreshInput(segment: DurationSegment) {
        setTextFieldFor(
            segment,
            TextFieldValue("", selection = TextRange(0))
        )
    }

    fun applyFieldIfNeeded(segment: DurationSegment) {
        val text = textFieldFor(segment).text
        if (text.isBlank()) return

        val parsed = text.toIntOrNull() ?: 0
        setCommittedFor(segment, parsed.coerceIn(0, maxValueFor(segment)))
    }

    fun nextSegmentAfterFilled(
        current: DurationSegment,
        currentDirection: DurationDirection
    ): DurationSegment? {
        return when (currentDirection) {
            DurationDirection.FORWARD -> when (current) {
                DurationSegment.HOURS -> DurationSegment.MINUTES
                DurationSegment.MINUTES -> DurationSegment.SECONDS
                DurationSegment.SECONDS -> null
            }

            DurationDirection.BACKWARD -> when (current) {
                DurationSegment.SECONDS -> DurationSegment.MINUTES
                DurationSegment.MINUTES -> DurationSegment.HOURS
                DurationSegment.HOURS -> null
            }
        }
    }

    fun displayedValueFor(segment: DurationSegment): String {
        val text = textFieldFor(segment).text
        return if (isEditing && activeSegment == segment && text.isNotBlank()) {
            text
        } else {
            when (segment) {
                DurationSegment.HOURS -> committedHours.toString().padStart(2, '0')
                DurationSegment.MINUTES -> committedMinutes.toString().padStart(2, '0')
                DurationSegment.SECONDS -> committedSeconds.toString().padStart(2, '0')
            }
        }
    }

    fun requestSegmentFocus(segment: DurationSegment) {
        pendingFocusTarget = segment
    }

    fun selectSegment(
        segment: DurationSegment,
        newDirection: DurationDirection,
        freshInput: Boolean
    ) {
        suppressBlurClose = true
        activeSegment = segment
        direction = newDirection

        if (freshInput) {
            resetFieldForFreshInput(segment)
        } else {
            putCursorToEnd(segment)
        }

        requestSegmentFocus(segment)
    }

    fun applyAndClose() {
        applyFieldIfNeeded(DurationSegment.HOURS)
        applyFieldIfNeeded(DurationSegment.MINUTES)
        applyFieldIfNeeded(DurationSegment.SECONDS)

        onApply(
            hmsToSeconds(
                DurationHms(
                    hours = committedHours,
                    minutes = committedMinutes,
                    seconds = committedSeconds
                )
            )
        )

        isEditing = false
        pendingFocusTarget = null
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun startEditing(initialSegment: DurationSegment) {
        onStartEditing()

        loadCommittedFromDuration()

        hourValue = TextFieldValue("")
        minuteValue = TextFieldValue("")
        secondValue = TextFieldValue("")

        isEditing = true
        startedInSession = editSession + 1
        suppressBlurClose = true

        val initialDirection = when (initialSegment) {
            DurationSegment.HOURS -> DurationDirection.FORWARD
            DurationSegment.MINUTES -> DurationDirection.FORWARD
            DurationSegment.SECONDS -> DurationDirection.BACKWARD
        }

        selectSegment(
            segment = initialSegment,
            newDirection = initialDirection,
            freshInput = true
        )
    }

    fun normalizeSegmentInput(segment: DurationSegment, digits: String): String {
        if (digits.isBlank()) return ""

        val rawTwoDigits = digits.take(2)
        val parsed = rawTwoDigits.toIntOrNull() ?: 0
        val capped = parsed.coerceIn(0, maxValueFor(segment))

        return when {
            parsed == capped -> rawTwoDigits
            else -> capped.toString().padStart(rawTwoDigits.length.coerceAtMost(2), '0')
        }
    }

    fun updateSegmentText(segment: DurationSegment, updated: TextFieldValue) {
        if (!isEditing || activeSegment != segment) return

        val rawDigits = updated.text.filter(Char::isDigit).take(2)
        val normalized = normalizeSegmentInput(segment, rawDigits)

        setTextFieldFor(
            segment,
            TextFieldValue(
                text = normalized,
                selection = TextRange(normalized.length)
            )
        )

        if (normalized.isNotBlank()) {
            setCommittedFor(segment, normalized.toIntOrNull() ?: 0)
        }

        if (normalized.length == 2) {
            val next = nextSegmentAfterFilled(segment, direction)
            if (next != null) {
                activeSegment = next
                suppressBlurClose = true
                resetFieldForFreshInput(next)
                requestSegmentFocus(next)
            } else {
                putCursorToEnd(segment)
            }
        }
    }

    LaunchedEffect(durationSeconds, isEditing) {
        if (!isEditing) {
            loadCommittedFromDuration()
        }
    }

    LaunchedEffect(editSession) {
        if (isEditing && startedInSession != editSession) {
            applyAndClose()
        }
    }

    LaunchedEffect(isEditing, pendingFocusTarget) {
        if (!isEditing) return@LaunchedEffect
        val target = pendingFocusTarget ?: return@LaunchedEffect

        when (target) {
            DurationSegment.HOURS -> hourFocusRequester.requestFocus()
            DurationSegment.MINUTES -> minuteFocusRequester.requestFocus()
            DurationSegment.SECONDS -> secondFocusRequester.requestFocus()
        }

        awaitFrame()
        putCursorToEnd(target)
        pendingFocusTarget = null
        keyboardController?.show()
    }

    LaunchedEffect(hourFocused, minuteFocused, secondFocused, isEditing, suppressBlurClose) {
        if (!isEditing) return@LaunchedEffect

        if (hourFocused || minuteFocused || secondFocused) {
            suppressBlurClose = false
            return@LaunchedEffect
        }

        if (suppressBlurClose) return@LaunchedEffect

        delay(120)

        if (
            isEditing &&
            !hourFocused &&
            !minuteFocused &&
            !secondFocused &&
            !suppressBlurClose
        ) {
            applyAndClose()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DurationSegmentField(
                    textFieldValue = hourValue,
                    displayValue = displayedValueFor(DurationSegment.HOURS),
                    placeholder = committedHours.toString().padStart(2, '0'),
                    selected = isEditing && activeSegment == DurationSegment.HOURS,
                    enabled = isEditing,
                    focusRequester = hourFocusRequester,
                    onClick = {
                        if (isEditing) {
                            selectSegment(
                                segment = DurationSegment.HOURS,
                                newDirection = direction,
                                freshInput = true
                            )
                        } else {
                            startEditing(DurationSegment.HOURS)
                        }
                    },
                    onValueChange = { updateSegmentText(DurationSegment.HOURS, it) },
                    onFocusChanged = {
                        hourFocused = it
                        if (it && isEditing) {
                            activeSegment = DurationSegment.HOURS
                            resetFieldForFreshInput(DurationSegment.HOURS)
                            putCursorToEnd(DurationSegment.HOURS)
                        }
                    }
                )

                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 28.sp
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                DurationSegmentField(
                    textFieldValue = minuteValue,
                    displayValue = displayedValueFor(DurationSegment.MINUTES),
                    placeholder = committedMinutes.toString().padStart(2, '0'),
                    selected = isEditing && activeSegment == DurationSegment.MINUTES,
                    enabled = isEditing,
                    focusRequester = minuteFocusRequester,
                    onClick = {
                        if (isEditing) {
                            selectSegment(
                                segment = DurationSegment.MINUTES,
                                newDirection = direction,
                                freshInput = true
                            )
                        } else {
                            startEditing(DurationSegment.MINUTES)
                        }
                    },
                    onValueChange = { updateSegmentText(DurationSegment.MINUTES, it) },
                    onFocusChanged = {
                        minuteFocused = it
                        if (it && isEditing) {
                            activeSegment = DurationSegment.MINUTES
                            resetFieldForFreshInput(DurationSegment.MINUTES)
                            putCursorToEnd(DurationSegment.MINUTES)
                        }
                    }
                )

                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                        fontSize = 28.sp
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                DurationSegmentField(
                    textFieldValue = secondValue,
                    displayValue = displayedValueFor(DurationSegment.SECONDS),
                    placeholder = committedSeconds.toString().padStart(2, '0'),
                    selected = isEditing && activeSegment == DurationSegment.SECONDS,
                    enabled = isEditing,
                    focusRequester = secondFocusRequester,
                    onClick = {
                        if (isEditing) {
                            selectSegment(
                                segment = DurationSegment.SECONDS,
                                newDirection = direction,
                                freshInput = true
                            )
                        } else {
                            startEditing(DurationSegment.SECONDS)
                        }
                    },
                    onValueChange = { updateSegmentText(DurationSegment.SECONDS, it) },
                    onFocusChanged = {
                        secondFocused = it
                        if (it && isEditing) {
                            activeSegment = DurationSegment.SECONDS
                            resetFieldForFreshInput(DurationSegment.SECONDS)
                            putCursorToEnd(DurationSegment.SECONDS)
                        }
                    }
                )
            }

            IconButton(
                onClick = {
                    if (isEditing) {
                        applyAndClose()
                    } else {
                        startEditing(DurationSegment.SECONDS)
                    }
                }
            ) {
                Icon(
                    imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                    contentDescription = if (isEditing) "Save duration" else "Edit duration"
                )
            }
        }
    }
}

@Composable
private fun DurationSegmentField(
    textFieldValue: TextFieldValue,
    displayValue: String,
    placeholder: String,
    selected: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onFocusChanged: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceVariant
                else Color.Transparent
            )
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = onValueChange,
            modifier = Modifier
                .width(34.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChanged(it.isFocused) },
            enabled = enabled,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium,
                fontSize = 28.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            decorationBox = { innerTextField ->
                when {
                    !enabled -> {
                        Text(
                            text = displayValue,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Medium,
                                fontSize = 28.sp,
                                textAlign = TextAlign.End
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(34.dp)
                        )
                    }

                    textFieldValue.text.isBlank() -> {
                        Box(
                            modifier = Modifier.width(34.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 28.sp,
                                    textAlign = TextAlign.End
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(34.dp)
                            )
                            innerTextField()
                        }
                    }

                    else -> {
                        innerTextField()
                    }
                }
            }
        )
    }
}

@Composable
private fun PickerInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onEditClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        CallInfoIcon(
            icon = icon,
            contentDescription = label
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (onEditClick != null) {
            IconButton(onClick = onEditClick) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit $label"
                )
            }
        }
    }
}

@Composable
private fun BillableSection(
    billable: Boolean,
    onBillableChanged: (Boolean) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = "Billable",
                    fontWeight = FontWeight.SemiBold
                )
            },
            supportingContent = {
                Text("Export this time entry as billable work.")
            },
            trailingContent = {
                Switch(
                    checked = billable,
                    onCheckedChange = onBillableChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.surface,
                        checkedTrackColor = MaterialTheme.colorScheme.onSurface,
                        checkedBorderColor = MaterialTheme.colorScheme.onSurface,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        )
    }
}

@Composable
private fun SaveSection(
    isSaving: Boolean,
    isGroupEdit: Boolean,
    onSaveClick: () -> Unit,
    colors: ButtonColors
) {
    Button(
        onClick = onSaveClick,
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
        colors = colors,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current
            )
        } else {
            Text(
                text = if (isGroupEdit) "Save group changes" else "Save changes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CallInfoIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeTimePickerDialog(
    title: String,
    initialInstant: Instant,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val zoneId = ZoneId.systemDefault()
    val localTime = remember(initialInstant) {
        initialInstant.atZone(zoneId).toLocalTime()
    }

    val pickerColorScheme = MaterialTheme.colorScheme.copy(
        primary = MaterialTheme.colorScheme.onSurface,
        onPrimary = MaterialTheme.colorScheme.surface,
        secondary = MaterialTheme.colorScheme.onSurfaceVariant,
        tertiary = MaterialTheme.colorScheme.onSurfaceVariant
    )

    val state = rememberTimePickerState(
        initialHour = localTime.hour,
        initialMinute = localTime.minute,
        is24Hour = true
    )

    MaterialTheme(colorScheme = pickerColorScheme) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = {
                TimeInput(
                    state = state,
                    colors = TimePickerDefaults.colors()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfirm(state.hour, state.minute)
                    },
                    colors = TextButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    colors = TextButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeDatePickerDialog(
    title: String,
    initialInstant: Instant,
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int, dayOfMonth: Int) -> Unit
) {
    val zoneId = ZoneId.systemDefault()
    val localDate = remember(initialInstant) {
        initialInstant.atZone(zoneId).toLocalDate()
    }

    val pickerColorScheme = MaterialTheme.colorScheme.copy(
        primary = MaterialTheme.colorScheme.onSurface,
        onPrimary = MaterialTheme.colorScheme.surface,
        secondary = MaterialTheme.colorScheme.onSurfaceVariant,
        tertiary = MaterialTheme.colorScheme.onSurfaceVariant
    )

    val initialMillis = remember(localDate) {
        localDate
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis
    )

    MaterialTheme(colorScheme = pickerColorScheme) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = state.selectedDateMillis ?: initialMillis
                        val selectedDate = Instant.ofEpochMilli(selectedMillis)
                            .atZone(zoneId)
                            .toLocalDate()

                        onConfirm(
                            selectedDate.year,
                            selectedDate.monthValue,
                            selectedDate.dayOfMonth
                        )
                    },
                    colors = TextButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    colors = TextButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Cancel")
                }
            }
        ) {
            Column(
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )

                DatePicker(
                    state = state,
                    showModeToggle = false,
                    colors = DatePickerDefaults.colors()
                )
            }
        }
    }
}

@Composable
private fun ErrorState(
    title: String,
    description: String,
    onRetryClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(onClick = onRetryClick) {
                Text("Retry")
            }
        }
    }
}

private fun calculateDurationSeconds(
    startTime: String,
    endTime: String
): Long {
    val start = parseInstant(startTime) ?: return 0L
    val end = parseInstant(endTime) ?: return 0L
    return Duration.between(start, end).seconds.coerceAtLeast(0L)
}

private fun calculateEndTimeFromDuration(
    startTime: String,
    durationSeconds: Long
): String? {
    val start = parseInstant(startTime) ?: return null
    return start.plusSeconds(durationSeconds.coerceAtLeast(0L)).toString()
}

private fun updateInstantLocalTime(
    original: String,
    hour: Int,
    minute: Int
): String? {
    val instant = parseInstant(original) ?: return null
    val zoneId = ZoneId.systemDefault()

    return instant.atZone(zoneId)
        .withHour(hour)
        .withMinute(minute)
        .withSecond(0)
        .withNano(0)
        .toInstant()
        .toString()
}

private fun updateInstantLocalDate(
    original: String,
    year: Int,
    month: Int,
    dayOfMonth: Int
): String? {
    val instant = parseInstant(original) ?: return null
    val zoneId = ZoneId.systemDefault()
    val zoned = instant.atZone(zoneId)
    val updatedDate = LocalDate.of(year, month, dayOfMonth)

    return ZonedDateTime.of(
        updatedDate,
        LocalTime.of(zoned.hour, zoned.minute, zoned.second),
        zoneId
    ).withNano(0).toInstant().toString()
}

private fun formatClockLabel(value: String): String {
    val zoneId = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    return parseInstant(value)?.atZone(zoneId)?.format(formatter) ?: "—"
}

private fun formatDurationHms(totalSeconds: Long): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0L)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

private fun formatDateLabel(startTime: String): String {
    val zoneId = ZoneId.systemDefault()
    val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault())
    return parseInstant(startTime)?.atZone(zoneId)?.format(formatter) ?: "Unknown date"
}

private fun parseInstant(value: String): Instant? {
    return runCatching { Instant.parse(value) }.getOrNull()
}

private fun secondsToHms(totalSeconds: Long): DurationHms {
    val safe = totalSeconds.coerceAtLeast(0L)
    return DurationHms(
        hours = (safe / 3600).toInt().coerceAtMost(99),
        minutes = ((safe % 3600) / 60).toInt(),
        seconds = (safe % 60).toInt()
    )
}

private fun hmsToSeconds(value: DurationHms): Long {
    val hours = value.hours.coerceIn(0, 99)
    val minutes = value.minutes.coerceIn(0, 59)
    val seconds = value.seconds.coerceIn(0, 59)
    return hours * 3600L + minutes * 60L + seconds
}