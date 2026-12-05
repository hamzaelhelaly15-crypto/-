package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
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
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Implements(PdfDocument::class)
class TestShadowPdfDocument {
    @Implementation
    fun __constructor__() = Unit

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        val bmp = Bitmap.createBitmap(
            pageInfo.pageWidth.coerceAtLeast(1),
            pageInfo.pageHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bmp)
        val ctor = PdfDocument.Page::class.java.getDeclaredConstructor(
            Canvas::class.java,
            PdfDocument.PageInfo::class.java
        )
        ctor.isAccessible = true
        return ctor.newInstance(canvas, pageInfo)
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) = Unit

    @Implementation
    fun writeTo(out: OutputStream) {
        val stub = "%PDF-1.4\n% National Logistics Robolectric Test Output\n1 0 obj <<>> endobj\ntrailer <<>>\n%%EOF\n"
            .repeat(3)
            .toByteArray(Charsets.US_ASCII)
        out.write(stub)
    }

    @Implementation
    fun close() = Unit
}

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
@Config(sdk = [35], shadows = [TestShadowPdfDocument::class])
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

    @Test
    fun `pdf text stream extraction and spoken arabic amounts work offline`() {
        val pdfBytes = "%PDF-1.4\n1 0 obj\n<< /Length 42 >>\nstream\nBT (Salim 3500 EGP) Tj ET\nendstream\nendobj".toByteArray(Charsets.ISO_8859_1)
        val pdfFile = ReportFileReader.buildFromBytes(
            uriString = "file://statement.pdf",
            displayName = "statement.pdf",
            mimeType = "application/pdf",
            bytes = pdfBytes
        )
        assertNotNull(pdfFile.inlineBytes)
        assertEquals("application/pdf", pdfFile.inlineMimeType)
        assertTrue(pdfFile.extractedText.orEmpty().contains("Salim 3500 EGP"))

        val spokenReport = ReportAnalyzerEngine.parseTextReportOffline(
            fileName = "تقرير_شفوي.txt",
            mimeType = "text/plain",
            rawText = "ليا عند سالم خمس آلاف جنيه\nعليا لمحمد خمسمية جنيه"
        )
        assertEquals(2, spokenReport.entries.size)
        assertEquals(500_000L, spokenReport.totalForMeMinor)
        assertEquals(50_000L, spokenReport.totalOnMeMinor)
    }

    @Test
    fun `structured commission and deductions statement parses accurately in glued and multi-line formats and builds RTL PDF`() {
        val gluedStatement = """
            أولاً: كشف العمولات المستحقة (المُحدّث)مالفترة الزمنيةقيمة العمولة (ج.م)البيان والملاحظات1يوليو 2026 (من 15/7 إلى 31/7)7,000 ج.منصف عمولة شهر 7 (على أساس 14,000 ج.م شهرياً)2أغسطس 2026 (شهر 8)14,000 ج.معمولة شهر أغسطس المعتمدة3سبتمبر 2026 (شهر 9)14,000 ج.معمولة شهر سبتمبر المعتمدة4أكتوبر 2026 (شهر 10)10,000 ج.معمولة شهر أكتوبر المعدلة5نوفمبر 2026 (شهر 11)10,000 ج.معمولة شهر نوفمبر المعتمدة—إجمالي العمولات المستحقة55,000 ج.مإجمالي العمولات قبل خصم المسحوباتثانياً: كشف المسحوبات والسلف والمصروفاتمالتصنيفالبيان وتفاصيل الحركةالقيمة (ج.م)1مسحوبات سابقةعمولة المستشفى قبل التخفيض   10,000 ج.م2مسحوبات سابقةتحت حساب العمولة للمستشفى قبل التخفيض   7,500 ج.م3مسحوبات سابقةتحت حساب المستشفى قبل التخفيض   2,500 ج.م4مسحوبات سابقةمن عمولة المستشفى (دفعة من شهر 10)   2,500 ج.م5مسحوبات سابقةمن عمولة المستشفى (دفعة من شهر 10)   500 ج.م6مصروفات تشغيليةحساب وجبات الرحلة   2,800 ج.م7مصروفات تشغيليةحساب وجبات تيست العبور   3,000 ج.م8مصروفات تشغيليةوجبات عدد 19 يوم (19 × 350 ج.م)   6,650 ج.م9سلف وعهدعهدة شهر أغسطس (من أصل 20,000 ج.م المتبقي منها)   4,000 ج.م10مصروفات تشغيليةإكراميات وانتقالات ومصروفات نثرية   3,500 ج.م—إجمالي المسحوبات والمصروفات42,950 ج.مثالثاً: الخلاصة والفرق والحساب النهائي12,050 ج.م
        """.trimIndent()

        val settlement = ReportAnalyzerEngine.parseSettlementFromText(
            rawText = gluedStatement,
            partyName = "شركة المستشفى",
            title = "كشف العمولات المستحقة والمسحوبات"
        )

        assertEquals(5, settlement.credits.size)
        assertEquals(10, settlement.debits.size)
        assertEquals(5_500_000L, settlement.totalCreditsMinor) // 55,000 EGP
        assertEquals(4_295_000L, settlement.totalDebitsMinor) // 42,950 EGP
        assertEquals(1_205_000L, settlement.netBalanceMinor)  // +12,050 EGP

        val pdfBytes = com.example.domain.BackupExportService.buildSettlementPdfBytes(settlement)
        assertTrue(pdfBytes.size > 100)
        val pdfHeader = String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII)
        assertEquals("%PDF-", pdfHeader)
    }

    @Test
    fun `six section official administrative settlement report parses exact totals excludes independent german canteen account and detects party`() {
        val officialReport = """
            المشغل: الشركة الوطنية اللوجستية | شركة الرواد للتطوير العقاري - مشروع العين
            كود النموذج: FRM-ADM-01 | NAT-LOG-2026 / RAW-AIN-01
            تقرير مالي رسمي (مُعدّل ومُحدّث)
            تاريخ التقرير الأصلي: 2026-10-23 | تاريخ التحديث: 2026-12-05
            رقم التقرير: REP-2026-SETT-01 (النسخة النهائية المعدلة)
            موضوع التقرير: تسوية العمولات وخصم المسحوبات والسلف والمصروفات
            طرف التسوية / المعني: م. شريف & قسم التسويق
            الفترة المغطاة: من 15/07/2026 حتى 30/11/2026
            أولاً: الملخص التنفيذي لنتائج التسوية المالية
            1. إجمالي العمولات المستحقة: حصر واعتماد إجمالي العمولات بمبلغ 55,000 ج.م.
            2. إجمالي المسحوبات والسلف والمصروفات: حصر كافة المسحوبات بإجمالي 42,950 ج.م.
            3. صافي الرصيد النهائي المستحق: 12,050 ج.م لصالحنا.
            4. تسوية حساب الكانتين الألمانية: فصل مبلغ 5,000 ج.م في حساب مستقل.
            ثانياً: كشف العمولات المستحقة (المُحدّث)
            1 | يوليو 2026 (من 15/7 إلى 31/7) | 7,000 ج.م | نصف عمولة شهر 7 (على أساس 14,000 ج.م شهرياً)
            2 | أغسطس 2026 (شهر 8) | 14,000 ج.م | عمولة شهر أغسطس المعتمدة بالكامل
            3 | سبتمبر 2026 (شهر 9) | 14,000 ج.م | عمولة شهر سبتمبر المعتمدة بالكامل
            4 | أكتوبر 2026 (شهر 10) | 10,000 ج.م | عمولة شهر أكتوبر المعدلة
            5 | نوفمبر 2026 (شهر 11) | 10,000 ج.م | عمولة شهر نوفمبر المعتمدة بالكامل
            — | إجمالي العمولات المستحقة | 55,000 ج.م | إجمالي العمولات قبل خصم المسحوبات
            ثالثاً: كشف المسحوبات والسلف والمصروفات المخصومة
            1 | مسحوبات سابقة | عمولة المستشفى قبل التخفيض | 10,000 ج.م | مخصوم من أصل العمولات
            2 | مسحوبات سابقة | تحت حساب العمولة للمستشفى قبل التخفيض | 7,500 ج.م | مخصوم من أصل العمولات
            3 | مسحوبات سابقة | تحت حساب المستشفى قبل التخفيض | 2,500 ج.م | مخصوم من أصل العمولات
            4 | مسحوبات سابقة | من عمولة المستشفى (دفعة من شهر 10) | 2,500 ج.م | مخصوم من أصل العمولات
            5 | مسحوبات سابقة | من عمولة المستشفى (دفعة من شهر 10) | 500 ج.م | مخصوم من أصل العمولات
            6 | مصروفات تشغيلية | حساب وجبات الرحلة | 2,800 ج.م | إعاشة وضيافة الرحلة
            7 | مصروفات تشغيلية | حساب وجبات تيست العبور | 3,000 ج.م | إعاشة اختبارات وتشغيل العبور
            8 | مصروفات تشغيلية | حساب 19 وجبة (19 × 350 ج.م) | 6,650 ج.م | مصروفات وجبات مضافة
            9 | سلف وعهد | سلفة من أصل عهدة 20,000 ج.م (مشتريات وقت تواجد الشيفات) | 4,000 ج.م | سلفة مشتريات من العهدة
            10 | سلف وعهد | سلفة من الكانتين الألمانية | 3,500 ج.م | سلفة نقدية مخصومة
            — | إجمالي المسحوبات والسلف والمصروفات المخصومة | 42,950 ج.م | مطابق ومفحوص
            رابعاً: الخلاصة والفرق والحساب النهائي للتسوية
            إجمالي العمولات المستحقة | 55,000 ج.م | مجموع عمولات الفترات
            يُخصم: إجمالي المسحوبات والسلف | 42,950 ج.م | مجموع كافة المسحوبات
            الفرق / صافي الحساب المستحق لنا | 12,050 ج.م | رصيد دائن متبقٍ لصالحنا
            خامساً: بيان حساب عمولة الكانتين الألمانية (حساب مستقل)
            البيان | القيمة (ج.م) | التوجيه المحاسبي والإيضاح
            دفعة مدفوعة من تحت حساب عمولة الألمانية | 5,000 ج.م | تم استبعاد هذا المبلغ من كشف المسحوبات أعلاه وإدراجه ضمن حساب عمولة الكانتين الألمانية المستقل
            سادساً: التوصيات المحاسبية واعتماد الإدارة
            1. اعتماد كشف العمولات المستحقة بمبلغ 55,000 ج.م وكشف المسحوبات بمبلغ 42,950 ج.م.
            2. صرف وتسوية الرصيد الصافي المستحق لصالحنا وقدره 12,050 ج.م.
            3. قيد مبلغ 5,000 ج.م في حساب عمولة الكانتين الألمانية المستقل.
            معد التقرير (المحاسب المالي) | مراجعة إدارة الحسابات والتدقيق | اعتماد المدير المالي والإداري
        """.trimIndent()

        val settlement = ReportAnalyzerEngine.parseSettlementFromText(rawText = officialReport)

        assertEquals("م. شريف & قسم التسويق", settlement.partyName)
        assertEquals(5, settlement.credits.size)
        assertEquals(10, settlement.debits.size)
        assertEquals(5_500_000L, settlement.totalCreditsMinor) // 55,000 EGP
        assertEquals(4_295_000L, settlement.totalDebitsMinor)  // 42,950 EGP (5,000 excluded!)
        assertEquals(1_205_000L, settlement.netBalanceMinor)   // +12,050 EGP
        assertTrue(settlement.notes.contains("5,000") || settlement.notes.contains("5000"))

        val pdfBytes = com.example.domain.BackupExportService.buildSettlementPdfBytes(settlement)
        assertTrue(pdfBytes.size > 100)
        assertEquals("%PDF-", String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII))
    }

    @Test
    fun `saving and deleting settlement updates contact receivable or liability without altering cashbox balance`() = runBlocking {
        val cashbox = FinancialAccount(
            id = "acc_cash_unchanged",
            scope = FinancialScope.COMPANY.name,
            accountType = AccountType.CASHBOX.name,
            name = "الخزينة الرئيسية",
            currency = "EGP",
            openingBalanceMinor = 500_000L,
            currentBalanceMinor = 500_000L
        )
        repo.saveAccount(cashbox).getOrThrow()

        val positiveSettlement = com.example.data.model.SettlementStatementRecord(
            title = "تسوية عمولات 2026",
            partyName = "شركة التوريدات",
            scope = FinancialScope.COMPANY.name,
            credits = listOf(
                com.example.data.model.SettlementLineItem(
                    id = "c1",
                    categoryOrPeriod = "يوليو - نوفمبر",
                    description = "إجمالي العمولات المعتمدة",
                    amountMinor = 5_500_000L
                )
            ),
            debits = listOf(
                com.example.data.model.SettlementLineItem(
                    id = "d1",
                    categoryOrPeriod = "مسحوبات ومصروفات",
                    description = "إجمالي المسحوبات والعهد",
                    amountMinor = 4_295_000L
                )
            ),
            totalCreditsMinor = 5_500_000L,
            totalDebitsMinor = 4_295_000L,
            netBalanceMinor = 1_205_000L
        )

        val savedPos = repo.saveSettlementStatement(positiveSettlement, syncNetDebtToLiabilities = true).getOrThrow()
        val snapAfterSave = repo.loadLiveSnapshot()

        // Cashbox balance remains untouched
        assertEquals(500_000L, snapAfterSave.accounts.first { it.id == cashbox.id }.currentBalanceMinor)
        assertEquals(1, snapAfterSave.settlements.size)

        val contact = snapAfterSave.contacts.firstOrNull { it.id == savedPos.linkedContactId }
        assertNotNull(contact)
        assertEquals(5_500_000L, contact!!.totalInvoicedMinor)
        assertEquals(4_295_000L, contact.totalPaidMinor)
        assertEquals(1_205_000L, contact.remainingBalanceMinor)
        assertEquals(0, snapAfterSave.liabilities.size)

        // Updating settlement to net negative creates/updates a liability cleanly without double-counting
        val updatedNeg = savedPos.copy(
            debits = savedPos.debits + com.example.data.model.SettlementLineItem(
                id = "d2",
                categoryOrPeriod = "خصم إضافي",
                description = "تسوية إضافية",
                amountMinor = 2_000_000L
            ),
            totalDebitsMinor = 6_295_000L,
            netBalanceMinor = -795_000L
        )
        val savedNeg = repo.saveSettlementStatement(updatedNeg, syncNetDebtToLiabilities = true).getOrThrow()
        val snapAfterUpdate = repo.loadLiveSnapshot()

        val contactAfterUpdate = snapAfterUpdate.contacts.first { it.id == savedNeg.linkedContactId }
        assertEquals(5_500_000L, contactAfterUpdate.totalInvoicedMinor)
        assertEquals(6_295_000L, contactAfterUpdate.totalPaidMinor)
        assertEquals(-795_000L, contactAfterUpdate.remainingBalanceMinor)

        val linkedLiab = snapAfterUpdate.liabilities.firstOrNull { it.id == savedNeg.linkedLiabilityId }
        assertNotNull(linkedLiab)
        assertEquals(795_000L, linkedLiab!!.remainingAmountMinor)

        // Deleting reverses contact deltas cleanly
        repo.deleteSettlementStatement(savedNeg).getOrThrow()
        val snapAfterDelete = repo.loadLiveSnapshot()
        assertEquals(0, snapAfterDelete.settlements.size)
        val contactAfterDelete = snapAfterDelete.contacts.first { it.id == savedNeg.linkedContactId }
        assertEquals(0L, contactAfterDelete.remainingBalanceMinor)
    }
}
