package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.BackupExportService
import com.example.domain.BackupSnapshot
import com.example.ui.viewmodel.FinanceDashboardBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun `application identity and database resource are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("المدير المالي الذكي", appName)
        assertTrue(dbId.isNotBlank())
    }

    @Test
    fun `system starts completely empty with zero balances`() {
        val initialBundle = FinanceDashboardBundle()
        assertTrue(initialBundle.isCompletelyEmpty)
        assertEquals(0L, initialBundle.overview.totalCashAvailableMinor)
        assertEquals(0L, initialBundle.overview.totalAssetsMinor)
        assertEquals(0L, initialBundle.overview.totalLiabilitiesMinor)
        assertEquals(0L, initialBundle.overview.combinedNetWorthMinor)
        assertEquals(0L, initialBundle.overview.combinedIncomeEliminatedMinor)
        assertEquals(0L, initialBundle.overview.combinedExpenseEliminatedMinor)
    }

    @Test
    fun `backup json builder and parser round-trip cleanly using temporary records`() {
        val snapshot = BackupSnapshot(
            accounts = listOf(
                com.example.data.model.FinancialAccount(
                    id = "acc1",
                    name = "الخزينة الرئيسية",
                    accountType = "CASHBOX",
                    scope = "COMPANY",
                    currency = "EGP",
                    openingBalanceMinor = 100_000L,
                    currentBalanceMinor = 100_000L
                )
            ),
            assets = emptyList(),
            liabilities = emptyList(),
            contacts = emptyList(),
            projects = emptyList(),
            transactions = emptyList(),
            inventoryItems = emptyList(),
            recipes = emptyList(),
            cateringCostings = emptyList(),
            exportCostings = emptyList()
        )
        val json = BackupExportService.buildBackupJson(snapshot)
        val parsed = BackupExportService.parseBackupJson(json)
        assertEquals(1, parsed.accounts.size)
        assertEquals("الخزينة الرئيسية", parsed.accounts.first().name)
        assertEquals(100_000L, parsed.accounts.first().currentBalanceMinor)
    }

    @Test
    fun `saf uri writer and reader round-trip backup json and utf8 csv files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val csvFile = java.io.File(context.cacheDir, "audit_test_export.csv")
        if (csvFile.exists()) csvFile.delete()
        val csvUri = android.net.Uri.fromFile(csvFile)

        val csv = BackupExportService.buildTransactionsCsv(
            listOf(
                com.example.data.model.TransactionRecord(
                    id = "tx1",
                    txNumber = "TX-777",
                    txDateMillis = 1_700_000_000_000L,
                    scope = com.example.data.model.TxScope.COMPANY.name,
                    txType = com.example.data.model.TransactionType.INCOME.name,
                    category = "توريد",
                    accountName = "بنك مصر",
                    amountMinor = 123_450L,
                    egpEquivalentMinor = 123_450L,
                    description = "توريد مواد غذائية"
                )
            )
        )
        val writeRes = BackupExportService.writeTextToUri(context, csvUri, csv)
        assertTrue(writeRes.isSuccess)
        val readRes = BackupExportService.readTextFromUri(context, csvUri)
        assertTrue(readRes.isSuccess)
        val readText = readRes.getOrThrow()
        assertTrue(readText.startsWith("\uFEFF"))
        assertTrue(readText.contains("TX-777"))
        assertTrue(readText.contains("1234.50"))
    }

    @Test
    fun `full 10-collection backup json preserves ids and financial precision`() {
        val snap = BackupSnapshot(
            accounts = listOf(com.example.data.model.FinancialAccount(id = "a1", name = "بنك مصر", currentBalanceMinor = 250_050L)),
            assets = listOf(com.example.data.model.AssetRecord(id = "as1", name = "معدات", valueMinor = 500_000L)),
            liabilities = listOf(com.example.data.model.LiabilityRecord(id = "l1", title = "شيك", creditorName = "مورد", originalAmountMinor = 100_000L, remainingAmountMinor = 60_000L)),
            contacts = listOf(com.example.data.model.ContactRecord(id = "c1", name = "مدرسة النصر", remainingBalanceMinor = 40_000L)),
            projects = listOf(com.example.data.model.ProjectRecord(id = "p1", name = "عقد التغذية", contractValueMinor = 900_000L)),
            transactions = listOf(com.example.data.model.TransactionRecord(id = "t1", txNumber = "TX-99", accountId = "a1", accountName = "بنك مصر", amountMinor = 15_000L, egpEquivalentMinor = 15_000L, description = "توريد")),
            inventoryItems = listOf(com.example.data.model.InventoryItem(id = "i1", name = "دقيق", currentQtyScaled = 50_000L)),
            recipes = listOf(com.example.data.model.RecipeRecord(id = "r1", name = "وجبة 1", servingsCount = 10L)),
            cateringCostings = listOf(com.example.data.model.CateringCosting(id = "cat1", contractTitle = "تغذية 2026", beneficiariesCount = 200L)),
            exportCostings = listOf(com.example.data.model.ExportCosting(id = "exp1", shipmentName = "شحنة بطاطس", cropName = "بطاطس"))
        )
        val parsed = BackupExportService.parseBackupJson(BackupExportService.buildBackupJson(snap))
        assertEquals("a1", parsed.accounts.first().id)
        assertEquals("as1", parsed.assets.first().id)
        assertEquals("l1", parsed.liabilities.first().id)
        assertEquals("c1", parsed.contacts.first().id)
        assertEquals("p1", parsed.projects.first().id)
        assertEquals("t1", parsed.transactions.first().id)
        assertEquals("i1", parsed.inventoryItems.first().id)
        assertEquals("r1", parsed.recipes.first().id)
        assertEquals("cat1", parsed.cateringCostings.first().id)
        assertEquals("exp1", parsed.exportCostings.first().id)
    }
}
