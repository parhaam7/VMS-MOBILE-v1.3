package com.example.ui.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Camera
import com.example.data.PtzPreset
import com.example.data.PtzState
import com.example.ui.components.GlassCircleButton
import com.example.ui.components.GlassPill
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.LiveUiState
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class PtzDeckTab(val label: String) { MOVE("Move"), LENS("Lens"), PRESETS("Presets") }

@Composable
fun PtzStudioScreen(
    state: LiveUiState,
    isLandscape: Boolean,
    onBack: () -> Unit,
    onSelectCamera: (String) -> Unit,
    onNudge: (Float, Float) -> Unit,
    onUpdatePtz: ((PtzState) -> PtzState) -> Unit,
    onResetHome: () -> Unit,
    onApplyPreset: (PtzPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleTour: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val ptzCameras = remember(state.cameras) { state.cameras.filter { it.ptz } }
    val activeCamera = state.cameras.find { it.id == state.ptzCameraId } ?: ptzCameras.firstOrNull()
    var activeTab by remember { mutableStateOf(PtzDeckTab.MOVE) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.BgCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize()) {
                PtzHeroFeed(
                    camera = activeCamera,
                    ptzCameras = ptzCameras,
                    ptzState = state.ptzState,
                    activeTourName = state.ptzTours.find { it.id == state.activeTourId }?.name,
                    onBack = onBack,
                    onSelectCamera = onSelectCamera,
                    onResetHome = onResetHome,
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                        .padding(8.dp)
                )
                PtzControlDeck(
                    activeTab = activeTab,
                    onTabChange = { activeTab = it },
                    state = state,
                    onNudge = onNudge,
                    onUpdatePtz = onUpdatePtz,
                    onResetHome = onResetHome,
                    onApplyPreset = onApplyPreset,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onToggleTour = onToggleTour,
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .padding(top = 8.dp, end = 8.dp, bottom = 8.dp)
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                PtzHeroFeed(
                    camera = activeCamera,
                    ptzCameras = ptzCameras,
                    ptzState = state.ptzState,
                    activeTourName = state.ptzTours.find { it.id == state.activeTourId }?.name,
                    onBack = onBack,
                    onSelectCamera = onSelectCamera,
                    onResetHome = onResetHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.43f)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                PtzControlDeck(
                    activeTab = activeTab,
                    onTabChange = { activeTab = it },
                    state = state,
                    onNudge = onNudge,
                    onUpdatePtz = onUpdatePtz,
                    onResetHome = onResetHome,
                    onApplyPreset = onApplyPreset,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onToggleTour = onToggleTour,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.57f)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PtzHeroFeed(
    camera: Camera?,
    ptzCameras: List<Camera>,
    ptzState: PtzState,
    activeTourName: String?,
    onBack: () -> Unit,
    onSelectCamera: (String) -> Unit,
    onResetHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pickerOpen by remember { mutableStateOf(false) }

    val animScale by animateFloatAsState(
        targetValue = (ptzState.zoom * ptzState.digitalZoom).coerceIn(1f, 4.5f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ptzZoom"
    )
    val animTx by animateFloatAsState(targetValue = -ptzState.pan * 1.1f, label = "ptzPan")
    val animTy by animateFloatAsState(targetValue = ptzState.tilt * 1.4f, label = "ptzTilt")

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF0E0E13))
            .border(0.75.dp, VmsColors.BorderRim, RoundedCornerShape(22.dp))
    ) {
        if (camera?.fallbackDrawableRes != null) {
            Image(
                painter = painterResource(camera.fallbackDrawableRes),
                contentDescription = camera.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = animScale,
                        scaleY = animScale,
                        translationX = animTx,
                        translationY = animTy
                    )
            )
        }

        // Precision center reticle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val c = Color.White.copy(alpha = 0.25f)
            drawCircle(c, radius = 20.dp.toPx(), center = Offset(cx, cy), style = Stroke(1f))
            drawLine(c, Offset(cx - 28.dp.toPx(), cy), Offset(cx - 8.dp.toPx(), cy), 1f)
            drawLine(c, Offset(cx + 8.dp.toPx(), cy), Offset(cx + 28.dp.toPx(), cy), 1f)
            drawLine(c, Offset(cx, cy - 28.dp.toPx()), Offset(cx, cy - 8.dp.toPx()), 1f)
            drawLine(c, Offset(cx, cy + 8.dp.toPx()), Offset(cx, cy + 28.dp.toPx()), 1f)
        }

        // Top Floating Controls
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassCircleButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Live wall",
                    onClick = onBack,
                    testTag = "ptz_back_button"
                )
                Box {
                    GlassPill(onClick = { pickerOpen = true }) {
                        PulsingLiveDot(VmsColors.LiveEmerald, 6.dp)
                        Text(camera?.name ?: "PTZ Camera", style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                        Icon(Icons.Filled.KeyboardArrowDown, null, tint = VmsColors.InkSecondary, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(
                        expanded = pickerOpen,
                        onDismissRequest = { pickerOpen = false },
                        containerColor = VmsColors.BgGlassStrong,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        ptzCameras.forEach { cam ->
                            DropdownMenuItem(
                                text = { Text(cam.name, color = VmsColors.InkPrimary) },
                                onClick = {
                                    pickerOpen = false
                                    onSelectCamera(cam.id)
                                }
                            )
                        }
                    }
                }
            }

            GlassCircleButton(
                icon = Icons.Filled.Home,
                contentDescription = "Reset PTZ Home",
                onClick = onResetHome,
                testTag = "ptz_home_button"
            )
        }

        // Active Auto-Tour indicator pill
        if (activeTourName != null) {
            Surface(
                shape = CircleShape,
                color = VmsColors.AccentSoft,
                border = BorderStroke(0.75.dp, VmsColors.BrandCrimson),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 62.dp, end = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PulsingLiveDot(VmsColors.BrandCrimson, 6.dp)
                    Text("TOUR · $activeTourName", style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.AccentInk)
                }
            }
        }

        // Single unified bottom telemetry pill (P · T · Z · DZ)
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.72f),
            border = BorderStroke(0.75.dp, VmsColors.BorderRim),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
        ) {
            Text(
                text = String.format(
                    Locale.US,
                    "P %+d°  ·  T %+d°  ·  Z %.1f×  ·  DZ %.1f×",
                    ptzState.pan, ptzState.tilt, ptzState.zoom, ptzState.digitalZoom
                ),
                style = VmsMonoStyle.copy(fontSize = 11.sp),
                color = VmsColors.InkPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PtzControlDeck(
    activeTab: PtzDeckTab,
    onTabChange: (PtzDeckTab) -> Unit,
    state: LiveUiState,
    onNudge: (Float, Float) -> Unit,
    onUpdatePtz: ((PtzState) -> PtzState) -> Unit,
    onResetHome: () -> Unit,
    onApplyPreset: (PtzPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleTour: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = VmsColors.BgGlass,
        border = BorderStroke(0.75.dp, VmsColors.BorderRim)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            // Sliding 3-tab segmented pill
            val tabs = PtzDeckTab.entries
            val idx = tabs.indexOf(activeTab)
            Surface(
                shape = CircleShape,
                color = VmsColors.BgSubtle,
                border = BorderStroke(0.5.dp, VmsColors.Hairline),
                modifier = Modifier.fillMaxWidth().height(40.dp)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                    val segW = maxWidth / tabs.size
                    val xOff by animateDpAsState(targetValue = segW * idx, label = "ptzTab")
                    Box(
                        modifier = Modifier
                            .offset(x = xOff)
                            .width(segW)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(VmsColors.InkPrimary)
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        tabs.forEach { tab ->
                            val sel = tab == activeTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable { onTabChange(tab) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (sel) VmsColors.BgCanvas else VmsColors.InkSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                when (activeTab) {
                    PtzDeckTab.MOVE -> PtzMoveTab(
                        ptzState = state.ptzState,
                        onNudge = onNudge,
                        onUpdatePtz = onUpdatePtz,
                        onResetHome = onResetHome
                    )
                    PtzDeckTab.LENS -> PtzLensTab(
                        ptzState = state.ptzState,
                        onUpdatePtz = onUpdatePtz
                    )
                    PtzDeckTab.PRESETS -> PtzPresetsTab(
                        presets = state.ptzPresets,
                        tours = state.ptzTours,
                        activeTourId = state.activeTourId,
                        onApplyPreset = onApplyPreset,
                        onSavePreset = onSavePreset,
                        onDeletePreset = onDeletePreset,
                        onToggleTour = onToggleTour
                    )
                }
            }
        }
    }
}

@Composable
private fun PtzMoveTab(
    ptzState: PtzState,
    onNudge: (Float, Float) -> Unit,
    onUpdatePtz: ((PtzState) -> PtzState) -> Unit,
    onResetHome: () -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Analog touch-drag Joystick pad
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .background(Color(0xFF101016))
                .border(1.dp, VmsColors.BorderRim, CircleShape)
                .pointerInput(Unit) {
                    val maxRadius = size.width * 0.34f
                    detectDragGestures(
                        onDragEnd = { knobOffset = Offset.Zero },
                        onDragCancel = { knobOffset = Offset.Zero },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val next = knobOffset + dragAmount
                            val dist = hypot(next.x, next.y)
                            val clamped = if (dist > maxRadius && dist > 0f) {
                                Offset(next.x / dist * maxRadius, next.y / dist * maxRadius)
                            } else next
                            knobOffset = clamped
                            onNudge(clamped.x / maxRadius, -clamped.y / maxRadius)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.minDimension * 0.32f, style = Stroke(1f))
                drawLine(Color.White.copy(alpha = 0.08f), Offset(size.width / 2, 14f), Offset(size.width / 2, size.height - 14f), 1f)
                drawLine(Color.White.copy(alpha = 0.08f), Offset(14f, size.height / 2), Offset(size.width - 14f, size.height / 2), 1f)
                // Joystick thumb puck
                val cx = size.width / 2 + knobOffset.x
                val cy = size.height / 2 + knobOffset.y
                drawCircle(VmsColors.BrandCrimson.copy(alpha = 0.25f), radius = 30.dp.toPx(), center = Offset(cx, cy))
                drawCircle(VmsColors.InkPrimary, radius = 22.dp.toPx(), center = Offset(cx, cy))
                drawCircle(VmsColors.BrandCrimson, radius = 6.dp.toPx(), center = Offset(cx, cy))
            }
        }

        // Quick Optical Zoom Pill + Home
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = VmsColors.BgSubtle,
                border = BorderStroke(0.75.dp, VmsColors.BorderRim)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onUpdatePtz { it.copy(zoom = (it.zoom - 0.4f).coerceIn(1f, 12f)) } }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = VmsColors.InkPrimary)
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f×", ptzState.zoom),
                        style = VmsMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = VmsColors.InkPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    IconButton(onClick = { onUpdatePtz { it.copy(zoom = (it.zoom + 0.4f).coerceIn(1f, 12f)) } }) {
                        Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = VmsColors.InkPrimary)
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = VmsColors.BgSubtle,
                border = BorderStroke(0.75.dp, VmsColors.BorderRim),
                modifier = Modifier.clip(CircleShape).clickable(onClick = onResetHome)
            ) {
                Text("Home", style = MaterialTheme.typography.labelLarge, color = VmsColors.InkPrimary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            }
        }

        // Step Speed slider
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Step Speed", style = MaterialTheme.typography.labelLarge, color = VmsColors.InkSecondary)
                Text("${ptzState.step} / 10", style = VmsMonoStyle.copy(fontSize = 11.5.sp), color = VmsColors.InkPrimary)
            }
            Slider(
                value = ptzState.step.toFloat(),
                onValueChange = { v -> onUpdatePtz { it.copy(step = v.roundToInt().coerceIn(1, 10)) } },
                valueRange = 1f..10f,
                colors = SliderDefaults.colors(thumbColor = VmsColors.InkPrimary, activeTrackColor = VmsColors.BrandCrimson)
            )
        }
    }
}

