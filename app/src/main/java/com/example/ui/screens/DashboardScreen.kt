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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MoneyMath
import com.example.domain.AlertSeverity
import com.example.ui.components.ExecutiveHeroBanner
import com.example.ui.components.FinancialComparisonChart
import com.example.ui.components.FinancialKpiCard
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.LossRed
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.PearlOutline
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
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

    val cashMinor = when (selectedScope) {
        DashboardViewScope.COMBINED -> overview.totalCashAvailableMinor
        DashboardViewScope.COMPANY -> overview.company.cashAvailableMinor
        DashboardViewScope.PERSONAL -> overview.personal.cashAvailableMinor
    }
    val assetsMinor = when (selectedScope) {
        DashboardViewScope.COMBINED -> overview.totalAssetsMinor
        DashboardViewScope.COMPANY -> overview.company.totalAssetsMinor
        DashboardViewScope.PERSONAL -> overview.personal.totalAssetsMinor
    }
    val liabilitiesMinor = when (selectedScope) {
        DashboardViewScope.COMBINED -> overview.totalLiabilitiesMinor
        DashboardViewScope.COMPANY -> overview.company.totalLiabilitiesMinor
        DashboardViewScope.PERSONAL -> overview.personal.totalLiabilitiesMinor
    }
    val netWorthMinor = when (selectedScope) {
        DashboardViewScope.COMBINED -> overview.combinedNetWorthMinor
        DashboardViewScope.COMPANY -> overview.company.netWorthMinor
        DashboardViewScope.PERSONAL -> overview.personal.netWorthMinor
    }
    val incomeMinor = when (selectedScope) {
        DashboardViewScope.COMBINED -> overview.combinedIncomeEliminatedMinor
        DashboardViewScope.COMPANY -> overview.company.operationalIncomeMinor
        DashboardViewScope.PERSONAL -> overview.personal.operationalIncomeMinor
    }
    val expenseMinor = when (selectedScope) {
        DashboardViewScope.COMBINED -> overview.combinedExpenseEliminatedMinor
        DashboardViewScope.COMPANY -> overview.company.operationalExpenseMinor
        DashboardViewScope.PERSONAL -> overview.personal.operationalExpenseMinor
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.5f)),
                    colors = CardDefaults.cardColors(containerColor = GoldContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = OnGoldContainer)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ابدأ من الصفر: الجرد المالي الأولي",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnGoldContainer
                            )
                        }
                        Text(
                            text = "جميع الأرصدة تبدأ من الصفر دون بيانات افتراضية. أدخل أرصدتك النقدية والبنكية والأصول والالتزامات الحالية لتفعيل التقارير وإعادة هيكلة الديون.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnGoldContainer
                        )
                        Button(
                            onClick = onOpenInitialInventory,
                            modifier = Modifier.height(48.dp).testTag("start_initial_inventory_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                            shape = RoundedCornerShape(12.dp)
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddTransaction,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_add_tx_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("قيد / معاملة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenInitialInventory,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_inventory_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Inventory2, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("جرد مالي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    icon = Icons.Default.ReceiptLong,
                    accentColor = LossRed,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebts
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinancialKpiCard(
                    title = "الإيرادات التشغيلية",
                    value = MoneyMath.formatMoney(incomeMinor),
                    subtitle = "صافي: ${MoneyMath.formatMoney(incomeMinor - expenseMinor)}",
                    icon = Icons.Default.TrendingUp,
                    accentColor = ProfitGreen,
                    modifier = Modifier.weight(1f)
                )
                FinancialKpiCard(
                    title = "المصروفات التشغيلية",
                    value = MoneyMath.formatMoney(expenseMinor),
                    subtitle = "تستثني السحب الشخصي",
                    icon = Icons.Default.TrendingDown,
                    accentColor = BrightGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Personal vs Company Quick Split Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "فصل الذمتين: الشخصي مقابل الشركة",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalPurpleDeep
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = RoyalPurple)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("الشخصي", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                                Text(
                                    "السيولة: ${MoneyMath.formatMoney(overview.personal.cashAvailableMinor)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "الصافي: ${MoneyMath.formatMoney(overview.personal.netWorthMinor)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RoyalPurpleDeep,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Business, contentDescription = null, tint = ElectricBlue)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("الشركة", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                                Text(
                                    "السيولة: ${MoneyMath.formatMoney(overview.company.cashAvailableMinor)}",
                                    style = MaterialTheme.typography.bodySmall,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = RoyalPurple)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "التنبيهات المالية (${bundle.alerts.size})",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(onClick = onOpenAlerts) {
                            Text("عرض الكل")
                        }
                    }
                    if (bundle.alerts.isEmpty()) {
                        Text(
                            text = "لا توجد تنبيهات حرجة حالياً بناءً على السجلات المسجلة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        bundle.alerts.take(3).forEach { alert ->
                            Surface(
                                color = if (alert.severity == AlertSeverity.CRITICAL) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (alert.severity == AlertSeverity.CRITICAL) LossRed else BrightGold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(alert.titleAr, style = MaterialTheme.typography.labelLarge)
                                        Text(alert.messageAr, style = MaterialTheme.typography.bodySmall)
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenCostControl,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إدارة التكاليف", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenAiAssistant,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("المساعد الذكي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
