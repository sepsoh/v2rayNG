package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.colorFabActive
import com.v2ray.ang.ui.mobile.compose.colorPing
import com.v2ray.ang.ui.mobile.compose.colorPingRed
import com.v2ray.ang.ui.mobile.main.MainStatus

private val BUTTON_OUTER_SIZE = 224.dp
private val BUTTON_HALO_SIZE = 192.dp
private val BUTTON_SPINNER_SIZE = 182.dp
private val BUTTON_CORE_SIZE = 168.dp
private val CARD_MAX_WIDTH = 420.dp
private val CONNECTED_BUTTON_COLOR = Color(0xFF008A5C)
private val CONNECTED_BORDER_COLOR = Color(0xFF34D399)
private val IDLE_DARK_BUTTON_COLOR = Color(0xFF2B2A30)
private val IDLE_LIGHT_BUTTON_COLOR = Color(0xFF212026)

@Composable
internal fun MainConnectPanel(
    status: MainStatus,
    displayText: String,
    isRunning: Boolean,
    isConnecting: Boolean,
    isTesting: Boolean,
    isDarkTheme: Boolean,
    selectedServer: ServerRowUiModel?,
    isUpdatingSubscription: Boolean,
    backgroundWorkerEnabled: Boolean,
    onToggleBackgroundWorker: (Boolean) -> Unit,
    onToggleService: () -> Unit,
    onTestCurrentServer: () -> Unit,
    onOpenServers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isBusy = isConnecting || isTesting
    val activeAccent = when {
        isRunning -> CONNECTED_BUTTON_COLOR
        isBusy -> colorFabActive
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val buttonContainerColor by animateColorAsState(
        targetValue = when {
            isRunning -> CONNECTED_BUTTON_COLOR
            isBusy -> colorFabActive
            isDarkTheme -> IDLE_DARK_BUTTON_COLOR
            else -> IDLE_LIGHT_BUTTON_COLOR
        },
        animationSpec = tween(durationMillis = 280),
        label = "ConnectButtonColor"
    )
    val buttonBorderColor by animateColorAsState(
        targetValue = when {
            isRunning -> CONNECTED_BORDER_COLOR.copy(alpha = 0.65f)
            isBusy -> colorFabActive.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkTheme) 0.5f else 0.3f)
        },
        animationSpec = tween(durationMillis = 280),
        label = "ConnectButtonBorder"
    )

    val statusBadgeText = when {
        isConnecting -> stringResource(R.string.status_connecting)
        isTesting -> stringResource(R.string.connection_test_testing)
        isRunning -> stringResource(R.string.connection_connected_tv)
        else -> stringResource(R.string.connection_not_connected)
    }
    val buttonAccDescription = stringResource(
        if (isRunning) R.string.acc_stop else R.string.acc_start
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            StatusBadgePill(
                text = statusBadgeText,
                dotColor = when {
                    isRunning -> colorPing
                    isBusy -> colorFabActive
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            Box(
                modifier = Modifier.size(BUTTON_OUTER_SIZE),
                contentAlignment = Alignment.Center
            ) {
                if (isRunning || isBusy) {
                    val pulseTransition = rememberInfiniteTransition(label = "ConnectPulse")
                    val pulseScale by pulseTransition.animateFloat(
                        initialValue = 0.92f,
                        targetValue = 1.08f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "PulseScale"
                    )
                    val pulseAlpha by pulseTransition.animateFloat(
                        initialValue = 0.28f,
                        targetValue = 0.06f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "PulseAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .size(BUTTON_OUTER_SIZE)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                            .clip(CircleShape)
                            .background(activeAccent.copy(alpha = pulseAlpha))
                    )
                }

                Box(
                    modifier = Modifier
                        .size(BUTTON_HALO_SIZE)
                        .clip(CircleShape)
                        .background(
                            activeAccent.copy(
                                alpha = if (isRunning || isBusy) 0.16f else 0.14f
                            )
                        )
                )

                val spinnerRotation = if (isBusy) {
                    val spinTransition = rememberInfiniteTransition(label = "ConnectSpinner")
                    val angle by spinTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1050, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "SpinnerRotation"
                    )
                    angle
                } else {
                    0f
                }

                if (isBusy) {
                    val ringColor = if (isRunning) CONNECTED_BORDER_COLOR else Color(0xFFFFD54F)
                    Canvas(
                        modifier = Modifier
                            .size(BUTTON_SPINNER_SIZE)
                            .graphicsLayer { rotationZ = spinnerRotation }
                    ) {
                        val strokeWidth = 4.5.dp.toPx()
                        drawArc(
                            color = ringColor.copy(alpha = 0.20f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.55f to ringColor.copy(alpha = 0.5f),
                                0.85f to Color.White,
                                1.0f to ringColor,
                            ),
                            startAngle = 0f,
                            sweepAngle = 240f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }

                Surface(
                    onClick = onToggleService,
                    enabled = !isConnecting,
                    shape = CircleShape,
                    color = buttonContainerColor,
                    border = BorderStroke(2.dp, buttonBorderColor),
                    shadowElevation = if (isRunning || isConnecting) 14.dp else 8.dp,
                    modifier = Modifier
                        .size(BUTTON_CORE_SIZE)
                        .semantics { contentDescription = buttonAccDescription }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.size(72.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isConnecting) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationZ = -spinnerRotation }
                                ) {
                                    val strokeWidth = 3.dp.toPx()
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.24f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth)
                                    )
                                    drawArc(
                                        color = Color.White,
                                        startAngle = 0f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_power_24dp),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(52.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                when {
                                    isConnecting -> R.string.status_connecting
                                    isRunning -> R.string.action_disconnect
                                    else -> R.string.nav_connect
                                }
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val showDetailPill = isRunning || isBusy || status is MainStatus.ConnectionTest
            if (showDetailPill) {
                Surface(
                    onClick = onTestCurrentServer,
                    enabled = isRunning,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.widthIn(max = CARD_MAX_WIDTH)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isRunning) {
                            Icon(
                                painter = painterResource(R.drawable.ic_stopwatch_24dp),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.action_tap_to_connect),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            SelectedServerCard(
                selectedServer = selectedServer,
                isRunning = isRunning,
                isUpdatingSubscription = isUpdatingSubscription,
                onClick = onOpenServers
            )

            Spacer(modifier = Modifier.height(12.dp))

            BackgroundWorkerToggleCard(
                enabled = backgroundWorkerEnabled,
                onToggle = onToggleBackgroundWorker,
            )
        }
    }
}

@Composable
private fun StatusBadgePill(
    text: String,
    dotColor: Color,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectedServerCard(
    selectedServer: ServerRowUiModel?,
    isRunning: Boolean,
    isUpdatingSubscription: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        tonalElevation = 2.dp,
        modifier = Modifier
            .widthIn(max = CARD_MAX_WIDTH)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isRunning -> colorPing
                            selectedServer != null -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (selectedServer != null) {
                    Text(
                        text = selectedServer.remarks,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedServer.typeDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorConfigType,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (selectedServer.testDelayMillis != 0L) {
                            Text(
                                text = stringResource(
                                    R.string.server_test_delay_value,
                                    selectedServer.testDelayMillis
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selectedServer.testDelayMillis < 0L) colorPingRed else colorPing,
                                maxLines = 1
                            )
                        }
                    }
                } else if (isUpdatingSubscription) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.status_loading_subscription),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.label_no_config_selected),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                painter = painterResource(R.drawable.ic_dns_24dp),
                contentDescription = stringResource(R.string.title_server),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun BackgroundWorkerToggleCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onToggle(!enabled) },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        tonalElevation = 1.dp,
        modifier = Modifier
            .widthIn(max = CARD_MAX_WIDTH)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.title_background_worker),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        if (enabled) R.string.desc_background_worker_on
                        else R.string.desc_background_worker_off
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}
