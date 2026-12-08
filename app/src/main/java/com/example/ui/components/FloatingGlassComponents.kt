package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AiEngineId
import com.example.data.AppTab
import com.example.ui.theme.VmsColors

/**
 * Floating frosted-glass 40dp visual circle inside a 48dp accessible touch target.
 */
@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    activeTint: Color? = null,
    testTag: String? = null
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = activeTint?.copy(alpha = 0.22f) ?: VmsColors.BgGlassPill,
            border = BorderStroke(
                width = 0.75.dp,
                color = activeTint?.copy(alpha = 0.55f) ?: VmsColors.BorderRim
            ),
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = activeTint ?: VmsColors.InkPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(VmsColors.BrandCrimson)
                    .border(1.dp, VmsColors.BgCanvas, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    height: Dp = 40.dp,
    borderColor: Color = VmsColors.BorderRim,
    containerColor: Color = VmsColors.BgGlassPill,
    contentPaddingHorizontal: Dp = 12.dp,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .let { m -> if (onClick != null) m.clickable(role = Role.Button, onClick = onClick) else m },
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(0.75.dp, borderColor),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = contentPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
fun PulsingLiveDot(
    color: Color = VmsColors.LiveEmerald,
    size: Dp = 7.dp,
    active: Boolean = true
) {
    val infinite = rememberInfiniteTransition(label = "liveDot")
    val alpha by infinite.animateFloat(
        initialValue = if (active) 0.4f else 0.45f,
        targetValue = if (active) 1f else 0.45f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "dotAlpha"
    )
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha))
    )
}

/**
 * Portrait Floating Bottom Capsule Dock (Live | Playback | AI) with animated white sliding pill.
 */
@Composable
fun FloatingBottomCapsuleDock(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = AppTab.entries
    val activeIdx = tabs.indexOf(activeTab).coerceAtLeast(0)

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .width(268.dp)
                .height(52.dp),
            shape = CircleShape,
            color = VmsColors.BgGlassStrong,
            border = BorderStroke(0.75.dp, VmsColors.BorderRim),
            shadowElevation = 14.dp
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val segmentWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = segmentWidth * activeIdx,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "dockIndicator"
                )

                // Sliding white pill indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(VmsColors.InkPrimary)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    tabs.forEach { tab ->
                        val selected = tab == activeTab
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) VmsColors.BgCanvas else VmsColors.InkSecondary,
                            label = "tabColor"
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("nav_tab_${tab.name.lowercase()}")
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab
                                ) { onSelectTab(tab) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tabIcon(tab),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tab.label,
                                color = contentColor,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Landscape Right Floating Icon-Only Liquid-Glass Navigation Rail.
 */
@Composable
fun FloatingLandscapeNavRail(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = AppTab.entries
    Surface(
        modifier = modifier
            .padding(end = 10.dp)
            .width(48.dp),
        shape = RoundedCornerShape(24.dp),
        color = VmsColors.BgGlassStrong,
        border = BorderStroke(0.75.dp, VmsColors.BorderRim),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            tabs.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("nav_rail_${tab.name.lowercase()}")
                        .clip(CircleShape)
                        .background(if (selected) VmsColors.InkPrimary else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelectTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.label,
                        tint = if (selected) VmsColors.BgCanvas else VmsColors.InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.LIVE -> Icons.Filled.Videocam
    AppTab.PLAYBACK -> Icons.Filled.History
    AppTab.AI -> Icons.Filled.AutoAwesome
}

@Composable
fun AiEngineIcon(engineId: AiEngineId): ImageVector = when (engineId) {
    AiEngineId.FACE -> Icons.Filled.Face
    AiEngineId.VEHICLE -> Icons.Outlined.DirectionsCar
    AiEngineId.OBJECT -> Icons.Outlined.Category
    AiEngineId.PPE -> Icons.Filled.Security
    AiEngineId.AREA -> Icons.Filled.PinDrop
    AiEngineId.COUNT -> Icons.Filled.Tag
    AiEngineId.FIRE -> Icons.Filled.LocalFireDepartment
}

@Composable
fun VmsToastOverlay(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        if (message != null) {
            Surface(
                shape = CircleShape,
                color = VmsColors.BgGlassStrong,
                border = BorderStroke(0.75.dp, VmsColors.BorderStrong),
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(VmsColors.BrandCrimson)
                    )
                    Text(
                        text = message,
                        color = VmsColors.InkPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ShutterFlashOverlay(flashNonce: Int) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(flashNonce) {
        if (flashNonce > 0) {
            alpha.snapTo(0.82f)
            alpha.animateTo(0f, tween(340))
        }
    }
    if (alpha.value > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = alpha.value))
        )
    }
}

@Composable
fun BrandShieldBadge(modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val cornerRadius = (size.value * 0.28f).dp
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.12f),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_dide_negar_logo),
                contentDescription = "Dide Negar VMS logo",
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
