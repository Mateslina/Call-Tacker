package cz.cvut.fit.calltracker.features.recents.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.BlockedNumberContract
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import cz.cvut.fit.calltracker.core.calling.ui.SimPickerBottomSheet
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEffect
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsUiEvent
import cz.cvut.fit.calltracker.features.recents.presentation.RecentsViewModel

@Composable
fun RecentsRoute(
    contentPadding: PaddingValues,
    onOpenContactDetail: (String) -> Unit,
    viewModel: RecentsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    val readCallLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.ReadCallLogPermissionResult(granted))
    }

    val readContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.ReadContactsPermissionResult(granted))
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.CallPermissionResult(granted))
    }

    val writeCallLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onEvent(RecentsUiEvent.WriteCallLogPermissionResult(granted))
    }

    LaunchedEffect(Unit) {
        viewModel.onEvent(RecentsUiEvent.ScreenOpened)
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RecentsUiEffect.RequestPermission -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        effect.permission
                    ) == PackageManager.PERMISSION_GRANTED

                    if (granted) {
                        when (effect.permission) {
                            Manifest.permission.READ_CALL_LOG ->
                                viewModel.onEvent(RecentsUiEvent.ReadCallLogPermissionResult(true))

                            Manifest.permission.READ_CONTACTS ->
                                viewModel.onEvent(RecentsUiEvent.ReadContactsPermissionResult(true))

                            Manifest.permission.CALL_PHONE ->
                                viewModel.onEvent(RecentsUiEvent.CallPermissionResult(true))

                            Manifest.permission.WRITE_CALL_LOG ->
                                viewModel.onEvent(RecentsUiEvent.WriteCallLogPermissionResult(true))
                        }
                    } else {
                        when (effect.permission) {
                            Manifest.permission.READ_CALL_LOG ->
                                readCallLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)

                            Manifest.permission.READ_CONTACTS ->
                                readContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)

                            Manifest.permission.CALL_PHONE ->
                                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)

                            Manifest.permission.WRITE_CALL_LOG ->
                                writeCallLogPermissionLauncher.launch(Manifest.permission.WRITE_CALL_LOG)
                        }
                    }
                }

                is RecentsUiEffect.OpenContactDetail -> {
                    onOpenContactDetail(effect.lookupKey)
                }
            }
        }
    }

    RecentsScreen(
        contentPadding = contentPadding,
        state = state,
        onCallClick = { viewModel.onEvent(RecentsUiEvent.CallClicked(it)) },
        onFilterSelected = { viewModel.onEvent(RecentsUiEvent.FilterSelected(it)) },
        onOpenContactDetail = { entry ->
            viewModel.onEvent(RecentsUiEvent.OpenContactDetailRequested(entry.number))
        },
        onCreateContact = { number ->
            openCreateContact(context, number)
        },
        onAddToExistingContact = { number ->
            openAddToExistingContact(context, number)
        },
        onCopyNumber = { number ->
            copyNumber(context, number)
        },
        onSendSms = { number ->
            openSms(context, number)
        },
        onBlockNumber = { number ->
            blockNumber(context, number)
        },
        onDeleteRecentGroup = { entries ->
            viewModel.onEvent(
                RecentsUiEvent.DeleteRecentGroupRequested(
                    callLogIds = entries.map { it.id }
                )
            )
        },
        onLoadMoreClick = {
            viewModel.onEvent(RecentsUiEvent.LoadMoreClicked)
        },
        onMessageShown = { viewModel.onEvent(RecentsUiEvent.MessageShown) }
    )

    if (state.showSimPicker) {
        SimPickerBottomSheet(
            options = state.simOptions,
            onDismiss = {
                viewModel.onEvent(RecentsUiEvent.SimPickerDismissed)
            },
            onSelect = { account ->
                viewModel.onEvent(RecentsUiEvent.SimSelected(account))
            }
        )
    }
}

private fun openCreateContact(context: Context, number: String) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.PHONE, number)
    }
    context.startActivity(intent)
}

private fun openAddToExistingContact(context: Context, number: String) {
    val intent = Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
        type = ContactsContract.Contacts.CONTENT_ITEM_TYPE
        putExtra(ContactsContract.Intents.Insert.PHONE, number)
    }
    context.startActivity(intent)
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

private fun blockNumber(context: Context, number: String) {
    if (number.isBlank()) {
        Toast.makeText(context, "Phone number not available", Toast.LENGTH_SHORT).show()
        return
    }

    if (!BlockedNumberContract.canCurrentUserBlockNumbers(context)) {
        Toast.makeText(context, "Blocking numbers is not available", Toast.LENGTH_SHORT).show()
        return
    }

    runCatching {
        val values = ContentValues().apply {
            put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number)
        }

        context.contentResolver.insert(
            BlockedNumberContract.BlockedNumbers.CONTENT_URI,
            values
        )
    }.onSuccess {
        Toast.makeText(context, "Number blocked", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Failed to block number", Toast.LENGTH_SHORT).show()
    }
}