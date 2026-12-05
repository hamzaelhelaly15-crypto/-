package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MoneyMath
import com.example.data.model.AssetCategory
import com.example.domain.AlertSeverity
import com.example.ui.components.ExecutiveHeroBanner
import com.example.ui.components.FinancialKpiCard
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonIconBadge
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle

@Composable
fun DashboardScreen(
    bundle: FinanceDashboardBundle,
    onOpenInitialInventory: () -> Unit = {},
    onAddTransaction: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenCostControl: () -> Unit = {},
    onOpenContacts: () -> Unit = {},
    onOpenReports: () -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    onOpenVoiceMic: () -> Unit = onOpenAiAssistant,
    onPickReportFile: () -> Unit = onOpenAiAssistant
) {
    val overview = bundle.overview
    val receivablesMinor = remember(bundle.contacts, bundle.projectSummaries, bundle.assets) {
        bundle.contacts.filter { it.remainingBalanceMinor > 0L }.sumOf { it.remainingBalanceMinor } +
            bundle.projectSummaries.sumOf { it.remainingReceivableMinor } +
            bundle.assets.filter {
                it.category == AssetCategory.CUSTOMER_RECEIVABLE.name ||
                    it.category == AssetCategory.INDIVIDUAL_RECEIVABLE.name
            }.sumOf { it.valueMinor }
    }
    val netEstimatedMinor = remember(overview, receivablesMinor) {
        overview.totalCashAvailableMinor + receivablesMinor - overview.totalLiabilitiesMinor
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        // Simple Hero Banner
        item {
            ExecutiveHeroBanner(
                title = "المتاح الآن",
                subtitle = "سجّل بالمايك أو ارفع أي ملف تقرير وكل شيء يتصنّف تلقائياً",
                primaryMetricLabel = "إجمالي الرصيد المتاح حالياً",
                primaryMetricValue = MoneyMath.formatMoney(overview.totalCashAvailableMinor),
                secondaryMetricLabel = "الصافي التقديري (المتاح + لينا - علينا)",
                secondaryMetricValue = MoneyMath.formatMoney(netEstimatedMinor)
            )
        }

        // Primary 1-Tap Action Strip: Smart Mic + Quick Add + Upload Report File
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                ) {
                    Button(
                        onClick = onOpenVoiceMic,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(FinanceDimens.PrimaryActionButtonSize)
                            .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 6.dp)
                            .testTag("dashboard_voice_mic_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color(0xFF070A14)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "المايك الذكي",
                            modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("المايك الذكي", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = onAddTransaction,
                        modifier = Modifier
                            .weight(1f)
                            .height(FinanceDimens.PrimaryActionButtonSize)
                            .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                            .testTag("dashboard_add_tx_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "تسجيل سريع",
                            modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تسجيل سريع", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = onPickReportFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .neonOutwardPop(BrightGold, cornerRadius = 10.dp, elevation = 4.dp)
                        .testTag("dashboard_upload_report_btn"),
                    border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.72f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = BrightGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "رفع / تحليل ملف تقرير خارجي (PDF / Excel / Word / صورة / نص)",
                        color = BrightGold,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Clean 2x2 Plain-Language KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                FinancialKpiCard(
                    title = "اللي داخل",
                    value = MoneyMath.formatMoney(overview.combinedIncomeEliminatedMinor),
                    subtitle = "مقبوضات وإيرادات",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = ProfitGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTransactions
                )
                FinancialKpiCard(
                    title = "اللي خارج",
                    value = MoneyMath.formatMoney(overview.combinedExpenseEliminatedMinor),
                    subtitle = "مدفوعات ومصروفات",
                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                    accentColor = BrightGold,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTransactions
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                FinancialKpiCard(
                    title = "حساب لينا",
                    value = MoneyMath.formatMoney(receivablesMinor),
                    subtitle = "فلوس لنا عند الغير",
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = ElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenContacts
                )
                FinancialKpiCard(
                    title = "اللي علينا",
                    value = MoneyMath.formatMoney(overview.totalLiabilitiesMinor),
                    subtitle = "${bundle.prioritizedDebts.size} دين / التزام",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    accentColor = LossRed,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebts
                )
            }
        }

        // Per-Person Account Report Shortcut Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ElectricBlue,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinanceDimens.CardInnerPadding),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        NeonIconBadge(
                            icon = Icons.Default.Groups,
                            tint = ElectricBlue,
                            size = FinanceDimens.CardIconContainerSize,
                            iconSize = FinanceDimens.CardIconSize,
                            cornerRadius = FinanceDimens.CardIconCornerRadius
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "تقرير حساب كل شخص",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${bundle.contacts.size} جهة • كشف مستقل لكل شخص",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onOpenContacts,
                            modifier = Modifier.height(34.dp),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text("الأشخاص", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onOpenReports,
                            modifier = Modifier.height(34.dp),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Summarize, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("التقارير", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                        }
                    }
                }
            }
        }

        // Calm Status / Alerts Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (bundle.alerts.isNotEmpty()) BrightGold else ProfitGreen,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(
                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                if (bundle.alerts.isEmpty()) Icons.Default.CheckCircle else Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (bundle.alerts.isEmpty()) ProfitGreen else BrightGold,
                                modifier = Modifier.size(FinanceDimens.CardIconSize)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (bundle.alerts.isEmpty()) "الحالة المالية" else "متابعات وتنبيهات (${bundle.alerts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (bundle.alerts.isNotEmpty()) {
                            OutlinedButton(onClick = onOpenAlerts, modifier = Modifier.height(32.dp), shape = RoundedCornerShape(9.dp)) {
                                Text("عرض الكل", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (bundle.alerts.isEmpty()) {
                        Text(
                            text = "كل الأمور مستقرة حالياً — لا توجد مواعيد متأخرة أو تنبيهات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary
                        )
                    } else {
                        bundle.alerts.take(2).forEach { alert ->
                            Surface(
                                color = if (alert.severity == AlertSeverity.CRITICAL) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (alert.severity == AlertSeverity.CRITICAL) LossRed else BrightGold,
                                        modifier = Modifier.size(FinanceDimens.CardIconSize)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(alert.titleAr, style = MaterialTheme.typography.labelLarge, color = NeonTextPrimary)
                                        Text(alert.messageAr, style = MaterialTheme.typography.bodySmall, color = NeonTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Open Full AI Assistant Chat Shortcut
        item {
            OutlinedButton(
                onClick = onOpenAiAssistant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 4.dp),
                border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.72f)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("فتح المساعد الذكي وسجل التحليلات", color = NeonTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
