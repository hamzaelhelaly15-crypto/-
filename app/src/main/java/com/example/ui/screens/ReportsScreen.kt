package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.MoneyMath
import com.example.data.model.AccountType
import com.example.data.model.AssetCategory
import com.example.data.model.ContactType
import com.example.data.model.FinancialScope
import com.example.data.model.IncotermModel
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityStatus
import com.example.data.model.SettlementStatementRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.domain.BackupExportService
import com.example.domain.FinancialEngine
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SettlementEditorAndPrintDialog
import com.example.ui.components.SettlementStatementSummaryCard
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel
import java.util.Calendar

enum class ReportPeriodFilter(val arabicLabel: String) {
    ALL("الكل"),
    DAILY("يومي"),
    WEEKLY("أسبوعي"),
    MONTHLY("شهري"),
    ANNUAL("سنوي"),
    CUSTOM("فترة مخصصة")
}

enum class ReportScopeFilter(val arabicLabel: String) {
    COMBINED("النظرة المجمعة"),
    COMPANY("الشركة الوطنية"),
    PERSONAL("أموالي الشخصية")
}

enum class FinancialReportType(val arabicLabel: String) {
    INCOME_STATEMENT("قائمة الدخل"),
    BALANCE_SHEET("الميزانية العمومية"),
    CASH_FLOW("التدفقات النقدية"),
    ASSETS_LIABILITIES("الأصول والالتزامات"),
    DEBTS_CHECKS("الديون والأقساط والشيكات"),
    CONTACTS_BALANCES("أرصدة العملاء والموردين"),
    PROJECT_PROFITABILITY("ربحية المشروعات"),
    PERSONAL_REPORT("التقرير الشخصي"),
    COMPANY_REPORT("تقرير الشركة"),
    COMBINED_OVERVIEW("النظرة المجمعة (بدون ازدواج)"),
    COST_CONTROL("تقارير الرقابة على التكاليف")
}

private data class ReportRowItem(
    val label: String,
    val value: String,
    val highlight: Boolean = false,
    val positive: Boolean? = null
)