@Composable
private fun PtzLensTab(
    ptzState: PtzState,
    onUpdatePtz: ((PtzState) -> PtzState) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        LensSliderRow("Optical Zoom", String.format(Locale.US, "%.1f×", ptzState.zoom), ptzState.zoom, 1f..12f) { v ->
            onUpdatePtz { it.copy(zoom = (v * 10f).roundToInt() / 10f) }
        }
        LensSliderRow("Digital Zoom", String.format(Locale.US, "%.1f×", ptzState.digitalZoom), ptzState.digitalZoom, 1f..4f) { v ->
            onUpdatePtz { it.copy(digitalZoom = (v * 10f).roundToInt() / 10f) }
        }
        LensSliderRow("Iris Aperture", "${ptzState.iris}%", ptzState.iris.toFloat(), 0f..100f) { v ->
            onUpdatePtz { it.copy(iris = v.roundToInt()) }
        }
        LensSliderRow("Focus Distance", "${ptzState.focus}%", ptzState.focus.toFloat(), 0f..100f) { v ->
            onUpdatePtz { it.copy(focus = v.roundToInt()) }
        }
        LensSliderRow("Pan Velocity", "${ptzState.velocity} / 10", ptzState.velocity.toFloat(), 1f..10f) { v ->
            onUpdatePtz { it.copy(velocity = v.roundToInt()) }
        }
    }
}

