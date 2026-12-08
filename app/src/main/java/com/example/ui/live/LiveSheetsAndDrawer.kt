package com.example.ui.live

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Formation
import com.example.data.ZagrosCameraRegistry
import com.example.ui.components.BrandShieldBadge
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.LiveUiState

@Composable
fun LiveNavigationDrawer(
    visible: Boolean,
    loggedInUser: String,
    state: LiveUiState,
    onDismiss: () -> Unit,
    onToggleSchedule: (String) -> Unit,
    onOpenCameras: () -> Unit,
    onOpenPtz: () -> Unit,
    onOpenPlayback: () -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(onClick = onDismiss)
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { -it },
        exit = slideOutHorizontally { -it }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .width(304.dp),
            color = VmsColors.BgGlassStrong,
            shape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
            border = BorderStroke(0.75.dp, VmsColors.BorderRim),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandShieldBadge(size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dide Negar VMS", style = MaterialTheme.typography.titleLarge, color = VmsColors.InkPrimary)
                        Text("Operator · $loggedInUser", style = VmsMonoStyle.copy(fontSize = 11.sp), color = VmsColors.InkSecondary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close drawer", tint = VmsColors.InkSecondary)
                    }
                }

                HorizontalDivider(color = VmsColors.Hairline)

                Text("PATROL SCHEDULES", style = VmsMonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp), color = VmsColors.InkTertiary)
                state.schedules.forEach { sch ->
                    val running = state.activeScheduleId == sch.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (running) VmsColors.AccentSoft else VmsColors.BgSubtle,
                        border = BorderStroke(0.75.dp, if (running) VmsColors.BrandCrimson.copy(alpha = 0.5f) else VmsColors.Hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleSchedule(sch.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                if (running) Icons.Filled.Stop else Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = if (running) VmsColors.AccentInk else VmsColors.InkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sch.name, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                                Text(
                                    text = if (running) "Running · ${state.scheduleRemainingSec}s" else "${sch.steps.size} layouts",
                                    style = VmsMonoStyle.copy(fontSize = 10.sp),
                                    color = if (running) VmsColors.AccentInk else VmsColors.InkTertiary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = VmsColors.Hairline)

                Text("TOOLS", style = VmsMonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp), color = VmsColors.InkTertiary)
                DrawerRow(Icons.Filled.Videocam, "All Cameras", "${state.cameras.size} units", onOpenCameras)
                DrawerRow(Icons.Filled.ControlCamera, "PTZ Control Studio", "Joystick & Tours", onOpenPtz)
                DrawerRow(Icons.Filled.History, "Playback Archive", "Tree & Layouts", onOpenPlayback)

                HorizontalDivider(color = VmsColors.Hairline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Data Saver (Sub Stream)", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                        Text("Optimizes 6-camera grid decoding", style = MaterialTheme.typography.bodySmall, color = VmsColors.InkTertiary)
                    }
                    Switch(
                        checked = state.dataSaver,
                        onCheckedChange = onToggleDataSaver,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = VmsColors.BrandCrimson
                        )
                    )
                }

                Spacer(Modifier.weight(1f, fill = true))

                OutlinedButton(
                    onClick = onSignOut,
                    shape = CircleShape,
                    border = BorderStroke(0.75.dp, VmsColors.BorderRim),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("drawer_signout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = VmsColors.AccentInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out ($loggedInUser)", color = VmsColors.AccentInk, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun DrawerRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = VmsColors.InkPrimary, modifier = Modifier.size(19.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VmsColors.InkTertiary)
        }
    }
}

