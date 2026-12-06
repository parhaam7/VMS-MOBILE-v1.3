package com.example.ui.playback

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CameraTreeNode
import com.example.data.PlaybackCatalog
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.PlaybackUiState

private enum class SourceTab { LAYOUTS, CAMERAS }

@Composable
fun PlaybackSourcesSheet(
    visible: Boolean,
    isLandscape: Boolean,
    state: PlaybackUiState,
    onDismiss: () -> Unit,
    onSelectLayoutPreset: (Int) -> Unit,
    onToggleTreeCamera: (CameraTreeNode.CameraLeaf) -> Unit,
    onToggleDir: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSetTime: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SourceTab.LAYOUTS) }

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.54f))
                .clickable(onClick = onDismiss)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = if (isLandscape) slideInHorizontally { it } else slideInVertically { it },
            exit = if (isLandscape) slideOutHorizontally { it } else slideOutVertically { it },
            modifier = Modifier.align(if (isLandscape) Alignment.CenterEnd else Alignment.BottomCenter)
        ) {
            Surface(
                modifier = if (isLandscape) {
                    Modifier.fillMaxHeight().width(370.dp).padding(10.dp)
                } else {
                    Modifier.fillMaxWidth().height(560.dp)
                },
                shape = if (isLandscape) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = VmsColors.BgGlassStrong,
                border = BorderStroke(0.75.dp, VmsColors.BorderRim),
                shadowElevation = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    if (!isLandscape) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Playback Sources", style = MaterialTheme.typography.titleLarge, color = VmsColors.InkPrimary)
                            Text("14 Layouts · ${PlaybackCatalog.TOTAL_TREE_CAMERAS} Tree Cameras", style = MaterialTheme.typography.bodySmall, color = VmsColors.InkSecondary)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close sources", tint = VmsColors.InkSecondary)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Segmented tab pill
                    Surface(
                        shape = CircleShape,
                        color = VmsColors.BgSubtle,
                        border = BorderStroke(0.5.dp, VmsColors.Hairline),
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                            SourceSegmentButton(
                                label = "Layouts (${PlaybackCatalog.LAYOUT_PRESETS.size})",
                                selected = activeTab == SourceTab.LAYOUTS,
                                onClick = { activeTab = SourceTab.LAYOUTS },
                                modifier = Modifier.weight(1f).testTag("pb_tab_layouts")
                            )
                            SourceSegmentButton(
                                label = "Camera Tree (${PlaybackCatalog.TOTAL_TREE_CAMERAS})",
                                selected = activeTab == SourceTab.CAMERAS,
                                onClick = { activeTab = SourceTab.CAMERAS },
                                modifier = Modifier.weight(1f).testTag("pb_tab_cameras")
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (activeTab == SourceTab.LAYOUTS) {
                        val activeLayoutIdx = state.tiles.firstOrNull()?.layoutIdx
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(PlaybackCatalog.LAYOUT_PRESETS, key = { it.index }) { preset ->
                                val selected = activeLayoutIdx == preset.index && state.tiles.isNotEmpty()
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) VmsColors.AccentSoft else VmsColors.BgSubtle,
                                    border = BorderStroke(0.75.dp, if (selected) VmsColors.BrandCrimson else VmsColors.Hairline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onSelectLayoutPreset(preset.index) }
                                        .testTag("pb_layout_${preset.index}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.GridView,
                                            contentDescription = null,
                                            tint = if (selected) VmsColors.AccentInk else VmsColors.InkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(preset.name, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                                            Text("${preset.cameraCount} cameras", style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.InkTertiary)
                                        }
                                        Icon(
                                            if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (selected) VmsColors.BrandCrimson else VmsColors.InkTertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Search tree cameras...", color = VmsColors.InkTertiary) },
                            leadingIcon = { Icon(Icons.Filled.Search, null, tint = VmsColors.InkSecondary, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = CircleShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = VmsColors.BgSubtle,
                                unfocusedContainerColor = VmsColors.BgSubtle,
                                focusedBorderColor = VmsColors.BorderStrong,
                                unfocusedBorderColor = VmsColors.BorderRim,
                                focusedTextColor = VmsColors.InkPrimary,
                                unfocusedTextColor = VmsColors.InkPrimary
                            ),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        )
                        Spacer(Modifier.height(8.dp))

                        val selectedCamIds = remember(state.tiles) { state.tiles.mapNotNull { it.cameraId }.toSet() }
                        val flatTree = remember(state.expandedDirIds, state.searchQuery) {
                            flattenTree(PlaybackCatalog.CAMERA_TREE, state.expandedDirIds, state.searchQuery.trim())
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(flatTree, key = { it.node.id }) { row ->
                                when (val node = row.node) {
                                    is CameraTreeNode.Directory -> {
                                        val isOpen = node.id in state.expandedDirIds || state.searchQuery.isNotBlank()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onToggleDir(node.id) }
                                                .padding(start = (row.depth * 14).dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                if (isOpen) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = VmsColors.InkTertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Icon(
                                                if (isOpen) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                                                contentDescription = null,
                                                tint = VmsColors.WarnAmber,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = node.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = VmsColors.InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${PlaybackCatalog.countCameras(node)}",
                                                style = VmsMonoStyle.copy(fontSize = 10.sp),
                                                color = VmsColors.InkTertiary
                                            )
                                        }
                                    }
                                    is CameraTreeNode.CameraLeaf -> {
                                        val checked = node.id in selectedCamIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (checked) VmsColors.AccentSoft else Color.Transparent)
                                                .clickable { onToggleTreeCamera(node) }
                                                .padding(start = (row.depth * 14 + 18).dp, top = 9.dp, bottom = 9.dp, end = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Videocam,
                                                contentDescription = null,
                                                tint = if (checked) VmsColors.AccentInk else VmsColors.InkSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = node.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = VmsColors.InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                if (checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (checked) VmsColors.BrandCrimson else VmsColors.InkTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.tiles.isEmpty()) "No sources selected" else "${state.tiles.size} source${if (state.tiles.size == 1) "" else "s"} ready",
                            style = VmsMonoStyle.copy(fontSize = 11.5.sp),
                            color = VmsColors.InkSecondary
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenSetTime()
                            },
                            enabled = state.tiles.isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VmsColors.InkPrimary,
                                contentColor = VmsColors.BgCanvas,
                                disabledContainerColor = VmsColors.BgSubtle,
                                disabledContentColor = VmsColors.InkTertiary
                            ),
                            modifier = Modifier.testTag("pb_sources_set_time_button")
                        ) {
                            Icon(Icons.Filled.Schedule, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Set Time", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .background(if (selected) VmsColors.InkPrimary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) VmsColors.BgCanvas else VmsColors.InkSecondary,
            maxLines = 1
        )
    }
}

private data class FlatTreeRow(val node: CameraTreeNode, val depth: Int)

private fun flattenTree(
    roots: List<CameraTreeNode>,
    expandedIds: Set<String>,
    query: String
): List<FlatTreeRow> {
    val result = mutableListOf<FlatTreeRow>()
    fun matches(node: CameraTreeNode): Boolean {
        if (query.isBlank()) return true
        return when (node) {
            is CameraTreeNode.CameraLeaf -> node.name.contains(query, true) || node.path.contains(query, true)
            is CameraTreeNode.Directory -> node.name.contains(query, true) || node.children.any { matches(it) }
        }
    }
    fun walk(nodes: List<CameraTreeNode>, depth: Int) {
        for (n in nodes) {
            if (!matches(n)) continue
            result.add(FlatTreeRow(n, depth))
            if (n is CameraTreeNode.Directory && (n.id in expandedIds || query.isNotBlank())) {
                walk(n.children, depth + 1)
            }
        }
    }
    walk(roots, 0)
    return result
}
