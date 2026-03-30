package cz.cvut.fit.calltracker.core.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithTag

private val TimesmithExpandedSectionMaxHeight = 320.dp

@Composable
fun TimesmithSectionTitle(
    title: String,
    onRefreshClick: (() -> Unit)? = null,
    isRefreshing: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        if (onRefreshClick != null) {
            IconButton(
                onClick = onRefreshClick,
                enabled = !isRefreshing
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh projects and tags"
                    )
                }
            }
        }
    }
}

@Composable
fun TimesmithProjectSelectionSection(
    selectedProjectId: String?,
    projects: List<TimesmithProject>,
    onProjectSelected: (String?) -> Unit,
    title: String = "Project",
    noProjectLabel: String = "No project",
    searchPlaceholder: String = "Search projects",
    emptyMessage: String = "No matching projects.",
    onRefreshClick: (() -> Unit)? = null,
    isRefreshing: Boolean = false
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredProjects = remember(projects, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            projects
        } else {
            projects.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
    }

    val selectedProject = projects.firstOrNull { it.id == selectedProjectId }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TimesmithSectionTitle(
            title = title,
            onRefreshClick = onRefreshClick,
            isRefreshing = isRefreshing
        )

        TimesmithOutlinedSelectorField(
            icon = Icons.Default.BusinessCenter,
            value = selectedProject?.name ?: noProjectLabel,
            hasSelection = selectedProject != null,
            leadingDotColor = selectedProject?.color?.let(::parseApiColor),
            showEmptyCircle = selectedProject == null,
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text(searchPlaceholder) },
                        colors = timesmithSelectionFieldColors()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = TimesmithExpandedSectionMaxHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimesmithProjectListRow(
                            name = noProjectLabel,
                            description = null,
                            color = null,
                            selected = selectedProjectId == null,
                            showEmptyCircle = true,
                            onClick = {
                                onProjectSelected(null)
                                expanded = false
                                searchQuery = ""
                            }
                        )

                        if (filteredProjects.isEmpty()) {
                            Text(
                                text = emptyMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            filteredProjects.forEach { project ->
                                TimesmithProjectListRow(
                                    name = project.name,
                                    description = project.description,
                                    color = project.color?.let(::parseApiColor),
                                    selected = project.id == selectedProjectId,
                                    showEmptyCircle = false,
                                    onClick = {
                                        onProjectSelected(project.id)
                                        expanded = false
                                        searchQuery = ""
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimesmithTagSelectionSection(
    selectedTagIds: Set<String>,
    tags: List<TimesmithTag>,
    onTagToggled: (String) -> Unit,
    title: String = "Tags",
    searchPlaceholder: String = "Search tags",
    emptyMessage: String = "No matching tags.",
    requiredTagId: String? = null,
    requiredTagName: String? = null,
    requiredTagHelpText: String? = null
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showRequiredTagInfo by rememberSaveable { mutableStateOf(false) }

    val requiredTag = tags.firstOrNull { it.id == requiredTagId }
    val selectedOptionalTags = tags.filter { it.id in selectedTagIds && it.id != requiredTagId }

    val filteredTags = remember(tags, selectedTagIds, requiredTagId, searchQuery) {
        val trimmed = searchQuery.trim()
        tags.filter { tag ->
            tag.id != requiredTagId &&
                    tag.id !in selectedTagIds &&
                    (trimmed.isBlank() || tag.name.contains(trimmed, ignoreCase = true))
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TimesmithSectionTitle(title = title)

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!requiredTagId.isNullOrBlank() && !requiredTagName.isNullOrBlank()) {
                TimesmithRequiredTagChip(
                    tag = requiredTag ?: TimesmithTag(
                        id = requiredTagId,
                        name = requiredTagName,
                        color = null
                    ),
                    onInfoClick = {
                        if (!requiredTagHelpText.isNullOrBlank()) {
                            showRequiredTagInfo = !showRequiredTagInfo
                        }
                    }
                )
            }

            selectedOptionalTags.forEach { tag ->
                TimesmithSelectedTagChip(
                    tag = tag,
                    onRemoveClick = { onTagToggled(tag.id) }
                )
            }

            TimesmithAddTagChip(
                expanded = expanded,
                onClick = { expanded = !expanded }
            )
        }

        if (!requiredTagHelpText.isNullOrBlank()) {
            AnimatedVisibility(visible = showRequiredTagInfo) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = requiredTagHelpText,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text(searchPlaceholder) },
                        colors = timesmithSelectionFieldColors()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = TimesmithExpandedSectionMaxHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filteredTags.isEmpty()) {
                            Text(
                                text = emptyMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            filteredTags.forEach { tag ->
                                TimesmithTagListRow(
                                    tag = tag,
                                    selected = false,
                                    onClick = {
                                        onTagToggled(tag.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimesmithOutlinedSelectorField(
    icon: ImageVector,
    value: String,
    hasSelection: Boolean,
    leadingDotColor: Color?,
    showEmptyCircle: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val valueColor = if (hasSelection) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.width(10.dp))

        if (showEmptyCircle) {
            TimesmithEmptyDot()
        } else {
            TimesmithColorDot(color = leadingDotColor)
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = value,
            modifier = Modifier.weight(1f),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.width(12.dp))

        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TimesmithProjectListRow(
    name: String,
    description: String?,
    color: Color?,
    selected: Boolean,
    showEmptyCircle: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showEmptyCircle) {
            TimesmithEmptyDot()
        } else {
            TimesmithColorDot(color = color)
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            description
                ?.takeIf { it.isNotBlank() }
                ?.let { value ->
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
        }

        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null
            )
        }
    }
}

@Composable
fun TimesmithRequiredTagChip(
    tag: TimesmithTag,
    onInfoClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .clip(chipShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = chipShape
            )
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimesmithColorDot(color = tag.color?.let(::parseApiColor))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tag.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onInfoClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "?",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TimesmithSelectedTagChip(
    tag: TimesmithTag,
    onRemoveClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .clip(chipShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = chipShape
            )
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimesmithColorDot(color = tag.color?.let(::parseApiColor))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tag.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(2.dp))
        IconButton(
            onClick = onRemoveClick,
            modifier = Modifier.size(22.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove tag",
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun TimesmithAddTagChip(
    expanded: Boolean,
    onClick: () -> Unit
) {
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .clip(chipShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = chipShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (expanded) Icons.Default.Close else Icons.Default.Add,
            contentDescription = if (expanded) "Close tag selection" else "Open tag selection",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun TimesmithTagListRow(
    tag: TimesmithTag,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimesmithColorDot(color = tag.color?.let(::parseApiColor))
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = tag.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )

        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null
            )
        }
    }
}

@Composable
fun TimesmithColorDot(
    color: Color?
) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color ?: MaterialTheme.colorScheme.outline)
    )
}

@Composable
fun TimesmithEmptyDot() {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .border(
                width = 1.4.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
    )
}

@Composable
fun timesmithSelectionFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.onSurface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

fun parseApiColor(raw: String?): Color? {
    val value = raw
        ?.trim()
        ?.removePrefix("#")
        ?.takeIf { it.length == 6 || it.length == 8 }
        ?: return null

    return runCatching {
        Color(AndroidColor.parseColor("#$value"))
    }.getOrNull()
}