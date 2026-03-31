package cz.cvut.fit.calltracker.features.recents.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.cvut.fit.calltracker.core.access.AppAccessViewModel
import cz.cvut.fit.calltracker.core.access.AppPermission
import cz.cvut.fit.calltracker.core.access.ui.rememberAppPermissionRequester
import cz.cvut.fit.calltracker.core.di.TimesmithEntryPoint
import cz.cvut.fit.calltracker.core.permissions.openAppSettings
import cz.cvut.fit.calltracker.core.permissions.ui.PermissionGate
import cz.cvut.fit.calltracker.features.recents.domain.model.CallLogEntry
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEffect
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEvent
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsViewModel
import dagger.hilt.android.EntryPointAccessors

@Composable
fun RecentsRoute(
    contentPadding: PaddingValues,
    onOpenContactDetail: (String) -> Unit,
    onOpenTimesmithExport: (List<CallLogEntry>) -> Unit,
    onOpenTimeEntryDetail: (String) -> Unit,
    onOpenTimeEntryGroupDetail: (
        primaryEntryId: String,
        entryIds: List<String>,
        groupTitle: String,
        groupDurationSeconds: Long
    ) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: RecentsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessViewModel: AppAccessViewModel = hiltViewModel()

    val timesmithEntryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        TimesmithEntryPoint::class.java
    )

    val timesmithRepository = timesmithEntryPoint.timesmithRepository()
    val exportedCallsStore = timesmithEntryPoint.exportedCallsStore()

    var isTimesmithLoggedIn by androidx.compose.runtime.remember {
        mutableStateOf(timesmithRepository.isLoggedIn())
    }

    val latestIsTimesmithLoggedIn by rememberUpdatedState(isTimesmithLoggedIn)

    val requester = rememberAppPermissionRequester { permission, granted ->
        when (permission) {
            AppPermission.ReadCallLog -> {
                viewModel.onEvent(RecentsUiEvent.ReadCallLogPermissionResult(granted))
            }

            AppPermission.ReadContacts -> {
                viewModel.onEvent(RecentsUiEvent.ReadContactsPermissionResult(granted))
            }

            AppPermission.ReadPhoneState,
            AppPermission.PostNotifications -> Unit
        }

        accessViewModel.refresh()
    }

    DisposableEffect(lifecycleOwner, timesmithRepository) {
        var skipInitialResume = true

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isTimesmithLoggedIn = timesmithRepository.isLoggedIn()

                if (skipInitialResume) {
                    skipInitialResume = false
                } else {
                    viewModel.onEvent(RecentsUiEvent.ScreenOpened)
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        isTimesmithLoggedIn = timesmithRepository.isLoggedIn()
        viewModel.onEvent(RecentsUiEvent.TimesmithLoginStateChanged(isTimesmithLoggedIn))
        viewModel.onEvent(RecentsUiEvent.ScreenOpened)
    }

    LaunchedEffect(latestIsTimesmithLoggedIn) {
        viewModel.onEvent(
            RecentsUiEvent.TimesmithLoginStateChanged(latestIsTimesmithLoggedIn)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RecentsUiEffect.RequestPermission -> {
                    requester.request(effect.permission)
                }

                is RecentsUiEffect.OpenContactDetail -> {
                    onOpenContactDetail(effect.lookupKey)
                }

                is RecentsUiEffect.OpenTimesmithExport -> {
                    onOpenTimesmithExport(effect.entries)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !state.hasReadCallLogPermission -> {
                PermissionGate(
                    title = "Call history access required",
                    description = "Allow access to show recent calls.",
                    onRequest = {
                        requester.request(AppPermission.ReadCallLog)
                    },
                    onOpenSettings = {
                        openAppSettings(context)
                    }
                )
            }

            else -> {
                RecentsScreen(
                    contentPadding = contentPadding,
                    state = state,
                    isTimesmithLoggedIn = isTimesmithLoggedIn,
                    exportedCallsStore = exportedCallsStore,
                    onOpenSettings = onOpenSettings,
                    onSearchQueryChanged = {
                        viewModel.onEvent(RecentsUiEvent.SearchQueryChanged(it))
                    },
                    onDirectionFilterSelected = {
                        viewModel.onEvent(RecentsUiEvent.DirectionFilterSelected(it))
                    },
                    onExportFilterSelected = {
                        viewModel.onEvent(RecentsUiEvent.ExportFilterSelected(it))
                    },
                    onCopyNumber = { number ->
                        copyNumber(context, number)
                    },
                    onSendSms = { number ->
                        openSms(context, number)
                    },
                    onExportToTimesmith = { entries ->
                        viewModel.onEvent(RecentsUiEvent.ExportToTimesmithRequested(entries))
                    },
                    onOpenTimeEntryDetail = onOpenTimeEntryDetail,
                    onOpenTimeEntryGroupDetail = onOpenTimeEntryGroupDetail,
                    onPullToRefresh = {
                        viewModel.onEvent(RecentsUiEvent.PullToRefreshRequested)
                    },
                    onReachedListEnd = {
                        viewModel.onEvent(RecentsUiEvent.ReachedListEnd)
                    },
                    onMessageShown = { viewModel.onEvent(RecentsUiEvent.MessageShown) }
                )
            }
        }
    }
}

private fun openSms(context: Context, number: String) {
    val intent = Intent(
        Intent.ACTION_SENDTO,
        Uri.parse("smsto:${Uri.encode(number)}")
    )
    context.startActivity(intent)
}

private fun copyNumber(context: Context, number: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText("phone_number", number))
    Toast.makeText(context, "Number copied", Toast.LENGTH_SHORT).show()
}