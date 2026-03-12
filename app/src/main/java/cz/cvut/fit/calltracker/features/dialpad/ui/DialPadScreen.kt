package cz.cvut.fit.calltracker.features.dialpad.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.features.contacts.domain.model.ContactItem

private const val KEY_SIZE = 72
private val NumberAreaHeight = 80.dp
private val SuggestionsHeight = 112.dp

@Composable
fun DialPadScreen(
    contentPadding: PaddingValues,
    number: String,
    suggestions: List<ContactItem>,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCallClicked: () -> Unit,
    onSuggestionClick: (ContactItem) -> Unit,
    onSuggestionCallClick: (ContactItem) -> Unit
) {
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .navigationBarsPadding()
            .padding(horizontal = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            NumberDisplay(number = number)

            Spacer(modifier = Modifier.height(12.dp))

            SuggestionSection(
                suggestions = suggestions,
                onSuggestionClick = onSuggestionClick,
                onSuggestionCallClick = onSuggestionCallClick
            )

            Spacer(modifier = Modifier.height(20.dp))

            DialPadKeyRow(
                keys = listOf(
                    DialKey("1", ""),
                    DialKey("2", "ABC"),
                    DialKey("3", "DEF")
                )
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDigit(it)
            }

            Spacer(modifier = Modifier.height(10.dp))

            DialPadKeyRow(
                keys = listOf(
                    DialKey("4", "GHI"),
                    DialKey("5", "JKL"),
                    DialKey("6", "MNO")
                )
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDigit(it)
            }

            Spacer(modifier = Modifier.height(10.dp))

            DialPadKeyRow(
                keys = listOf(
                    DialKey("7", "PQRS"),
                    DialKey("8", "TUV"),
                    DialKey("9", "WXYZ")
                )
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDigit(it)
            }

            Spacer(modifier = Modifier.height(10.dp))

            DialPadKeyRow(
                keys = listOf(
                    DialKey("*", ""),
                    DialKey("0", "+"),
                    DialKey("#", "")
                )
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDigit(it)
            }

            Spacer(modifier = Modifier.height(14.dp))

            BottomActions(
                hasNumber = number.isNotBlank(),
                onCallClicked = onCallClicked,
                onBackspace = onBackspace,
                onClear = onClear
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private data class DialKey(
    val value: String,
    val letters: String
)

@Composable
private fun NumberDisplay(
    number: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(NumberAreaHeight),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.ifBlank { " " },
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SuggestionSection(
    suggestions: List<ContactItem>,
    onSuggestionClick: (ContactItem) -> Unit,
    onSuggestionCallClick: (ContactItem) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(SuggestionsHeight)
            .alpha(if (suggestions.isEmpty()) 0f else 1f)
    ) {
        if (suggestions.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = suggestions,
                    key = { "${it.lookupKey}-${it.phoneNumber}" }
                ) { contact ->
                    SuggestionRow(
                        contact = contact,
                        onClick = { onSuggestionClick(contact) },
                        onCallClick = { onSuggestionCallClick(contact) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    contact: ContactItem,
    onClick: () -> Unit,
    onCallClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onCallClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.size(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = contact.phoneNumber,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onCallClick) {
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = "Call suggestion",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DialPadKeyRow(
    keys: List<DialKey>,
    onDigit: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        keys.forEach { key ->
            DialPadKeyButton(
                value = key.value,
                letters = key.letters,
                onClick = { onDigit(key.value) }
            )
        }
    }
}

@Composable
private fun DialPadKeyButton(
    value: String,
    letters: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.size(KEY_SIZE.dp),
        onClick = onClick,
        shape = CircleShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold
                )

                if (letters.isNotBlank()) {
                    Text(
                        text = letters,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomActions(
    hasNumber: Boolean,
    onCallClicked: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .size(KEY_SIZE.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            onClick = onCallClicked
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Call"
                )
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(KEY_SIZE.dp)
                .alpha(if (hasNumber) 1f else 0f)
                .combinedClickable(
                    onClick = onBackspace,
                    onLongClick = onClear
                ),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Box(
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Backspace,
                    contentDescription = "Delete"
                )
            }
        }
    }
}