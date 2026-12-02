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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MoneyMath
import com.example.domain.AlertSeverity
import com.example.ui.components.ExecutiveHeroBanner
import com.example.ui.components.FinancialComparisonChart
import com.example.ui.components.FinancialKpiCard
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle

private enum class DashboardViewScope(val label: String) {
    COMBINED("المجمعة"),
    COMPANY("الشركة"),
    PERSONAL("الشخصية")
}

@Composable
fun DashboardScreen(
    bundle: FinanceDashboardBundle,
    onOpenInitialInventory: () -> Unit,
    onAddTransaction: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenCostControl: () -> Unit
) {
    var selectedScope by remember { mutableStateOf(DashboardViewScope.COMBINED) }
    val overview = bundle.overview

    val metrics = remember(selectedScope, overview) {
        when (selectedScope) {
            DashboardViewScope.COMBINED -> longArrayOf(
                overview.totalCashAvailableMinor,
                overview.totalAssetsMinor,
                overview.totalLiabilitiesMinor,
                overview.combinedNetWorthMinor,
                overview.combinedIncomeEliminatedMinor,
                overview.combinedExpenseEliminatedMinor
            )
            DashboardViewScope.COMPANY -> longArrayOf(
                overview.company.cashAvailableMinor,
                overview.company.totalAssetsMinor,
                overview.company.totalLiabilitiesMinor,
                overview.company.netWorthMinor,
                overview.company.operationalIncomeMinor,
                overview.company.operationalExpenseMinor
            )
            DashboardViewScope.PERSONAL -> longArrayOf(
                overview.personal.cashAvailableMinor,
                overview.personal.totalAssetsMinor,
                overview.personal.totalLiabilitiesMinor,
                overview.personal.netWorthMinor,
                overview.personal.operationalIncomeMinor,
                overview.personal.operationalExpenseMinor
            )
        }
    }
    val cashMinor = metrics[0]
    val assetsMinor = metrics[1]
    val liabilitiesMinor = metrics[2]
    val netWorthMinor = metrics[3]
    val incomeMinor = metrics[4]
    val expenseMinor = metrics[5]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        // Scope Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardViewScope.entries.forEach { scope ->
                    FilterChip(
                        selected = selectedScope == scope,
                        onClick = { selectedScope = scope },
                        label = {
                            Text(
                                text = scope.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Guided Initial Inventory Banner when system starts completely empty
        if (bundle.isCompletelyEmpty) {
            item {
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = BrightGold,
                    cornerRadius = FinanceDimens.HeroCornerRadius,
                    containerColor = GoldContainer.copy(alpha = 0.86f)
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(FinanceDimens.CardIconSize)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ابدأ من الصفر: الجرد المالي الأولي",
                                style = MaterialTheme.typography.titleSmall,
                                color = BrightGold
                            )
                        }
                        Text(
                            text = "جميع الأرصدة تبدأ من الصفر دون بيانات افتراضية. أدخل أرصدتك النقدية والبنكية والأصول والالتزامات الحالية لتفعيل التقارير وإعادة هيكلة الديون.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnGoldContainer
                        )
                        Button(
                            onClick = onOpenInitialInventory,
                            modifier = Modifier
                                .height(FinanceDimens.PrimaryActionButtonSize)
                                .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                                .testTag("start_initial_inventory_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("بدء الجرد المالي الأولي")
                        }
                    }
                }
            }
        }

        // Executive Hero Banner
        item {
            ExecutiveHeroBanner(
                title = when (selectedScope) {
                    DashboardViewScope.COMBINED -> "المركز المالي المجمع"
                    DashboardViewScope.COMPANY -> "الشركة الوطنية اللوجستية"
                    DashboardViewScope.PERSONAL -> "الحسابات الشخصية للمالك"
                },
                subtitle = if (selectedScope == DashboardViewScope.COMBINED) {
                    "مع استبعاد التحويلات الداخلية لمنع الازدواج"
                } else {
                    "فصل محاسبي مستقل عن الذمة المالية الأخرى"
                },
                primaryMetricLabel = "صافي المركز المالي الفعلي (الأصول - الالتزامات)",
                primaryMetricValue = MoneyMath.formatMoney(netWorthMinor),
                secondaryMetricLabel = "السيولة النقدية المتاحة",
                secondaryMetricValue = MoneyMath.formatMoney(cashMinor)
            )
        }

        // Quick Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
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
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("قيد / معاملة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenInitialInventory,
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 4.dp)
                        .testTag("dashboard_inventory_btn"),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.72f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Inventory2, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("جرد مالي", color = NeonTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                FinancialKpiCard(
                    title = "إجمالي الأصول",
                    value = MoneyMath.formatMoney(assetsMinor),
                    subtitle = "نقدية + مستحقات + أصول",
                    icon = Icons.Default.AccountBalance,
                    accentColor = ElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInitialInventory
                )
                FinancialKpiCard(
                    title = "إجمالي الالتزامات",
                    value = MoneyMath.formatMoney(liabilitiesMinor),
                    subtitle = "${bundle.prioritizedDebts.size} التزام قائم",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    accentColor = LossRed,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebts
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                FinancialKpiCard(
                    title = "الإيرادات التشغيلية",
                    value = MoneyMath.formatMoney(incomeMinor),
                    subtitle = "صافي: ${MoneyMath.formatMoney(incomeMinor - expenseMinor)}",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = ProfitGreen,
                    modifier = Modifier.weight(1f)
                )
                FinancialKpiCard(
                    title = "المصروفات التشغيلية",
                    value = MoneyMath.formatMoney(expenseMinor),
                    subtitle = "تستثني السحب الشخصي",
                    icon = Icons.AutoMirrored.Filled.TrendingDown,
                    accentColor = BrightGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Personal vs Company Quick Split Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = RoyalPurple,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(
                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "فصل الذمتين: الشخصي مقابل الشركة",
                        style = MaterialTheme.typography.titleSmall,
                        color = NeonTextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = RoyalPurple, modifier = Modifier.size(FinanceDimens.CardIconSize))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("الشخصي", style = MaterialTheme.typography.labelLarge, color = NeonTextPrimary, maxLines = 1)
                                }
                                Text(
                                    "السيولة: ${MoneyMath.formatMoney(overview.personal.cashAvailableMinor)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "الصافي: ${MoneyMath.formatMoney(overview.personal.netWorthMinor)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Business, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(FinanceDimens.CardIconSize))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("الشركة", style = MaterialTheme.typography.labelLarge, color = NeonTextPrimary, maxLines = 1)
                                }
                                Text(
                                    "السيولة: ${MoneyMath.formatMoney(overview.company.cashAvailableMinor)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "الصافي: ${MoneyMath.formatMoney(overview.company.netWorthMinor)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = "تمويلاتك للشركة: ${MoneyMath.formatMoney(overview.ownerAdvancesToCompanyMinor)}  •  مسحوباتك: ${MoneyMath.formatMoney(overview.ownerWithdrawalsFromCompanyMinor)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
                    )
                }
            }
        }

        // Visual Financial Indicator Chart
        item {
            FinancialComparisonChart(
                assetsMinor = assetsMinor,
                liabilitiesMinor = liabilitiesMinor,
                incomeMinor = incomeMinor,
                expenseMinor = expenseMinor
            )
        }

        // Active Alerts Preview
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (bundle.alerts.isNotEmpty()) LossRed else ElectricBlue,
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
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = RoyalPurple, modifier = Modifier.size(FinanceDimens.CardIconSize))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "التنبيهات المالية (${bundle.alerts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(onClick = onOpenAlerts, modifier = Modifier.height(34.dp), shape = RoundedCornerShape(9.dp)) {
                            Text("عرض الكل", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (bundle.alerts.isEmpty()) {
                        Text(
                            text = "لا توجد تنبيهات حرجة حالياً بناءً على السجلات المسجلة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary
                        )
                    } else {
                        bundle.alerts.take(3).forEach { alert ->
                            Surface(
                                color = if (alert.severity == AlertSeverity.CRITICAL) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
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

        // Shortcuts to Cost Control Pro & AI Assistant
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                OutlinedButton(
                    onClick = onOpenCostControl,
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 4.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.72f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إدارة التكاليف", color = NeonTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenAiAssistant,
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color(0xFF070A14)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("المساعد الذكي", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
