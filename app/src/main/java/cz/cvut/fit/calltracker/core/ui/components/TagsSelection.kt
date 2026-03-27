package cz.cvut.fit.calltracker.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag

@Composable
fun TagsSection(
    selectedTagIds: Set<String>,
    tags: List<TimesmithTag>,
    onTagToggled: (String) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredTags = remember(tags, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            tags
        } else {
            tags.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
    }

    val selectedNames = remember(tags, selectedTagIds) {
        tags.filter { it.id in selectedTagIds }.joinToString(", ") { it.name }
    }

    val selectedTags = remember(tags, selectedTagIds) {
        tags.filter { it.id in selectedTagIds }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(title = "Tags")

        OutlinedSelectorField(
            icon = null,
            value = if (selectedNames.isBlank()) "No tags" else selectedNames,
            hasSelection = selectedTagIds.isNotEmpty(),
            leadingDotColor = null,
            showEmptyCircle = selectedTagIds.isEmpty(),
            expanded = expanded,
            onClick = { expanded = !expanded }
        )

        AnimatedVisibility(visible = expanded) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        placeholder = {
                            Text("Search tags")
                        },
                        colors = selectorFieldColors()
                    )

                    filteredTags.forEachIndexed { index, tag ->
                        val isLast = index == filteredTags.lastIndex
                        SelectableItemRow(
                            title = tag.name,
                            subtitle = null,
                            selected = tag.id in selectedTagIds,
                            onClick = { onTagToggled(tag.id) },
                            leadingDotColor = tag.color?.let { parseApiColor(it) },
                            showEmptyCircle = false,
                            isTop = index == 0,
                            isBottom = isLast
                        )
                    }
                }
            }
        }

        if (selectedTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                selectedTags.forEach { tag ->
                    SelectedTagPill(
                        label = tag.name,
                        color = tag.color?.let { parseApiColor(it) },
                        onClick = { onTagToggled(tag.id) }
                    )
                }
            }
        }
    }
}