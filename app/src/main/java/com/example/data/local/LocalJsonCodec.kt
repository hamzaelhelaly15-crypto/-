package com.example.data.local

import com.example.data.model.AssetRecord
import com.example.data.model.AuditLog
import com.example.data.model.CateringCosting
import com.example.data.model.ContactRecord
import com.example.data.model.ExportCosting
import com.example.data.model.FinancialAccount
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityRecord
import com.example.data.model.ProductionRun
import com.example.data.model.ProjectRecord
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.StockMovement
import com.example.data.model.TransactionRecord
import com.example.data.model.UserSettings
import com.example.data.model.PoEventRecord
import com.example.data.model.PoEventType
import com.example.data.model.PoEventStatus
import com.example.data.model.CostCenter
import com.example.data.model.SettlementLineItem
import com.example.data.model.SettlementStatementRecord
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject

object CollectionNames {
    const val ACCOUNTS = "accounts"
    const val ASSETS = "assets"
    const val LIABILITIES = "liabilities"
    const val CONTACTS = "contacts"
    const val PROJECTS = "projects"
    const val TRANSACTIONS = "transactions"
    const val INVENTORY_ITEMS = "inventoryItems"
    const val STOCK_MOVEMENTS = "stockMovements"
    const val RECIPES = "recipes"
    const val PRODUCTION_RUNS = "productionRuns"
    const val CATERING_COSTINGS = "cateringCostings"
    const val EXPORT_COSTINGS = "exportCostings"
    const val PO_EVENTS = "po_events"
    const val SETTLEMENTS = "settlements"
    const val AUDIT_LOGS = "auditLogs"
    const val SETTINGS = "settings"

    val allUserCollections = listOf(
        ACCOUNTS, ASSETS, LIABILITIES, CONTACTS, PROJECTS, TRANSACTIONS,
        INVENTORY_ITEMS, STOCK_MOVEMENTS, RECIPES, PRODUCTION_RUNS,
        CATERING_COSTINGS, EXPORT_COSTINGS, PO_EVENTS, SETTLEMENTS, AUDIT_LOGS, SETTINGS
    )
}

