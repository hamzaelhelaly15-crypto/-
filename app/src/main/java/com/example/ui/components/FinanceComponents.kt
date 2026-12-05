package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.MoneyMath
import com.example.data.sync.SyncStatusSummary
import com.example.data.sync.SyncVisualState
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedContainer
import com.example.ui.theme.NeonBackground
import com.example.ui.theme.NeonGlassSurface
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.OnWarningAmberContainer
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import kotlin.math.max

@Composable
fun CrispCompanyLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String = "شعار الشركة الوطنية اللوجستية"
) {
    val logoBitmap = ImageBitmap.imageResource(id = R.drawable.ic_company_logo)
    Image(
        bitmap = logoBitmap,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.High,
        modifier = modifier.size(size)
    )
}

@Composable
fun NeonScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .background(NeonBackground)
            .drawBehind {
                // Crisp edge-only ambient glow so middle cards and text remain razor-sharp
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(RoyalPurple.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.04f),
                        radius = size.maxDimension * 0.34f
                    ),
                    radius = size.maxDimension * 0.34f,
                    center = Offset(size.width * 0.92f, size.height * 0.04f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricBlue.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.94f),
                        radius = size.maxDimension * 0.34f
                    ),
                    radius = size.maxDimension * 0.34f,
                    center = Offset(size.width * 0.08f, size.height * 0.94f)
                )
            }
    ) {
        content()
    }
}

fun Modifier.neonOutwardPop(
    accentColor: Color,
    cornerRadius: Dp = 16.dp,
    elevation: Dp = 10.dp
): Modifier = this.shadow(
    elevation = elevation,
    shape = RoundedCornerShape(cornerRadius),
    clip = false,
    ambientColor = accentColor.copy(alpha = 0.72f),
    spotColor = accentColor.copy(alpha = 0.68f)
)

