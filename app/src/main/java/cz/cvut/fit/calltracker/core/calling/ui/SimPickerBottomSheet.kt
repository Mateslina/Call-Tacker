package cz.cvut.fit.calltracker.core.calling.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.calling.domain.model.CallAccountItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimPickerBottomSheet(
    options: List<CallAccountItem>,
    onDismiss: () -> Unit,
    onSelect: (CallAccountItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = "Choose SIM",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )

            Text(
                text = "Select which account should place this call.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            HorizontalDivider(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

            options.forEach { option ->
                ListItem(
                    modifier = Modifier.clickable { onSelect(option) },
                    headlineContent = {
                        Text(text = option.label)
                    },
                    supportingContent = {
                        option.address?.takeIf { it.isNotBlank() }?.let {
                            Text(text = it)
                        }
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.SimCard,
                            contentDescription = null
                        )
                    }
                )
            }
        }
    }
}