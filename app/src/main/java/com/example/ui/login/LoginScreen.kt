package com.example.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ZagrosGateway
import com.example.ui.components.BrandShieldBadge
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.AuthUiState
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun LoginScreen(
    state: AuthUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCaptchaInputChange: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onLoginClick: () -> Unit
) {
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.shakeNonce) {
        if (state.shakeNonce > 0) {
            for (dx in listOf(-14f, 14f, -10f, 10f, -5f, 5f, 0f)) {
                shakeOffset.animateTo(dx, tween(45))
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.BgCanvas)
            .statusBarsPadding()
            .imePadding()
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

        // Subtle crimson & cobalt ambient radial aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(VmsColors.BrandCrimson.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.5f, size.height * 0.16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(VmsColors.InfoSky.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.85f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.85f, size.height * 0.85f)
            )
        }

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                LoginBrandColumn(
                    modifier = Modifier.weight(0.95f),
                    centered = false
                )
                LoginFormCard(
                    state = state,
                    shakePx = shakeOffset.value.roundToInt(),
                    onUsernameChange = onUsernameChange,
                    onPasswordChange = onPasswordChange,
                    onCaptchaInputChange = onCaptchaInputChange,
                    onRefreshCaptcha = onRefreshCaptcha,
                    onLoginClick = onLoginClick,
                    modifier = Modifier
                        .weight(1.05f)
                        .verticalScroll(rememberScrollState())
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LoginBrandColumn(centered = true)
                Spacer(Modifier.height(28.dp))
                LoginFormCard(
                    state = state,
                    shakePx = shakeOffset.value.roundToInt(),
                    onUsernameChange = onUsernameChange,
                    onPasswordChange = onPasswordChange,
                    onCaptchaInputChange = onCaptchaInputChange,
                    onRefreshCaptcha = onRefreshCaptcha,
                    onLoginClick = onLoginClick,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }
        }
    }
}

@Composable
private fun LoginBrandColumn(
    centered: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    ) {
        BrandShieldBadge(size = 74.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            color = VmsColors.InkPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = VmsColors.InkSecondary
        )
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = CircleShape,
            color = VmsColors.BgSubtle,
            border = BorderStroke(0.75.dp, VmsColors.BorderRim)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulsingLiveDot(color = VmsColors.LiveEmerald, size = 7.dp)
                Text(
                    text = ZagrosGateway.HOST,
                    style = VmsMonoStyle.copy(fontSize = 11.sp),
                    color = VmsColors.InkSecondary
                )
            }
        }
    }
}

@Composable
private fun LoginFormCard(
    state: AuthUiState,
    shakePx: Int,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCaptchaInputChange: (String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var passwordVisible by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(shakePx, 0) },
        shape = RoundedCornerShape(24.dp),
        color = VmsColors.BgGlass,
        border = BorderStroke(0.75.dp, VmsColors.BorderRim),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = VmsColors.BgSubtle,
                unfocusedContainerColor = VmsColors.BgSubtle,
                focusedBorderColor = VmsColors.BorderStrong,
                unfocusedBorderColor = VmsColors.BorderRim,
                focusedTextColor = VmsColors.InkPrimary,
                unfocusedTextColor = VmsColors.InkPrimary,
                focusedLabelColor = VmsColors.InkSecondary,
                unfocusedLabelColor = VmsColors.InkTertiary,
                cursorColor = VmsColors.BrandCrimson
            )

            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                label = { Text(stringResource(R.string.login_username_label)) },
                leadingIcon = {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = VmsColors.InkSecondary, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_username_input")
            )

            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = { Text(stringResource(R.string.login_password_label)) },
                leadingIcon = {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = VmsColors.InkSecondary, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.testTag("login_toggle_password")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(R.string.cd_toggle_password),
                            tint = VmsColors.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = if (state.captchaRequired) ImeAction.Next else ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (!state.captchaRequired) onLoginClick() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input")
            )

            // 3-fail CAPTCHA gate
            AnimatedVisibility(visible = state.captchaRequired) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CaptchaCanvasBox(
                            code = state.captchaCode,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        )
                        IconButton(
                            onClick = onRefreshCaptcha,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VmsColors.BgSubtle)
                                .border(0.75.dp, VmsColors.BorderRim, RoundedCornerShape(14.dp))
                                .testTag("login_captcha_refresh")
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh_captcha),
                                tint = VmsColors.InkPrimary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.captchaInput,
                        onValueChange = onCaptchaInputChange,
                        label = { Text(stringResource(R.string.login_captcha_label)) },
                        placeholder = { Text("Enter 8-character code", color = VmsColors.InkTertiary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        textStyle = VmsMonoStyle.copy(fontSize = 15.sp, letterSpacing = 2.sp, color = VmsColors.InkPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onLoginClick() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_captcha_input")
                    )
                }
            }

            if (state.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VmsColors.AccentSoft,
                    border = BorderStroke(0.75.dp, VmsColors.BrandCrimson.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = state.errorMessage,
                        color = VmsColors.AccentInk,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            Button(
                onClick = onLoginClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VmsColors.InkPrimary,
                    contentColor = VmsColors.BgCanvas
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_submit_button")
            ) {
                Text(
                    text = stringResource(R.string.login_cta),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Credentials: demo / m1234567",
                    style = VmsMonoStyle.copy(fontSize = 10.5.sp),
                    color = VmsColors.InkTertiary
                )
                if (state.failCount > 0 && !state.captchaRequired) {
                    Text(
                        text = "${3 - state.failCount} tries left",
                        style = VmsMonoStyle.copy(fontSize = 10.5.sp),
                        color = VmsColors.WarnAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun CaptchaCanvasBox(
    code: String,
    modifier: Modifier = Modifier
) {
    val seed = remember(code) { code.hashCode() }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF101016))
            .border(0.75.dp, VmsColors.BorderRim, RoundedCornerShape(14.dp))
    ) {
        val rng = Random(seed)
        // Interference lines
        for (i in 0 until 6) {
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(rng.nextFloat() * size.width, rng.nextFloat() * size.height),
                end = Offset(rng.nextFloat() * size.width, rng.nextFloat() * size.height),
                strokeWidth = 1.5f
            )
        }
        // Noise dots
        for (i in 0 until 28) {
            drawCircle(
                color = VmsColors.BrandCrimson.copy(alpha = 0.28f),
                radius = 1.8f,
                center = Offset(rng.nextFloat() * size.width, rng.nextFloat() * size.height)
            )
        }
        // Distorted glyphs
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#F5F5F7")
            textSize = size.height * 0.52f
            typeface = android.graphics.Typeface.MONOSPACE
            isFakeBoldText = true
        }
        val step = size.width / (code.length + 1)
        code.forEachIndexed { idx, ch ->
            val x = step * (idx + 0.65f)
            val y = size.height * 0.66f + (rng.nextFloat() - 0.5f) * 10f
            val rot = (rng.nextFloat() - 0.5f) * 28f
            drawContext.canvas.nativeCanvas.save()
            drawContext.canvas.nativeCanvas.rotate(rot, x, y)
            drawContext.canvas.nativeCanvas.drawText(ch.toString(), x, y, paint)
            drawContext.canvas.nativeCanvas.restore()
        }
    }
}
