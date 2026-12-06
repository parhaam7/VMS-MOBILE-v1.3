package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AiEngineId
import com.example.data.AiEventPayload
import com.example.data.AiReportEvent
import com.example.data.AiTelemetryRepository
import com.example.data.AiTimeWindow
import com.example.ui.components.AiEngineIcon
import com.example.ui.components.GlassCircleButton
import com.example.ui.components.GlassPill
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.AiDetailSelection
import com.example.viewmodel.AiPivotMode
import com.example.viewmodel.AiReportsUiState

@Composable
fun AiReportsScreen(
    state: AiReportsUiState,
    windowEvents: List<AiReportEvent>,
    isLandscape: Boolean,
    onToggleLiveStream: () -> Unit,
    onSelectWindow: (AiTimeWindow) -> Unit,
    onSelectPivot: (AiPivotMode) -> Unit,
    onOpenEngineDetail: (AiEngineId) -> Unit,
    onOpenCameraDetail: (String) -> Unit,
    onCloseDetail: () -> Unit,
    onSetAlertsOnly: (Boolean) -> Unit,
    onJumpToLiveCamera: (String) -> Unit
) {
    BackHandler(enabled = !isLandscape && state.detailSelection != null) {
        onCloseDetail()
    }

    val effectiveDetail: AiDetailSelection? = state.detailSelection
        ?: if (isLandscape) {
            if (state.pivotMode == AiPivotMode.BY_ENGINE) AiDetailSelection.ByEngine(AiEngineId.FACE)
            else AiDetailSelection.ByCamera(AiTelemetryRepository.CAMERAS.first().id)
        } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.BgCanvas)
            .statusBarsPadding()
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 62.dp) // Leave room for landscape right nav rail
            ) {
                AiOverviewPane(
                    state = state,
                    windowEvents = windowEvents,
                    selectedDetail = effectiveDetail,
                    isLandscape = true,
                    onToggleLiveStream = onToggleLiveStream,
                    onSelectWindow = onSelectWindow,
                    onSelectPivot = onSelectPivot,
                    onOpenEngineDetail = onOpenEngineDetail,
                    onOpenCameraDetail = onOpenCameraDetail,
                    modifier = Modifier.weight(0.43f).fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(VmsColors.Hairline)
                )
                if (effectiveDetail != null) {
                    AiDetailFeedPane(
                        selection = effectiveDetail,
                        windowEvents = windowEvents,
                        alertsOnly = state.alertsOnly,
                        nowMs = state.nowMs,
                        showBackButton = false,
                        onBack = onCloseDetail,
                        onSetAlertsOnly = onSetAlertsOnly,
                        onJumpToLiveCamera = onJumpToLiveCamera,
                        modifier = Modifier.weight(0.57f).fillMaxHeight()
                    )
                }
            }
        } else {
            if (state.detailSelection == null) {
                AiOverviewPane(
                    state = state,
                    windowEvents = windowEvents,
                    selectedDetail = null,
                    isLandscape = false,
                    onToggleLiveStream = onToggleLiveStream,
                    onSelectWindow = onSelectWindow,
                    onSelectPivot = onSelectPivot,
                    onOpenEngineDetail = onOpenEngineDetail,
                    onOpenCameraDetail = onOpenCameraDetail,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AiDetailFeedPane(
                    selection = state.detailSelection,
                    windowEvents = windowEvents,
                    alertsOnly = state.alertsOnly,
                    nowMs = state.nowMs,
                    showBackButton = true,
                    onBack = onCloseDetail,
                    onSetAlertsOnly = onSetAlertsOnly,
                    onJumpToLiveCamera = onJumpToLiveCamera,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun AiOverviewPane(
    state: AiReportsUiState,
    windowEvents: List<AiReportEvent>,
    selectedDetail: AiDetailSelection?,
    isLandscape: Boolean,
    onToggleLiveStream: () -> Unit,
    onSelectWindow: (AiTimeWindow) -> Unit,
    onSelectPivot: (AiPivotMode) -> Unit,
    onOpenEngineDetail: (AiEngineId) -> Unit,
    onOpenCameraDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalDetections = windowEvents.size
    val totalAlerts = remember(windowEvents) { windowEvents.count { it.isAlert } }
    val avgConfidence = remember(windowEvents) {
        if (windowEvents.isEmpty()) 0 else windowEvents.sumOf { it.confidence } / windowEvents.size
    }
    val countedSum = remember(windowEvents) {
        windowEvents.sumOf { ev ->
            (ev.payload as? AiEventPayload.ObjectCount)?.delta ?: 0
        }
    }

    val countsByEngine = remember(windowEvents) {
        windowEvents.groupingBy { it.engineId }.eachCount()
    }
    val alertsByEngine = remember(windowEvents) {
        windowEvents.filter { it.isAlert }.groupingBy { it.engineId }.eachCount()
    }
    val maxEngineCount = (countsByEngine.values.maxOrNull() ?: 1).coerceAtLeast(1)

    val countsByCamera = remember(windowEvents) {
        windowEvents.groupingBy { it.cameraId }.eachCount()
    }
    val alertsByCamera = remember(windowEvents) {
        windowEvents.filter { it.isAlert }.groupingBy { it.cameraId }.eachCount()
    }
    val maxCameraCount = (countsByCamera.values.maxOrNull() ?: 1).coerceAtLeast(1)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = if (isLandscape) 20.dp else 94.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Floating minimalist top header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPill(
                    onClick = onToggleLiveStream,
                    contentPaddingHorizontal = 12.dp,
                    modifier = Modifier.testTag("ai_live_toggle_pill")
                ) {
                    PulsingLiveDot(
                        color = if (state.isLiveStreaming) VmsColors.LiveEmerald else VmsColors.WarnAmber,
                        size = 7.dp,
                        active = state.isLiveStreaming
                    )
                    Text(
                        text = "AI Reports",
                        style = MaterialTheme.typography.titleMedium,
                        color = VmsColors.InkPrimary
                    )
                    Text(
                        text = if (state.isLiveStreaming) "LIVE" else "PAUSED",
                        style = VmsMonoStyle.copy(fontSize = 9.5.sp),
                        color = if (state.isLiveStreaming) VmsColors.LiveEmeraldInk else VmsColors.WarnAmber
                    )
                }

                // 1H | 24H | 7D pills
                Surface(
                    shape = CircleShape,
                    color = VmsColors.BgGlassPill,
                    border = BorderStroke(0.75.dp, VmsColors.BorderRim)
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        AiTimeWindow.entries.forEach { win ->
                            val sel = win == state.timeWindow
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) VmsColors.InkPrimary else Color.Transparent)
                                    .clickable { onSelectWindow(win) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("ai_window_${win.id}")
                            ) {
                                Text(
                                    text = win.label,
                                    style = VmsMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = if (sel) VmsColors.BgCanvas else VmsColors.InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Open Typographic 4-KPI Strip
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                HorizontalDivider(color = VmsColors.Hairline)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KpiStat("Detections", totalDetections.toString(), VmsColors.InkPrimary)
                    KpiStat("Alerts", totalAlerts.toString(), VmsColors.AccentInk)
                    KpiStat("Confidence", "$avgConfidence%", VmsColors.LiveEmeraldInk)
                    KpiStat("Counted", "+$countedSum", VmsColors.InfoSkyInk)
                }
                HorizontalDivider(color = VmsColors.Hairline)
            }
        }

        // Segmented Pivot: By Engine | By Camera
        item {
            Surface(
                shape = CircleShape,
                color = VmsColors.BgSubtle,
                border = BorderStroke(0.5.dp, VmsColors.Hairline),
                modifier = Modifier.fillMaxWidth().height(38.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                    PivotTab(
                        label = "By Engine (7)",
                        selected = state.pivotMode == AiPivotMode.BY_ENGINE,
                        onClick = { onSelectPivot(AiPivotMode.BY_ENGINE) },
                        modifier = Modifier.weight(1f).testTag("ai_pivot_engine")
                    )
                    PivotTab(
                        label = "By Camera (8)",
                        selected = state.pivotMode == AiPivotMode.BY_CAMERA,
                        onClick = { onSelectPivot(AiPivotMode.BY_CAMERA) },
                        modifier = Modifier.weight(1f).testTag("ai_pivot_camera")
                    )
                }
            }
        }

        if (state.pivotMode == AiPivotMode.BY_ENGINE) {
            items(AiTelemetryRepository.ENGINES, key = { it.id }) { engine ->
                val count = countsByEngine[engine] ?: 0
                val alerts = alertsByEngine[engine] ?: 0
                val isSelected = (selectedDetail as? AiDetailSelection.ByEngine)?.engineId == engine

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) VmsColors.BgSubtle else Color.Transparent)
                        .clickable { onOpenEngineDetail(engine) }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("ai_engine_row_${engine.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(engine.color.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AiEngineIcon(engine),
                                contentDescription = engine.fullName,
                                tint = engine.color,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(engine.fullName, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text(engine.model, style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.InkTertiary)
                        }
                        if (alerts > 0) {
                            Surface(shape = CircleShape, color = VmsColors.AccentSoft) {
                                Text(
                                    text = "$alerts",
                                    style = VmsMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = VmsColors.AccentInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = count.toString(),
                            style = VmsMonoStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = VmsColors.InkPrimary
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = VmsColors.InkTertiary, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((count.toFloat() / maxEngineCount).coerceIn(0.03f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(engine.color)
                        )
                    }
                }
                HorizontalDivider(color = VmsColors.Hairline)
            }
        } else {
            items(AiTelemetryRepository.CAMERAS, key = { it.id }) { cam ->
                val count = countsByCamera[cam.id] ?: 0
                val alerts = alertsByCamera[cam.id] ?: 0
                val isSelected = (selectedDetail as? AiDetailSelection.ByCamera)?.cameraId == cam.id

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) VmsColors.BgSubtle else Color.Transparent)
                        .clickable { onOpenCameraDetail(cam.id) }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("ai_camera_row_${cam.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VmsColors.BgSubtle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Videocam, null, tint = VmsColors.InkPrimary, modifier = Modifier.size(17.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cam.name, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text("${cam.zone} · ${cam.engines.size} engines", style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.InkTertiary)
                        }
                        if (alerts > 0) {
                            Surface(shape = CircleShape, color = VmsColors.AccentSoft) {
                                Text(
                                    text = "$alerts",
                                    style = VmsMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = VmsColors.AccentInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = count.toString(),
                            style = VmsMonoStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = VmsColors.InkPrimary
                        )
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = VmsColors.InkTertiary, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((count.toFloat() / maxCameraCount).coerceIn(0.03f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(VmsColors.InfoSky)
                        )
                    }
                }
                HorizontalDivider(color = VmsColors.Hairline)
            }
        }
    }
}

@Composable
private fun AiDetailFeedPane(
    selection: AiDetailSelection,
    windowEvents: List<AiReportEvent>,
    alertsOnly: Boolean,
    nowMs: Long,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSetAlertsOnly: (Boolean) -> Unit,
    onJumpToLiveCamera: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val (title, subtitle, accentColor) = when (selection) {
        is AiDetailSelection.ByEngine -> Triple(
            selection.engineId.fullName,
            selection.engineId.model,
            selection.engineId.color
        )
        is AiDetailSelection.ByCamera -> {
            val cam = AiTelemetryRepository.CAMERAS.find { it.id == selection.cameraId }
            Triple(cam?.name ?: selection.cameraId, cam?.zone ?: "Camera feed", VmsColors.InfoSky)
        }
    }

    val filteredEvents = remember(selection, windowEvents, alertsOnly) {
        windowEvents.filter { ev ->
            val matchScope = when (selection) {
                is AiDetailSelection.ByEngine -> ev.engineId == selection.engineId
                is AiDetailSelection.ByCamera -> ev.cameraId == selection.cameraId
            }
            matchScope && (!alertsOnly || ev.isAlert)
        }
    }

    Column(modifier = modifier.navigationBarsPadding()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showBackButton) {
                GlassCircleButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to AI overview",
                    onClick = onBack,
                    testTag = "ai_detail_back_button"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = VmsColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$subtitle · ${filteredEvents.size} events", style = VmsMonoStyle.copy(fontSize = 10.5.sp), color = accentColor)
            }

            // All | Alerts filter toggle
            Surface(
                shape = CircleShape,
                color = VmsColors.BgSubtle,
                border = BorderStroke(0.5.dp, VmsColors.BorderRim)
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    FilterChipMini("All", !alertsOnly) { onSetAlertsOnly(false) }
                    FilterChipMini("Alerts", alertsOnly) { onSetAlertsOnly(true) }
                }
            }
        }

        HorizontalDivider(color = VmsColors.Hairline)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredEvents, key = { it.id }) { event ->
                AiRichEventRow(
                    event = event,
                    nowMs = nowMs,
                    onClick = { onJumpToLiveCamera(event.cameraId) }
                )
            }
        }
    }
}

