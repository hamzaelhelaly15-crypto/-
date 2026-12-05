package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.core.MeasurementUnit
import com.example.core.MoneyMath
import com.example.core.UnitConverter
import com.example.data.model.AssetRecord
import com.example.data.model.CateringCosting
import com.example.data.model.ContactRecord
import com.example.data.model.ExportCosting
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.LiabilityStatus
import com.example.data.model.ProductionRun
import com.example.data.model.ProjectRecord
import com.example.data.model.ProjectStatus
import com.example.data.model.RecipeRecord
import com.example.data.model.RiskLevel
import com.example.data.model.StockMovement
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.model.UserSettings
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.max
import kotlin.math.min

@Immutable
data class ScopeFinancialSummary(
    val cashAvailableMinor: Long = 0L,
    val nonCashAssetsMinor: Long = 0L,
    val totalAssetsMinor: Long = 0L,
    val totalLiabilitiesMinor: Long = 0L,
    val netWorthMinor: Long = 0L,
    val operationalIncomeMinor: Long = 0L,
    val operationalExpenseMinor: Long = 0L,
    val netOperationalProfitMinor: Long = 0L
)

@Immutable
data class CombinedFinancialOverview(
    val personal: ScopeFinancialSummary,
    val company: ScopeFinancialSummary,
    val totalCashAvailableMinor: Long,
    val totalAssetsMinor: Long,
    val totalLiabilitiesMinor: Long,
    val combinedNetWorthMinor: Long,
    val combinedIncomeEliminatedMinor: Long,
    val combinedExpenseEliminatedMinor: Long,
    val combinedNetProfitMinor: Long,
    val ownerAdvancesToCompanyMinor: Long,
    val ownerWithdrawalsFromCompanyMinor: Long,
    val netOwnerEquityPositionMinor: Long
)

@Immutable
data class ProjectFinancialSummary(
    val project: ProjectRecord,
    val inflowsMinor: Long,
    val outflowsMinor: Long,
    val netCashFlowMinor: Long,
    val netProfitMinor: Long,
    val profitMarginBps: Long,
    val remainingReceivableMinor: Long,
    val totalBudgetMinor: Long,
    val budgetUtilizationBps: Long
)

@Immutable
data class DebtPriorityItem(
    val liability: LiabilityRecord,
    val priorityScore: Int,
    val isOverdue: Boolean,
    val daysUntilDue: Long,
    val priorityReasonAr: String
)

@Immutable
data class DebtPlanAllocation(
    val liabilityId: String,
    val title: String,
    val creditorName: String,
    val plannedPaymentMinor: Long,
    val remainingAfterPaymentMinor: Long,
    val noteAr: String
)

@Immutable
data class DebtRestructuringPlan(
    val id: String,
    val titleAr: String,
    val horizonAr: String,
    val strategySummaryAr: String,
    val startingCashMinor: Long,
    val totalPlannedPaymentsMinor: Long,
    val expectedRemainingCashMinor: Long,
    val allocations: List<DebtPlanAllocation>
)

@Immutable
data class RecipeCostBreakdown(
    val ingredientsCostMinor: Long,
    val packagingCostMinor: Long,
    val laborCostMinor: Long,
    val energyCostMinor: Long,
    val transportCostMinor: Long,
    val overheadCostMinor: Long,
    val totalRecipeCostMinor: Long,
    val costPerServingMinor: Long,
    val sellingPricePerServingMinor: Long,
    val grossProfitPerServingMinor: Long,
    val marginBps: Long,
    val breakEvenSellingPriceMinor: Long,
    val effectiveYieldRatio: BigDecimal
)

@Immutable
data class ProductionVarianceSummary(
    val run: ProductionRun,
    val varianceMinor: Long,
    val variancePercentBps: Long,
    val wastePercentBps: Long,
    val isAnomaly: Boolean
)

data class CateringCostBreakdown(
    val totalMeals: Long,
    val totalRevenueMinor: Long,
    val totalFoodCostMinor: Long,
    val totalPackagingCostMinor: Long,
    val totalFixedAndOperatingMinor: Long,
    val totalCostMinor: Long,
    val netProfitMinor: Long,
    val marginBps: Long,
    val costPerMealMinor: Long,
    val breakEvenMeals: Long,
    val minViablePricePerMealMinor: Long,
    val workingCapitalRequiredMinor: Long,
    val preOpsLiquidityRequiredMinor: Long
)

data class CateringWhatIfParams(
    val foodPriceDeltaPct: Double = 0.0,
    val laborDeltaPct: Double = 0.0,
    val transportDeltaPct: Double = 0.0,
    val volumeDeltaPct: Double = 0.0,
    val sellingPriceDeltaPct: Double = 0.0
)

