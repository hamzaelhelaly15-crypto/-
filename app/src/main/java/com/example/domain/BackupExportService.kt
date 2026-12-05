package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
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
import com.example.data.model.FinancialScope
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityRecord
import com.example.data.model.ProjectRecord
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.SettlementLineItem
import com.example.data.model.SettlementStatementRecord
import com.example.data.model.StockMovement
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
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

    fun buildFinancialReportPdfBytes(
        reportTitle: String,
        lines: List<String>
    ): ByteArray {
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
                    headerTitle, 0, headerTitle.length, titlePaint, (pageWidth - 2 * margin).toInt()
                ).setTextDirection(TextDirectionHeuristics.RTL)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                c.save()
                c.translate(margin, 32f)
                header.draw(c)
                c.restore()

                val subTitle = "$reportTitle — تاريخ الإصدار: ${MoneyMath.formatDateTime(System.currentTimeMillis())}"
                val sub = StaticLayout.Builder.obtain(
                    subTitle, 0, subTitle.length, subtitlePaint, (pageWidth - 2 * margin).toInt()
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
            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            baos.toByteArray()
        } finally {
            runCatching { doc.close() }
        }
    }

    fun writeSettlementPdfToUri(
        context: Context,
        uri: Uri,
        statement: SettlementStatementRecord
    ): Result<Unit> = try {
        val bytes = buildSettlementPdfBytes(statement)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
        } ?: error("تعذر فتح مسار حفظ PDF")
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun buildSettlementPdfBytes(statement: SettlementStatementRecord): ByteArray {
        val doc = PdfDocument()
        return try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 34f
            val contentWidth = pageWidth - 2f * margin // 527px

            // RTL column widths from right to left: index(30) | period/cat(130) | description(262) | amount(105)
            val colAmountW = 105f
            val colDescW = 262f
            val colCatW = 130f
            val colIdxW = 30f
            val xAmount = margin
            val xDesc = xAmount + colAmountW
            val xCat = xDesc + colDescW
            val xIdx = xCat + colCatW

            val titlePaint = TextPaint().apply {
                color = Color.parseColor("#4A148C")
                textSize = 16f
                isFakeBoldText = true
            }
            val metaPaint = TextPaint().apply {
                color = Color.parseColor("#0055CC")
                textSize = 10.5f
                isFakeBoldText = true
            }
            val sectionHeaderPaint = TextPaint().apply {
                color = Color.WHITE
                textSize = 12f
                isFakeBoldText = true
            }
            val thPaint = TextPaint().apply {
                color = Color.parseColor("#2E1065")
                textSize = 10f
                isFakeBoldText = true
            }
            val cellPaint = TextPaint().apply {
                color = Color.parseColor("#1C1B1F")
                textSize = 9.5f
            }
            val cellBoldPaint = TextPaint().apply {
                color = Color.parseColor("#1C1B1F")
                textSize = 10f
                isFakeBoldText = true
            }
            val netGreenPaint = TextPaint().apply {
                color = Color.parseColor("#0B7A3E")
                textSize = 12f
                isFakeBoldText = true
            }
            val netRedPaint = TextPaint().apply {
                color = Color.parseColor("#B00020")
                textSize = 12f
                isFakeBoldText = true
            }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#B8B2CC")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val goldLinePaint = Paint().apply {
                color = Color.parseColor("#D4AF37")
                strokeWidth = 2f
            }
            val sectionBgPaint = Paint().apply { style = Paint.Style.FILL }
            val rowFillPaint = Paint().apply { style = Paint.Style.FILL }

            fun makeRtlLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout =
                StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(16))
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            fun drawPageHeader(c: Canvas): Float {
                val h1 = "الشركة الوطنية اللوجستية | المدير المالي الذكي"
                val l1 = makeRtlLayout(h1, titlePaint, contentWidth.toInt())
                c.save()
                c.translate(margin, 24f)
                l1.draw(c)
                c.restore()

                val titleStr = "${statement.title.ifBlank { "كشف حساب وتسوية (لنا وعلينا)" }} — الجهة: ${statement.partyName} (${FinancialScope.safeValueOf(statement.scope).arabicLabel})"
                val l2 = makeRtlLayout(titleStr, metaPaint, contentWidth.toInt())
                c.save()
                c.translate(margin, 46f)
                l2.draw(c)
                c.restore()

                val dateStr = "تاريخ الإصدار: ${MoneyMath.formatDateTime(System.currentTimeMillis())} | صفحة $pageNum"
                val l3 = makeRtlLayout(dateStr, cellPaint, contentWidth.toInt())
                c.save()
                c.translate(margin, 63f)
                l3.draw(c)
                c.restore()

                c.drawLine(margin, 80f, pageWidth - margin, 80f, goldLinePaint)
                return 92f
            }

            var y = drawPageHeader(canvas)

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > pageHeight - 36f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = drawPageHeader(canvas)
                }
            }

            fun drawTableRow(
                c1Idx: String,
                c2Cat: String,
                c3Desc: String,
                c4Amount: String,
                bgColor: Int,
                textPaint: TextPaint,
                amountPaint: TextPaint = textPaint
            ) {
                val pad = 5f
                val lIdx = makeRtlLayout(c1Idx, textPaint, (colIdxW - 2 * pad).toInt())
                val lCat = makeRtlLayout(c2Cat, textPaint, (colCatW - 2 * pad).toInt())
                val lDesc = makeRtlLayout(c3Desc, textPaint, (colDescW - 2 * pad).toInt())
                val lAmt = makeRtlLayout(c4Amount, amountPaint, (colAmountW - 2 * pad).toInt())
                val rowH = maxOf(lIdx.height, lCat.height, lDesc.height, lAmt.height) + 10f

                ensureSpace(rowH)

                rowFillPaint.color = bgColor
                canvas.drawRect(margin, y, margin + contentWidth, y + rowH, rowFillPaint)
                canvas.drawRect(xAmount, y, xAmount + colAmountW, y + rowH, borderPaint)
                canvas.drawRect(xDesc, y, xDesc + colDescW, y + rowH, borderPaint)
                canvas.drawRect(xCat, y, xCat + colCatW, y + rowH, borderPaint)
                canvas.drawRect(xIdx, y, xIdx + colIdxW, y + rowH, borderPaint)

                fun drawInCell(x: Float, layout: StaticLayout) {
                    canvas.save()
                    canvas.translate(x + pad, y + 5f)
                    layout.draw(canvas)
                    canvas.restore()
                }
                drawInCell(xAmount, lAmt)
                drawInCell(xDesc, lDesc)
                drawInCell(xCat, lCat)
                drawInCell(xIdx, lIdx)

                y += rowH
            }

            fun drawSectionBanner(title: String, bannerHex: String) {
                ensureSpace(48f)
                sectionBgPaint.color = Color.parseColor(bannerHex)
                canvas.drawRect(margin, y, margin + contentWidth, y + 24f, sectionBgPaint)
                val l = makeRtlLayout(title, sectionHeaderPaint, (contentWidth - 12f).toInt())
                canvas.save()
                canvas.translate(margin + 6f, y + 4f)
                l.draw(canvas)
                canvas.restore()
                y += 24f
            }

            fun drawItemsTable(
                sectionTitle: String,
                bannerHex: String,
                col2Header: String,
                col3Header: String,
                col4Header: String,
                items: List<SettlementLineItem>,
                totalLabel: String,
                totalMinor: Long,
                totalBgHex: String
            ) {
                drawSectionBanner(sectionTitle, bannerHex)
                drawTableRow(
                    c1Idx = "م",
                    c2Cat = col2Header,
                    c3Desc = col3Header,
                    c4Amount = col4Header,
                    bgColor = Color.parseColor("#EDE7F6"),
                    textPaint = thPaint
                )
                if (items.isEmpty()) {
                    drawTableRow(
                        c1Idx = "—",
                        c2Cat = "لا توجد بنود",
                        c3Desc = "لم يتم إدراج بنود في هذا القسم",
                        c4Amount = MoneyMath.formatMoney(0L, statement.currency),
                        bgColor = Color.WHITE,
                        textPaint = cellPaint
                    )
                } else {
                    items.forEachIndexed { idx, item ->
                        val bg = if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F8F6FC")
                        val descWithNotes = if (item.notes.isNotBlank()) "${item.description} (${item.notes})" else item.description
                        drawTableRow(
                            c1Idx = "${idx + 1}",
                            c2Cat = item.categoryOrPeriod,
                            c3Desc = descWithNotes,
                            c4Amount = MoneyMath.formatMoney(item.amountMinor, statement.currency),
                            bgColor = bg,
                            textPaint = cellPaint,
                            amountPaint = cellBoldPaint
                        )
                    }
                }
                drawTableRow(
                    c1Idx = "—",
                    c2Cat = "الإجمالي",
                    c3Desc = totalLabel,
                    c4Amount = MoneyMath.formatMoney(totalMinor, statement.currency),
                    bgColor = Color.parseColor(totalBgHex),
                    textPaint = cellBoldPaint
                )
                y += 12f
            }

            // Section 1: Credits ("اللي لينا")
            drawItemsTable(
                sectionTitle = "أولاً: كشف المستحقات والعمولات (اللي لينا)",
                bannerHex = "#4A148C",
                col2Header = "الفترة / التصنيف",
                col3Header = "البيان والملاحظات",
                col4Header = "القيمة (${statement.currency})",
                items = statement.credits,
                totalLabel = "إجمالي المستحقات (لنا) قبل خصم المسحوبات",
                totalMinor = statement.totalCreditsMinor,
                totalBgHex = "#E8F5E9"
            )

            // Section 2: Debits ("اللي علينا / المخصوم")
            drawItemsTable(
                sectionTitle = "ثانياً: كشف المسحوبات والسلف والمصروفات (المخصوم / اللي علينا)",
                bannerHex = "#1E3A8A",
                col2Header = "التصنيف",
                col3Header = "البيان وتفاصيل الحركة",
                col4Header = "القيمة (${statement.currency})",
                items = statement.debits,
                totalLabel = "إجمالي المسحوبات والسلف والمصروفات المطلوب خصمها",
                totalMinor = statement.totalDebitsMinor,
                totalBgHex = "#FFEBEE"
            )

            // Section 3: Final Summary
            val net = statement.netBalanceMinor
            val netLabel = when {
                net > 0L -> "الفرق / صافي الحساب المستحق لنا"
                net < 0L -> "الفرق / صافي الحساب المستحق علينا"
                else -> "صافي الحساب (متوازن - صفر)"
            }
            val netExplanation = when {
                net > 0L -> "رصيد متبقٍ لصالحنا بعد خصم المسحوبات والسلف من المستحقات"
                net < 0L -> "رصيد متبقٍ علينا لصالح الجهة بعد مقاصة المستحقات والمسحوبات"
                else -> "تمت التسوية بالكامل دون رصيد متبقٍ"
            }

            drawSectionBanner("ثالثاً: الخلاصة والفرق والحساب النهائي", "#7C5800")
            drawTableRow(
                c1Idx = "1",
                c2Cat = "إجمالي المستحقات (لنا)",
                c3Desc = "مجموع بنود القسم الأول (${statement.credits.size} بند)",
                c4Amount = MoneyMath.formatMoney(statement.totalCreditsMinor, statement.currency),
                bgColor = Color.WHITE,
                textPaint = cellBoldPaint
            )
            drawTableRow(
                c1Idx = "2",
                c2Cat = "إجمالي المسحوبات والخصومات",
                c3Desc = "مجموع المسحوبات والسلف والمصروفات (${statement.debits.size} بند)",
                c4Amount = MoneyMath.formatMoney(statement.totalDebitsMinor, statement.currency),
                bgColor = Color.parseColor("#F8F6FC"),
                textPaint = cellBoldPaint
            )
            drawTableRow(
                c1Idx = "=",
                c2Cat = netLabel,
                c3Desc = netExplanation,
                c4Amount = MoneyMath.formatMoney(kotlin.math.abs(net), statement.currency),
                bgColor = if (net >= 0L) Color.parseColor("#E8F5E9") else Color.parseColor("#FFEBEE"),
                textPaint = cellBoldPaint,
                amountPaint = if (net >= 0L) netGreenPaint else netRedPaint
            )

            if (statement.notes.isNotBlank()) {
                y += 12f
                drawSectionBanner("رابعاً: حسابات مستقلة وملاحظات محاسبية", "#5D4037")
                val notesLayout = makeRtlLayout(statement.notes.trim(), cellPaint, (contentWidth - 16f).toInt())
                val boxH = notesLayout.height + 16f
                ensureSpace(boxH)
                rowFillPaint.color = Color.parseColor("#FFF8E1")
                canvas.drawRect(margin, y, margin + contentWidth, y + boxH, rowFillPaint)
                canvas.drawRect(margin, y, margin + contentWidth, y + boxH, borderPaint)
                canvas.save()
                canvas.translate(margin + 8f, y + 8f)
                notesLayout.draw(canvas)
                canvas.restore()
                y += boxH
            }

            // Signature / Approval Footer Block
            y += 18f
            ensureSpace(56f)
            val sigColW = contentWidth / 3f
            val sigTitles = listOf("اعتماد المدير المالي والإداري", "مراجعة إدارة الحسابات والتدقيق", "معد التقرير (المحاسب المالي)")
            sigTitles.forEachIndexed { idx, sigTitle ->
                val sx = margin + idx * sigColW
                rowFillPaint.color = Color.parseColor("#F3EDF7")
                canvas.drawRect(sx, y, sx + sigColW, y + 20f, rowFillPaint)
                canvas.drawRect(sx, y, sx + sigColW, y + 20f, borderPaint)
                val tl = makeRtlLayout(sigTitle, thPaint, (sigColW - 8f).toInt())
                canvas.save()
                canvas.translate(sx + 4f, y + 3f)
                tl.draw(canvas)
                canvas.restore()

                rowFillPaint.color = Color.WHITE
                canvas.drawRect(sx, y + 20f, sx + sigColW, y + 52f, rowFillPaint)
                canvas.drawRect(sx, y + 20f, sx + sigColW, y + 52f, borderPaint)
                val signLine = makeRtlLayout("التوقيع / الختم: .....................", cellPaint, (sigColW - 8f).toInt())
                canvas.save()
                canvas.translate(sx + 4f, y + 32f)
                signLine.draw(canvas)
                canvas.restore()
            }

            doc.finishPage(page)
            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            baos.toByteArray()
        } finally {
            runCatching { doc.close() }
        }
    }

    fun printPdfBytes(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray
    ): Result<Unit> {
        return try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return Result.failure(IllegalStateException("خدمة الطباعة غير متاحة على هذا الجهاز"))
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(jobName.ifBlank { "FinancialReport" } + ".pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    try {
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            out.write(pdfBytes)
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.localizedMessage ?: "تعذر تجهيز ملف الطباعة")
                    }
                }
            }
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