@Composable
fun ReportsScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    val context = LocalContext.current
    var selectedReport by remember { mutableStateOf(FinancialReportType.INCOME_STATEMENT) }
    var periodFilter by remember { mutableStateOf(ReportPeriodFilter.ALL) }
    var scopeFilter by remember { mutableStateOf(ReportScopeFilter.COMBINED) }
    var showSettlementDialog by remember { mutableStateOf(false) }
    var editingSettlement by remember { mutableStateOf<SettlementStatementRecord?>(null) }
    var deletingSettlement by remember { mutableStateOf<SettlementStatementRecord?>(null) }
    var pendingPdfSettlement by remember { mutableStateOf<SettlementStatementRecord?>(null) }

    val now = remember { System.currentTimeMillis() }
    var customStartMillis by remember { mutableLongStateOf(now - 30L * 86_400_000L) }
    var customEndMillis by remember { mutableLongStateOf(now) }

    val (fromMillis, toMillis) = remember(periodFilter, customStartMillis, customEndMillis) {
        val cal = Calendar.getInstance()
        when (periodFilter) {
            ReportPeriodFilter.ALL -> null to null
            ReportPeriodFilter.DAILY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to System.currentTimeMillis()
            }
            ReportPeriodFilter.WEEKLY -> (System.currentTimeMillis() - 7L * 86_400_000L) to System.currentTimeMillis()
            ReportPeriodFilter.MONTHLY -> (System.currentTimeMillis() - 30L * 86_400_000L) to System.currentTimeMillis()
            ReportPeriodFilter.ANNUAL -> (System.currentTimeMillis() - 365L * 86_400_000L) to System.currentTimeMillis()
            ReportPeriodFilter.CUSTOM -> {
                val start = minOf(customStartMillis, customEndMillis)
                val end = maxOf(customStartMillis, customEndMillis) + 86_399_999L
                start to end
            }
        }
    }

    val filteredTx = remember(bundle.transactions, fromMillis, toMillis, scopeFilter) {
        bundle.transactions.filter { tx ->
            val inRange = (fromMillis == null || tx.txDateMillis >= fromMillis) &&
                (toMillis == null || tx.txDateMillis <= toMillis)
            val inScope = when (scopeFilter) {
                ReportScopeFilter.COMBINED -> true
                ReportScopeFilter.COMPANY -> tx.scope == TxScope.COMPANY.name
                ReportScopeFilter.PERSONAL -> tx.scope == TxScope.PERSONAL.name
            }
            inRange && inScope && tx.status != TransactionStatus.VOIDED.name
        }
    }

    val periodOverview = remember(bundle.accounts, bundle.assets, bundle.liabilities, bundle.transactions, fromMillis, toMillis) {
        FinancialEngine.computeCombinedOverview(
            accounts = bundle.accounts,
            assets = bundle.assets,
            liabilities = bundle.liabilities,
            transactions = bundle.transactions,
            fromMillis = fromMillis,
            toMillis = toMillis
        )
    }

    val reportLines: List<ReportRowItem> = remember(selectedReport, scopeFilter, periodOverview, bundle, filteredTx) {
        when (selectedReport) {
            FinancialReportType.INCOME_STATEMENT -> {
                val scopeSummary = when (scopeFilter) {
                    ReportScopeFilter.PERSONAL -> periodOverview.personal
                    ReportScopeFilter.COMPANY -> periodOverview.company
                    ReportScopeFilter.COMBINED -> null
                }
                val income = scopeSummary?.operationalIncomeMinor ?: periodOverview.combinedIncomeEliminatedMinor
                val expense = scopeSummary?.operationalExpenseMinor ?: periodOverview.combinedExpenseEliminatedMinor
                val net = income - expense
                val byCategoryIncome = filteredTx
                    .filter { TransactionType.safeValueOf(it.txType).isOperationalIncome }
                    .groupBy { it.category.ifBlank { "إيرادات أخرى" } }
                    .mapValues { (_, list) -> list.sumOf { it.egpEquivalentMinor } }
                val byCategoryExpense = filteredTx
                    .filter { TransactionType.safeValueOf(it.txType).isOperationalExpense }
                    .groupBy { it.category.ifBlank { "مصروفات أخرى" } }
                    .mapValues { (_, list) -> list.sumOf { it.egpEquivalentMinor } }

                buildList {
                    add(ReportRowItem("النطاق المحاسبي", scopeFilter.arabicLabel))
                    add(ReportRowItem("إجمالي الإيرادات التشغيلية", MoneyMath.formatMoney(income), highlight = true, positive = true))
                    byCategoryIncome.forEach { (cat, amt) ->
                        add(ReportRowItem("  • إيراد: $cat", MoneyMath.formatMoney(amt)))
                    }
                    add(ReportRowItem("إجمالي المصروفات التشغيلية", MoneyMath.formatMoney(expense), highlight = true, positive = false))
                    byCategoryExpense.forEach { (cat, amt) ->
                        add(ReportRowItem("  • مصروف: $cat", MoneyMath.formatMoney(amt)))
                    }
                    add(ReportRowItem("صافي الربح / الخسارة التشغيلية", MoneyMath.formatMoney(net), highlight = true, positive = net >= 0L))
                    add(ReportRowItem("التحويلات المستبعدة لمنع الازدواج", MoneyMath.formatMoney(
                        filteredTx.filter {
                            val t = TransactionType.safeValueOf(it.txType)
                            t == TransactionType.INTERNAL_TRANSFER || t == TransactionType.OWNER_CONTRIBUTION || t == TransactionType.OWNER_WITHDRAWAL
                        }.sumOf { it.egpEquivalentMinor }
                    )))
                }
            }

            FinancialReportType.BALANCE_SHEET -> {
                val cash = when (scopeFilter) {
                    ReportScopeFilter.PERSONAL -> periodOverview.personal.cashAvailableMinor
                    ReportScopeFilter.COMPANY -> periodOverview.company.cashAvailableMinor
                    ReportScopeFilter.COMBINED -> periodOverview.totalCashAvailableMinor
                }
                val nonCash = when (scopeFilter) {
                    ReportScopeFilter.PERSONAL -> periodOverview.personal.nonCashAssetsMinor
                    ReportScopeFilter.COMPANY -> periodOverview.company.nonCashAssetsMinor
                    ReportScopeFilter.COMBINED -> periodOverview.totalAssetsMinor - periodOverview.totalCashAvailableMinor
                }
                val totalAssets = cash + nonCash
                val totalLiab = when (scopeFilter) {
                    ReportScopeFilter.PERSONAL -> periodOverview.personal.totalLiabilitiesMinor
                    ReportScopeFilter.COMPANY -> periodOverview.company.totalLiabilitiesMinor
                    ReportScopeFilter.COMBINED -> periodOverview.totalLiabilitiesMinor
                }
                val equity = totalAssets - totalLiab
                listOf(
                    ReportRowItem("الأصول المتداولة (النقدية والبنوك والمحافظ)", MoneyMath.formatMoney(cash)),
                    ReportRowItem("الأصول غير النقدية والمستحقات والمعدات", MoneyMath.formatMoney(nonCash)),
                    ReportRowItem("إجمالي الأصول", MoneyMath.formatMoney(totalAssets), highlight = true, positive = true),
                    ReportRowItem("إجمالي الالتزامات والديون القائمة", MoneyMath.formatMoney(totalLiab), highlight = true, positive = false),
                    ReportRowItem("صافي حقوق الملكية / المركز المالي", MoneyMath.formatMoney(equity), highlight = true, positive = equity >= 0L),
                    ReportRowItem("صافي تمويلات المالك للشركة", MoneyMath.formatMoney(periodOverview.netOwnerEquityPositionMinor))
                )
            }

            FinancialReportType.CASH_FLOW -> {
                val operatingIn = filteredTx.filter {
                    val t = TransactionType.safeValueOf(it.txType)
                    t == TransactionType.INCOME || t == TransactionType.COLLECTION || t == TransactionType.CUSTOMER_PAYMENT || t == TransactionType.REFUND
                }.sumOf { it.egpEquivalentMinor }
                val operatingOut = filteredTx.filter {
                    val t = TransactionType.safeValueOf(it.txType)
                    t == TransactionType.EXPENSE || t == TransactionType.SUPPLIER_PAYMENT
                }.sumOf { it.egpEquivalentMinor }
                val financingIn = filteredTx.filter {
                    val t = TransactionType.safeValueOf(it.txType)
                    t == TransactionType.LOAN_RECEIVED || t == TransactionType.OWNER_CONTRIBUTION
                }.sumOf { it.egpEquivalentMinor }
                val financingOut = filteredTx.filter {
                    val t = TransactionType.safeValueOf(it.txType)
                    t == TransactionType.LOAN_REPAYMENT || t == TransactionType.OWNER_WITHDRAWAL
                }.sumOf { it.egpEquivalentMinor }
                val netFlow = (operatingIn - operatingOut) + (financingIn - financingOut)
                listOf(
                    ReportRowItem("التدفقات الداخلة التشغيلية", MoneyMath.formatMoney(operatingIn), positive = true),
                    ReportRowItem("التدفقات الخارجة التشغيلية", MoneyMath.formatMoney(operatingOut), positive = false),
                    ReportRowItem("صافي التدفق التشغيلي", MoneyMath.formatMoney(operatingIn - operatingOut), highlight = true, positive = operatingIn >= operatingOut),
                    ReportRowItem("التدفقات التمويلية الداخلة (قروض/تمويل مالك)", MoneyMath.formatMoney(financingIn)),
                    ReportRowItem("التدفقات التمويلية الخارجة (سداد قروض/مسحوبات)", MoneyMath.formatMoney(financingOut)),
                    ReportRowItem("صافي التدفق النقدي للفترة", MoneyMath.formatMoney(netFlow), highlight = true, positive = netFlow >= 0L)
                )
            }

            FinancialReportType.ASSETS_LIABILITIES -> buildList {
                bundle.accounts.filter {
                    !it.archived && (scopeFilter == ReportScopeFilter.COMBINED ||
                        (scopeFilter == ReportScopeFilter.PERSONAL && it.scope == FinancialScope.PERSONAL.name) ||
                        (scopeFilter == ReportScopeFilter.COMPANY && it.scope == FinancialScope.COMPANY.name))
                }.forEach { acc ->
                    add(ReportRowItem("حساب (${AccountType.safeValueOf(acc.accountType).arabicLabel}): ${acc.name}", MoneyMath.formatMoney(acc.currentBalanceMinor, acc.currency), positive = true))
                }
                bundle.assets.filter {
                    scopeFilter == ReportScopeFilter.COMBINED ||
                        (scopeFilter == ReportScopeFilter.PERSONAL && it.scope == FinancialScope.PERSONAL.name) ||
                        (scopeFilter == ReportScopeFilter.COMPANY && it.scope == FinancialScope.COMPANY.name)
                }.forEach { a ->
                    add(ReportRowItem("أصل (${AssetCategory.safeValueOf(a.category).arabicLabel}): ${a.name}", MoneyMath.formatMoney(a.valueMinor, a.currency)))
                }
                bundle.liabilities.filter {
                    it.status != LiabilityStatus.SETTLED.name &&
                        (scopeFilter == ReportScopeFilter.COMBINED ||
                            (scopeFilter == ReportScopeFilter.PERSONAL && it.scope == FinancialScope.PERSONAL.name) ||
                            (scopeFilter == ReportScopeFilter.COMPANY && it.scope == FinancialScope.COMPANY.name))
                }.forEach { l ->
                    add(ReportRowItem("التزام (${LiabilityCategory.safeValueOf(l.category).arabicLabel}): ${l.title}", MoneyMath.formatMoney(l.remainingAmountMinor, l.currency), positive = false))
                }
            }

            FinancialReportType.DEBTS_CHECKS -> buildList {
                val debts = bundle.prioritizedDebts
                add(ReportRowItem("عدد الالتزامات النشطة", "${debts.size} التزام", highlight = true))
                add(ReportRowItem("إجمالي المديونيات المتبقية", MoneyMath.formatMoney(debts.sumOf { it.liability.remainingAmountMinor }), highlight = true, positive = false))
                val checksTotal = debts.filter {
                    it.liability.category == LiabilityCategory.OUTSTANDING_CHECK.name ||
                        it.liability.category == LiabilityCategory.PROMISSORY_NOTE.name
                }.sumOf { it.liability.remainingAmountMinor }
                add(ReportRowItem("إجمالي الشيكات والكمبيالات القائمة", MoneyMath.formatMoney(checksTotal), positive = false))
                debts.forEach { d ->
                    val statusTag = if (d.isOverdue) "متأخر" else "استحقاق ${MoneyMath.formatDate(d.liability.dueDateMillis)}"
                    add(ReportRowItem("${d.liability.title} (${d.liability.creditorName}) — $statusTag", MoneyMath.formatMoney(d.liability.remainingAmountMinor, d.liability.currency)))
                }
            }

            FinancialReportType.CONTACTS_BALANCES -> buildList {
                val customers = bundle.contacts.filter { it.contactType in listOf(ContactType.CUSTOMER.name, ContactType.CONTRACTING_ENTITY.name, ContactType.INDIVIDUAL.name) }
                val suppliers = bundle.contacts.filter { it.contactType in listOf(ContactType.SUPPLIER.name, ContactType.COMPANY.name, ContactType.BANK.name) }
                add(ReportRowItem("إجمالي أرصدة العملاء والجهات (${customers.size})", MoneyMath.formatMoney(customers.sumOf { it.remainingBalanceMinor }), highlight = true, positive = true))
                add(ReportRowItem("إجمالي أرصدة الموردين والشركات (${suppliers.size})", MoneyMath.formatMoney(suppliers.sumOf { it.remainingBalanceMinor }), highlight = true, positive = false))
                bundle.contacts.forEach { c ->
                    add(ReportRowItem("${c.name} (${ContactType.safeValueOf(c.contactType).arabicLabel})", MoneyMath.formatMoney(c.remainingBalanceMinor, c.currency)))
                }
            }

            FinancialReportType.PROJECT_PROFITABILITY -> buildList {
                bundle.projectSummaries.forEach { p ->
                    add(
                        ReportRowItem(
                            "${p.project.name} (${p.project.clientName}) — هامش ${MoneyMath.formatPercentFromBps(p.profitMarginBps)}",
                            "صافي ${MoneyMath.formatMoney(p.netProfitMinor, p.project.currency)} | تحصيل متبقٍ ${MoneyMath.formatMoney(p.remainingReceivableMinor)}",
                            highlight = true,
                            positive = p.netProfitMinor >= 0L
                        )
                    )
                }
            }

            FinancialReportType.PERSONAL_REPORT -> {
                val p = periodOverview.personal
                listOf(
                    ReportRowItem("السيولة الشخصية المتاحة", MoneyMath.formatMoney(p.cashAvailableMinor), positive = true),
                    ReportRowItem("الأصول الشخصية غير النقدية", MoneyMath.formatMoney(p.nonCashAssetsMinor)),
                    ReportRowItem("الالتزامات الشخصية القائمة", MoneyMath.formatMoney(p.totalLiabilitiesMinor), positive = false),
                    ReportRowItem("صافي الثروة الشخصية", MoneyMath.formatMoney(p.netWorthMinor), highlight = true, positive = p.netWorthMinor >= 0L),
                    ReportRowItem("الإيرادات الشخصية", MoneyMath.formatMoney(p.operationalIncomeMinor)),
                    ReportRowItem("المصروفات الشخصية", MoneyMath.formatMoney(p.operationalExpenseMinor)),
                    ReportRowItem("سلف/تمويلات مقدمة منك للشركة", MoneyMath.formatMoney(periodOverview.ownerAdvancesToCompanyMinor)),
                    ReportRowItem("مسحوباتك الشخصية من الشركة", MoneyMath.formatMoney(periodOverview.ownerWithdrawalsFromCompanyMinor))
                )
            }

            FinancialReportType.COMPANY_REPORT -> {
                val c = periodOverview.company
                listOf(
                    ReportRowItem("السيولة المتاحة بالشركة الوطنية", MoneyMath.formatMoney(c.cashAvailableMinor), positive = true),
                    ReportRowItem("أصول ومعدات ومستحقات الشركة", MoneyMath.formatMoney(c.nonCashAssetsMinor)),
                    ReportRowItem("التزامات وديون الشركة", MoneyMath.formatMoney(c.totalLiabilitiesMinor), positive = false),
                    ReportRowItem("صافي المركز المالي للشركة", MoneyMath.formatMoney(c.netWorthMinor), highlight = true, positive = c.netWorthMinor >= 0L),
                    ReportRowItem("إيرادات الشركة التشغيلية", MoneyMath.formatMoney(c.operationalIncomeMinor), positive = true),
                    ReportRowItem("مصروفات الشركة التشغيلية", MoneyMath.formatMoney(c.operationalExpenseMinor), positive = false),
                    ReportRowItem("صافي الربح التشغيلي للشركة", MoneyMath.formatMoney(c.netOperationalProfitMinor), highlight = true, positive = c.netOperationalProfitMinor >= 0L)
                )
            }

            FinancialReportType.COMBINED_OVERVIEW -> listOf(
                ReportRowItem("إجمالي السيولة النقدية المجمعة", MoneyMath.formatMoney(periodOverview.totalCashAvailableMinor), highlight = true, positive = true),
                ReportRowItem("إجمالي الأصول المجمعة", MoneyMath.formatMoney(periodOverview.totalAssetsMinor)),
                ReportRowItem("إجمالي الالتزامات المجمعة", MoneyMath.formatMoney(periodOverview.totalLiabilitiesMinor), positive = false),
                ReportRowItem("صافي الثروة المجمعة", MoneyMath.formatMoney(periodOverview.combinedNetWorthMinor), highlight = true, positive = periodOverview.combinedNetWorthMinor >= 0L),
                ReportRowItem("الإيرادات المجمعة (بعد استبعاد التحويلات)", MoneyMath.formatMoney(periodOverview.combinedIncomeEliminatedMinor), positive = true),
                ReportRowItem("المصروفات المجمعة (بعد استبعاد المسحوبات)", MoneyMath.formatMoney(periodOverview.combinedExpenseEliminatedMinor), positive = false),
                ReportRowItem("صافي الربح المجمع", MoneyMath.formatMoney(periodOverview.combinedNetProfitMinor), highlight = true, positive = periodOverview.combinedNetProfitMinor >= 0L),
                ReportRowItem("صافي مركز جاري المالك (تمويل - سحب)", MoneyMath.formatMoney(periodOverview.netOwnerEquityPositionMinor))
            )

            FinancialReportType.COST_CONTROL -> buildList {
                val stockVal = bundle.inventoryItems.sumOf { MoneyMath.computeLineCostMinor(it.currentQtyScaled, it.weightedAvgCostMilliMinor) }
                add(ReportRowItem("قيمة المخزون الحالية (WAC)", MoneyMath.formatMoney(stockVal), highlight = true))
                add(ReportRowItem("الأصناف دون الحد الأدنى", "${bundle.inventoryItems.count { it.minStockQtyScaled > 0 && it.currentQtyScaled <= it.minStockQtyScaled }} صنف"))
                bundle.recipes.forEach { r ->
                    val b = FinancialEngine.calculateRecipeCost(r)
                    add(ReportRowItem("وصفة: ${r.name} (إصدار ${r.revisionNumber})", "تكلفة الوجبة ${MoneyMath.formatMoney(b.costPerServingMinor)} | هامش ${MoneyMath.formatPercentFromBps(b.marginBps)}"))
                }
                val totalVariance = bundle.productionVariances.sumOf { it.varianceMinor }
                val totalWaste = bundle.productionRuns.sumOf { it.wasteCostMinor }
                add(ReportRowItem("إجمالي انحراف الإنتاج (فعلي - نظري)", MoneyMath.formatMoney(totalVariance), positive = totalVariance <= 0L))
                add(ReportRowItem("إجمالي تكلفة الهالك المسجلة", MoneyMath.formatMoney(totalWaste), positive = false))
                bundle.cateringCostings.forEach { c ->
                    val b = FinancialEngine.calculateCateringCosting(c)
                    add(ReportRowItem("عقد إعاشة: ${c.contractTitle}", "ربح ${MoneyMath.formatMoney(b.netProfitMinor)} | رأس مال عامل ${MoneyMath.formatMoney(b.workingCapitalRequiredMinor)}"))
                }
                bundle.exportCostings.forEach { e ->
                    val b = FinancialEngine.calculateExportCosting(e)
                    add(ReportRowItem("تصدير ${e.shipmentName} (${IncotermModel.safeValueOf(e.incoterm).name})", "ربح ${MoneyMath.formatMoney(b.netProfitEgpMinor)} | فاقد ${MoneyMath.formatPercentFromBps(b.weightLossBps)}"))
                }
            }
        }
    }

    fun buildCurrentReportTextLines(): List<String> = buildList {
        add("الفترة: ${periodFilter.arabicLabel} | النطاق: ${scopeFilter.arabicLabel}")
        add("--------------------------------------------------")
        reportLines.forEach { item ->
            add("${item.label}: ${item.value}")
        }
        add("--------------------------------------------------")
        add("عدد القيود في الفترة: ${filteredTx.size}")
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(context, uri, filteredTx)
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPdfReportToUri(context, uri, selectedReport.arabicLabel, buildCurrentReportTextLines())
        }
    }

    val settlementPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val target = pendingPdfSettlement
        pendingPdfSettlement = null
        if (uri != null && target != null) {
            viewModel.exportSettlementPdfToUri(context, uri, target)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "التقارير المالية وكشوف التسوية",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonTextPrimary
                )
                Text(
                    text = "تقارير مطابقة للقيود وكشوف (لنا وعلينا) جاهزة للطباعة المباشرة وPDF وExcel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Export & Direct Print action row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = {
                        val bytes = BackupExportService.buildFinancialReportPdfBytes(
                            reportTitle = selectedReport.arabicLabel,
                            lines = buildCurrentReportTextLines()
                        )
                        BackupExportService.printPdfBytes(context, selectedReport.arabicLabel, bytes)
                            .onFailure { viewModel.postMessage(it.localizedMessage ?: "تعذر بدء الطباعة") }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("print_report_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrightGold, contentColor = androidx.compose.ui.graphics.Color(0xFF140E00)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("طباعة", maxLines = 1, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val safeName = "NationalLogistics_${selectedReport.name}_${System.currentTimeMillis()}.pdf"
                        pdfLauncher.launch(safeName)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("export_pdf_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val safeName = "NationalLogistics_Transactions_${System.currentTimeMillis()}.csv"
                        csvLauncher.launch(safeName)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("export_csv_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Excel CSV", maxLines = 1)
                }
            }
        }

        // Report Type Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FinancialReportType.entries) { reportType ->
                    FilterChip(
                        selected = selectedReport == reportType,
                        onClick = { selectedReport = reportType },
                        label = { Text(reportType.arabicLabel) }
                    )
                }
            }
        }

        // Period Filter
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportPeriodFilter.entries) { period ->
                    FilterChip(
                        selected = periodFilter == period,
                        onClick = { periodFilter = period },
                        label = { Text(period.arabicLabel) }
                    )
                }
            }
        }

        if (periodFilter == ReportPeriodFilter.CUSTOM) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DatePickerField(
                        label = "من",
                        dateMillis = customStartMillis,
                        onDateSelected = { customStartMillis = it },
                        modifier = Modifier.weight(1f)
                    )
                    DatePickerField(
                        label = "إلى",
                        dateMillis = customEndMillis,
                        onDateSelected = { customEndMillis = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Scope Filter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportScopeFilter.entries.forEach { sf ->
                    FilterChip(
                        selected = scopeFilter == sf,
                        onClick = { scopeFilter = sf },
                        label = { Text(sf.arabicLabel) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Report Output Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Summarize,
                                contentDescription = null,
                                tint = RoyalPurple,
                                modifier = Modifier.size(FinanceDimens.CardIconSize)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedReport.arabicLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonTextPrimary
                            )
                        }
                        Surface(
                            color = BrightGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "${filteredTx.size} معاملة",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    HorizontalDivider()

                    if (reportLines.isEmpty()) {
                        EmptyFinanceState(
                            icon = Icons.Default.Download,
                            title = "لا توجد بيانات مطابقة لهذا التقرير",
                            description = "لم يتم تسجيل أرصدة أو معاملات ضمن النطاق أو الفترة المختارة بعد."
                        )
                    } else {
                        reportLines.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = row.label,
                                    style = if (row.highlight) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = row.value,
                                    style = if (row.highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (row.highlight) FontWeight.Bold else FontWeight.Medium,
                                    color = when (row.positive) {
                                        true -> ProfitGreen
                                        false -> LossRed
                                        null -> ElectricBlue
                                    }
                                )
                            }
                            if (idx < reportLines.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        }

        // Itemized Settlements & Detailed Printing Section ("لنا وعلينا")
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = BrightGold,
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
                                Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(FinanceDimens.CardIconSize)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "كشوف التسوية والعمولات (لنا وعلينا)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeonTextPrimary
                                )
                                Text(
                                    text = "${bundle.settlements.size} كشف محفوظ جاهز للطباعة المفصلة وPDF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonTextSecondary
                                )
                            }
                        }
                        Button(
                            onClick = {
                                editingSettlement = null
                                showSettlementDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrightGold, contentColor = androidx.compose.ui.graphics.Color(0xFF140E00)),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("open_new_settlement_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("تسوية / لصق", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (bundle.settlements.isNotEmpty()) {
            items(bundle.settlements, key = { it.id }) { st ->
                SettlementStatementSummaryCard(
                    statement = st,
                    onEdit = {
                        editingSettlement = st
                        showSettlementDialog = true
                    },
                    onPrint = {
                        val bytes = BackupExportService.buildSettlementPdfBytes(st)
                        BackupExportService.printPdfBytes(context, st.title, bytes)
                            .onFailure { viewModel.postMessage(it.localizedMessage ?: "تعذر بدء الطباعة") }
                    },
                    onExportPdf = {
                        pendingPdfSettlement = st
                        settlementPdfLauncher.launch("Settlement_${st.partyName.replace(" ", "_")}_${System.currentTimeMillis()}.pdf")
                    },
                    onDelete = { deletingSettlement = st }
                )
            }
        }
    }

    if (showSettlementDialog) {
        SettlementEditorAndPrintDialog(
            initialStatement = editingSettlement,
            existingContacts = bundle.contacts,
            viewModel = viewModel,
            onDismiss = {
                showSettlementDialog = false
                editingSettlement = null
            }
        )
    }

    deletingSettlement?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف كشف التسوية",
            message = "هل تريد حذف كشف التسوية (${target.partyName}) وعكس أثره من رصيد الجهة؟",
            onConfirm = {
                viewModel.deleteSettlementStatement(target)
                deletingSettlement = null
            },
            onDismiss = { deletingSettlement = null }
        )
    }
}