object LocalJsonCodec {
    private fun JSONObject.optNullableStr(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun JSONObject.putTimestamp(prefix: String, ts: Timestamp?) {
        if (ts != null) {
            put("${prefix}Sec", ts.seconds)
            put("${prefix}Nano", ts.nanoseconds)
        }
    }

    private fun JSONObject.optTimestamp(prefix: String): Timestamp? {
        if (!has("${prefix}Sec")) return null
        val sec = optLong("${prefix}Sec", 0L)
        val nano = optInt("${prefix}Nano", 0)
        return if (sec > 0L) Timestamp(sec, nano) else null
    }

    fun encodeAccount(a: FinancialAccount): String = JSONObject().apply {
        put("id", a.id)
        put("userId", a.userId)
        put("name", a.name)
        put("accountType", a.accountType)
        put("scope", a.scope)
        put("currency", a.currency)
        put("openingBalanceMinor", a.openingBalanceMinor)
        put("currentBalanceMinor", a.currentBalanceMinor)
        a.bankName?.let { put("bankName", it) }
        a.accountNumberLast4?.let { put("accountNumberLast4", it) }
        a.notes?.let { put("notes", it) }
        put("archived", a.archived)
        putTimestamp("createdAt", a.createdAt)
        putTimestamp("updatedAt", a.updatedAt)
    }.toString()

    fun decodeAccount(json: String): FinancialAccount = JSONObject(json).let { o ->
        FinancialAccount(
            id = o.optString("id"),
            userId = o.optString("userId"),
            name = o.optString("name"),
            accountType = o.optString("accountType"),
            scope = o.optString("scope"),
            currency = o.optString("currency", "EGP"),
            openingBalanceMinor = o.optLong("openingBalanceMinor"),
            currentBalanceMinor = o.optLong("currentBalanceMinor"),
            bankName = o.optNullableStr("bankName"),
            accountNumberLast4 = o.optNullableStr("accountNumberLast4"),
            notes = o.optNullableStr("notes"),
            archived = o.optBoolean("archived", false),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeAsset(a: AssetRecord): String = JSONObject().apply {
        put("id", a.id)
        put("userId", a.userId)
        put("name", a.name)
        put("category", a.category)
        put("scope", a.scope)
        put("valueMinor", a.valueMinor)
        put("currency", a.currency)
        put("locationOrAccount", a.locationOrAccount)
        put("valuationDateMillis", a.valuationDateMillis)
        a.attachmentRef?.let { put("attachmentRef", it) }
        a.notes?.let { put("notes", it) }
        putTimestamp("createdAt", a.createdAt)
        putTimestamp("updatedAt", a.updatedAt)
    }.toString()

    fun decodeAsset(json: String): AssetRecord = JSONObject(json).let { o ->
        AssetRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            name = o.optString("name"),
            category = o.optString("category"),
            scope = o.optString("scope"),
            valueMinor = o.optLong("valueMinor"),
            currency = o.optString("currency", "EGP"),
            locationOrAccount = o.optString("locationOrAccount"),
            valuationDateMillis = o.optLong("valuationDateMillis"),
            attachmentRef = o.optNullableStr("attachmentRef"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeLiability(l: LiabilityRecord): String = JSONObject().apply {
        put("id", l.id)
        put("userId", l.userId)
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
        l.attachmentRef?.let { put("attachmentRef", it) }
        l.notes?.let { put("notes", it) }
        putTimestamp("createdAt", l.createdAt)
        putTimestamp("updatedAt", l.updatedAt)
    }.toString()

    fun decodeLiability(json: String): LiabilityRecord = JSONObject(json).let { o ->
        LiabilityRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            title = o.optString("title"),
            creditorName = o.optString("creditorName"),
            category = o.optString("category"),
            scope = o.optString("scope"),
            originalAmountMinor = o.optLong("originalAmountMinor"),
            paidAmountMinor = o.optLong("paidAmountMinor"),
            remainingAmountMinor = o.optLong("remainingAmountMinor"),
            currency = o.optString("currency", "EGP"),
            dueDateMillis = o.optLong("dueDateMillis"),
            paymentSchedule = o.optString("paymentSchedule"),
            riskLevel = o.optString("riskLevel"),
            negotiable = o.optBoolean("negotiable", true),
            penaltyRateBps = o.optLong("penaltyRateBps"),
            status = o.optString("status"),
            attachmentRef = o.optNullableStr("attachmentRef"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeContact(c: ContactRecord): String = JSONObject().apply {
        put("id", c.id)
        put("userId", c.userId)
        put("name", c.name)
        put("contactType", c.contactType)
        put("scope", c.scope)
        c.phone?.let { put("phone", it) }
        c.email?.let { put("email", it) }
        c.address?.let { put("address", it) }
        put("openingBalanceMinor", c.openingBalanceMinor)
        put("totalInvoicedMinor", c.totalInvoicedMinor)
        put("totalPaidMinor", c.totalPaidMinor)
        put("remainingBalanceMinor", c.remainingBalanceMinor)
        put("currency", c.currency)
        c.attachmentRef?.let { put("attachmentRef", it) }
        c.notes?.let { put("notes", it) }
        putTimestamp("createdAt", c.createdAt)
        putTimestamp("updatedAt", c.updatedAt)
    }.toString()

    fun decodeContact(json: String): ContactRecord = JSONObject(json).let { o ->
        ContactRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            name = o.optString("name"),
            contactType = o.optString("contactType"),
            scope = o.optString("scope"),
            phone = o.optNullableStr("phone"),
            email = o.optNullableStr("email"),
            address = o.optNullableStr("address"),
            openingBalanceMinor = o.optLong("openingBalanceMinor"),
            totalInvoicedMinor = o.optLong("totalInvoicedMinor"),
            totalPaidMinor = o.optLong("totalPaidMinor"),
            remainingBalanceMinor = o.optLong("remainingBalanceMinor"),
            currency = o.optString("currency", "EGP"),
            attachmentRef = o.optNullableStr("attachmentRef"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeProject(p: ProjectRecord): String = JSONObject().apply {
        put("id", p.id)
        put("userId", p.userId)
        put("name", p.name)
        put("category", p.category)
        p.clientContactId?.let { put("clientContactId", it) }
        put("clientName", p.clientName)
        p.contractReference?.let { put("contractReference", it) }
        put("startDateMillis", p.startDateMillis)
        put("endDateMillis", p.endDateMillis)
        put("contractValueMinor", p.contractValueMinor)
        put("currency", p.currency)
        put("status", p.status)
        put("directCostBudgetMinor", p.directCostBudgetMinor)
        put("indirectCostBudgetMinor", p.indirectCostBudgetMinor)
        p.documentRef?.let { put("documentRef", it) }
        p.notes?.let { put("notes", it) }
        putTimestamp("createdAt", p.createdAt)
        putTimestamp("updatedAt", p.updatedAt)
    }.toString()

    fun decodeProject(json: String): ProjectRecord = JSONObject(json).let { o ->
        ProjectRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            name = o.optString("name"),
            category = o.optString("category"),
            clientContactId = o.optNullableStr("clientContactId"),
            clientName = o.optString("clientName"),
            contractReference = o.optNullableStr("contractReference"),
            startDateMillis = o.optLong("startDateMillis"),
            endDateMillis = o.optLong("endDateMillis"),
            contractValueMinor = o.optLong("contractValueMinor"),
            currency = o.optString("currency", "EGP"),
            status = o.optString("status"),
            directCostBudgetMinor = o.optLong("directCostBudgetMinor"),
            indirectCostBudgetMinor = o.optLong("indirectCostBudgetMinor"),
            documentRef = o.optNullableStr("documentRef"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeTransaction(t: TransactionRecord): String = JSONObject().apply {
        put("id", t.id)
        put("userId", t.userId)
        put("txNumber", t.txNumber)
        put("txDateMillis", t.txDateMillis)
        put("scope", t.scope)
        put("txType", t.txType)
        put("category", t.category)
        put("accountId", t.accountId)
        put("accountName", t.accountName)
        t.targetAccountId?.let { put("targetAccountId", it) }
        t.targetAccountName?.let { put("targetAccountName", it) }
        t.projectId?.let { put("projectId", it) }
        t.projectName?.let { put("projectName", it) }
        t.contactId?.let { put("contactId", it) }
        t.contactName?.let { put("contactName", it) }
        t.liabilityId?.let { put("liabilityId", it) }
        put("amountMinor", t.amountMinor)
        put("currency", t.currency)
        put("exchangeRateScaled", t.exchangeRateScaled)
        put("egpEquivalentMinor", t.egpEquivalentMinor)
        put("paymentMethod", t.paymentMethod)
        put("description", t.description)
        t.attachmentRef?.let { put("attachmentRef", it) }
        put("status", t.status)
        t.notes?.let { put("notes", it) }
        putTimestamp("createdAt", t.createdAt)
        putTimestamp("updatedAt", t.updatedAt)
    }.toString()

    fun decodeTransaction(json: String): TransactionRecord = JSONObject(json).let { o ->
        TransactionRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            txNumber = o.optString("txNumber"),
            txDateMillis = o.optLong("txDateMillis"),
            scope = o.optString("scope"),
            txType = o.optString("txType"),
            category = o.optString("category"),
            accountId = o.optString("accountId"),
            accountName = o.optString("accountName"),
            targetAccountId = o.optNullableStr("targetAccountId"),
            targetAccountName = o.optNullableStr("targetAccountName"),
            projectId = o.optNullableStr("projectId"),
            projectName = o.optNullableStr("projectName"),
            contactId = o.optNullableStr("contactId"),
            contactName = o.optNullableStr("contactName"),
            liabilityId = o.optNullableStr("liabilityId"),
            amountMinor = o.optLong("amountMinor"),
            currency = o.optString("currency", "EGP"),
            exchangeRateScaled = o.optLong("exchangeRateScaled", 10_000L),
            egpEquivalentMinor = o.optLong("egpEquivalentMinor"),
            paymentMethod = o.optString("paymentMethod"),
            description = o.optString("description"),
            attachmentRef = o.optNullableStr("attachmentRef"),
            status = o.optString("status"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeInventoryItem(i: InventoryItem): String = JSONObject().apply {
        put("id", i.id)
        put("userId", i.userId)
        put("name", i.name)
        put("itemKind", i.itemKind)
        put("baseUnit", i.baseUnit)
        put("currentQtyScaled", i.currentQtyScaled)
        put("minStockQtyScaled", i.minStockQtyScaled)
        put("weightedAvgCostMilliMinor", i.weightedAvgCostMilliMinor)
        put("lastPurchaseCostMilliMinor", i.lastPurchaseCostMilliMinor)
        put("currency", i.currency)
        i.notes?.let { put("notes", it) }
        putTimestamp("createdAt", i.createdAt)
        putTimestamp("updatedAt", i.updatedAt)
    }.toString()

    fun decodeInventoryItem(json: String): InventoryItem = JSONObject(json).let { o ->
        InventoryItem(
            id = o.optString("id"),
            userId = o.optString("userId"),
            name = o.optString("name"),
            itemKind = o.optString("itemKind"),
            baseUnit = o.optString("baseUnit"),
            currentQtyScaled = o.optLong("currentQtyScaled"),
            minStockQtyScaled = o.optLong("minStockQtyScaled"),
            weightedAvgCostMilliMinor = o.optLong("weightedAvgCostMilliMinor"),
            lastPurchaseCostMilliMinor = o.optLong("lastPurchaseCostMilliMinor"),
            currency = o.optString("currency", "EGP"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeStockMovement(m: StockMovement): String = JSONObject().apply {
        put("id", m.id)
        put("userId", m.userId)
        put("itemId", m.itemId)
        put("itemName", m.itemName)
        put("movementType", m.movementType)
        put("quantityInputScaled", m.quantityInputScaled)
        put("inputUnit", m.inputUnit)
        put("quantityBaseScaled", m.quantityBaseScaled)
        put("unitCostMilliMinor", m.unitCostMilliMinor)
        put("totalCostMinor", m.totalCostMinor)
        m.supplierContactId?.let { put("supplierContactId", it) }
        m.supplierName?.let { put("supplierName", it) }
        m.projectId?.let { put("projectId", it) }
        put("movementDateMillis", m.movementDateMillis)
        m.reason?.let { put("reason", it) }
        m.notes?.let { put("notes", it) }
        putTimestamp("createdAt", m.createdAt)
        putTimestamp("updatedAt", m.updatedAt)
    }.toString()

    fun decodeStockMovement(json: String): StockMovement = JSONObject(json).let { o ->
        StockMovement(
            id = o.optString("id"),
            userId = o.optString("userId"),
            itemId = o.optString("itemId"),
            itemName = o.optString("itemName"),
            movementType = o.optString("movementType"),
            quantityInputScaled = o.optLong("quantityInputScaled"),
            inputUnit = o.optString("inputUnit"),
            quantityBaseScaled = o.optLong("quantityBaseScaled"),
            unitCostMilliMinor = o.optLong("unitCostMilliMinor"),
            totalCostMinor = o.optLong("totalCostMinor"),
            supplierContactId = o.optNullableStr("supplierContactId"),
            supplierName = o.optNullableStr("supplierName"),
            projectId = o.optNullableStr("projectId"),
            movementDateMillis = o.optLong("movementDateMillis"),
            reason = o.optNullableStr("reason"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeRecipe(r: RecipeRecord): String = JSONObject().apply {
        put("id", r.id)
        put("userId", r.userId)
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
        r.revisionNotes?.let { put("revisionNotes", it) }
        putTimestamp("createdAt", r.createdAt)
        putTimestamp("updatedAt", r.updatedAt)
    }.toString()

    fun decodeRecipe(json: String): RecipeRecord = JSONObject(json).let { o ->
        val ingArr = o.optJSONArray("ingredients") ?: JSONArray()
        val ings = (0 until ingArr.length()).map { idx ->
            val obj = ingArr.getJSONObject(idx)
            RecipeIngredient(
                itemId = obj.optString("itemId"),
                itemName = obj.optString("itemName"),
                quantityScaled = obj.optLong("quantityScaled"),
                unit = obj.optString("unit"),
                unitCostMilliMinor = obj.optLong("unitCostMilliMinor")
            )
        }
        RecipeRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            name = o.optString("name"),
            category = o.optString("category"),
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
            ingredients = ings,
            revisionNotes = o.optNullableStr("revisionNotes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeProductionRun(p: ProductionRun): String = JSONObject().apply {
        put("id", p.id)
        put("userId", p.userId)
        put("recipeId", p.recipeId)
        put("recipeName", p.recipeName)
        p.projectId?.let { put("projectId", it) }
        put("plannedQtyScaled", p.plannedQtyScaled)
        put("actualQtyScaled", p.actualQtyScaled)
        put("theoreticalConsumedCostMinor", p.theoreticalConsumedCostMinor)
        put("actualConsumedCostMinor", p.actualConsumedCostMinor)
        put("returnedCostMinor", p.returnedCostMinor)
        put("wasteCostMinor", p.wasteCostMinor)
        put("damagedQtyScaled", p.damagedQtyScaled)
        p.lossReason?.let { put("lossReason", it) }
        put("runDateMillis", p.runDateMillis)
        p.notes?.let { put("notes", it) }
        putTimestamp("createdAt", p.createdAt)
        putTimestamp("updatedAt", p.updatedAt)
    }.toString()

    fun decodeProductionRun(json: String): ProductionRun = JSONObject(json).let { o ->
        ProductionRun(
            id = o.optString("id"),
            userId = o.optString("userId"),
            recipeId = o.optString("recipeId"),
            recipeName = o.optString("recipeName"),
            projectId = o.optNullableStr("projectId"),
            plannedQtyScaled = o.optLong("plannedQtyScaled"),
            actualQtyScaled = o.optLong("actualQtyScaled"),
            theoreticalConsumedCostMinor = o.optLong("theoreticalConsumedCostMinor"),
            actualConsumedCostMinor = o.optLong("actualConsumedCostMinor"),
            returnedCostMinor = o.optLong("returnedCostMinor"),
            wasteCostMinor = o.optLong("wasteCostMinor"),
            damagedQtyScaled = o.optLong("damagedQtyScaled"),
            lossReason = o.optNullableStr("lossReason"),
            runDateMillis = o.optLong("runDateMillis"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeCateringCosting(c: CateringCosting): String = JSONObject().apply {
        put("id", c.id)
        put("userId", c.userId)
        put("contractTitle", c.contractTitle)
        c.projectId?.let { put("projectId", it) }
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
        c.notes?.let { put("notes", it) }
        putTimestamp("createdAt", c.createdAt)
        putTimestamp("updatedAt", c.updatedAt)
    }.toString()

    fun decodeCateringCosting(json: String): CateringCosting = JSONObject(json).let { o ->
        CateringCosting(
            id = o.optString("id"),
            userId = o.optString("userId"),
            contractTitle = o.optString("contractTitle"),
            projectId = o.optNullableStr("projectId"),
            beneficiariesCount = o.optLong("beneficiariesCount"),
            mealsPerDay = o.optLong("mealsPerDay", 1L),
            operatingDays = o.optLong("operatingDays", 1L),
            sellingPricePerMealMinor = o.optLong("sellingPricePerMealMinor"),
            foodCostPerMealMinor = o.optLong("foodCostPerMealMinor"),
            packagingCostPerMealMinor = o.optLong("packagingCostPerMealMinor"),
            laborCostTotalMinor = o.optLong("laborCostTotalMinor"),
            transportCostTotalMinor = o.optLong("transportCostTotalMinor"),
            fuelCostTotalMinor = o.optLong("fuelCostTotalMinor"),
            utilitiesCostTotalMinor = o.optLong("utilitiesCostTotalMinor"),
            managementOverheadMinor = o.optLong("managementOverheadMinor"),
            otherDirectCostMinor = o.optLong("otherDirectCostMinor"),
            collectionLagDays = o.optLong("collectionLagDays", 30L),
            currency = o.optString("currency", "EGP"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeExportCosting(e: ExportCosting): String = JSONObject().apply {
        put("id", e.id)
        put("userId", e.userId)
        put("shipmentName", e.shipmentName)
        put("cropName", e.cropName)
        put("incoterm", e.incoterm)
        e.projectId?.let { put("projectId", it) }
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
        e.notes?.let { put("notes", it) }
        putTimestamp("createdAt", e.createdAt)
        putTimestamp("updatedAt", e.updatedAt)
    }.toString()

    fun decodeExportCosting(json: String): ExportCosting = JSONObject(json).let { o ->
        ExportCosting(
            id = o.optString("id"),
            userId = o.optString("userId"),
            shipmentName = o.optString("shipmentName"),
            cropName = o.optString("cropName"),
            incoterm = o.optString("incoterm", "FOB"),
            projectId = o.optNullableStr("projectId"),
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
            sellingPricePerTonForeignMinor = o.optLong("sellingPricePerTonForeignMinor"),
            notes = o.optNullableStr("notes"),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodeAuditLog(a: AuditLog): String = JSONObject().apply {
        put("id", a.id)
        put("userId", a.userId)
        put("action", a.action)
        put("entityType", a.entityType)
        put("entityId", a.entityId)
        put("summary", a.summary)
        a.beforeSnapshot?.let { put("beforeSnapshot", it) }
        a.afterSnapshot?.let { put("afterSnapshot", it) }
        put("performedByEmail", a.performedByEmail)
        putTimestamp("createdAt", a.createdAt)
    }.toString()

    fun decodeAuditLog(json: String): AuditLog = JSONObject(json).let { o ->
        AuditLog(
            id = o.optString("id"),
            userId = o.optString("userId"),
            action = o.optString("action"),
            entityType = o.optString("entityType"),
            entityId = o.optString("entityId"),
            summary = o.optString("summary"),
            beforeSnapshot = o.optNullableStr("beforeSnapshot"),
            afterSnapshot = o.optNullableStr("afterSnapshot"),
            performedByEmail = o.optString("performedByEmail"),
            createdAt = o.optTimestamp("createdAt")
        )
    }

    fun encodeSettings(s: UserSettings): String = JSONObject().apply {
        put("id", s.id)
        put("userId", s.userId)
        put("defaultCurrency", s.defaultCurrency)
        put("lowCashAlertThresholdMinor", s.lowCashAlertThresholdMinor)
        put("upcomingDueDays", s.upcomingDueDays)
        put("wasteAlertPercentBps", s.wasteAlertPercentBps)
        put("alertsEnabled", s.alertsEnabled)
        putTimestamp("createdAt", s.createdAt)
        putTimestamp("updatedAt", s.updatedAt)
    }.toString()

    fun decodeSettings(json: String): UserSettings = JSONObject(json).let { o ->
        UserSettings(
            id = o.optString("id", "preferences"),
            userId = o.optString("userId"),
            defaultCurrency = o.optString("defaultCurrency", "EGP"),
            lowCashAlertThresholdMinor = o.optLong("lowCashAlertThresholdMinor", 500_000L),
            upcomingDueDays = o.optLong("upcomingDueDays", 7L),
            wasteAlertPercentBps = o.optLong("wasteAlertPercentBps", 500L),
            alertsEnabled = o.optBoolean("alertsEnabled", true),
            createdAt = o.optTimestamp("createdAt"),
            updatedAt = o.optTimestamp("updatedAt")
        )
    }

    fun encodePoEvent(e: PoEventRecord): String = JSONObject().apply {
        put("id", e.id)
        put("type", e.type.name)
        put("title", e.title)
        put("entityName", e.entityName)
        put("costCenter", e.costCenter.name)
        put("currency", e.currency)
        put("totalAmount", e.totalAmount)
        put("itemsDescription", e.itemsDescription)
        put("executionDate", e.executionDate)
        put("status", e.status.name)
        put("authorizedByOwner", e.authorizedByOwner)
        e.authorizationTimestamp?.let { put("authorizationTimestamp", it) }
        e.aiFilterSummary?.let { put("aiFilterSummary", it) }
        e.aiAlerts?.let { put("aiAlerts", it) }
        e.cfoDecision?.let { put("cfoDecision", it) }
        put("auditTrail", e.auditTrail)
        put("createdAt", e.createdAt)
    }.toString()

    fun decodePoEvent(json: String): PoEventRecord = JSONObject(json).let { o ->
        PoEventRecord(
            id = o.optString("id"),
            type = PoEventType.safeValueOf(o.optString("type")),
            title = o.optString("title"),
            entityName = o.optString("entityName"),
            costCenter = CostCenter.safeValueOf(o.optString("costCenter")),
            currency = o.optString("currency", "EGP"),
            totalAmount = o.optDouble("totalAmount", 0.0),
            itemsDescription = o.optString("itemsDescription"),
            executionDate = o.optLong("executionDate", System.currentTimeMillis()),
            status = PoEventStatus.safeValueOf(o.optString("status")),
            authorizedByOwner = o.optBoolean("authorizedByOwner", false),
            authorizationTimestamp = if (o.has("authorizationTimestamp") && !o.isNull("authorizationTimestamp")) o.optLong("authorizationTimestamp") else null,
            aiFilterSummary = o.optNullableStr("aiFilterSummary"),
            aiAlerts = o.optNullableStr("aiAlerts"),
            cfoDecision = o.optNullableStr("cfoDecision"),
            auditTrail = o.optString("auditTrail", "أنشئ بواسطة المالك"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
    }

    fun encodeSettlement(s: SettlementStatementRecord): String = JSONObject().apply {
        put("id", s.id)
        put("userId", s.userId)
        put("title", s.title)
        put("partyName", s.partyName)
        put("scope", s.scope)
        put("currency", s.currency)
        put("totalCreditsMinor", s.totalCreditsMinor)
        put("totalDebitsMinor", s.totalDebitsMinor)
        put("netBalanceMinor", s.netBalanceMinor)
        s.linkedContactId?.let { put("linkedContactId", it) }
        s.linkedLiabilityId?.let { put("linkedLiabilityId", it) }
        put("notes", s.notes)
        put("createdAtMillis", s.createdAtMillis)
        put("updatedAtMillis", s.updatedAtMillis)
        fun encodeItems(items: List<SettlementLineItem>) = JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("categoryOrPeriod", item.categoryOrPeriod)
                    put("description", item.description)
                    put("amountMinor", item.amountMinor)
                    put("notes", item.notes)
                })
            }
        }
        put("credits", encodeItems(s.credits))
        put("debits", encodeItems(s.debits))
    }.toString()

    fun decodeSettlement(json: String): SettlementStatementRecord = JSONObject(json).let { o ->
        fun decodeItems(arr: JSONArray?): List<SettlementLineItem> {
            if (arr == null) return emptyList()
            return List(arr.length()) { idx ->
                val obj = arr.optJSONObject(idx) ?: JSONObject()
                SettlementLineItem(
                    id = obj.optString("id"),
                    categoryOrPeriod = obj.optString("categoryOrPeriod"),
                    description = obj.optString("description"),
                    amountMinor = obj.optLong("amountMinor", 0L),
                    notes = obj.optString("notes")
                )
            }
        }
        SettlementStatementRecord(
            id = o.optString("id"),
            userId = o.optString("userId"),
            title = o.optString("title", "كشف حساب وتسوية (لنا وعلينا)"),
            partyName = o.optString("partyName"),
            scope = o.optString("scope", "COMPANY"),
            currency = o.optString("currency", "EGP"),
            credits = decodeItems(o.optJSONArray("credits")),
            debits = decodeItems(o.optJSONArray("debits")),
            totalCreditsMinor = o.optLong("totalCreditsMinor", 0L),
            totalDebitsMinor = o.optLong("totalDebitsMinor", 0L),
            netBalanceMinor = o.optLong("netBalanceMinor", 0L),
            linkedContactId = o.optNullableStr("linkedContactId"),
            linkedLiabilityId = o.optNullableStr("linkedLiabilityId"),
            notes = o.optString("notes"),
            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
        )
    }

    fun toCreateMap(collection: String, uid: String, json: String): Map<String, Any> = when (collection) {
        CollectionNames.ACCOUNTS -> decodeAccount(json).toCreateMap(uid)
        CollectionNames.ASSETS -> decodeAsset(json).toCreateMap(uid)
        CollectionNames.LIABILITIES -> decodeLiability(json).toCreateMap(uid)
        CollectionNames.CONTACTS -> decodeContact(json).toCreateMap(uid)
        CollectionNames.PROJECTS -> decodeProject(json).toCreateMap(uid)
        CollectionNames.TRANSACTIONS -> decodeTransaction(json).toCreateMap(uid)
        CollectionNames.INVENTORY_ITEMS -> decodeInventoryItem(json).toCreateMap(uid)
        CollectionNames.STOCK_MOVEMENTS -> decodeStockMovement(json).toCreateMap(uid)
        CollectionNames.RECIPES -> decodeRecipe(json).toCreateMap(uid)
        CollectionNames.PRODUCTION_RUNS -> decodeProductionRun(json).toCreateMap(uid)
        CollectionNames.CATERING_COSTINGS -> decodeCateringCosting(json).toCreateMap(uid)
        CollectionNames.EXPORT_COSTINGS -> decodeExportCosting(json).toCreateMap(uid)
        CollectionNames.PO_EVENTS -> decodePoEvent(json).let { e ->
            mapOf(
                "id" to e.id,
                "userId" to uid,
                "type" to e.type.name,
                "title" to e.title,
                "entityName" to e.entityName,
                "costCenter" to e.costCenter.name,
                "currency" to e.currency,
                "totalAmount" to e.totalAmount,
                "itemsDescription" to e.itemsDescription,
                "executionDate" to e.executionDate,
                "status" to e.status.name,
                "authorizedByOwner" to e.authorizedByOwner,
                "authorizationTimestamp" to (e.authorizationTimestamp ?: 0L),
                "aiFilterSummary" to (e.aiFilterSummary ?: ""),
                "aiAlerts" to (e.aiAlerts ?: ""),
                "cfoDecision" to (e.cfoDecision ?: ""),
                "auditTrail" to e.auditTrail,
                "createdAt" to e.createdAt
            )
        }
        CollectionNames.SETTLEMENTS -> decodeSettlement(json).let { s ->
            mapOf(
                "id" to s.id,
                "userId" to uid,
                "title" to s.title,
                "partyName" to s.partyName,
                "scope" to s.scope,
                "currency" to s.currency,
                "totalCreditsMinor" to s.totalCreditsMinor,
                "totalDebitsMinor" to s.totalDebitsMinor,
                "netBalanceMinor" to s.netBalanceMinor,
                "linkedContactId" to (s.linkedContactId ?: ""),
                "linkedLiabilityId" to (s.linkedLiabilityId ?: ""),
                "notes" to s.notes,
                "createdAtMillis" to s.createdAtMillis,
                "updatedAtMillis" to s.updatedAtMillis,
                "payloadJson" to json
            )
        }
        CollectionNames.AUDIT_LOGS -> decodeAuditLog(json).toCreateMap(uid)
        CollectionNames.SETTINGS -> decodeSettings(json).toCreateMap(uid)
        else -> emptyMap()
    }
}