@Composable
fun NeonGlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = ElectricBlue,
    cornerRadius: Dp = FinanceDimens.CardCornerRadius,
    containerColor: Color = NeonGlassSurface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.88f),
            ElectricBlue.copy(alpha = 0.58f),
            RoyalPurple.copy(alpha = 0.52f)
        )
    )
    Card(
        modifier = modifier
            .neonOutwardPop(accentColor = accentColor, cornerRadius = cornerRadius, elevation = 6.dp)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.10f),
                        0.28f to Color.Transparent,
                        1.0f to accentColor.copy(alpha = 0.04f)
                    )
                )
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun NeonIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = FinanceDimens.CardIconContainerSize,
    iconSize: Dp = FinanceDimens.CardIconSize,
    cornerRadius: Dp = FinanceDimens.CardIconCornerRadius,
    contentDescription: String? = null
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .size(size)
            .neonOutwardPop(accentColor = tint, cornerRadius = cornerRadius, elevation = 3.dp),
        shape = shape,
        color = tint.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.62f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun SyncStatusBadge(
    syncStatus: SyncStatusSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgColor, fgColor, icon, label) = when (syncStatus.visualState) {
        SyncVisualState.LOCAL_ONLY -> Quad(
            ElectricBlueContainer.copy(alpha = 0.85f),
            ElectricBlue,
            Icons.Default.CloudDone,
            "محلي آمن"
        )
        SyncVisualState.SYNCED -> Quad(
            ProfitGreenContainer.copy(alpha = 0.85f),
            ProfitGreen,
            Icons.Default.CloudDone,
            "متصل"
        )
        SyncVisualState.SYNCING -> Quad(
            ElectricBlueContainer.copy(alpha = 0.85f),
            ElectricBlue,
            Icons.Default.CloudSync,
            "مزامنة..."
        )
        SyncVisualState.PENDING -> Quad(
            WarningAmberContainer,
            OnWarningAmberContainer,
            Icons.Default.CloudQueue,
            "معلّق (${syncStatus.pendingCount})"
        )
        SyncVisualState.OFFLINE -> Quad(
            Color(0xFF1D243C),
            NeonTextSecondary,
            Icons.Default.CloudOff,
            if (syncStatus.pendingCount > 0) "محلي (${syncStatus.pendingCount})" else "غير متصل"
        )
        SyncVisualState.FAILED -> Quad(
            LossRedContainer,
            LossRed,
            Icons.Default.SyncProblem,
            "فشل (${syncStatus.failedCount})"
        )
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(50.dp),
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.45f)),
        modifier = modifier.testTag("sync_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = syncStatus.visualState.arabicLabel,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun ExecutiveHeroBanner(
    title: String,
    subtitle: String,
    primaryMetricLabel: String,
    primaryMetricValue: String,
    secondaryMetricLabel: String,
    secondaryMetricValue: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .neonOutwardPop(accentColor = RoyalPurple, cornerRadius = FinanceDimens.HeroCornerRadius, elevation = 6.dp),
        shape = RoundedCornerShape(FinanceDimens.HeroCornerRadius),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            1.1.dp,
            Brush.linearGradient(
                listOf(RoyalPurple.copy(alpha = 0.85f), ElectricBlue.copy(alpha = 0.80f), BrightGold.copy(alpha = 0.60f))
            )
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xE61F103D),
                        Color(0xE6121C38),
                        Color(0xE60B243B)
                    )
                )
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(RoyalPurple, ElectricBlue, BrightGold)
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = NeonTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = BrightGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "EGP",
                            color = BrightGold,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = primaryMetricLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonTextSecondary
                    )
                    Text(
                        text = primaryMetricValue,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = secondaryMetricLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = secondaryMetricValue,
                            style = MaterialTheme.typography.labelLarge,
                            color = BrightGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FinancialKpiCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color = RoyalPurple,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    NeonGlassCard(
        modifier = modifier,
        accentColor = accentColor,
        cornerRadius = FinanceDimens.CardCornerRadius,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonIconBadge(
                    icon = icon,
                    tint = accentColor,
                    size = FinanceDimens.CardIconContainerSize,
                    iconSize = FinanceDimens.CardIconSize,
                    cornerRadius = FinanceDimens.CardIconCornerRadius
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = NeonTextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FinancialComparisonChart(
    assetsMinor: Long,
    liabilitiesMinor: Long,
    incomeMinor: Long,
    expenseMinor: Long,
    modifier: Modifier = Modifier
) {
    val maxVal = listOf(assetsMinor, liabilitiesMinor, incomeMinor, expenseMinor, 1L)
        .maxOf { kotlin.math.abs(it) }
        .toFloat()

    NeonGlassCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = RoyalPurple,
        cornerRadius = FinanceDimens.CardCornerRadius
    ) {
        Column(
            modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "المؤشر المالي المرئي",
                style = MaterialTheme.typography.titleSmall,
                color = NeonTextPrimary
            )
            val bars = listOf(
                Triple("إجمالي الأصول", assetsMinor.coerceAtLeast(0L), ElectricBlue),
                Triple("إجمالي الالتزامات", liabilitiesMinor.coerceAtLeast(0L), LossRed),
                Triple("الإيرادات التشغيلية", incomeMinor.coerceAtLeast(0L), ProfitGreen),
                Triple("المصروفات التشغيلية", expenseMinor.coerceAtLeast(0L), BrightGold)
            )
            bars.forEach { (label, amount, color) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = MoneyMath.formatMoney(amount),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = color,
                            maxLines = 1
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    ) {
                        drawRoundRect(
                            color = Color(0x28FFFFFF),
                            cornerRadius = CornerRadius(5f, 5f),
                            size = size
                        )
                        val ratio = if (maxVal > 0f) (amount.toFloat() / maxVal).coerceIn(0f, 1f) else 0f
                        if (ratio > 0f) {
                            drawRoundRect(
                                color = color,
                                cornerRadius = CornerRadius(5f, 5f),
                                size = Size(width = max(size.width * ratio, 8f), height = size.height),
                                topLeft = Offset.Zero
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyFinanceState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "empty_state_action"
) {
    NeonGlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = ElectricBlue,
        cornerRadius = FinanceDimens.CardCornerRadius
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinanceDimens.CardInnerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeonIconBadge(
                icon = icon,
                tint = ElectricBlue,
                size = FinanceDimens.CardIconContainerSize,
                iconSize = FinanceDimens.CardIconSize,
                cornerRadius = FinanceDimens.CardIconCornerRadius
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = NeonTextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = NeonTextSecondary
            )
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag(testTag),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ClearImeOnDispose() {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    DisposableEffect(focusManager, keyboardController) {
        onDispose {
            runCatching {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
        }
    }
}

@Composable
fun rememberSafeImeAction(action: () -> Unit): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentAction by rememberUpdatedState(action)
    return remember(focusManager, keyboardController) {
        {
            runCatching {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
            currentAction()
        }
    }
}

@Composable
fun ConfirmSensitiveActionDialog(
    title: String,
    message: String,
    confirmLabel: String = "تأكيد التنفيذ",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ClearImeOnDispose()
    val safeConfirm = rememberSafeImeAction(onConfirm)
    val safeDismiss = rememberSafeImeAction(onDismiss)
    AlertDialog(
        onDismissRequest = safeDismiss,
        icon = {
            Icon(Icons.Default.Warning, contentDescription = null, tint = LossRed)
        },
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = safeConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = LossRed),
                modifier = Modifier.testTag("confirm_sensitive_action")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = safeDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun <T> DropdownSelectorField(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val openMenu = {
        runCatching {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        expanded = true
    }
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = {
                Icon(Icons.Default.ArrowDropDown, contentDescription = "اختيار")
            },
            modifier = Modifier
                .fillMaxWidth()
                .let { if (enabled) it.clickable { openMenu() } else it }
        )
        if (enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable { openMenu() }
            )
        }
        DropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, display) ->
                DropdownMenuItem(
                    text = { Text(display) },
                    onClick = {
                        expanded = false
                        onSelected(value)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    dateMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val safeOpen = rememberSafeImeAction { showPicker = true }
    OutlinedButton(
        onClick = safeOpen,
        modifier = modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(Icons.Default.CalendarMonth, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("$label: ${MoneyMath.formatDate(dateMillis)}")
    }
    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis.takeIf { it > 0L } ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let(onDateSelected)
                        showPicker = false
                    }
                ) { Text("اختيار") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
