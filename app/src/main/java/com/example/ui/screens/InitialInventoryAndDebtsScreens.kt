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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ReportAnalyzerEngine
import com.example.core.MoneyMath
import com.example.data.model.AssetCategory
import com.example.data.model.AssetRecord
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.LiabilityStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentSchedule
import com.example.data.model.RiskLevel
import com.example.domain.DebtPriorityItem
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.ExecutiveHeroBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonOutline
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel

@Composable
fun DebtsAndRestructuringScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel,
    initialTab: Int = 0
) {
    val activeReportFilter by viewModel.activeAccountReportFilter.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var scopeFilter by remember { mutableStateOf<FinancialScope?>(null) }
    var showAddLiability by remember { mutableStateOf(false) }
    var editingLiability by remember { mutableStateOf<LiabilityRecord?>(null) }
    var pendingEditLiability by remember { mutableStateOf<LiabilityRecord?>(null) }
    var showAddAsset by remember { mutableStateOf(false) }
    var payingLiability by remember { mutableStateOf<LiabilityRecord?>(null) }
    var deletingLiability by remember { mutableStateOf<LiabilityRecord?>(null) }
    var deletingAsset by remember { mutableStateOf<AssetRecord?>(null) }

    val activePrioritized = bundle.prioritizedDebts
    val settledItems = remember(bundle.liabilities) {
        bundle.liabilities
            .filter { it.status == LiabilityStatus.SETTLED.name || it.remainingAmountMinor <= 0L }
            .map {
                DebtPriorityItem(
                    liability = it,
                    priorityScore = 0,
                    isOverdue = false,
                    daysUntilDue = 0L,
                    priorityReasonAr = "مسدد بالكامل"
                )
            }
    }
    val allDebtItems = remember(activePrioritized, settledItems) {
        activePrioritized + settledItems
    }
    val filteredDebtItems = remember(allDebtItems, scopeFilter, activeReportFilter) {
        allDebtItems.filter { item ->
            val matchScope = scopeFilter == null || FinancialScope.safeValueOf(item.liability.scope) == scopeFilter
            val matchReport = activeReportFilter?.let { filter ->
                ReportAnalyzerEngine.matchesAccountLiability(item.liability, filter)
            } ?: true
            matchScope && matchReport
        }
    }

    val companyOwed = remember(bundle.liabilities) {
        bundle.liabilities
            .filter {
                it.status != LiabilityStatus.SETTLED.name &&
                    FinancialScope.safeValueOf(it.scope) == FinancialScope.COMPANY
            }
            .sumOf { it.remainingAmountMinor }
    }
    val personalOwed = remember(bundle.liabilities) {
        bundle.liabilities
            .filter {
                it.status != LiabilityStatus.SETTLED.name &&
                    FinancialScope.safeValueOf(it.scope) == FinancialScope.PERSONAL
            }
            .sumOf { it.remainingAmountMinor }
    }
    val totalOwed = companyOwed + personalOwed

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("سجل الديون") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الجرد والأصول") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("إعادة الهيكلة") })
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = FinanceDimens.ScreenHorizontalPadding,
                        vertical = FinanceDimens.ScreenVerticalPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                ) {
                    item {
                        ExecutiveHeroBanner(
                            title = "سجل الديون والالتزامات والشيكات",
                            subtitle = "مفصول بين الشركة والشخصي ومرتب حسب الأولوية",
                            primaryMetricLabel = "إجمالي الالتزامات المتبقية",
                            primaryMetricValue = MoneyMath.formatMoney(totalOwed),
                            secondaryMetricLabel = "السيولة النقدية المتاحة للسداد",
                            secondaryMetricValue = MoneyMath.formatMoney(bundle.overview.totalCashAvailableMinor)
                        )
                    }

                    // Strict separation between Company and Personal liabilities
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NeonGlassCard(
                                modifier = Modifier.weight(1f),
                                accentColor = ElectricBlue,
                                cornerRadius = FinanceDimens.CardCornerRadius
                            ) {
                                Column(
                                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Business, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(FinanceDimens.CardIconSize))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            "التزامات الشركة",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NeonTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = MoneyMath.formatMoney(companyOwed),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ElectricBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            NeonGlassCard(
                                modifier = Modifier.weight(1f),
                                accentColor = RoyalPurple,
                                cornerRadius = FinanceDimens.CardCornerRadius
                            ) {
                                Column(
                                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = RoyalPurple, modifier = Modifier.size(FinanceDimens.CardIconSize))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            "الالتزامات الشخصية",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NeonTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = MoneyMath.formatMoney(personalOwed),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = NeonTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Scope Filter Chips
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                        ) {
                            FilterChip(
                                selected = scopeFilter == null,
                                onClick = { scopeFilter = null },
                                label = { Text("الكل (${allDebtItems.size})", maxLines = 1) },
                                modifier = Modifier.testTag("debts_filter_all")
                            )
                            FilterChip(
                                selected = scopeFilter == FinancialScope.COMPANY,
                                onClick = { scopeFilter = FinancialScope.COMPANY },
                                label = { Text("الشركة", maxLines = 1) },
                                modifier = Modifier.testTag("debts_filter_company")
                            )
                            FilterChip(
                                selected = scopeFilter == FinancialScope.PERSONAL,
                                onClick = { scopeFilter = FinancialScope.PERSONAL },
                                label = { Text("الشخصية", maxLines = 1) },
                                modifier = Modifier.testTag("debts_filter_personal")
                            )
                        }
                    }

                    activeReportFilter?.let { reportFilter ->
                        item {
                            Surface(
                                color = ElectricBlue.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(FinanceDimens.CardCornerRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("debts_report_filter_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.FilterList, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "فلتر التقرير: ${reportFilter.summaryLabel} (${filteredDebtItems.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.clearAccountReportFilter() }) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = BrightGold, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("إلغاء", color = BrightGold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { showAddLiability = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(FinanceDimens.PrimaryActionButtonSize)
                                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                                    .testTag("add_liability_btn"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تسجيل التزام / دين / قسط / شيك")
                            }
                            var showDebtSettlementDialog by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { showDebtSettlementDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(FinanceDimens.PrimaryActionButtonSize)
                                    .testTag("debts_open_settlement_btn"),
                                border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = BrightGold, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تسوية وطباعة كشف (لنا وعلينا)", color = BrightGold, maxLines = 1)
                            }
                            if (showDebtSettlementDialog) {
                                com.example.ui.components.SettlementEditorAndPrintDialog(
                                    existingContacts = bundle.contacts,
                                    viewModel = viewModel,
                                    onDismiss = { showDebtSettlementDialog = false }
                                )
                            }
                        }
                    }
                    if (filteredDebtItems.isEmpty()) {
                        item {
                            EmptyFinanceState(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                title = if (bundle.liabilities.isEmpty()) {
                                    "لا توجد التزامات أو ديون مسجلة"
                                } else {
                                    "لا توجد التزامات في هذا النطاق"
                                },
                                description = "سجّل الالتزامات الشخصية أو التزامات الشركة والشيكات وأرصدة الموردين لمتابعة السداد.",
                                actionLabel = "إضافة التزام جديد",
                                onAction = { showAddLiability = true }
                            )
                        }
                    } else {
                        items(filteredDebtItems, key = { it.liability.id }) { item ->
                            LiabilityPriorityCard(
                                item = item,
                                onPay = { payingLiability = item.liability },
                                onEdit = { editingLiability = item.liability },
                                onDelete = { deletingLiability = item.liability }
                            )
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = FinanceDimens.ScreenHorizontalPadding,
                        vertical = FinanceDimens.ScreenVerticalPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                ) {
                    item {
                        ExecutiveHeroBanner(
                            title = "الجرد المالي الأولي والأصول",
                            subtitle = "المستحقات، المخزون، المعدات، المركبات، والأصول المملوكة",
                            primaryMetricLabel = "إجمالي الأصول غير النقدية",
                            primaryMetricValue = MoneyMath.formatMoney(bundle.assets.sumOf { it.valueMinor }),
                            secondaryMetricLabel = "إجمالي الأصول الكلي (مع النقدية)",
                            secondaryMetricValue = MoneyMath.formatMoney(bundle.overview.totalAssetsMinor)
                        )
                    }
                    item {
                        Button(
                            onClick = { showAddAsset = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(FinanceDimens.PrimaryActionButtonSize)
                                .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 6.dp)
                                .testTag("add_asset_btn"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = androidx.compose.ui.graphics.Color(0xFF060913))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إضافة أصل أو مستحقات جديدة", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (bundle.assets.isEmpty()) {
                        item {
                            EmptyFinanceState(
                                icon = Icons.Default.Inventory2,
                                title = "سجل الأصول فارغ",
                                description = "أضف مستحقات العملاء أو المخزون أو المعدات أو المركبات مع تحديد الملكية (شخصي / شركة).",
                                actionLabel = "إضافة أصل",
                                onAction = { showAddAsset = true }
                            )
                        }
                    } else {
                        items(bundle.assets, key = { it.id }) { asset ->
                            NeonGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = ElectricBlue,
                                cornerRadius = FinanceDimens.CardCornerRadius
                            ) {
                                Row(
                                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(asset.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${AssetCategory.safeValueOf(asset.category).arabicLabel} • ${FinancialScope.safeValueOf(asset.scope).arabicLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "الموقع: ${asset.locationOrAccount} • التقييم: ${MoneyMath.formatDate(asset.valuationDateMillis)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            MoneyMath.formatMoney(asset.valueMinor, asset.currency),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ElectricBlue
                                        )
                                        IconButton(
                                            onClick = { deletingAsset = asset },
                                            modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "حذف الأصل",
                                                tint = LossRed,
                                                modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val plans = bundle.restructuringPlans
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = FinanceDimens.ScreenHorizontalPadding,
                        vertical = FinanceDimens.ScreenVerticalPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                ) {
                    item {
                        NeonGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentColor = RoyalPurple,
                            cornerRadius = FinanceDimens.CardCornerRadius
                        ) {
                            Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(FinanceDimens.CardIconSize))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "مساعد إعادة هيكلة الديون والسيولة",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = NeonTextPrimary
                                    )
                                }
                                Text(
                                    "تحسب الخطط من بياناتك الفعلية فقط حسب: المخاطر القانونية، التأخير، أثر التوقف التشغيلي، الغرامات، السيولة المتاحة، وقابلية التفاوض.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    if (plans.isEmpty()) {
                        item {
                            EmptyFinanceState(
                                icon = Icons.Default.AutoFixHigh,
                                title = "لا توجد التزامات لإعادة هيكلتها",
                                description = "عند تسجيل الالتزامات والحسابات النقدية، سيُنشئ النظام تلقائياً 5 سيناريوهات واقعية للسداد دون استنزاف السيولة."
                            )
                        }
                    } else {
                        items(plans, key = { it.id }) { plan ->
                            NeonGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = RoyalPurple,
                                cornerRadius = FinanceDimens.CardCornerRadius
                            ) {
                                Column(
                                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(plan.titleAr, style = MaterialTheme.typography.titleMedium, color = NeonTextPrimary)
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                plan.horizonAr,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(plan.strategySummaryAr, style = MaterialTheme.typography.bodySmall)
                                    HorizontalDivider()
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("السيولة المتاحة للخطة:", style = MaterialTheme.typography.bodySmall)
                                        Text(MoneyMath.formatMoney(plan.startingCashMinor), fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("إجمالي السداد المقترح:", style = MaterialTheme.typography.bodySmall)
                                        Text(MoneyMath.formatMoney(plan.totalPlannedPaymentsMinor), fontWeight = FontWeight.Bold, color = RoyalPurple)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("السيولة المتوقعة بعد التنفيذ:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            MoneyMath.formatMoney(plan.expectedRemainingCashMinor),
                                            fontWeight = FontWeight.Bold,
                                            color = if (plan.expectedRemainingCashMinor >= 0L) ProfitGreen else LossRed
                                        )
                                    }
                                    plan.allocations.forEach { alloc ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("${alloc.title} (${alloc.creditorName})", style = MaterialTheme.typography.labelLarge)
                                                    Text(MoneyMath.formatMoney(alloc.plannedPaymentMinor), fontWeight = FontWeight.Bold, color = ElectricBlue)
                                                }
                                                Text(
                                                    "${alloc.noteAr} • المتبقي بعد الدفعة: ${MoneyMath.formatMoney(alloc.remainingAfterPaymentMinor)}",
                                                    style = MaterialTheme.typography.bodySmall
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
        }
    }

    if (showAddLiability) {
        LiabilityEditorDialog(
            initial = null,
            onSave = {
                viewModel.saveLiability(it)
                showAddLiability = false
            },
            onDismiss = { showAddLiability = false }
        )
    }

    editingLiability?.let { current ->
        LiabilityEditorDialog(
            initial = current,
            onSave = { updated ->
                editingLiability = null
                pendingEditLiability = updated
            },
            onDismiss = { editingLiability = null }
        )
    }

    pendingEditLiability?.let { updated ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد تعديل الالتزام",
            message = "هل تريد حفظ التعديلات على الالتزام (${updated.title}) بقيمة ${MoneyMath.formatMoney(updated.originalAmountMinor, updated.currency)}؟",
            onConfirm = {
                viewModel.saveLiability(updated)
                pendingEditLiability = null
            },
            onDismiss = { pendingEditLiability = null }
        )
    }

    if (showAddAsset) {
        AssetEditorDialog(
            onSave = {
                viewModel.saveAsset(it)
                showAddAsset = false
            },
            onDismiss = { showAddAsset = false }
        )
    }

    payingLiability?.let { liab ->
        RecordDebtPaymentDialog(
            liability = liab,
            accounts = bundle.accounts.filter { !it.archived },
            onConfirm = { acc, amount, method, notes ->
                viewModel.recordLiabilityPayment(liab, acc, amount, method, notes)
                payingLiability = null
            },
            onDismiss = { payingLiability = null }
        )
    }

    deletingLiability?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف الالتزام",
            message = "هل تريد حذف الالتزام (${target.title})؟ سيتم تسجيل الحذف في سجل التدقيق.",
            onConfirm = {
                viewModel.deleteLiability(target)
                deletingLiability = null
            },
            onDismiss = { deletingLiability = null }
        )
    }

    deletingAsset?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف الأصل",
            message = "هل تريد حذف الأصل (${target.name}) من الجرد؟",
            onConfirm = {
                viewModel.deleteAsset(target)
                deletingAsset = null
            },
            onDismiss = { deletingAsset = null }
        )
    }
}

@Composable
private fun LiabilityPriorityCard(
    item: DebtPriorityItem,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val l = item.liability
    val risk = RiskLevel.safeValueOf(l.riskLevel)
    val status = LiabilityStatus.safeValueOf(l.status)
    val isSettled = status == LiabilityStatus.SETTLED || l.remainingAmountMinor <= 0L
    val scope = FinancialScope.safeValueOf(l.scope)
    val statusColor = when {
        isSettled -> ProfitGreen
        item.isOverdue || status == LiabilityStatus.OVERDUE -> LossRed
        status == LiabilityStatus.PARTIAL -> BrightGold
        else -> ElectricBlue
    }
    val statusLabel = when {
        isSettled -> LiabilityStatus.SETTLED.arabicLabel
        item.isOverdue -> LiabilityStatus.OVERDUE.arabicLabel
        else -> status.arabicLabel
    }

    NeonGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("liability_card_${l.id}"),
        accentColor = if (isSettled) ProfitGreen else if (item.isOverdue || risk == RiskLevel.HIGH_LEGAL) LossRed else ElectricBlue,
        cornerRadius = FinanceDimens.CardCornerRadius
    ) {
        Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = l.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${l.creditorName} • ${LiabilityCategory.safeValueOf(l.category).arabicLabel} • ${scope.arabicLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "الأصلي: ${MoneyMath.formatMoney(l.originalAmountMinor, l.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextPrimary
                )
                Text(
                    "المدفوع: ${MoneyMath.formatMoney(l.paidAmountMinor, l.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ProfitGreen
                )
                Text(
                    "المتبقي: ${MoneyMath.formatMoney(l.remainingAmountMinor, l.currency)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSettled) ProfitGreen else LossRed
                )
            }

            Text(
                text = "الاستحقاق: ${MoneyMath.formatDate(l.dueDateMillis)} • ${risk.arabicLabel} • ${item.priorityReasonAr}",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricBlue,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isSettled) {
                    Button(
                        onClick = onPay,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("pay_debt_btn_${l.id}"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("سداد جزئي / كلي")
                    }
                } else {
                    Text(
                        "مكتمل السداد",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProfitGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(FinanceDimens.SmallIconButtonSize)
                            .testTag("edit_debt_btn_${l.id}")
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "تعديل الالتزام",
                            tint = ElectricBlue,
                            modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(FinanceDimens.SmallIconButtonSize)
                            .testTag("delete_debt_btn_${l.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "حذف الالتزام",
                            tint = LossRed,
                            modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecordDebtPaymentDialog(
    liability: LiabilityRecord,
    accounts: List<FinancialAccount>,
    onConfirm: (FinancialAccount, Long, String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedAccount by remember { mutableStateOf(accounts.firstOrNull()) }
    var amountText by remember { mutableStateOf(MoneyMath.formatMoneyPlain(liability.remainingAmountMinor).replace(",", "")) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedAmount = MoneyMath.parseToMinor(amountText) ?: 0L
    val cashAfter = (selectedAccount?.currentBalanceMinor ?: 0L) - parsedAmount

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سداد التزام: ${liability.title}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("المتبقي حالياً: ${MoneyMath.formatMoney(liability.remainingAmountMinor, liability.currency)}", fontWeight = FontWeight.Bold)
                if (accounts.isEmpty()) {
                    Text("يجب إضافة حساب خزينة أو بنك أولاً لتنفيذ السداد.", color = LossRed)
                } else {
                    DropdownSelectorField(
                        label = "الدفع من حساب",
                        selectedText = selectedAccount?.name ?: "اختر الحساب",
                        options = accounts.map { it to "${it.name} (${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)})" },
                        onSelected = { selectedAccount = it }
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("مبلغ الدفعة *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        color = if (cashAfter >= 0L) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "رصيد الحساب بعد السداد: ${MoneyMath.formatMoney(cashAfter, selectedAccount?.currency ?: "EGP")}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    DropdownSelectorField(
                        label = "طريقة الدفع",
                        selectedText = method.arabicLabel,
                        options = PaymentMethod.entries.map { it to it.arabicLabel },
                        onSelected = { method = it }
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات السداد") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                enabled = accounts.isNotEmpty(),
                onClick = {
                    val acc = selectedAccount
                    val amt = MoneyMath.parseToMinor(amountText)
                    if (acc == null || amt == null || amt <= 0L) {
                        error = "أدخل مبلغاً صحيحاً"
                    } else if (amt > liability.remainingAmountMinor) {
                        error = "المبلغ أكبر من الرصيد المتبقي على الالتزام"
                    } else {
                        onConfirm(acc, amt, method.name, notes.ifBlank { null })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("تأكيد السداد") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AssetEditorDialog(
    onSave: (AssetRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AssetCategory.CUSTOMER_RECEIVABLE) }
    var scope by remember { mutableStateOf(FinancialScope.COMPANY) }
    var valueText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("EGP") }
    var location by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة أصل للجرد المالي") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الأصل *") }, modifier = Modifier.fillMaxWidth())
                DropdownSelectorField(
                    label = "فئة الأصل",
                    selectedText = category.arabicLabel,
                    options = AssetCategory.entries.map { it to it.arabicLabel },
                    onSelected = { category = it }
                )
                DropdownSelectorField(
                    label = "الملكية",
                    selectedText = scope.arabicLabel,
                    options = FinancialScope.entries.map { it to it.arabicLabel },
                    onSelected = { scope = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = { Text("القيمة الحالية *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.uppercase() },
                        label = { Text("العملة") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("الموقع / الجهة") }, modifier = Modifier.fillMaxWidth())
                DatePickerField(label = "تاريخ التقييم", dateMillis = dateMillis, onDateSelected = { dateMillis = it })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات ومستندات") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = MoneyMath.parseToMinor(valueText)
                    if (name.isBlank() || v == null || v < 0L) {
                        error = "يرجى إدخال اسم الأصل وقيمة صحيحة"
                    } else {
                        onSave(
                            AssetRecord(
                                name = name.trim(),
                                category = category.name,
                                scope = scope.name,
                                valueMinor = v,
                                currency = currency.ifBlank { "EGP" },
                                locationOrAccount = location.ifBlank { "المقر الرئيسي" },
                                valuationDateMillis = dateMillis,
                                notes = notes.ifBlank { null }
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ الأصل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun LiabilityEditorDialog(
    initial: LiabilityRecord? = null,
    onSave: (LiabilityRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var creditor by remember(initial) { mutableStateOf(initial?.creditorName ?: "") }
    var category by remember(initial) {
        mutableStateOf(LiabilityCategory.safeValueOf(initial?.category))
    }
    var scope by remember(initial) {
        mutableStateOf(FinancialScope.safeValueOf(initial?.scope))
    }
    var origText by remember(initial) {
        mutableStateOf(
            initial?.let { MoneyMath.formatMoneyPlain(it.originalAmountMinor).replace(",", "") } ?: ""
        )
    }
    var paidText by remember(initial) {
        mutableStateOf(
            initial?.let { MoneyMath.formatMoneyPlain(it.paidAmountMinor).replace(",", "") } ?: "0"
        )
    }
    var dueMillis by remember(initial) {
        mutableLongStateOf(initial?.dueDateMillis ?: (System.currentTimeMillis() + 7L * 86_400_000L))
    }
    var schedule by remember(initial) {
        mutableStateOf(PaymentSchedule.safeValueOf(initial?.paymentSchedule))
    }
    var risk by remember(initial) {
        mutableStateOf(RiskLevel.safeValueOf(initial?.riskLevel))
    }
    var negotiable by remember(initial) { mutableStateOf(initial?.negotiable ?: true) }
    var penaltyPctText by remember(initial) {
        mutableStateOf(
            initial?.let { (it.penaltyRateBps / 100.0).let { pct -> if (pct == 0.0) "0" else pct.toString() } } ?: "0"
        )
    }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "تسجيل دين / التزام مالي" else "تعديل الالتزام المالي") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("بيان الالتزام *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = creditor, onValueChange = { creditor = it }, label = { Text("الدائن / المستفيد *") }, modifier = Modifier.fillMaxWidth())
                DropdownSelectorField(
                    label = "الفئة",
                    selectedText = category.arabicLabel,
                    options = LiabilityCategory.entries.map { it to it.arabicLabel },
                    onSelected = { category = it }
                )
                DropdownSelectorField(
                    label = "المسؤولية",
                    selectedText = scope.arabicLabel,
                    options = FinancialScope.entries.map { it to it.arabicLabel },
                    onSelected = { scope = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = origText,
                        onValueChange = { origText = it },
                        label = { Text("المبلغ الأصلي *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text("المدفوع سابقاً") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                DatePickerField(label = "تاريخ الاستحقاق", dateMillis = dueMillis, onDateSelected = { dueMillis = it })
                DropdownSelectorField(
                    label = "جدول السداد",
                    selectedText = schedule.arabicLabel,
                    options = PaymentSchedule.entries.map { it to it.arabicLabel },
                    onSelected = { schedule = it }
                )
                DropdownSelectorField(
                    label = "مستوى المخاطر القانونية/التشغيلية",
                    selectedText = risk.arabicLabel,
                    options = RiskLevel.entries.map { it to it.arabicLabel },
                    onSelected = { risk = it }
                )
                OutlinedTextField(
                    value = penaltyPctText,
                    onValueChange = { penaltyPctText = it },
                    label = { Text("نسبة الفائدة/الغرامة %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = negotiable, onCheckedChange = { negotiable = it })
                    Text("قابل للتفاوض وإعادة الجدولة")
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات ومستندات") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val orig = MoneyMath.parseToMinor(origText)
                    val paid = MoneyMath.parseToMinor(paidText.ifBlank { "0" }) ?: 0L
                    val penaltyBps = MoneyMath.parsePercentToBps(penaltyPctText.ifBlank { "0" }) ?: 0L
                    if (title.isBlank() || creditor.isBlank() || orig == null || orig <= 0L) {
                        error = "يرجى إدخال البيان والدائن والمبلغ الأصلي"
                    } else if (paid > orig) {
                        error = "المدفوع سابقاً لا يمكن أن يتجاوز المبلغ الأصلي"
                    } else {
                        val base = initial ?: LiabilityRecord()
                        onSave(
                            base.copy(
                                title = title.trim(),
                                creditorName = creditor.trim(),
                                category = category.name,
                                scope = scope.name,
                                originalAmountMinor = orig,
                                paidAmountMinor = paid,
                                remainingAmountMinor = orig - paid,
                                dueDateMillis = dueMillis,
                                paymentSchedule = schedule.name,
                                riskLevel = risk.name,
                                negotiable = negotiable,
                                penaltyRateBps = penaltyBps,
                                notes = notes.ifBlank { null }
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text(if (initial == null) "حفظ الالتزام" else "حفظ التعديلات") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun GuidedInitialInventoryDialog(
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    var step by remember { mutableIntStateOf(1) }
    var showAccountForm by remember { mutableStateOf(false) }
    var showAssetForm by remember { mutableStateOf(false) }
    var showLiabilityForm by remember { mutableStateOf(false) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("معالج الجرد المالي الأولي (الخطوة $step من 3)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (step) {
                    1 -> {
                        Text("الخطوة 1: سجّل الخزائن النقدية والحسابات البنكية والمحافظ الإلكترونية (شخصي وشركة) بأرصدتها الافتتاحية الحقيقية.")
                        Button(onClick = { showAccountForm = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("+ إضافة خزينة / حساب بنكي / محفظة")
                        }
                    }
                    2 -> {
                        Text("الخطوة 2: سجّل الأصول الأخرى والمستحقات لدى العملاء والأفراد والمخزون والمعدات والمركبات.")
                        Button(onClick = { showAssetForm = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("+ إضافة أصل أو مستحقات")
                        }
                    }
                    else -> {
                        Text("الخطوة 3: سجّل جميع الديون والالتزامات، أرصدة الموردين، الدفعات المقدمة، القروض، الشيكات، والكمبيالات.")
                        Button(onClick = { showLiabilityForm = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("+ إضافة التزام أو شيك أو دين")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (step > 1) {
                    OutlinedButton(onClick = { step-- }) { Text("السابق") }
                }
                Button(
                    onClick = { if (step < 3) step++ else onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                ) {
                    Text(if (step < 3) "التالي" else "إنهاء الجرد")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )

    if (showAccountForm) {
        AccountEditorDialog(
            defaultScope = FinancialScope.COMPANY,
            initial = null,
            onSave = { viewModel.saveAccount(it); showAccountForm = false },
            onDismiss = { showAccountForm = false }
        )
    }
    if (showAssetForm) {
        AssetEditorDialog(
            onSave = { viewModel.saveAsset(it); showAssetForm = false },
            onDismiss = { showAssetForm = false }
        )
    }
    if (showLiabilityForm) {
        LiabilityEditorDialog(
            onSave = { viewModel.saveLiability(it); showLiabilityForm = false },
            onDismiss = { showLiabilityForm = false }
        )
    }
}