data class ExportCostBreakdown(
    val grossKgScaled: Long,
    val rejectedKgScaled: Long,
    val netExportableKgScaled: Long,
    val weightLossBps: Long,
    val totalShipmentCostEgpMinor: Long,
    val costPerKgEgpMinor: Long,
    val costPerTonEgpMinor: Long,
    val expectedRevenueForeignMinor: Long,
    val expectedRevenueEgpMinor: Long,
    val grossProfitEgpMinor: Long,
    val netProfitEgpMinor: Long,
    val marginBps: Long
)

enum class AlertSeverity(val arabicLabel: String) {
    CRITICAL("حرج"),
    WARNING("تنبيه"),
    INFO("معلومة")
}

data class FinanceAlert(
    val id: String,
    val titleAr: String,
    val messageAr: String,
    val severity: AlertSeverity,
    val categoryAr: String
)

object FinancialEngine {

    fun computeCombinedOverview(
        accounts: List<FinancialAccount>,
        assets: List<AssetRecord>,
        liabilities: List<LiabilityRecord>,
        transactions: List<TransactionRecord>,
        fromMillis: Long? = null,
        toMillis: Long? = null
    ): CombinedFinancialOverview {
        val activeAccounts = accounts.filter { !it.archived }
        val activeTx = transactions.filter {
            it.status != TransactionStatus.VOIDED.name &&
                (fromMillis == null || it.txDateMillis >= fromMillis) &&
                (toMillis == null || it.txDateMillis <= toMillis)
        }

        fun buildScope(scope: FinancialScope): ScopeFinancialSummary {
            val cash = activeAccounts
                .filter { it.scope == scope.name }
                .sumOf { it.currentBalanceMinor }
            val nonCashAssets = assets
                .filter { it.scope == scope.name }
                .sumOf { it.valueMinor }
            val totalAssets = cash + nonCashAssets
            val totalLiab = liabilities
                .filter { it.scope == scope.name && it.status != LiabilityStatus.SETTLED.name }
                .sumOf { it.remainingAmountMinor }

            val scopedTx = activeTx.filter { it.scope == scope.name }
            val income = scopedTx
                .filter { TransactionType.safeValueOf(it.txType).isOperationalIncome }
                .sumOf { it.egpEquivalentMinor }
            val expense = scopedTx
                .filter { TransactionType.safeValueOf(it.txType).isOperationalExpense }
                .sumOf { it.egpEquivalentMinor }

            return ScopeFinancialSummary(
                cashAvailableMinor = cash,
                nonCashAssetsMinor = nonCashAssets,
                totalAssetsMinor = totalAssets,
                totalLiabilitiesMinor = totalLiab,
                netWorthMinor = totalAssets - totalLiab,
                operationalIncomeMinor = income,
                operationalExpenseMinor = expense,
                netOperationalProfitMinor = income - expense
            )
        }

        val personal = buildScope(FinancialScope.PERSONAL)
        val company = buildScope(FinancialScope.COMPANY)

        // Internal transfers, owner contributions, and owner withdrawals are NEVER counted as income or expense
        val ownerAdvances = activeTx
            .filter { it.txType == TransactionType.OWNER_CONTRIBUTION.name }
            .sumOf { it.egpEquivalentMinor }
        val ownerWithdrawals = activeTx
            .filter { it.txType == TransactionType.OWNER_WITHDRAWAL.name }
            .sumOf { it.egpEquivalentMinor }

        val combinedIncome = personal.operationalIncomeMinor + company.operationalIncomeMinor
        val combinedExpense = personal.operationalExpenseMinor + company.operationalExpenseMinor
        val totalCash = personal.cashAvailableMinor + company.cashAvailableMinor
        val totalAssets = personal.totalAssetsMinor + company.totalAssetsMinor
        val totalLiab = personal.totalLiabilitiesMinor + company.totalLiabilitiesMinor

        return CombinedFinancialOverview(
            personal = personal,
            company = company,
            totalCashAvailableMinor = totalCash,
            totalAssetsMinor = totalAssets,
            totalLiabilitiesMinor = totalLiab,
            combinedNetWorthMinor = totalAssets - totalLiab,
            combinedIncomeEliminatedMinor = combinedIncome,
            combinedExpenseEliminatedMinor = combinedExpense,
            combinedNetProfitMinor = combinedIncome - combinedExpense,
            ownerAdvancesToCompanyMinor = ownerAdvances,
            ownerWithdrawalsFromCompanyMinor = ownerWithdrawals,
            netOwnerEquityPositionMinor = ownerAdvances - ownerWithdrawals
        )
    }

