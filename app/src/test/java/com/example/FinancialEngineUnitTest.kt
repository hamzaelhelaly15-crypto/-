package com.example

import com.example.core.MeasurementUnit
import com.example.core.MoneyMath
import com.example.core.UnitConverter
import com.example.data.model.AssetRecord
import com.example.data.model.CateringCosting
import com.example.data.model.ExportCosting
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.IncotermModel
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.ProductionRun
import com.example.data.model.ProjectRecord
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.RiskLevel
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.domain.BackupExportService
import com.example.domain.CateringWhatIfParams
import com.example.domain.FinancialEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialEngineUnitTest {

    @Test
    fun `unit converter converts metric weight and volume accurately`() {
        val fiveHundredGrams = MoneyMath.parseToScaled("500")!!
        val inKg = UnitConverter.convertScaled(fiveHundredGrams, MeasurementUnit.GRAM, MeasurementUnit.KILOGRAM)
        assertEquals(5_000L, inKg) // 0.5 kg

        val twoTons = MoneyMath.parseToScaled("2")!!
        val inKgFromTon = UnitConverter.convertScaled(twoTons, MeasurementUnit.TON, MeasurementUnit.KILOGRAM)
        assertEquals(20_000_000L, inKgFromTon) // 2000 kg

        val ml = MoneyMath.parseToScaled("250")!!
        val liters = UnitConverter.convertScaled(ml, MeasurementUnit.MILLILITER, MeasurementUnit.LITER)
        assertEquals(2_500L, liters) // 0.25 L
    }

    @Test
    fun `combined overview strictly separates personal vs company and eliminates internal transfers`() {
        val accounts = listOf(
            FinancialAccount(id = "p_cash", name = "محفظة شخصية", scope = FinancialScope.PERSONAL.name, currentBalanceMinor = 500_000L),
            FinancialAccount(id = "c_bank", name = "بنك الشركة", scope = FinancialScope.COMPANY.name, currentBalanceMinor = 2_000_000L)
        )
        val assets = listOf(
            AssetRecord(id = "a1", name = "مستحقات عميل", scope = FinancialScope.COMPANY.name, valueMinor = 1_000_000L)
        )
        val liabilities = listOf(
            LiabilityRecord(id = "l1", title = "قرض شخصي", creditorName = "بنك", scope = FinancialScope.PERSONAL.name, remainingAmountMinor = 100_000L)
        )
        val transactions = listOf(
            // Owner advances 3000 EGP from personal to company -> MUST NOT inflate income or expenses
            TransactionRecord(
                id = "t1",
                scope = TxScope.INTER_ACCOUNT.name,
                txType = TransactionType.OWNER_CONTRIBUTION.name,
                accountId = "p_cash",
                targetAccountId = "c_bank",
                amountMinor = 300_000L,
                egpEquivalentMinor = 300_000L
            ),
            // Owner withdraws 1000 EGP from company -> MUST NOT count as company operating expense
            TransactionRecord(
                id = "t2",
                scope = TxScope.INTER_ACCOUNT.name,
                txType = TransactionType.OWNER_WITHDRAWAL.name,
                accountId = "c_bank",
                targetAccountId = "p_cash",
                amountMinor = 100_000L,
                egpEquivalentMinor = 100_000L
            ),
            // Real company revenue 5000 EGP and real company expense 2000 EGP
            TransactionRecord(
                id = "t3",
                scope = TxScope.COMPANY.name,
                txType = TransactionType.INCOME.name,
                accountId = "c_bank",
                amountMinor = 500_000L,
                egpEquivalentMinor = 500_000L
            ),
            TransactionRecord(
                id = "t4",
                scope = TxScope.COMPANY.name,
                txType = TransactionType.EXPENSE.name,
                accountId = "c_bank",
                amountMinor = 200_000L,
                egpEquivalentMinor = 200_000L
            )
        )

        val overview = FinancialEngine.computeCombinedOverview(accounts, assets, liabilities, transactions)

        assertEquals(500_000L, overview.personal.cashAvailableMinor)
        assertEquals(400_000L, overview.personal.netWorthMinor)
        assertEquals(2_000_000L, overview.company.cashAvailableMinor)
        assertEquals(3_000_000L, overview.company.netWorthMinor)

        // Internal transfer elimination verified:
        assertEquals(500_000L, overview.combinedIncomeEliminatedMinor)
        assertEquals(200_000L, overview.combinedExpenseEliminatedMinor)
        assertEquals(300_000L, overview.combinedNetProfitMinor)
        assertEquals(300_000L, overview.ownerAdvancesToCompanyMinor)
        assertEquals(100_000L, overview.ownerWithdrawalsFromCompanyMinor)
        assertEquals(200_000L, overview.netOwnerEquityPositionMinor)

        // Net change check on c_bank: +3000 (adv) - 1000 (wd) + 5000 (inc) - 2000 (exp) = +5000 EGP
        val cBankDelta = FinancialEngine.computeAccountNetChangeFromTx("c_bank", transactions)
        assertEquals(500_000L, cBankDelta)
    }

    @Test
    fun `debt prioritization and restructuring plans preserve liquidity buffer and calculate remaining cash`() {
        val now = 1_700_000_000_000L
        val checkDebt = LiabilityRecord(
            id = "d_check",
            title = "شيك مورد أغذية",
            creditorName = "مورد 1",
            category = LiabilityCategory.OUTSTANDING_CHECK.name,
            remainingAmountMinor = 400_000L,
            dueDateMillis = now - 86_400_000L, // overdue
            riskLevel = RiskLevel.HIGH_LEGAL.name,
            negotiable = false
        )
        val supplierDebt = LiabilityRecord(
            id = "d_sup",
            title = "رصيد مورد آجل",
            creditorName = "مورد 2",
            category = LiabilityCategory.SUPPLIER_BALANCE.name,
            remainingAmountMinor = 600_000L,
            dueDateMillis = now + 40L * 86_400_000L,
            riskLevel = RiskLevel.LOW.name,
            negotiable = true
        )

        val prioritized = FinancialEngine.prioritizeDebts(listOf(supplierDebt, checkDebt), nowMillis = now)
        assertEquals("d_check", prioritized.first().liability.id)
        assertTrue(prioritized.first().priorityScore > prioritized.last().priorityScore)

        val plans = FinancialEngine.generateRestructuringPlans(
            prioritizedDebts = prioritized,
            availableCashMinor = 1_000_000L, // 10,000 EGP
            expectedIncomingCollectionsMinor = 600_000L
        )
        assertEquals(5, plans.size)
        val emergency = plans.first()
        // Emergency plan reserves at least 25% of cash (never drains 100% liquidity)
        assertTrue(emergency.expectedRemainingCashMinor >= 250_000L)
        assertEquals(emergency.startingCashMinor - emergency.totalPlannedPaymentsMinor, emergency.expectedRemainingCashMinor)
    }

    @Test
    fun `weighted average cost, recipe loss adjustment, and catering what-if calculations are exact`() {
        // 100 kg @ 20 EGP + 100 kg @ 30 EGP -> 200 kg @ 25 EGP WAC
        val qty1 = MoneyMath.parseToScaled("100")!!
        val cost1 = MoneyMath.unitPriceMinorToMilliMinor(2_000L) // 20.00 EGP -> 2000 * 100
        val qty2 = MoneyMath.parseToScaled("100")!!
        val cost2 = MoneyMath.unitPriceMinorToMilliMinor(3_000L) // 30.00 EGP
        val wac = MoneyMath.computeWeightedAverageCostMilliMinor(qty1, cost1, qty2, cost2)
        assertEquals(MoneyMath.unitPriceMinorToMilliMinor(2_500L), wac)

        // Recipe: 10 kg @ 20 EGP = 200 EGP raw, 20% prep loss -> 200 / 0.8 = 250 EGP adjusted
        // + 50 EGP overhead -> 300 EGP total / 10 servings = 30 EGP per serving
        val recipe = RecipeRecord(
            id = "r1",
            name = "وجبة مدرسية",
            servingsCount = 10L,
            prepLossPercentBps = 2000L, // 20%
            overheadCostMinor = 5_000L, // 50 EGP
            sellingPricePerServingMinor = 4_000L, // 40 EGP
            ingredients = listOf(
                RecipeIngredient(
                    itemId = "i1",
                    itemName = "أرز",
                    quantityScaled = MoneyMath.parseToScaled("10")!!,
                    unitCostMilliMinor = MoneyMath.unitPriceMinorToMilliMinor(2_000L)
                )
            )
        )
        val breakdown = FinancialEngine.calculateRecipeCost(recipe)
        assertEquals(25_000L, breakdown.ingredientsCostMinor)
        assertEquals(30_000L, breakdown.totalRecipeCostMinor)
        assertEquals(3_000L, breakdown.costPerServingMinor)
        assertEquals(1_000L, breakdown.grossProfitPerServingMinor)
        assertEquals(2500L, breakdown.marginBps) // 25% margin

        // Catering + What-If (+10% food price increase)
        val catering = CateringCosting(
            id = "cat1",
            contractTitle = "عقد تغذية",
            beneficiariesCount = 100L,
            mealsPerDay = 1L,
            operatingDays = 10L, // 1000 meals
            sellingPricePerMealMinor = 5_000L, // 50 EGP -> 50,000 EGP revenue
            foodCostPerMealMinor = 2_000L, // 20 EGP
            packagingCostPerMealMinor = 500L, // 5 EGP
            laborCostTotalMinor = 1_000_000L, // 10,000 EGP
            collectionLagDays = 5L
        )
        val baseCat = FinancialEngine.calculateCateringCosting(catering)
        assertEquals(1000L, baseCat.totalMeals)
        assertEquals(5_000_000L, baseCat.totalRevenueMinor)
        assertEquals(3_500_000L, baseCat.totalCostMinor)
        assertEquals(1_500_000L, baseCat.netProfitMinor)

        val stressedCat = FinancialEngine.calculateCateringCosting(catering, CateringWhatIfParams(foodPriceDeltaPct = 10.0))
        assertTrue(stressedCat.totalFoodCostMinor > baseCat.totalFoodCostMinor)
        assertTrue(stressedCat.netProfitMinor < baseCat.netProfitMinor)
    }

    @Test
    fun `export costing calculates weight loss and explicit foreign exchange revenue accurately`() {
        val export = ExportCosting(
            id = "e1",
            shipmentName = "شحنة موالح",
            cropName = "برتقال",
            incoterm = IncotermModel.FOB.name,
            grossPurchasedKgScaled = MoneyMath.parseToScaled("10000")!!, // 10 tons gross
            rejectedKgScaled = MoneyMath.parseToScaled("1000")!!, // 1 ton rejected -> 9 tons net (10% loss)
            purchaseCostMinor = 10_000_000L, // 100,000 EGP
            shippingCostMinor = 2_000_000L, // 20,000 EGP -> total 120,000 EGP
            sellingCurrency = "USD",
            exchangeRateToEgpScaled = MoneyMath.parseToScaled("50")!!, // 1 USD = 50 EGP
            sellingPricePerTonForeignMinor = 60_000L // $600/ton -> 9 * $600 = $5,400 -> 270,000 EGP
        )
        val res = FinancialEngine.calculateExportCosting(export)
        assertEquals(1000L, res.weightLossBps) // 10.00%
        assertEquals(12_000_000L, res.totalShipmentCostEgpMinor)
        assertEquals(540_000L, res.expectedRevenueForeignMinor) // $5,400.00
        assertEquals(27_000_000L, res.expectedRevenueEgpMinor) // 270,000 EGP
        assertEquals(15_000_000L, res.netProfitEgpMinor) // 150,000 EGP profit
    }

    @Test
    fun `production variance flags anomalies and csv includes utf8 bom`() {
        val runs = listOf(
            ProductionRun(
                id = "pr1",
                recipeName = "صنف 1",
                theoreticalConsumedCostMinor = 100_000L,
                actualConsumedCostMinor = 120_000L,
                wasteCostMinor = 10_000L
            )
        )
        val variances = FinancialEngine.calculateProductionVariances(runs, wasteThresholdBps = 500L)
        assertTrue(variances.first().isAnomaly)
        assertEquals(20_000L, variances.first().varianceMinor)

        val csv = BackupExportService.buildTransactionsCsv(
            listOf(
                TransactionRecord(
                    id = "tx1",
                    txNumber = "TX-1",
                    txDateMillis = 1_700_000_000_000L,
                    scope = TxScope.COMPANY.name,
                    txType = TransactionType.INCOME.name,
                    category = "توريد",
                    accountName = "بنك مصر",
                    amountMinor = 50_000L,
                    egpEquivalentMinor = 50_000L,
                    description = "دفعة توريد"
                )
            )
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("TX-1"))
        assertTrue(csv.contains("500.00"))
    }

    @Test
    fun `alerts engine detects overdue checks, low cash, low inventory, and waste anomalies`() {
        val now = System.currentTimeMillis()
        val accounts = listOf(
            FinancialAccount(id = "a1", name = "خزينة", currentBalanceMinor = 50_000L) // 500 EGP < 5000 EGP threshold
        )
        val liabilities = listOf(
            LiabilityRecord(
                id = "l1",
                title = "شيك متأخر",
                creditorName = "مورد",
                category = LiabilityCategory.OUTSTANDING_CHECK.name,
                remainingAmountMinor = 100_000L,
                dueDateMillis = now - 86_400_000L
            )
        )
        val inventory = listOf(
            com.example.data.model.InventoryItem(
                id = "inv1",
                name = "سكر",
                currentQtyScaled = 10_000L,
                minStockQtyScaled = 50_000L
            )
        )
        val runs = listOf(
            ProductionRun(
                id = "pr1",
                recipeName = "وجبة أ",
                theoreticalConsumedCostMinor = 100_000L,
                actualConsumedCostMinor = 130_000L,
                wasteCostMinor = 20_000L
            )
        )
        val alerts = FinancialEngine.generateAlerts(
            accounts = accounts,
            liabilities = liabilities,
            projects = emptyList(),
            transactions = emptyList(),
            inventoryItems = inventory,
            productionRuns = runs,
            contacts = emptyList(),
            settings = com.example.data.model.UserSettings(lowCashAlertThresholdMinor = 500_000L, wasteAlertPercentBps = 500L)
        )
        assertTrue(alerts.any { it.id == "low_cash" && it.titleAr.contains("الرصيد المتاح") && it.categoryAr == "الرصيد المتاح" })
        assertTrue(alerts.any { it.categoryAr.contains("الالتزامات") })
        assertTrue(alerts.any { it.titleAr.contains("نقص مخزون") })
        assertTrue(alerts.any { it.categoryAr.contains("الإنتاج") })
    }

    @Test
    fun `ai financial context strictly reflects zero-state without fabricated figures`() {
        val aiService = com.example.ai.AiFinancialAssistantService()
        val overview = FinancialEngine.computeCombinedOverview(emptyList(), emptyList(), emptyList(), emptyList())
        val ctx = aiService.buildLiveFinancialContext(
            overview = overview,
            accounts = emptyList(),
            prioritizedDebts = emptyList(),
            projectSummaries = emptyList(),
            inventoryItems = emptyList(),
            recipes = emptyList()
        )
        assertTrue(ctx.contains("لا توجد حسابات مسجلة حتى الآن"))
        assertTrue(ctx.contains("لا توجد التزامات قائمة مسجلة"))
        assertTrue(ctx.contains("لا توجد مشروعات مسجلة"))
    }
}