@Composable
private fun LensSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkSecondary)
            Text(valueText, style = VmsMonoStyle.copy(fontSize = 11.5.sp), color = VmsColors.InkPrimary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = VmsColors.InkPrimary, activeTrackColor = VmsColors.BrandCrimson)
        )
    }
}

@Composable
private fun PtzPresetsTab(
    presets: List<PtzPreset>,
    tours: List<com.example.data.PtzTour>,
    activeTourId: String?,
    onApplyPreset: (PtzPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleTour: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                placeholder = { Text("Save current position...", color = VmsColors.InkTertiary) },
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
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        onSavePreset(newName)
                        newName = ""
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = VmsColors.InkPrimary, contentColor = VmsColors.BgCanvas)
            ) {
                Text("Save")
            }
        }

        Text("SAVED PRESETS", style = VmsMonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp), color = VmsColors.InkTertiary)
        presets.forEach { preset ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VmsColors.BgSubtle,
                border = BorderStroke(0.5.dp, VmsColors.Hairline),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onApplyPreset(preset) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                        Text(
                            text = String.format(Locale.US, "P %+d° · T %+d° · %.1f×", preset.pan, preset.tilt, preset.zoom),
                            style = VmsMonoStyle.copy(fontSize = 10.sp),
                            color = VmsColors.InkTertiary
                        )
                    }
                    IconButton(onClick = { onDeletePreset(preset.id) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete preset", tint = VmsColors.InkTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("AUTO-TOURS", style = VmsMonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp), color = VmsColors.InkTertiary)
        tours.forEach { tour ->
            val running = tour.id == activeTourId
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (running) VmsColors.AccentSoft else VmsColors.BgSubtle,
                border = BorderStroke(0.75.dp, if (running) VmsColors.BrandCrimson else VmsColors.Hairline),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onToggleTour(tour.id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tour.name, style = MaterialTheme.typography.titleSmall, color = VmsColors.InkPrimary)
                        Text("${tour.presetIds.size} stops · ${tour.dwellSec}s dwell", style = VmsMonoStyle.copy(fontSize = 10.sp), color = VmsColors.InkTertiary)
                    }
                    Icon(
                        if (running) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = if (running) VmsColors.AccentInk else VmsColors.InkPrimary
                    )
                }
            }
        }
    }
}