    fun computeAccountNetChangeFromTx(
        accountId: String,
        transactions: List<TransactionRecord>
    ): Long {
        var delta = 0L
        for (tx in transactions) {
            if (tx.status == TransactionStatus.VOIDED.name) continue
            val type = TransactionType.safeValueOf(tx.txType)
            if (tx.accountId == accountId) {
                when (type) {
                    TransactionType.INCOME,
                    TransactionType.COLLECTION,
                    TransactionType.CUSTOMER_PAYMENT,
                    TransactionType.CASH_DEPOSIT,
                    TransactionType.LOAN_RECEIVED,
                    TransactionType.REFUND -> delta += tx.amountMinor

                    TransactionType.EXPENSE,
                    TransactionType.SUPPLIER_PAYMENT,
                    TransactionType.CASH_WITHDRAWAL,
                    TransactionType.INTERNAL_TRANSFER,
                    TransactionType.OWNER_CONTRIBUTION,
                    TransactionType.OWNER_WITHDRAWAL,
                    TransactionType.LOAN_REPAYMENT -> delta -= tx.amountMinor

                    TransactionType.ADJUSTMENT -> delta += tx.amountMinor
                }
            }
            if (tx.targetAccountId == accountId &&
                (type == TransactionType.INTERNAL_TRANSFER ||
                    type == TransactionType.OWNER_CONTRIBUTION ||
                    type == TransactionType.OWNER_WITHDRAWAL)
            ) {
                delta += tx.amountMinor
            }
        }
        return delta
    }

    fun computeProjectSummaries(
        projects: List<ProjectRecord>,
        transactions: List<TransactionRecord>
    ): List<ProjectFinancialSummary> {
        val activeTx = transactions.filter { it.status != TransactionStatus.VOIDED.name }
        return projects.map { project ->
            val pTx = activeTx.filter { it.projectId == project.id }
            val inflows = pTx.filter {
                val t = TransactionType.safeValueOf(it.txType)
                t == TransactionType.INCOME || t == TransactionType.COLLECTION || t == TransactionType.CUSTOMER_PAYMENT
            }.sumOf { it.egpEquivalentMinor }

            val outflows = pTx.filter {
                val t = TransactionType.safeValueOf(it.txType)
                t == TransactionType.EXPENSE || t == TransactionType.SUPPLIER_PAYMENT
            }.sumOf { it.egpEquivalentMinor }

            val netCashFlow = inflows - outflows
            val netProfit = inflows - outflows
            val marginBps = MoneyMath.computeMarginBps(inflows, netProfit)
            val receivable = (project.contractValueMinor - inflows).coerceAtLeast(0L)
            val totalBudget = project.directCostBudgetMinor + project.indirectCostBudgetMinor
            val utilization = if (totalBudget > 0L) {
                MoneyMath.computeMarginBps(totalBudget, outflows)
            } else 0L

            ProjectFinancialSummary(
                project = project,
                inflowsMinor = inflows,
                outflowsMinor = outflows,
                netCashFlowMinor = netCashFlow,
                netProfitMinor = netProfit,
                profitMarginBps = marginBps,
                remainingReceivableMinor = receivable,
                totalBudgetMinor = totalBudget,
                budgetUtilizationBps = utilization
            )
        }
    }

