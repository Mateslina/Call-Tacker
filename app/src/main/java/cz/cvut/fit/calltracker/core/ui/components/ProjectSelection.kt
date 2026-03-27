package cz.cvut.fit.calltracker.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BusinessCenter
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import cz.cvut.fit.calltracker.core.timesmith.model.TimesmithProject

@Composable
fun ProjectSection(
    selectedProjectId: String?,
    projects: List<TimesmithProject>,
    onProjectSelected: (String?) -> Unit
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
        SectionTitle(title = "Project")

        OutlinedSelectorField(
            icon = Icons.Default.BusinessCenter,
            value = selectedProject?.name ?: "No project",
            hasSelection = selectedProject != null,
            leadingDotColor = selectedProject?.color?.let { parseApiColor(it) },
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        placeholder = {
                            Text("Search projects")
                        },
                        colors = selectorFieldColors()
                    )

                    SelectableItemRow(
                        title = "No project",
                        subtitle = "Use no project for this entry",
                        selected = selectedProject == null,
                        onClick = {
                            onProjectSelected(null)
                            expanded = false
                            searchQuery = ""
                        },
                        leadingDotColor = null,
                        showEmptyCircle = true,
                        isTop = true,
                        isBottom = filteredProjects.isEmpty()
                    )

                    filteredProjects.forEachIndexed { index, project ->
                        val isLast = index == filteredProjects.lastIndex
                        SelectableItemRow(
                            title = project.name,
                            subtitle = null,
                            selected = selectedProjectId == project.id,
                            onClick = {
                                onProjectSelected(project.id)
                                expanded = false
                                searchQuery = ""
                            },
                            leadingDotColor = project.color?.let { parseApiColor(it) },
                            showEmptyCircle = false,
                            isTop = false,
                            isBottom = isLast
                        )
                    }
                }
            }
        }
    }
}