@Composable
fun LiveSheetHost(
    activeSheet: LiveSheetType?,
    isLandscape: Boolean,
    state: LiveUiState,
    onDismiss: () -> Unit,
    onChangeFormation: (String) -> Unit,
    onToggleLabels: () -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSaveLayout: () -> Unit,
    onRevertLayout: () -> Unit,
    onAddCamera: (String) -> Unit,
    onToggleSchedule: (String) -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onJumpToCamera: (String) -> Unit
) {
    AnimatedVisibility(visible = activeSheet != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(onClick = onDismiss)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = activeSheet != null,
            enter = if (isLandscape) slideInHorizontally { it } else slideInVertically { it },
            exit = if (isLandscape) slideOutHorizontally { it } else slideOutVertically { it },
            modifier = Modifier.align(if (isLandscape) Alignment.CenterEnd else Alignment.BottomCenter)
        ) {
            if (activeSheet != null) {
                Surface(
                    modifier = if (isLandscape) {
                        Modifier
                            .fillMaxHeight()
                            .width(360.dp)
                            .padding(10.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(520.dp)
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

                        when (activeSheet) {
                            LiveSheetType.DIMENSIONS -> LayoutDimensionsSheetContent(
                                state = state,
                                onChangeFormation = onChangeFormation,
                                onToggleLabels = onToggleLabels,
                                onToggleDataSaver = onToggleDataSaver,
                                onSave = onSaveLayout,
                                onRevert = onRevertLayout,
                                onClose = onDismiss
                            )
                            LiveSheetType.CAMERAS -> CamerasDirectorySheetContent(
                                state = state,
                                onSelectCamera = onAddCamera,
                                onClose = onDismiss
                            )
                            LiveSheetType.SCHEDULES -> SchedulesSheetContent(
                                state = state,
                                onToggleSchedule = onToggleSchedule,
                                onClose = onDismiss
                            )
                            LiveSheetType.ALERTS -> AlertsSheetContent(
                                state = state,
                                onMarkRead = onMarkAlertRead,
                                onMarkAllRead = onMarkAllAlertsRead,
                                onJumpToCamera = onJumpToCamera,
                                onClose = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(title: String, subtitle: String? = null, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = VmsColors.InkPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VmsColors.InkSecondary)
            }
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = "Close sheet", tint = VmsColors.InkSecondary)
        }
    }
}

@Composable
private fun ColumnScope.LayoutDimensionsSheetContent(
    state: LiveUiState,
    onChangeFormation: (String) -> Unit,
    onToggleLabels: () -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSave: () -> Unit,
    onRevert: () -> Unit,
    onClose: () -> Unit
) {
    SheetHeader("Layout Dimensions", "9 adaptive wall formations", onClose)
    Spacer(Modifier.height(10.dp))

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f)
    ) {
        items(ZagrosCameraRegistry.FORMATIONS) { f ->
            val selected = f.id == state.formationId
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) VmsColors.AccentSoft else VmsColors.BgSubtle,
                border = BorderStroke(1.dp, if (selected) VmsColors.BrandCrimson else VmsColors.Hairline),
                modifier = Modifier
                    .height(82.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onChangeFormation(f.id) }
                    .testTag("formation_${f.id}")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    FormationMiniGlyph(formation = f, active = selected)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = f.label,
                        style = VmsMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = if (selected) VmsColors.AccentInk else VmsColors.InkPrimary
                    )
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
        Text("Show camera labels", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
        Switch(
            checked = state.showLabels,
            onCheckedChange = { onToggleLabels() },
            colors = SwitchDefaults.colors(checkedTrackColor = VmsColors.BrandCrimson)
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Sub-stream in grid (Data Saver)", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
        Switch(
            checked = state.dataSaver,
            onCheckedChange = onToggleDataSaver,
            colors = SwitchDefaults.colors(checkedTrackColor = VmsColors.BrandCrimson)
        )
    }

    if (state.isLayoutModified) {
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onRevert,
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Text("Revert", color = VmsColors.InkSecondary)
            }
            Button(
                onClick = onSave,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = VmsColors.InkPrimary, contentColor = VmsColors.BgCanvas),
                modifier = Modifier.weight(1f)
            ) {
                Text("Save Layout", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FormationMiniGlyph(formation: Formation, active: Boolean) {
    Canvas(modifier = Modifier.size(width = 40.dp, height = 30.dp)) {
        val gap = 2.dp.toPx()
        val cw = (size.width - gap * (formation.landscapeCols - 1)) / formation.landscapeCols
        val ch = (size.height - gap * (formation.landscapeRows - 1)) / formation.landscapeRows
        val fill = if (active) VmsColors.BrandCrimson else Color.White.copy(alpha = 0.34f)
        formation.landscapeCells.forEach { cell ->
            drawRoundRect(
                color = fill,
                topLeft = Offset((cw + gap) * cell.col, (ch + gap) * cell.row),
                size = Size(cw * cell.colSpan + gap * (cell.colSpan - 1), ch * cell.rowSpan + gap * (cell.rowSpan - 1)),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun ColumnScope.CamerasDirectorySheetContent(
    state: LiveUiState,
    onSelectCamera: (String) -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Zagros", "Online", "Favourites", "Recent")
    val onWallIds = remember(state.slots) { state.slots.mapNotNull { it.cameraId }.toSet() }

    val filtered = remember(state.cameras, query, filter) {
        state.cameras.filter { cam ->
            val matchFilter = when (filter) {
                "Zagros" -> cam.isLiveStream
                "Online" -> cam.online
                "Favourites" -> cam.favourite
                "Recent" -> cam.recent
                else -> true
            }
            val matchQuery = query.isBlank() ||
                cam.name.contains(query, ignoreCase = true) ||
                cam.zone.contains(query, ignoreCase = true) ||
                cam.ip.contains(query, ignoreCase = true)
            matchFilter && matchQuery
        }
    }

    SheetHeader("Cameras", "${state.cameras.count { it.online }} online · ${state.cameras.size} total", onClose)
    Spacer(Modifier.height(8.dp))

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search name, zone, or IP...", color = VmsColors.InkTertiary) },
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
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        filters.forEach { f ->
            val sel = f == filter
            Surface(
                shape = CircleShape,
                color = if (sel) VmsColors.InkPrimary else VmsColors.BgSubtle,
                modifier = Modifier.clip(CircleShape).clickable { filter = f }
            ) {
                Text(
                    text = f,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sel) VmsColors.BgCanvas else VmsColors.InkSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f)
    ) {
        items(filtered, key = { it.id }) { cam ->
            val isOnWall = cam.id in onWallIds
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isOnWall) VmsColors.AccentSoft else VmsColors.BgSubtle,
                border = BorderStroke(0.75.dp, if (isOnWall) VmsColors.BrandCrimson.copy(alpha = 0.45f) else VmsColors.Hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectCamera(cam.id) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF101015))
                    ) {
                        if (cam.fallbackDrawableRes != null) {
                            Image(
                                painter = painterResource(cam.fallbackDrawableRes),
                                contentDescription = cam.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                        ) {
                            PulsingLiveDot(
                                color = if (cam.online) VmsColors.LiveEmerald else VmsColors.BrandCrimson,
                                size = 6.dp,
                                active = cam.online
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(cam.name, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(cam.zone, style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.InkTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (isOnWall) {
                        Text("ON WALL", style = VmsMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = VmsColors.AccentInk)
                    } else if (cam.isLiveStream) {
                        Text("ZAGROS", style = VmsMonoStyle.copy(fontSize = 9.5.sp), color = VmsColors.LiveEmeraldInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SchedulesSheetContent(
    state: LiveUiState,
    onToggleSchedule: (String) -> Unit,
    onClose: () -> Unit
) {
    SheetHeader("Patrol Schedules", "Automated multi-layout cycling", onClose)
    Spacer(Modifier.height(10.dp))

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
        items(state.schedules, key = { it.id }) { sch ->
            val active = state.activeScheduleId == sch.id
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (active) VmsColors.AccentSoft else VmsColors.BgSubtle,
                border = BorderStroke(0.75.dp, if (active) VmsColors.BrandCrimson else VmsColors.Hairline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sch.name, style = MaterialTheme.typography.titleMedium, color = VmsColors.InkPrimary)
                            Text(
                                text = if (active) "Running · Next switch in ${state.scheduleRemainingSec}s" else "${sch.steps.size} steps",
                                style = VmsMonoStyle.copy(fontSize = 10.5.sp),
                                color = if (active) VmsColors.AccentInk else VmsColors.InkSecondary
                            )
                        }
                        Button(
                            onClick = { onToggleSchedule(sch.id) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) VmsColors.BrandCrimson else VmsColors.InkPrimary,
                                contentColor = if (active) Color.White else VmsColors.BgCanvas
                            )
                        ) {
                            Icon(if (active) Icons.Filled.Stop else Icons.Filled.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (active) "Stop" else "Start")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        sch.steps.forEachIndexed { idx, step ->
                            val layName = state.layouts.find { it.id == step.layoutId }?.name ?: step.layoutId
                            val isCurrent = active && state.scheduleStepIndex == idx
                            Surface(
                                shape = CircleShape,
                                color = if (isCurrent) VmsColors.BrandCrimson else Color.White.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = "$layName (${step.durationSec}s)",
                                    style = VmsMonoStyle.copy(fontSize = 10.sp),
                                    color = VmsColors.InkPrimary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
private fun ColumnScope.AlertsSheetContent(
    state: LiveUiState,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onJumpToCamera: (String) -> Unit,
    onClose: () -> Unit
) {
    var category by remember { mutableStateOf("all") }
    val cats = listOf("all" to "All", "vehicle" to "Vehicle", "face" to "Face", "ppe" to "PPE", "fire" to "Fire", "other" to "Other")
    val filtered = remember(state.alerts, category) {
        if (category == "all") state.alerts else state.alerts.filter { it.category == category }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("AI Alerts", style = MaterialTheme.typography.titleLarge, color = VmsColors.InkPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMarkAllRead) {
                Icon(Icons.Filled.DoneAll, contentDescription = "Mark all read", tint = VmsColors.InkSecondary)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close alerts", tint = VmsColors.InkSecondary)
            }
        }
    }

    Spacer(Modifier.height(6.dp))
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        cats.forEach { (id, label) ->
            val sel = id == category
            Surface(
                shape = CircleShape,
                color = if (sel) VmsColors.InkPrimary else VmsColors.BgSubtle,
                modifier = Modifier.clip(CircleShape).clickable { category = id }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sel) VmsColors.BgCanvas else VmsColors.InkSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
        items(filtered, key = { it.id }) { alert ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (!alert.read) VmsColors.AccentSoft else VmsColors.BgSubtle,
                border = BorderStroke(0.75.dp, if (!alert.read) VmsColors.BrandCrimson.copy(alpha = 0.45f) else VmsColors.Hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onMarkRead(alert.id)
                        onJumpToCamera(alert.cameraId)
                    }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!alert.read) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(VmsColors.BrandCrimson))
                            }
                            Text(alert.title, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                        }
                        Text("${alert.confidence}%", style = VmsMonoStyle.copy(fontSize = 10.5.sp), color = VmsColors.LiveEmeraldInk)
                    }
                    Text(alert.detail, style = MaterialTheme.typography.bodySmall, color = VmsColors.InkSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(alert.cameraName, style = MaterialTheme.typography.labelMedium, color = VmsColors.AccentInk)
                        Text(alert.timestamp, style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.InkTertiary)
                    }
                }
            }
        }
    }
}
