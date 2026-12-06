package com.example.ui.playback

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PlaybackCatalog
import com.example.data.PlaybackDate
import com.example.data.PlaybackRange
import com.example.data.PlaybackTime
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import java.util.Locale

private val MONTH_NAMES = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)
private val WEEKDAYS = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")

/**
 * Mandatory Set Playback Time Dialog following strict M-DIS interaction rules:
 * 1. All 4 hour/minute digit boxes are STRICTLY NON-CLICKABLE & NON-FOCUSABLE read-only displays.
 * 2. REVERSED STEPPER POLARITY:
 *      - Top ▲ button DECREASES value (-1, wraps 00 -> 23 / 00 -> 59)
 *      - Bottom ▼ button INCREASES value (+1, wraps 23 -> 00 / 59 -> 00)
 */
@Composable
fun SetTimeDialog(
    initialRange: PlaybackRange?,
    isLandscape: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PlaybackRange) -> Unit
) {
    val startDate = initialRange?.date ?: PlaybackCatalog.DEFAULT_PLAYBACK_DATE
    var selectedDate by remember { mutableStateOf(startDate) }
    var viewYear by remember { mutableIntStateOf(startDate.year) }
    var viewMonth by remember { mutableIntStateOf(startDate.month) }

    var fromTime by remember { mutableStateOf(initialRange?.from ?: PlaybackCatalog.DEFAULT_FROM) }
    var toTime by remember { mutableStateOf(initialRange?.to ?: PlaybackCatalog.DEFAULT_TO) }

    val isValid = toTime.toTotalMinutes() > fromTime.toTotalMinutes()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.90f else 0.94f)
                .widthIn(max = if (isLandscape) 720.dp else 440.dp)
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(26.dp),
            color = VmsColors.BgGlassStrong,
            border = BorderStroke(0.75.dp, VmsColors.BorderRim),
            shadowElevation = 22.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Set Playback Time", style = MaterialTheme.typography.titleLarge, color = VmsColors.InkPrimary)
                        Text(
                            text = "${PlaybackCatalog.formatDateShort(selectedDate)} · ${PlaybackCatalog.formatTime(fromTime)} – ${PlaybackCatalog.formatTime(toTime)}",
                            style = VmsMonoStyle.copy(fontSize = 11.sp),
                            color = VmsColors.InkSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close set time", tint = VmsColors.InkSecondary)
                    }
                }

                // Quick Range Presets strip
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlaybackCatalog.QUICK_RANGE_PRESETS.forEach { preset ->
                        val active = fromTime == preset.from && toTime == preset.to
                        Surface(
                            shape = CircleShape,
                            color = if (active) VmsColors.InkPrimary else VmsColors.BgSubtle,
                            border = BorderStroke(0.5.dp, if (active) Color.Transparent else VmsColors.Hairline),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    fromTime = preset.from
                                    toTime = preset.to
                                }
                                .testTag("quick_range_${preset.id}")
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) VmsColors.BgCanvas else VmsColors.InkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        CalendarPane(
                            viewYear = viewYear,
                            viewMonth = viewMonth,
                            selectedDate = selectedDate,
                            onPrevMonth = {
                                if (viewMonth == 0) { viewMonth = 11; viewYear -= 1 } else viewMonth -= 1
                            },
                            onNextMonth = {
                                if (viewMonth == 11) { viewMonth = 0; viewYear += 1 } else viewMonth += 1
                            },
                            onSelectDate = { selectedDate = it },
                            modifier = Modifier.weight(1.1f)
                        )
                        TimeRangeSteppersPane(
                            fromTime = fromTime,
                            toTime = toTime,
                            isValid = isValid,
                            onFromChange = { fromTime = it },
                            onToChange = { toTime = it },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                } else {
                    CalendarPane(
                        viewYear = viewYear,
                        viewMonth = viewMonth,
                        selectedDate = selectedDate,
                        onPrevMonth = {
                            if (viewMonth == 0) { viewMonth = 11; viewYear -= 1 } else viewMonth -= 1
                        },
                        onNextMonth = {
                            if (viewMonth == 11) { viewMonth = 0; viewYear += 1 } else viewMonth += 1
                        },
                        onSelectDate = { selectedDate = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    TimeRangeSteppersPane(
                        fromTime = fromTime,
                        toTime = toTime,
                        isValid = isValid,
                        onFromChange = { fromTime = it },
                        onToChange = { toTime = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        border = BorderStroke(0.75.dp, VmsColors.BorderRim),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel", color = VmsColors.InkSecondary)
                    }
                    Button(
                        onClick = {
                            if (isValid) onConfirm(PlaybackRange(selectedDate, fromTime, toTime))
                        },
                        enabled = isValid,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VmsColors.InkPrimary,
                            contentColor = VmsColors.BgCanvas,
                            disabledContainerColor = VmsColors.BgSubtle,
                            disabledContentColor = VmsColors.InkTertiary
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("set_time_apply_button")
                    ) {
                        Text("Start Playback", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarPane(
    viewYear: Int,
    viewMonth: Int,
    selectedDate: PlaybackDate,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (PlaybackDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val cells = remember(viewYear, viewMonth) { PlaybackCatalog.calendarCells(viewYear, viewMonth) }
    val today = PlaybackCatalog.REFERENCE_TODAY

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = VmsColors.BgSubtle,
        border = BorderStroke(0.5.dp, VmsColors.Hairline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onPrevMonth, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = VmsColors.InkPrimary)
                }
                Text(
                    text = "${MONTH_NAMES[viewMonth]} $viewYear",
                    style = MaterialTheme.typography.titleSmall,
                    color = VmsColors.InkPrimary
                )
                IconButton(onClick = onNextMonth, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = VmsColors.InkPrimary)
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAYS.forEach { wd ->
                    Text(
                        text = wd,
                        style = VmsMonoStyle.copy(fontSize = 10.sp),
                        color = VmsColors.InkTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val rows = cells.chunked(7)
            rows.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val date = week.getOrNull(col)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (date != null) {
                                val isSel = date == selectedDate
                                val isToday = date == today
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isSel) VmsColors.BrandCrimson else Color.Transparent)
                                        .let { m ->
                                            if (isToday && !isSel) m.border(1.dp, VmsColors.BorderStrong, CircleShape) else m
                                        }
                                        .clickable { onSelectDate(date) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = date.day.toString(),
                                        style = VmsMonoStyle.copy(fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium),
                                        color = if (isSel) Color.White else VmsColors.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeRangeSteppersPane(
    fromTime: PlaybackTime,
    toTime: PlaybackTime,
    isValid: Boolean,
    onFromChange: (PlaybackTime) -> Unit,
    onToChange: (PlaybackTime) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = VmsColors.BgSubtle,
        border = BorderStroke(0.5.dp, VmsColors.Hairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeBlockStepper(
                    title = "FROM",
                    time = fromTime,
                    tagPrefix = "from",
                    onChange = onFromChange
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(92.dp)
                        .background(VmsColors.Hairline)
                )
                TimeBlockStepper(
                    title = "TO",
                    time = toTime,
                    tagPrefix = "to",
                    onChange = onToChange
                )
            }

            if (isValid) {
                Surface(shape = CircleShape, color = VmsColors.LiveEmeraldSoft) {
                    Text(
                        text = "Duration · ${PlaybackCatalog.formatDurationLabel(fromTime, toTime)}",
                        style = VmsMonoStyle.copy(fontSize = 11.sp),
                        color = VmsColors.LiveEmeraldInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            } else {
                Surface(shape = CircleShape, color = VmsColors.AccentSoft) {
                    Text(
                        text = "End time must be after start time",
                        style = MaterialTheme.typography.labelMedium,
                        color = VmsColors.AccentInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeBlockStepper(
    title: String,
    time: PlaybackTime,
    tagPrefix: String,
    onChange: (PlaybackTime) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = VmsMonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
            color = VmsColors.InkTertiary
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ReversedDigitStepper(
                value = time.hour,
                maxExclusive = 24,
                label = "$title hour",
                tagPrefix = "${tagPrefix}_hour",
                onValueChange = { h -> onChange(time.copy(hour = h)) }
            )
            Text(
                text = ":",
                style = VmsMonoStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = VmsColors.InkSecondary
            )
            ReversedDigitStepper(
                value = time.minute,
                maxExclusive = 60,
                label = "$title minute",
                tagPrefix = "${tagPrefix}_min",
                onValueChange = { m -> onChange(time.copy(minute = m)) }
            )
        }
    }
}

/**
 * STRICT M-DIS STEPPER:
 * - Top ▲ DECREASES value (-1 with wrap)
 * - Middle digit box is NON-CLICKABLE and NON-FOCUSABLE
 * - Bottom ▼ INCREASES value (+1 with wrap)
 */
@Composable
private fun ReversedDigitStepper(
    value: Int,
    maxExclusive: Int,
    label: String,
    tagPrefix: String,
    onValueChange: (Int) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Top ▲ = DECREASE (-1)
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .clickable {
                    val next = (value - 1 + maxExclusive) % maxExclusive
                    onValueChange(next)
                }
                .testTag("${tagPrefix}_up_decrease"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = "Decrease $label",
                tint = VmsColors.InkPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        // Read-only digit box: STRICTLY NO clickable / NO focusable modifier
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0E0E14))
                .border(0.75.dp, VmsColors.BorderRim, RoundedCornerShape(10.dp))
                .testTag("${tagPrefix}_value_readonly"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format(Locale.US, "%02d", value),
                style = VmsMonoStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = VmsColors.InkPrimary
            )
        }

        // Bottom ▼ = INCREASE (+1)
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .clickable {
                    val next = (value + 1) % maxExclusive
                    onValueChange(next)
                }
                .testTag("${tagPrefix}_down_increase"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = "Increase $label",
                tint = VmsColors.InkPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