    fun prioritizeDebts(
        liabilities: List<LiabilityRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DebtPriorityItem> {
        val dayMillis = 86_400_000L
        return liabilities
            .filter { it.status != LiabilityStatus.SETTLED.name && it.remainingAmountMinor > 0L }
            .map { l ->
                val daysUntilDue = if (l.dueDateMillis > 0L) {
                    (l.dueDateMillis - nowMillis) / dayMillis
                } else 999L
                val isOverdue = l.dueDateMillis > 0L && l.dueDateMillis < nowMillis

                val risk = RiskLevel.safeValueOf(l.riskLevel)
                val cat = LiabilityCategory.safeValueOf(l.category)

                var score = 0
                val reasons = mutableListOf<String>()

                // 1. Legal risk & consequences of delay
                when (risk) {
                    RiskLevel.HIGH_LEGAL -> {
                        score += 40
                        reasons.add("مخاطر قانونية عالية")
                    }
                    RiskLevel.CRITICAL_OPERATIONAL -> {
                        score += 34
                        reasons.add("يؤثر على استمرارية التشغيل")
                    }
                    RiskLevel.MEDIUM -> score += 16
                    RiskLevel.LOW -> score += 6
                }

                // Checks & promissory notes carry elevated legal enforcement risk
                if (cat == LiabilityCategory.OUTSTANDING_CHECK || cat == LiabilityCategory.PROMISSORY_NOTE) {
                    score += 18
                    reasons.add("شيك/كمبيالة واجبة السداد")
                } else if (cat == LiabilityCategory.TAXES_GOV || cat == LiabilityCategory.SALARIES) {
                    score += 15
                    reasons.add("التزام سيادي أو رواتب")
                }

                // 2. Due date & overdue status
                when {
                    isOverdue -> {
                        score += 30
                        reasons.add("متأخر عن موعد الاستحقاق")
                    }
                    daysUntilDue <= 7 -> {
                        score += 22
                        reasons.add("مستحق خلال 7 أيام")
                    }
                    daysUntilDue <= 30 -> {
                        score += 12
                        reasons.add("مستحق خلال 30 يوماً")
                    }
                    else -> score += 4
                }

                // 4. Penalties / interest
                if (l.penaltyRateBps > 0L) {
                    score += min(15, (l.penaltyRateBps / 100L).toInt().coerceAtLeast(3))
                    reasons.add("عليه غرامة/فائدة تأخير")
                }

                // 6. Negotiability (non-negotiable gets higher urgency)
                if (!l.negotiable) {
                    score += 10
                    reasons.add("غير قابل لإعادة الجدولة")
                }

                DebtPriorityItem(
                    liability = l,
                    priorityScore = score,
                    isOverdue = isOverdue,
                    daysUntilDue = daysUntilDue,
                    priorityReasonAr = reasons.joinToString(" • ").ifBlank { "التزام مجدول" }
                )
            }
            .sortedWith(compareByDescending<DebtPriorityItem> { it.priorityScore }.thenBy { it.liability.dueDateMillis })
    }

    fun generateRestructuringPlans(
        prioritizedDebts: List<DebtPriorityItem>,
        availableCashMinor: Long,
        expectedIncomingCollectionsMinor: Long
    ): List<DebtRestructuringPlan> {
        if (prioritizedDebts.isEmpty()) return emptyList()

        // Never recommend wiping out 100% of operating liquidity in Emergency plan: reserve 25% buffer
        val emergencyBudget = (availableCashMinor * 75L) / 100L
        val plan30Budget = availableCashMinor + (expectedIncomingCollectionsMinor / 3L)
        val plan60Budget = availableCashMinor + ((expectedIncomingCollectionsMinor * 2L) / 3L)
        val plan90Budget = availableCashMinor + expectedIncomingCollectionsMinor

        fun allocate(
            id: String,
            titleAr: String,
            horizonAr: String,
            strategyAr: String,
            budgetMinor: Long,
            maxRatioPerDebt: Double,
            startingCash: Long
        ): DebtRestructuringPlan {
            var remainingBudget = budgetMinor.coerceAtLeast(0L)
            val allocations = mutableListOf<DebtPlanAllocation>()
            var totalPaid = 0L

            for (item in prioritizedDebts) {
                if (remainingBudget <= 0L) break
                val owed = item.liability.remainingAmountMinor
                val targetCap = BigDecimal(owed)
                    .multiply(BigDecimal(maxRatioPerDebt))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
                    .coerceAtLeast(min(owed, 100_00L))
                val pay = min(remainingBudget, min(owed, targetCap))
                if (pay > 0L) {
                    remainingBudget -= pay
                    totalPaid += pay
                    val note = when {
                        pay >= owed -> "سداد كامل لإغلاق الالتزام"
                        item.liability.negotiable -> "دفعة تفاوضية مجدولة"
                        else -> "دفعة جزئية عاجلة لتخفيف المخاطر"
                    }
                    allocations.add(
                        DebtPlanAllocation(
                            liabilityId = item.liability.id,
                            title = item.liability.title,
                            creditorName = item.liability.creditorName,
                            plannedPaymentMinor = pay,
                            remainingAfterPaymentMinor = owed - pay,
                            noteAr = note
                        )
                    )
                }
            }

            return DebtRestructuringPlan(
                id = id,
                titleAr = titleAr,
                horizonAr = horizonAr,
                strategySummaryAr = strategyAr,
                startingCashMinor = startingCash,
                totalPlannedPaymentsMinor = totalPaid,
                expectedRemainingCashMinor = startingCash - totalPaid,
                allocations = allocations
            )
        }

        val emergency = allocate(
            id = "emergency",
            titleAr = "خطة التثبيت الطارئة",
            horizonAr = "فوري (0–7 أيام)",
            strategyAr = "توجيه بحد أقصى 75% من السيولة المتاحة فقط لأعلى الالتزامات خطورة قانونية أو تشغيلية مع الإبقاء على احتياطي طوارئ.",
            budgetMinor = emergencyBudget,
            maxRatioPerDebt = 0.50,
            startingCash = availableCashMinor
        )

        val plan30 = allocate(
            id = "30d",
            titleAr = "خطة 30 يوماً",
            horizonAr = "30 يوماً",
            strategyAr = "سداد الدفعات الحرجة والشيكات المتأخرة بالاعتماد على السيولة الحالية وثلث التحصيلات المتوقعة.",
            budgetMinor = plan30Budget,
            maxRatioPerDebt = 0.65,
            startingCash = availableCashMinor + (expectedIncomingCollectionsMinor / 3L)
        )

        val plan60 = allocate(
            id = "60d",
            titleAr = "خطة 60 يوماً",
            horizonAr = "60 يوماً",
            strategyAr = "توسيع السداد التدريجي للموردين والأقساط القابلة للتفاوض مع الحفاظ على رأس المال العامل.",
            budgetMinor = plan60Budget,
            maxRatioPerDebt = 0.85,
            startingCash = availableCashMinor + ((expectedIncomingCollectionsMinor * 2L) / 3L)
        )

        val plan90 = allocate(
            id = "90d",
            titleAr = "خطة 90 يوماً",
            horizonAr = "90 يوماً",
            strategyAr = "تسوية أغلب الالتزامات قصيرة ومتوسطة الأجل بالتوازي مع تدفقات التحصيل المسجلة.",
            budgetMinor = plan90Budget,
            maxRatioPerDebt = 1.0,
            startingCash = plan90Budget
        )

        val totalOwed = prioritizedDebts.sumOf { it.liability.remainingAmountMinor }
        val longTermAllocations = prioritizedDebts.map { item ->
            DebtPlanAllocation(
                liabilityId = item.liability.id,
                title = item.liability.title,
                creditorName = item.liability.creditorName,
                plannedPaymentMinor = item.liability.remainingAmountMinor,
                remainingAfterPaymentMinor = 0L,
                noteAr = if (item.liability.negotiable) "جدولة طويلة الأجل على أقساط شهرية" else "سداد كامل حسب الاستحقاق"
            )
        }
        val longTerm = DebtRestructuringPlan(
            id = "long_term",
            titleAr = "خطة السداد طويلة الأجل",
            horizonAr = "6–12 شهراً",
            strategySummaryAr = "هيكلة شاملة لجميع الالتزامات المتبقية بما يحمي التدفق النقدي التشغيلي للشركة.",
            startingCashMinor = plan90Budget,
            totalPlannedPaymentsMinor = totalOwed,
            expectedRemainingCashMinor = plan90Budget - totalOwed,
            allocations = longTermAllocations
        )

        return listOf(emergency, plan30, plan60, plan90, longTerm)
    }

    fun calculateRecipeCost(recipe: RecipeRecord): RecipeCostBreakdown {
        val rawIngredientsCost = recipe.ingredients.sumOf { ing ->
            MoneyMath.computeLineCostMinor(ing.quantityScaled, ing.unitCostMilliMinor)
        }
        val lossRatio = BigDecimal(recipe.prepLossPercentBps).divide(BigDecimal(10_000), 6, RoundingMode.HALF_UP)
        val usableRatio = BigDecimal.ONE.subtract(lossRatio).coerceAtLeast(BigDecimal("0.01"))
        val adjustedIngredientsCost = BigDecimal(rawIngredientsCost)
            .divide(usableRatio, 0, RoundingMode.HALF_UP)
            .longValueExact()

        val totalCost = adjustedIngredientsCost +
            recipe.packagingCostMinor +
            recipe.laborCostMinor +
            recipe.energyCostMinor +
            recipe.transportCostMinor +
            recipe.overheadCostMinor

        val servings = recipe.servingsCount.coerceAtLeast(1L)
        val costPerServing = BigDecimal(totalCost)
            .divide(BigDecimal(servings), 0, RoundingMode.HALF_UP)
            .longValueExact()

        val selling = recipe.sellingPricePerServingMinor
        val profitPerServing = selling - costPerServing
        val marginBps = MoneyMath.computeMarginBps(selling, profitPerServing)

        return RecipeCostBreakdown(
            ingredientsCostMinor = adjustedIngredientsCost,
            packagingCostMinor = recipe.packagingCostMinor,
            laborCostMinor = recipe.laborCostMinor,
            energyCostMinor = recipe.energyCostMinor,
            transportCostMinor = recipe.transportCostMinor,
            overheadCostMinor = recipe.overheadCostMinor,
            totalRecipeCostMinor = totalCost,
            costPerServingMinor = costPerServing,
            sellingPricePerServingMinor = selling,
            grossProfitPerServingMinor = profitPerServing,
            marginBps = marginBps,
            breakEvenSellingPriceMinor = costPerServing,
            effectiveYieldRatio = usableRatio
        )
    }

    fun calculateProductionVariances(
        runs: List<ProductionRun>,
        wasteThresholdBps: Long = 500L
    ): List<ProductionVarianceSummary> {
        return runs.map { run ->
            val variance = run.actualConsumedCostMinor - run.theoreticalConsumedCostMinor
            val varianceBps = if (run.theoreticalConsumedCostMinor > 0L) {
                MoneyMath.computeMarginBps(run.theoreticalConsumedCostMinor, variance)
            } else 0L
            val wasteBps = if (run.actualConsumedCostMinor > 0L) {
                MoneyMath.computeMarginBps(run.actualConsumedCostMinor, run.wasteCostMinor)
            } else 0L
            val anomaly = kotlin.math.abs(varianceBps) > wasteThresholdBps || wasteBps > wasteThresholdBps
            ProductionVarianceSummary(
                run = run,
                varianceMinor = variance,
                variancePercentBps = varianceBps,
                wastePercentBps = wasteBps,
                isAnomaly = anomaly
            )
        }
    }

    fun calculateCateringCosting(
        catering: CateringCosting,
        whatIf: CateringWhatIfParams = CateringWhatIfParams()
    ): CateringCostBreakdown {
        val volFactor = BigDecimal.ONE.add(BigDecimal(whatIf.volumeDeltaPct / 100.0)).coerceAtLeast(BigDecimal.ZERO)
        val foodFactor = BigDecimal.ONE.add(BigDecimal(whatIf.foodPriceDeltaPct / 100.0)).coerceAtLeast(BigDecimal.ZERO)
        val laborFactor = BigDecimal.ONE.add(BigDecimal(whatIf.laborDeltaPct / 100.0)).coerceAtLeast(BigDecimal.ZERO)
        val transportFactor = BigDecimal.ONE.add(BigDecimal(whatIf.transportDeltaPct / 100.0)).coerceAtLeast(BigDecimal.ZERO)
        val priceFactor = BigDecimal.ONE.add(BigDecimal(whatIf.sellingPriceDeltaPct / 100.0)).coerceAtLeast(BigDecimal.ZERO)

        val baseMeals = catering.beneficiariesCount * catering.mealsPerDay * catering.operatingDays
        val totalMeals = BigDecimal(baseMeals).multiply(volFactor).setScale(0, RoundingMode.HALF_UP).longValueExact().coerceAtLeast(0L)

        val adjSellingPerMeal = BigDecimal(catering.sellingPricePerMealMinor).multiply(priceFactor)
            .setScale(0, RoundingMode.HALF_UP).longValueExact()
        val adjFoodPerMeal = BigDecimal(catering.foodCostPerMealMinor).multiply(foodFactor)
            .setScale(0, RoundingMode.HALF_UP).longValueExact()

        val totalRevenue = totalMeals * adjSellingPerMeal
        val totalFood = totalMeals * adjFoodPerMeal
        val totalPackaging = totalMeals * catering.packagingCostPerMealMinor
        val adjLabor = BigDecimal(catering.laborCostTotalMinor).multiply(laborFactor).setScale(0, RoundingMode.HALF_UP).longValueExact()
        val adjTransport = BigDecimal(catering.transportCostTotalMinor).multiply(transportFactor).setScale(0, RoundingMode.HALF_UP).longValueExact()

        val totalFixedAndOp = adjLabor + adjTransport + catering.fuelCostTotalMinor +
            catering.utilitiesCostTotalMinor + catering.managementOverheadMinor + catering.otherDirectCostMinor

        val totalCost = totalFood + totalPackaging + totalFixedAndOp
        val netProfit = totalRevenue - totalCost
        val marginBps = MoneyMath.computeMarginBps(totalRevenue, netProfit)

        val costPerMeal = if (totalMeals > 0L) {
            BigDecimal(totalCost).divide(BigDecimal(totalMeals), 0, RoundingMode.HALF_UP).longValueExact()
        } else 0L

        val variablePerMeal = adjFoodPerMeal + catering.packagingCostPerMealMinor
        val contributionMargin = adjSellingPerMeal - variablePerMeal
        val breakEvenMeals = if (contributionMargin > 0L) {
            BigDecimal(totalFixedAndOp).divide(BigDecimal(contributionMargin), 0, RoundingMode.CEILING).longValueExact()
        } else 0L

        val opDays = catering.operatingDays.coerceAtLeast(1L)
        val dailyCost = BigDecimal(totalCost).divide(BigDecimal(opDays), 0, RoundingMode.HALF_UP).longValueExact()
        val workingCapital = dailyCost * catering.collectionLagDays.coerceAtLeast(0L)
        val preOpsLiquidity = dailyCost * min(opDays, 7L)

        return CateringCostBreakdown(
            totalMeals = totalMeals,
            totalRevenueMinor = totalRevenue,
            totalFoodCostMinor = totalFood,
            totalPackagingCostMinor = totalPackaging,
            totalFixedAndOperatingMinor = totalFixedAndOp,
            totalCostMinor = totalCost,
            netProfitMinor = netProfit,
            marginBps = marginBps,
            costPerMealMinor = costPerMeal,
            breakEvenMeals = breakEvenMeals,
            minViablePricePerMealMinor = costPerMeal,
            workingCapitalRequiredMinor = workingCapital,
            preOpsLiquidityRequiredMinor = preOpsLiquidity
        )
    }

    fun calculateExportCosting(export: ExportCosting): ExportCostBreakdown {
        val gross = export.grossPurchasedKgScaled.coerceAtLeast(0L)
        val rejected = export.rejectedKgScaled.coerceIn(0L, gross)
        val netKg = (gross - rejected).coerceAtLeast(0L)

        val weightLossBps = if (gross > 0L) {
            MoneyMath.computeMarginBps(gross, rejected)
        } else 0L

        val totalCost = export.purchaseCostMinor +
            export.harvestingCostMinor +
            export.sortingGradingCostMinor +
            export.washingTreatmentLabCostMinor +
            export.packagingCostMinor +
            export.storageRefrigCostMinor +
            export.internalTransportCostMinor +
            export.customsClearanceCostMinor +
            export.shippingCostMinor +
            export.insuranceCostMinor +
            export.bankFeesCostMinor +
            export.exportDocsOtherCostMinor

        val netKgBd = MoneyMath.scaledToBigDecimal(netKg)
        val netTonBd = netKgBd.divide(BigDecimal("1000"), 6, RoundingMode.HALF_UP)

        val costPerKgMinor = if (netKgBd > BigDecimal.ZERO) {
            BigDecimal(totalCost).divide(netKgBd, 0, RoundingMode.HALF_UP).longValueExact()
        } else 0L

        val costPerTonMinor = if (netTonBd > BigDecimal.ZERO) {
            BigDecimal(totalCost).divide(netTonBd, 0, RoundingMode.HALF_UP).longValueExact()
        } else 0L

        val revForeignMinor = netTonBd
            .multiply(BigDecimal(export.sellingPricePerTonForeignMinor))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

        val revEgpMinor = MoneyMath.convertToEgpMinor(revForeignMinor, export.exchangeRateToEgpScaled)
        val grossProfit = revEgpMinor - export.purchaseCostMinor
        val netProfit = revEgpMinor - totalCost
        val marginBps = MoneyMath.computeMarginBps(revEgpMinor, netProfit)

        return ExportCostBreakdown(
            grossKgScaled = gross,
            rejectedKgScaled = rejected,
            netExportableKgScaled = netKg,
            weightLossBps = weightLossBps,
            totalShipmentCostEgpMinor = totalCost,
            costPerKgEgpMinor = costPerKgMinor,
            costPerTonEgpMinor = costPerTonMinor,
            expectedRevenueForeignMinor = revForeignMinor,
            expectedRevenueEgpMinor = revEgpMinor,
            grossProfitEgpMinor = grossProfit,
            netProfitEgpMinor = netProfit,
            marginBps = marginBps
        )
    }

    fun generateAlerts(
        accounts: List<FinancialAccount>,
        liabilities: List<LiabilityRecord>,
        projects: List<ProjectRecord>,
        transactions: List<TransactionRecord>,
        inventoryItems: List<InventoryItem>,
        productionRuns: List<ProductionRun>,
        contacts: List<ContactRecord>,
        settings: UserSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FinanceAlert> {
        if (!settings.alertsEnabled) return emptyList()
        val alerts = mutableListOf<FinanceAlert>()
        val dayMillis = 86_400_000L
        val upcomingWindow = settings.upcomingDueDays * dayMillis

        // 1 & 2 & 3. Overdue debts, upcoming installments, checks approaching maturity
        for (l in liabilities) {
            if (l.status == LiabilityStatus.SETTLED.name || l.remainingAmountMinor <= 0L) continue
            if (l.dueDateMillis > 0L && l.dueDateMillis < nowMillis) {
                alerts.add(
                    FinanceAlert(
                        id = "overdue_${l.id}",
                        titleAr = "التزام متأخر: ${l.title}",
                        messageAr = "المتبقي ${MoneyMath.formatMoney(l.remainingAmountMinor, l.currency)} لصالح ${l.creditorName}",
                        severity = AlertSeverity.CRITICAL,
                        categoryAr = "الديون والالتزامات"
                    )
                )
            } else if (l.dueDateMillis in nowMillis..(nowMillis + upcomingWindow)) {
                val isCheck = l.category == LiabilityCategory.OUTSTANDING_CHECK.name ||
                    l.category == LiabilityCategory.PROMISSORY_NOTE.name
                alerts.add(
                    FinanceAlert(
                        id = "upcoming_${l.id}",
                        titleAr = if (isCheck) "شيك/كمبيالة يقترب استحقاقها: ${l.title}" else "قسط/التزام قريب: ${l.title}",
                        messageAr = "تاريخ الاستحقاق ${MoneyMath.formatDate(l.dueDateMillis)} بمبلغ ${MoneyMath.formatMoney(l.remainingAmountMinor, l.currency)}",
                        severity = AlertSeverity.WARNING,
                        categoryAr = if (isCheck) "الشيكات والكمبيالات" else "الأقساط"
                    )
                )
            }
        }

        // 4. Low cash balance (only alert once actual money or transactions exist)
        val totalCash = accounts.filter { !it.archived }.sumOf { it.currentBalanceMinor }
        if (accounts.isNotEmpty() && (totalCash > 0L || transactions.isNotEmpty()) && totalCash < settings.lowCashAlertThresholdMinor) {
            alerts.add(
                FinanceAlert(
                    id = "low_cash",
                    titleAr = "الرصيد المتاح منخفض",
                    messageAr = "المتاح الآن ${MoneyMath.formatMoney(totalCash)} أقل من حد التنبيه المحدد (${MoneyMath.formatMoney(settings.lowCashAlertThresholdMinor)})",
                    severity = AlertSeverity.WARNING,
                    categoryAr = "الرصيد المتاح"
                )
            )
        }

        // 5 & 10. Negative project cash flow & upcoming contract obligations
        val projectSummaries = computeProjectSummaries(projects, transactions)
        for (ps in projectSummaries) {
            if (ps.netCashFlowMinor < 0L) {
                alerts.add(
                    FinanceAlert(
                        id = "proj_cf_${ps.project.id}",
                        titleAr = "تدفق نقدي سالب في مشروع: ${ps.project.name}",
                        messageAr = "صافي التدفق ${MoneyMath.formatMoney(ps.netCashFlowMinor, ps.project.currency)}",
                        severity = AlertSeverity.WARNING,
                        categoryAr = "المشروعات"
                    )
                )
            }
            if (ps.project.status == ProjectStatus.ACTIVE.name &&
                ps.project.endDateMillis in nowMillis..(nowMillis + upcomingWindow * 2)
            ) {
                alerts.add(
                    FinanceAlert(
                        id = "proj_end_${ps.project.id}",
                        titleAr = "اقتراب انتهاء عقد مشروع: ${ps.project.name}",
                        messageAr = "تاريخ الانتهاء ${MoneyMath.formatDate(ps.project.endDateMillis)}",
                        severity = AlertSeverity.INFO,
                        categoryAr = "العقود"
                    )
                )
            }
        }

        // 7. Inventory shortages
        for (item in inventoryItems) {
            if (item.minStockQtyScaled > 0L && item.currentQtyScaled <= item.minStockQtyScaled) {
                val unit = MeasurementUnit.safeValueOf(item.baseUnit).arabicLabel
                alerts.add(
                    FinanceAlert(
                        id = "inv_low_${item.id}",
                        titleAr = "نقص مخزون: ${item.name}",
                        messageAr = "الكمية الحالية ${MoneyMath.formatQty(item.currentQtyScaled)} $unit (الحد الأدنى ${MoneyMath.formatQty(item.minStockQtyScaled)})",
                        severity = AlertSeverity.WARNING,
                        categoryAr = "COST CONTROL PRO"
                    )
                )
            }
        }

        // 8. Unusual production waste / variance
        val variances = calculateProductionVariances(productionRuns, settings.wasteAlertPercentBps)
        for (v in variances.filter { it.isAnomaly }) {
            alerts.add(
                FinanceAlert(
                    id = "prod_var_${v.run.id}",
                    titleAr = "انحراف أو هالك غير معتاد: ${v.run.recipeName}",
                    messageAr = "انحراف التكلفة ${MoneyMath.formatPercentFromBps(v.variancePercentBps)} | الهالك ${MoneyMath.formatPercentFromBps(v.wastePercentBps)}",
                    severity = AlertSeverity.WARNING,
                    categoryAr = "الإنتاج والهالك"
                )
            )
        }

        // 9. Delayed customer collections (high positive remaining receivable)
        for (c in contacts) {
            if (c.remainingBalanceMinor > 0L && c.contactType in listOf("CUSTOMER", "CONTRACTING_ENTITY")) {
                alerts.add(
                    FinanceAlert(
                        id = "cust_rec_${c.id}",
                        titleAr = "مستحقات قائمة لدى عميل: ${c.name}",
                        messageAr = "المتبقي للتحصيل ${MoneyMath.formatMoney(c.remainingBalanceMinor, c.currency)}",
                        severity = AlertSeverity.INFO,
                        categoryAr = "التحصيلات"
                    )
                )
            }
        }

        return alerts.sortedBy { it.severity.ordinal }
    }
}