@Composable
private fun AiRichEventRow(
    event: AiReportEvent,
    nowMs: Long,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            event.isLiveArrival -> event.engineId.color.copy(alpha = 0.14f)
            event.isAlert -> VmsColors.AccentSoft
            else -> VmsColors.BgSubtle
        },
        border = BorderStroke(
            width = 0.75.dp,
            color = when {
                event.isLiveArrival -> event.engineId.color.copy(alpha = 0.55f)
                event.isAlert -> VmsColors.BrandCrimson.copy(alpha = 0.4f)
                else -> VmsColors.Hairline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (val p = event.payload) {
                is AiEventPayload.Face -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(event.engineId.color.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(p.initials, style = VmsMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = event.engineId.color)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.personName, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text("${p.role} · ${p.matchStatus}", style = MaterialTheme.typography.bodySmall, color = if (p.isWatchlist) VmsColors.AccentInk else VmsColors.InkSecondary)
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
                is AiEventPayload.Vehicle -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Miniature LTR Iranian license plate
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF3F4F6))
                                    .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(6.dp)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF1D4ED8))
                                        .padding(horizontal = 4.dp, vertical = 5.dp)
                                ) {
                                    Text("IR", fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                                Text(
                                    text = " ${p.plateLeft} ${p.plateLetter} ${p.plateMid} ",
                                    style = VmsMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = Color(0xFF111827)
                                )
                                Box(
                                    modifier = Modifier
                                        .border(0.5.dp, Color(0xFF9CA3AF))
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    Text(p.plateRegion, style = VmsMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = Color(0xFF111827))
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.color} ${p.vehicleType}", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text(p.direction, style = MaterialTheme.typography.bodySmall, color = VmsColors.InkSecondary)
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
                is AiEventPayload.DetectedObject -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.label} · ${p.trackId}", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text("Dwell ${p.dwellSec}s · ${p.zone}", style = MaterialTheme.typography.bodySmall, color = VmsColors.InkSecondary)
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
                is AiEventPayload.Ppe -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(p.missingSummary, style = MaterialTheme.typography.titleSmall, color = if (event.isAlert) VmsColors.AccentInk else VmsColors.InkPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PpeDot("Helmet", p.helmet)
                                PpeDot("Vest", p.vest)
                                PpeDot("Gloves", p.gloves)
                                PpeDot("Mask", p.mask)
                            }
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
                is AiEventPayload.RestrictedArea -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.zoneName, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text("${p.rule} · ${p.dwellSec}s inside", style = MaterialTheme.typography.bodySmall, color = VmsColors.AccentInk)
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
                is AiEventPayload.ObjectCount -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.lineName} · ${p.category}", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                            Text("${p.direction} +${p.delta}  (Total ${p.runningTotal})", style = VmsMonoStyle.copy(fontSize = 11.sp), color = VmsColors.InfoSkyInk)
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
                is AiEventPayload.FireSmoke -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.hazardType, style = MaterialTheme.typography.titleSmall, color = VmsColors.EngineFire)
                            Text("Area ${p.areaPct}% · Spread: ${p.spreadRate}", style = VmsMonoStyle.copy(fontSize = 11.sp), color = VmsColors.InkSecondary)
                        }
                        ConfidenceChip(event.confidence)
                    }
                }
            }

            // Footer metadata row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(event.engineId.color))
                    Text("${event.cameraName} · ${event.engineId.shortName}", style = MaterialTheme.typography.labelMedium, color = VmsColors.InkSecondary)
                }
                Text(
                    text = "${AiTelemetryRepository.formatClockHms(event.timestampMs)} · ${AiTelemetryRepository.formatRelativeTime(event.timestampMs, nowMs)}",
                    style = VmsMonoStyle.copy(fontSize = 10.sp),
                    color = VmsColors.InkTertiary
                )
            }
        }
    }
}

@Composable
private fun PpeDot(label: String, worn: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (worn) VmsColors.LiveEmerald else VmsColors.BrandCrimson)
        )
        Text(label, style = VmsMonoStyle.copy(fontSize = 9.5.sp), color = if (worn) VmsColors.InkSecondary else VmsColors.AccentInk)
    }
}

@Composable
private fun ConfidenceChip(confidence: Int) {
    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.08f)) {
        Text(
            text = "$confidence%",
            style = VmsMonoStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
            color = VmsColors.LiveEmeraldInk,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun KpiStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = VmsMonoStyle.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = VmsColors.InkTertiary)
    }
}

@Composable
private fun PivotTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
            color = if (selected) VmsColors.BgCanvas else VmsColors.InkSecondary
        )
    }
}

@Composable
private fun FilterChipMini(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) VmsColors.InkPrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) VmsColors.BgCanvas else VmsColors.InkSecondary
        )
    }
}
