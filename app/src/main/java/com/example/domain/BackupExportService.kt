package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.example.core.MoneyMath
import com.example.data.model.AssetRecord
import com.example.data.model.CateringCosting
import com.example.data.model.ContactRecord
import com.example.data.model.ExportCosting
import com.example.data.model.FinancialAccount
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityRecord
import com.example.data.model.ProjectRecord
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

data class BackupSnapshot(
    val accounts: List<FinancialAccount>,
    val assets: List<AssetRecord>,
    val liabilities: List<LiabilityRecord>,
    val contacts: List<ContactRecord>,
    val projects: List<ProjectRecord>,
    val transactions: List<TransactionRecord>,
    val inventoryItems: List<InventoryItem>,
    val recipes: List<RecipeRecord>,
    val cateringCostings: List<CateringCosting>,
    val exportCostings: List<ExportCosting>
)

object BackupExportService {

    fun buildBackupJson(snapshot: BackupSnapshot): String {
        val root = JSONObject()
        root.put("app", "NationalLogisticsFinance")
        root.put("schemaVersion", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        root.put("accounts", JSONArray().apply {
            snapshot.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("accountType", a.accountType)
                    put("scope", a.scope)
                    put("currency", a.currency)
                    put("openingBalanceMinor", a.openingBalanceMinor)
                    put("currentBalanceMinor", a.currentBalanceMinor)
                    put("bankName", a.bankName ?: "")
                    put("accountNumberLast4", a.accountNumberLast4 ?: "")
                    put("notes", a.notes ?: "")
                    put("archived", a.archived)
                })
            }
        })

        root.put("assets", JSONArray().apply {
            snapshot.assets.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("category", a.category)
                    put("scope", a.scope)
                    put("valueMinor", a.valueMinor)
                    put("currency", a.currency)
                    put("locationOrAccount", a.locationOrAccount)
                    put("valuationDateMillis", a.valuationDateMillis)
                    put("notes", a.notes ?: "")
                })
            }
        })

        root.put("liabilities", JSONArray().apply {
            snapshot.liabilities.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("title", l.title)
                    put("creditorName", l.creditorName)
                    put("category", l.category)
                    put("scope", l.scope)
                    put("originalAmountMinor", l.originalAmountMinor)
                    put("paidAmountMinor", l.paidAmountMinor)
                    put("remainingAmountMinor", l.remainingAmountMinor)
                    put("currency", l.currency)
                    put("dueDateMillis", l.dueDateMillis)
                    put("paymentSchedule", l.paymentSchedule)
                    put("riskLevel", l.riskLevel)
                    put("negotiable", l.negotiable)
                    put("penaltyRateBps", l.penaltyRateBps)
                    put("status", l.status)
                    put("notes", l.notes ?: "")
                })
            }
        })

        root.put("contacts", JSONArray().apply {
            snapshot.contacts.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("contactType", c.contactType)
                    put("scope", c.scope)
                    put("phone", c.phone ?: "")
                    put("email", c.email ?: "")
                    put("address", c.address ?: "")
                    put("openingBalanceMinor", c.openingBalanceMinor)
                    put("totalInvoicedMinor", c.totalInvoicedMinor)
                    put("totalPaidMinor", c.totalPaidMinor)
                    put("remainingBalanceMinor", c.remainingBalanceMinor)
                    put("currency", c.currency)
                    put("notes", c.notes ?: "")
                })
            }
        })

        root.put("projects", JSONArray().apply {
            snapshot.projects.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("category", p.category)
                    put("clientContactId", p.clientContactId ?: "")
                    put("clientName", p.clientName)
                    put("contractReference", p.contractReference ?: "")
                    put("startDateMillis", p.startDateMillis)
                    put("endDateMillis", p.endDateMillis)
                    put("contractValueMinor", p.contractValueMinor)
                    put("currency", p.currency)
                    put("status", p.status)
                    put("directCostBudgetMinor", p.directCostBudgetMinor)
                    put("indirectCostBudgetMinor", p.indirectCostBudgetMinor)
                    put("notes", p.notes ?: "")
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            snapshot.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("txNumber", t.txNumber)
                    put("txDateMillis", t.txDateMillis)
                    put("scope", t.scope)
                    put("txType", t.txType)
                    put("category", t.category)
                    put("accountId", t.accountId)
                    put("accountName", t.accountName)
                    put("targetAccountId", t.targetAccountId ?: "")
                    put("targetAccountName", t.targetAccountName ?: "")
                    put("projectId", t.projectId ?: "")
                    put("projectName", t.projectName ?: "")
                    put("contactId", t.contactId ?: "")
                    put("contactName", t.contactName ?: "")
                    put("liabilityId", t.liabilityId ?: "")
                    put("amountMinor", t.amountMinor)
                    put("currency", t.currency)
                    put("exchangeRateScaled", t.exchangeRateScaled)
                    put("egpEquivalentMinor", t.egpEquivalentMinor)
                    put("paymentMethod", t.paymentMethod)
                    put("description", t.description)
                    put("status", t.status)
                    put("notes", t.notes ?: "")
                })
            }
        })

        root.put("inventoryItems", JSONArray().apply {
            snapshot.inventoryItems.forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id)
                    put("name", i.name)
                    put("itemKind", i.itemKind)
                    put("baseUnit", i.baseUnit)
                    put("currentQtyScaled", i.currentQtyScaled)
                    put("minStockQtyScaled", i.minStockQtyScaled)
                    put("weightedAvgCostMilliMinor", i.weightedAvgCostMilliMinor)
                    put("lastPurchaseCostMilliMinor", i.lastPurchaseCostMilliMinor)
                    put("currency", i.currency)
                    put("notes", i.notes ?: "")
                })
            }
        })

        root.put("recipes", JSONArray().apply {
            snapshot.recipes.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("category", r.category)
                    put("revisionNumber", r.revisionNumber)
                    put("servingsCount", r.servingsCount)
                    put("prepLossPercentBps", r.prepLossPercentBps)
                    put("finalUsableQtyScaled", r.finalUsableQtyScaled)
                    put("usableUnit", r.usableUnit)
                    put("packagingCostMinor", r.packagingCostMinor)
                    put("laborCostMinor", r.laborCostMinor)
                    put("energyCostMinor", r.energyCostMinor)
                    put("transportCostMinor", r.transportCostMinor)
                    put("overheadCostMinor", r.overheadCostMinor)
                    put("sellingPricePerServingMinor", r.sellingPricePerServingMinor)
                    put("currency", r.currency)
                    put("ingredients", JSONArray().apply {
                        r.ingredients.forEach { ing ->
                            put(JSONObject().apply {
                                put("itemId", ing.itemId)
                                put("itemName", ing.itemName)
                                put("quantityScaled", ing.quantityScaled)
                                put("unit", ing.unit)
                                put("unitCostMilliMinor", ing.unitCostMilliMinor)
                            })
                        }
                    })
                })
            }
        })

        root.put("cateringCostings", JSONArray().apply {
            snapshot.cateringCostings.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("contractTitle", c.contractTitle)
                    put("beneficiariesCount", c.beneficiariesCount)
                    put("mealsPerDay", c.mealsPerDay)
                    put("operatingDays", c.operatingDays)
                    put("sellingPricePerMealMinor", c.sellingPricePerMealMinor)
                    put("foodCostPerMealMinor", c.foodCostPerMealMinor)
                    put("packagingCostPerMealMinor", c.packagingCostPerMealMinor)
                    put("laborCostTotalMinor", c.laborCostTotalMinor)
                    put("transportCostTotalMinor", c.transportCostTotalMinor)
                    put("fuelCostTotalMinor", c.fuelCostTotalMinor)
                    put("utilitiesCostTotalMinor", c.utilitiesCostTotalMinor)
                    put("managementOverheadMinor", c.managementOverheadMinor)
                    put("otherDirectCostMinor", c.otherDirectCostMinor)
                    put("collectionLagDays", c.collectionLagDays)
                    put("currency", c.currency)
                })
            }
        })

        root.put("exportCostings", JSONArray().apply {
            snapshot.exportCostings.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("shipmentName", e.shipmentName)
                    put("cropName", e.cropName)
                    put("incoterm", e.incoterm)
                    put("grossPurchasedKgScaled", e.grossPurchasedKgScaled)
                    put("rejectedKgScaled", e.rejectedKgScaled)
                    put("purchaseCostMinor", e.purchaseCostMinor)
                    put("harvestingCostMinor", e.harvestingCostMinor)
                    put("sortingGradingCostMinor", e.sortingGradingCostMinor)
                    put("washingTreatmentLabCostMinor", e.washingTreatmentLabCostMinor)
                    put("packagingCostMinor", e.packagingCostMinor)
                    put("storageRefrigCostMinor", e.storageRefrigCostMinor)
                    put("internalTransportCostMinor", e.internalTransportCostMinor)
                    put("customsClearanceCostMinor", e.customsClearanceCostMinor)
                    put("shippingCostMinor", e.shippingCostMinor)
                    put("insuranceCostMinor", e.insuranceCostMinor)
                    put("bankFeesCostMinor", e.bankFeesCostMinor)
                    put("exportDocsOtherCostMinor", e.exportDocsOtherCostMinor)
                    put("sellingCurrency", e.sellingCurrency)
                    put("exchangeRateToEgpScaled", e.exchangeRateToEgpScaled)
                    put("exchangeRateDateMillis", e.exchangeRateDateMillis)
                    put("sellingPricePerTonForeignMinor", e.sellingPricePerTonForeignMinor)
                })
            }
        })

        return root.toString(2)
    }

    fun parseBackupJson(jsonText: String): BackupSnapshot {
        val root = JSONObject(jsonText)
        val accounts = mutableListOf<FinancialAccount>()
        val accArr = root.optJSONArray("accounts") ?: JSONArray()
        for (i in 0 until accArr.length()) {
            val o = accArr.getJSONObject(i)
            accounts.add(
                FinancialAccount(
                    id = o.optString("id"),
                    name = o.getString("name"),
                    accountType = o.optString("accountType", "CASHBOX"),
                    scope = o.optString("scope", "COMPANY"),
                    currency = o.optString("currency", "EGP"),
                    openingBalanceMinor = o.optLong("openingBalanceMinor"),
                    currentBalanceMinor = o.optLong("currentBalanceMinor"),
                    bankName = o.optString("bankName").ifBlank { null },
                    accountNumberLast4 = o.optString("accountNumberLast4").ifBlank { null },
                    notes = o.optString("notes").ifBlank { null },
                    archived = o.optBoolean("archived", false)
                )
            )
        }

        val assets = mutableListOf<AssetRecord>()
        val assetArr = root.optJSONArray("assets") ?: JSONArray()
        for (i in 0 until assetArr.length()) {
            val o = assetArr.getJSONObject(i)
            assets.add(
                AssetRecord(
                    id = o.optString("id"),
                    name = o.getString("name"),
                    category = o.optString("category", "OTHER"),
                    scope = o.optString("scope", "COMPANY"),
                    valueMinor = o.optLong("valueMinor"),
                    currency = o.optString("currency", "EGP"),
                    locationOrAccount = o.optString("locationOrAccount", "غير محدد"),
                    valuationDateMillis = o.optLong("valuationDateMillis"),
                    notes = o.optString("notes").ifBlank { null }
                )
            )
        }

        val liabilities = mutableListOf<LiabilityRecord>()
        val liabArr = root.optJSONArray("liabilities") ?: JSONArray()
        for (i in 0 until liabArr.length()) {
            val o = liabArr.getJSONObject(i)
            liabilities.add(
                LiabilityRecord(
                    id = o.optString("id"),
                    title = o.getString("title"),
                    creditorName = o.getString("creditorName"),
                    category = o.optString("category", "COMPANY_DEBT"),
                    scope = o.optString("scope", "COMPANY"),
                    originalAmountMinor = o.optLong("originalAmountMinor"),
                    paidAmountMinor = o.optLong("paidAmountMinor"),
                    remainingAmountMinor = o.optLong("remainingAmountMinor"),
                    currency = o.optString("currency", "EGP"),
                    dueDateMillis = o.optLong("dueDateMillis"),
                    paymentSchedule = o.optString("paymentSchedule", "ONE_TIME"),
                    riskLevel = o.optString("riskLevel", "MEDIUM"),
                    negotiable = o.optBoolean("negotiable", true),
                    penaltyRateBps = o.optLong("penaltyRateBps"),
                    status = o.optString("status", "ACTIVE"),
                    notes = o.optString("notes").ifBlank { null }
                )
            )
        }

        val contacts = mutableListOf<ContactRecord>()
        val contArr = root.optJSONArray("contacts") ?: JSONArray()
        for (i in 0 until contArr.length()) {
            val o = contArr.getJSONObject(i)
            contacts.add(
                ContactRecord(
                    id = o.optString("id"),
                    name = o.getString("name"),
                    contactType = o.optString("contactType", "CUSTOMER"),
                    scope = o.optString("scope", "COMPANY"),
                    phone = o.optString("phone").ifBlank { null },
                    email = o.optString("email").ifBlank { null },
                    address = o.optString("address").ifBlank { null },
                    openingBalanceMinor = o.optLong("openingBalanceMinor"),
                    totalInvoicedMinor = o.optLong("totalInvoicedMinor"),
                    totalPaidMinor = o.optLong("totalPaidMinor"),
                    remainingBalanceMinor = o.optLong("remainingBalanceMinor"),
                    currency = o.optString("currency", "EGP"),
                    notes = o.optString("notes").ifBlank { null }
                )
            )
        }

        val projects = mutableListOf<ProjectRecord>()
        val projArr = root.optJSONArray("projects") ?: JSONArray()
        for (i in 0 until projArr.length()) {
            val o = projArr.getJSONObject(i)
            projects.add(
                ProjectRecord(
                    id = o.optString("id"),
                    name = o.getString("name"),
                    category = o.optString("category", "FOOD_SUPPLY"),
                    clientContactId = o.optString("clientContactId").ifBlank { null },
                    clientName = o.optString("clientName", "غير محدد"),
                    contractReference = o.optString("contractReference").ifBlank { null },
                    startDateMillis = o.optLong("startDateMillis"),
                    endDateMillis = o.optLong("endDateMillis"),
                    contractValueMinor = o.optLong("contractValueMinor"),
                    currency = o.optString("currency", "EGP"),
                    status = o.optString("status", "ACTIVE"),
                    directCostBudgetMinor = o.optLong("directCostBudgetMinor"),
                    indirectCostBudgetMinor = o.optLong("indirectCostBudgetMinor"),
                    notes = o.optString("notes").ifBlank { null }
                )
            )
        }

        val txs = mutableListOf<TransactionRecord>()
        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val o = txArr.getJSONObject(i)
            txs.add(
                TransactionRecord(
                    id = o.optString("id"),
                    txNumber = o.getString("txNumber"),
                    txDateMillis = o.optLong("txDateMillis"),
                    scope = o.optString("scope", "COMPANY"),
                    txType = o.optString("txType", "EXPENSE"),
                    category = o.optString("category", "عام"),
                    accountId = o.getString("accountId"),
                    accountName = o.optString("accountName"),
                    targetAccountId = o.optString("targetAccountId").ifBlank { null },
                    targetAccountName = o.optString("targetAccountName").ifBlank { null },
                    projectId = o.optString("projectId").ifBlank { null },
                    projectName = o.optString("projectName").ifBlank { null },
                    contactId = o.optString("contactId").ifBlank { null },
                    contactName = o.optString("contactName").ifBlank { null },
                    liabilityId = o.optString("liabilityId").ifBlank { null },
                    amountMinor = o.optLong("amountMinor"),
                    currency = o.optString("currency", "EGP"),
                    exchangeRateScaled = o.optLong("exchangeRateScaled", 10_000L),
                    egpEquivalentMinor = o.optLong("egpEquivalentMinor"),
                    paymentMethod = o.optString("paymentMethod", "CASH"),
                    description = o.optString("description"),
                    status = o.optString("status", "POSTED"),
                    notes = o.optString("notes").ifBlank { null }
                )
            )
        }

        val inv = mutableListOf<InventoryItem>()
        val invArr = root.optJSONArray("inventoryItems") ?: JSONArray()
        for (i in 0 until invArr.length()) {
            val o = invArr.getJSONObject(i)
            inv.add(
                InventoryItem(
                    id = o.optString("id"),
                    name = o.getString("name"),
                    itemKind = o.optString("itemKind", "RAW_MATERIAL"),
                    baseUnit = o.optString("baseUnit", "KILOGRAM"),
                    currentQtyScaled = o.optLong("currentQtyScaled"),
                    minStockQtyScaled = o.optLong("minStockQtyScaled"),
                    weightedAvgCostMilliMinor = o.optLong("weightedAvgCostMilliMinor"),
                    lastPurchaseCostMilliMinor = o.optLong("lastPurchaseCostMilliMinor"),
                    currency = o.optString("currency", "EGP"),
                    notes = o.optString("notes").ifBlank { null }
                )
            )
        }

        val recipes = mutableListOf<RecipeRecord>()
        val recArr = root.optJSONArray("recipes") ?: JSONArray()
        for (i in 0 until recArr.length()) {
            val o = recArr.getJSONObject(i)
            val ingArr = o.optJSONArray("ingredients") ?: JSONArray()
            val ings = (0 until ingArr.length()).map { j ->
                val io = ingArr.getJSONObject(j)
                RecipeIngredient(
                    itemId = io.optString("itemId"),
                    itemName = io.optString("itemName"),
                    quantityScaled = io.optLong("quantityScaled"),
                    unit = io.optString("unit", "KILOGRAM"),
                    unitCostMilliMinor = io.optLong("unitCostMilliMinor")
                )
            }
            recipes.add(
                RecipeRecord(
                    id = o.optString("id"),
                    name = o.getString("name"),
                    category = o.optString("category", "وجبات"),
                    revisionNumber = o.optLong("revisionNumber", 1L),
                    servingsCount = o.optLong("servingsCount", 1L),
                    prepLossPercentBps = o.optLong("prepLossPercentBps"),
                    finalUsableQtyScaled = o.optLong("finalUsableQtyScaled", 10_000L),
                    usableUnit = o.optString("usableUnit", "KILOGRAM"),
                    packagingCostMinor = o.optLong("packagingCostMinor"),
                    laborCostMinor = o.optLong("laborCostMinor"),
                    energyCostMinor = o.optLong("energyCostMinor"),
                    transportCostMinor = o.optLong("transportCostMinor"),
                    overheadCostMinor = o.optLong("overheadCostMinor"),
                    sellingPricePerServingMinor = o.optLong("sellingPricePerServingMinor"),
                    currency = o.optString("currency", "EGP"),
                    ingredients = ings
                )
            )
        }

        val caterings = mutableListOf<CateringCosting>()
        val catArr = root.optJSONArray("cateringCostings") ?: JSONArray()
        for (i in 0 until catArr.length()) {
            val o = catArr.getJSONObject(i)
            caterings.add(
                CateringCosting(
                    id = o.optString("id"),
                    contractTitle = o.getString("contractTitle"),
                    beneficiariesCount = o.optLong("beneficiariesCount"),
                    mealsPerDay = o.optLong("mealsPerDay"),
                    operatingDays = o.optLong("operatingDays"),
                    sellingPricePerMealMinor = o.optLong("sellingPricePerMealMinor"),
                    foodCostPerMealMinor = o.optLong("foodCostPerMealMinor"),
                    packagingCostPerMealMinor = o.optLong("packagingCostPerMealMinor"),
                    laborCostTotalMinor = o.optLong("laborCostTotalMinor"),
                    transportCostTotalMinor = o.optLong("transportCostTotalMinor"),
                    fuelCostTotalMinor = o.optLong("fuelCostTotalMinor"),
                    utilitiesCostTotalMinor = o.optLong("utilitiesCostTotalMinor"),
                    managementOverheadMinor = o.optLong("managementOverheadMinor"),
                    otherDirectCostMinor = o.optLong("otherDirectCostMinor"),
                    collectionLagDays = o.optLong("collectionLagDays"),
                    currency = o.optString("currency", "EGP")
                )
            )
        }

        val exports = mutableListOf<ExportCosting>()
        val expArr = root.optJSONArray("exportCostings") ?: JSONArray()
        for (i in 0 until expArr.length()) {
            val o = expArr.getJSONObject(i)
            exports.add(
                ExportCosting(
                    id = o.optString("id"),
                    shipmentName = o.getString("shipmentName"),
                    cropName = o.getString("cropName"),
                    incoterm = o.optString("incoterm", "FOB"),
                    grossPurchasedKgScaled = o.optLong("grossPurchasedKgScaled"),
                    rejectedKgScaled = o.optLong("rejectedKgScaled"),
                    purchaseCostMinor = o.optLong("purchaseCostMinor"),
                    harvestingCostMinor = o.optLong("harvestingCostMinor"),
                    sortingGradingCostMinor = o.optLong("sortingGradingCostMinor"),
                    washingTreatmentLabCostMinor = o.optLong("washingTreatmentLabCostMinor"),
                    packagingCostMinor = o.optLong("packagingCostMinor"),
                    storageRefrigCostMinor = o.optLong("storageRefrigCostMinor"),
                    internalTransportCostMinor = o.optLong("internalTransportCostMinor"),
                    customsClearanceCostMinor = o.optLong("customsClearanceCostMinor"),
                    shippingCostMinor = o.optLong("shippingCostMinor"),
                    insuranceCostMinor = o.optLong("insuranceCostMinor"),
                    bankFeesCostMinor = o.optLong("bankFeesCostMinor"),
                    exportDocsOtherCostMinor = o.optLong("exportDocsOtherCostMinor"),
                    sellingCurrency = o.optString("sellingCurrency", "USD"),
                    exchangeRateToEgpScaled = o.optLong("exchangeRateToEgpScaled", 10_000L),
                    exchangeRateDateMillis = o.optLong("exchangeRateDateMillis"),
                    sellingPricePerTonForeignMinor = o.optLong("sellingPricePerTonForeignMinor")
                )
            )
        }

        return BackupSnapshot(accounts, assets, liabilities, contacts, projects, txs, inv, recipes, caterings, exports)
    }

    fun buildTransactionsCsv(transactions: List<TransactionRecord>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Arabic Excel compatibility
        sb.appendLine("رقم القيد,التاريخ,الحساب المالي,النوع,التصنيف,الخزينة/البنك,المبلغ,العملة,المعادل بالجنيه,المشروع,الجهة,الوصف,الحالة")
        transactions.forEach { t ->
            fun esc(s: String?) = "\"${(s ?: "").replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(t.txNumber),
                    esc(MoneyMath.formatDate(t.txDateMillis)),
                    esc(TxScope.safeValueOf(t.scope).arabicLabel),
                    esc(TransactionType.safeValueOf(t.txType).arabicLabel),
                    esc(t.category),
                    esc(t.accountName),
                    MoneyMath.formatMoneyPlain(t.amountMinor).replace(",", ""),
                    esc(t.currency),
                    MoneyMath.formatMoneyPlain(t.egpEquivalentMinor).replace(",", ""),
                    esc(t.projectName),
                    esc(t.contactName),
                    esc(t.description),
                    esc(t.status)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = try {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("تعذر فتح مسار الحفظ")
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = try {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: error("تعذر قراءة الملف")
        Result.success(text)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun generateFinancialReportPdf(
        context: Context,
        uri: Uri,
        reportTitle: String,
        lines: List<String>
    ): Result<Unit> {
        val doc = PdfDocument()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f

            val titlePaint = TextPaint().apply {
                color = Color.parseColor("#4A148C")
                textSize = 18f
                isFakeBoldText = true
            }
            val subtitlePaint = TextPaint().apply {
                color = Color.parseColor("#0066FF")
                textSize = 12f
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint().apply {
                color = Color.parseColor("#1C1B1F")
                textSize = 11.5f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#D4AF37")
                strokeWidth = 2f
            }

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas: Canvas = page.canvas

            fun drawHeader(c: Canvas) {
                val headerTitle = "الشركة الوطنية اللوجستية | المدير المالي الذكي"
                val header = StaticLayout.Builder.obtain(
                    headerTitle,
                    0, headerTitle.length, titlePaint, (pageWidth - 2 * margin).toInt()
                ).setTextDirection(TextDirectionHeuristics.RTL)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                c.save()
                c.translate(margin, 32f)
                header.draw(c)
                c.restore()

                val subTitle = "$reportTitle — تاريخ الإصدار: ${MoneyMath.formatDateTime(System.currentTimeMillis())}"
                val sub = StaticLayout.Builder.obtain(
                    subTitle,
                    0, subTitle.length,
                    subtitlePaint, (pageWidth - 2 * margin).toInt()
                ).setTextDirection(TextDirectionHeuristics.RTL)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                c.save()
                c.translate(margin, 62f)
                sub.draw(c)
                c.restore()

                c.drawLine(margin, 88f, pageWidth - margin, 88f, linePaint)
            }

            drawHeader(canvas)
            var y = 104f

            for (line in lines) {
                val layout = StaticLayout.Builder.obtain(
                    line, 0, line.length, bodyPaint, (pageWidth - 2 * margin).toInt()
                ).setTextDirection(TextDirectionHeuristics.RTL)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

                if (y + layout.height > pageHeight - 40f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    drawHeader(canvas)
                    y = 104f
                }

                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 8f
            }

            doc.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                doc.writeTo(out)
            } ?: error("تعذر حفظ ملف PDF")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { doc.close() }
        }
    }
}
