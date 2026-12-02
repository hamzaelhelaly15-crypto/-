package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AccountReportFilter
import com.example.ai.AiFinancialAssistantService
import com.example.ai.AttachedReportFile
import com.example.ai.OwnerReportRelation
import com.example.ai.ReportAnalysisResult
import com.example.ai.ReportAnalyzerEngine
import com.example.ai.ReportExtractedEntry
import com.example.ai.ReportFileReader
import com.example.data.local.AppDatabase
import com.example.data.model.AccountType
import com.example.data.model.ContactRecord
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.repository.FinancialRepository
import com.example.data.sync.CloudTransport
import com.example.data.sync.NetworkStatusProvider
import com.example.data.sync.RemoteDocumentRecord
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private class ReportTestNetworkProvider(initialOnline: Boolean) : NetworkStatusProvider {
    val state = MutableStateFlow(initialOnline)
    override val isOnline: StateFlow<Boolean> = state
}

private class ReportTestCloudTransport : CloudTransport {
    private val docs = ConcurrentHashMap<String, MutableMap<String, RemoteDocumentRecord>>()

    override fun isAuthenticatedAndVerifiedFor(uid: String): Boolean = uid.isNotBlank()

    override suspend fun upsertDocument(uid: String, collection: String, docId: String, jsonPayload: String) {
        val map = docs.getOrPut("$uid/$collection") { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        map[docId] = RemoteDocumentRecord(docId, jsonPayload, now, map[docId]?.createdAtMillis ?: now)
    }

    override suspend fun deleteDocument(uid: String, collection: String, docId: String) {
        docs["$uid/$collection"]?.remove(docId)
    }

    override suspend fun fetchCollection(uid: String, collection: String): List<RemoteDocumentRecord> {
        return docs["$uid/$collection"]?.values?.toList().orEmpty()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReportAttachmentAndFilterRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var network: ReportTestNetworkProvider
    private lateinit var cloud: ReportTestCloudTransport
    private lateinit var repo: FinancialRepository

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        network = ReportTestNetworkProvider(initialOnline = false)
        cloud = ReportTestCloudTransport()
        repo = FinancialRepository(
            roomDb = db,
            cloudTransport = cloud,
            networkProvider = network,
            uidProvider = { "owner_uid_verified" },
            emailProvider = { "hamzaelhelaly15@gmail.com" }
        )
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun buildZipBytes(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun `universal reader decodes txt utf8 and arabic windows1256 csv json docx xlsx pdf png and arbitrary binary`() {
        // UTF-8 TXT
        val txtUtf8 = ReportFileReader.buildFromBytes(
            uriString = "file://report.txt",
            displayName = "تقرير_يومي.txt",
            mimeType = "text/plain",
            bytes = "أحمد ادى محمود 5000".toByteArray(Charsets.UTF_8)
        )
        assertTrue(txtUtf8.extractedText.orEmpty().contains("أحمد ادى محمود 5000"))

        // Windows-1256 Arabic CSV
        val win1256Bytes = "سالم;توريد;2500".toByteArray(Charset.forName("windows-1256"))
        val csvWin = ReportFileReader.buildFromBytes(
            uriString = "file://arabic.csv",
            displayName = "كشف.csv",
            mimeType = "text/csv",
            bytes = win1256Bytes
        )
        assertTrue(csvWin.extractedText.orEmpty().contains("سالم"))
        assertTrue(csvWin.extractedText.orEmpty().contains("2500"))

        // JSON
        val jsonFile = ReportFileReader.buildFromBytes(
            uriString = "file://ledger.json",
            displayName = "ledger.json",
            mimeType = "application/json",
            bytes = """{"from":"خالد","amount":1200}""".toByteArray(Charsets.UTF_8)
        )
        assertTrue(jsonFile.extractedText.orEmpty().contains("1200"))

        // DOCX
        val docxBytes = buildZipBytes(
            mapOf(
                "word/document.xml" to """
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                      <w:body>
                        <w:p><w:r><w:t>ليا عند سالم 4000 جنيه</w:t></w:r></w:p>
                        <w:p><w:r><w:t>عليا لمورد الدقيق 1500 جنيه</w:t></w:r></w:p>
                      </w:body>
                    </w:document>
                """.trimIndent()
            )
        )
        val docxFile = ReportFileReader.buildFromBytes(
            uriString = "file://doc.docx",
            displayName = "تقرير.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            bytes = docxBytes
        )
        assertTrue(docxFile.extractedText.orEmpty().contains("ليا عند سالم 4000 جنيه"))
        assertTrue(docxFile.extractedText.orEmpty().contains("عليا لمورد الدقيق 1500 جنيه"))

        // XLSX
        val xlsxBytes = buildZipBytes(
            mapOf(
                "xl/sharedStrings.xml" to """
                    <sst><si><t>أحمد</t></si><si><t>محمود</t></si></sst>
                """.trimIndent(),
                "xl/worksheets/sheet1.xml" to """
                    <worksheet><sheetData>
                      <row><c t="s"><v>0</v></c><c t="s"><v>1</v></c><c><v>7500</v></c></row>
                    </sheetData></worksheet>
                """.trimIndent()
            )
        )
        val xlsxFile = ReportFileReader.buildFromBytes(
            uriString = "file://sheet.xlsx",
            displayName = "حسابات.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            bytes = xlsxBytes
        )
        assertTrue(xlsxFile.extractedText.orEmpty().contains("أحمد | محمود | 7500"))

        // PDF & PNG -> native inlineBytes
        val pdfFile = ReportFileReader.buildFromBytes(
            uriString = "file://scan.pdf",
            displayName = "كشف.pdf",
            mimeType = "application/pdf",
            bytes = "%PDF-1.4 sample".toByteArray(Charsets.US_ASCII)
        )
        assertNotNull(pdfFile.inlineBytes)
        assertEquals("application/pdf", pdfFile.inlineMimeType)

        val pngFile = ReportFileReader.buildFromBytes(
            uriString = "file://img.png",
            displayName = "فاتورة.png",
            mimeType = "image/png",
            bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        )
        assertNotNull(pngFile.inlineBytes)
        assertEquals("image/png", pngFile.inlineMimeType)

        // Arbitrary unknown .dat binary with embedded readable note
        val binaryWithNote = byteArrayOf(0, 1, 2, 3) + "مبلغ مستحق 950 جنيه".toByteArray(Charsets.UTF_8) + byteArrayOf(0, 4)
        val unknownFile = ReportFileReader.buildFromBytes(
            uriString = "file://dump.dat",
            displayName = "backup.dat",
            mimeType = "application/octet-stream",
            bytes = binaryWithNote
        )
        assertTrue(unknownFile.extractedText.orEmpty().contains("950"))
    }

    @Test
    fun `offline arabic parser handles colloquial transfers and calculates forMe onMe taken and net accurately`() {
        val rawReport = """
            ليا عند سالم 5000 جنيه
            عليا لمورد الزيت 2000 جنيه
            اخدت من خالد 1500 جنيه
            أحمد ادى محمود 3000 جنيه
            سطر بدون مبلغ واضح
        """.trimIndent()

        val result = ReportAnalyzerEngine.parseTextReportOffline(
            fileName = "حسابات_اليوم.txt",
            mimeType = "text/plain",
            rawText = rawReport
        )

        assertEquals(4, result.entries.size)
        assertEquals(500_000L, result.totalForMeMinor)
        assertEquals(200_000L, result.totalOnMeMinor)
        assertEquals(150_000L, result.totalTakenMinor)
        assertEquals(300_000L, result.totalThirdPartyMinor)
        assertEquals(300_000L, result.netOwnerPositionMinor) // 5000 - 2000 = +3000 EGP
        assertTrue(result.positionVerdictLabel.contains("صافي لك"))
        assertEquals(1, result.missingOrUnclearLines.size)
        assertTrue(result.partySummaries.any { it.partyName.contains("سالم") && it.netForOwnerMinor == 500_000L })
        assertTrue(result.partySummaries.any { it.partyName.contains("مورد الزيت") && it.netForOwnerMinor == -200_000L })
    }

    @Test
    fun `account report filter matches transactions liabilities and contacts accurately`() {
        val filter = AccountReportFilter(
            reportId = "rpt_1",
            sourceFileName = "تقرير.txt",
            selectedParty = "سالم",
            selectedRelation = OwnerReportRelation.FOR_ME,
            queryKeywords = listOf("سالم"),
            summaryLabel = "ليا • سالم"
        )

        val matchingTx = TransactionRecord(
            id = "tx1",
            txNumber = "TX-1",
            scope = TxScope.COMPANY.name,
            txType = TransactionType.COLLECTION.name,
            category = "تحصيل",
            accountId = "acc1",
            accountName = "خزينة الشركة",
            contactName = "سالم محمد",
            amountMinor = 500_000L,
            egpEquivalentMinor = 500_000L,
            description = "تحصيل دفعة سالم"
        )
        val nonMatchingPartyTx = matchingTx.copy(id = "tx2", contactName = "كريم", description = "تحصيل كريم")
        val nonMatchingRelationTx = matchingTx.copy(id = "tx3", txType = TransactionType.EXPENSE.name)

        assertTrue(ReportAnalyzerEngine.matchesAccountTransaction(matchingTx, filter))
        assertFalse(ReportAnalyzerEngine.matchesAccountTransaction(nonMatchingPartyTx, filter))
        assertFalse(ReportAnalyzerEngine.matchesAccountTransaction(nonMatchingRelationTx, filter))

        val matchingLiab = LiabilityRecord(
            id = "l1",
            scope = FinancialScope.COMPANY.name,
            category = LiabilityCategory.SUPPLIER_BALANCE.name,
            title = "دفعة سالم للتوريد",
            creditorName = "سالم",
            originalAmountMinor = 100_000L,
            remainingAmountMinor = 100_000L
        )
        val nonMatchingLiab = matchingLiab.copy(id = "l2", title = "إيجار", creditorName = "المالك العقاري")
        assertTrue(ReportAnalyzerEngine.matchesAccountLiability(matchingLiab, filter))
        assertFalse(ReportAnalyzerEngine.matchesAccountLiability(nonMatchingLiab, filter))

        val matchingContact = ContactRecord(
            id = "c1",
            scope = FinancialScope.COMPANY.name,
            contactType = ContactType.CUSTOMER.name,
            name = "سالم للتجارة"
        )
        val nonMatchingContact = matchingContact.copy(id = "c2", name = "الهدى للمواد الغذائية")
        assertTrue(ReportAnalyzerEngine.matchesAccountContact(matchingContact, filter))
        assertFalse(ReportAnalyzerEngine.matchesAccountContact(nonMatchingContact, filter))
    }

    @Test
    fun `viewModel analyzes dropped report applies account filter and imports confirmed entries to selected account`() = runBlocking {
        val companyAcc = FinancialAccount(
            id = "acc_company_1",
            scope = FinancialScope.COMPANY.name,
            accountType = AccountType.CASHBOX.name,
            name = "خزينة الشركة الرئيسية",
            currency = "EGP",
            openingBalanceMinor = 1_000_000L,
            currentBalanceMinor = 1_000_000L
        )
        repo.saveAccount(companyAcc).getOrThrow()

        val fakeAiService = object : AiFinancialAssistantService() {
            override suspend fun analyzeAttachedReport(
                file: AttachedReportFile,
                userInstruction: String,
                financialContext: String,
                ownerNames: List<String>
            ): ReportAnalysisResult {
                return ReportAnalyzerEngine.parseTextReportOffline(
                    fileName = file.displayName,
                    mimeType = file.mimeType,
                    rawText = file.extractedText.orEmpty(),
                    ownerNames = ownerNames
                )
            }
        }

        val vm = FinanceViewModel(repo, "owner_uid_verified", fakeAiService)
        network.state.value = true

        vm.attachDroppedText(
            label = "تقرير_التصفية.txt",
            text = "ليا عند شركة النور 4000 جنيه\nعليا لشركة النقل 1000 جنيه",
            autoAnalyze = true
        )
        delay(200)

        val analysis = vm.activeReportAnalysis.value
        assertNotNull(analysis)
        assertEquals(400_000L, analysis!!.totalForMeMinor)
        assertEquals(100_000L, analysis.totalOnMeMinor)
        assertEquals(300_000L, analysis.netOwnerPositionMinor)

        vm.applyReportFilterToAccount(selectedParty = "النور", selectedRelation = OwnerReportRelation.FOR_ME)
        val activeFilter = vm.activeAccountReportFilter.value
        assertNotNull(activeFilter)
        assertEquals("النور", activeFilter!!.selectedParty)
        assertEquals(OwnerReportRelation.FOR_ME, activeFilter.selectedRelation)

        val filteredEntries = ReportAnalyzerEngine.filterEntries(
            entries = analysis.entries,
            selectedRelation = OwnerReportRelation.FOR_ME,
            selectedParty = "النور",
            searchQuery = ""
        )
        assertEquals(1, filteredEntries.size)

        vm.importFilteredReportEntriesToAccount(filteredEntries, companyAcc)
        delay(250)

        val snap = repo.loadLiveSnapshot()
        val updatedAcc = snap.accounts.first { it.id == companyAcc.id }
        assertEquals(1_400_000L, updatedAcc.currentBalanceMinor)
        assertEquals(1, snap.transactions.size)
        assertEquals(FinancialScope.COMPANY.name, snap.transactions.first().scope)

        vm.clearAccountReportFilter()
        assertNull(vm.activeAccountReportFilter.value)
    }
}
