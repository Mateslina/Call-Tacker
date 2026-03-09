package cz.cvut.fit.calltracker.features.dialpad.ui

import android.app.Activity
import android.app.role.RoleManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun DialPadScreen(
    contentPadding: PaddingValues,
    number: String,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCallClicked: () -> Unit
) {
    val context = LocalContext.current

    // Launcher to handle the result of the Role Manager dialog
    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Optional: Handle success (e.g., show a Toast or update UI state)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(text = number.ifBlank { "Enter number" })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBackspace) { Text("⌫") }
            Button(onClick = onClear) { Text("Clear") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("1") }) { Text("1") }
            Button(onClick = { onDigit("2") }) { Text("2") }
            Button(onClick = { onDigit("3") }) { Text("3") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("4") }) { Text("4") }
            Button(onClick = { onDigit("5") }) { Text("5") }
            Button(onClick = { onDigit("6") }) { Text("6") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("7") }) { Text("7") }
            Button(onClick = { onDigit("8") }) { Text("8") }
            Button(onClick = { onDigit("9") }) { Text("9") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDigit("*") }) { Text("*") }
            Button(onClick = { onDigit("0") }) { Text("0") }
            Button(onClick = { onDigit("#") }) { Text("#") }
        }

        Button(
            enabled = number.isNotBlank(),
            onClick = onCallClicked
        ) {
            Text("Call")
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = context.getSystemService(RoleManager::class.java)
                    if (roleManager != null &&
                        roleManager.isRoleAvailable(RoleManager.ROLE_DIALER) &&
                        !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
                    ) {
                        // Create the intent and launch it via the launcher
                        val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                        roleLauncher.launch(intent)
                    }
                }
            }
        ) {
            Text("Set as default dialer")
        }
    }
}