package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiConversationTurn
import com.example.ai.AiFinancialAssistantService
import com.example.ai.AiInteractiveIntentResult
import com.example.ai.AiInteractiveIntentType
import com.example.ai.AssistantCommandEngine
import com.example.ai.AssistantExecutionOutcome
import com.example.ai.PendingAssistantAction
import com.example.data.local.AppDatabase
import com.example.data.model.AccountType
import com.example.data.model.ContactRecord
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityRecord
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.repository.FinancialRepository
import com.example.data.sync.CloudTransport
import com.example.data.sync.NetworkStatusProvider
import com.example.data.sync.RemoteDocumentRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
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
import java.util.concurrent.ConcurrentHashMap

private class AssistantTestNetworkProvider(initialOnline: Boolean) : NetworkStatusProvider {
    val state = MutableStateFlow(initialOnline)
    override val isOnline: StateFlow<Boolean> = state
}

private class AssistantTestCloudTransport : CloudTransport {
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssistantCommandExecutorRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var network: AssistantTestNetworkProvider
    private lateinit var cloud: AssistantTestCloudTransport
    private var currentUid: String? = "owner_uid_verified"
    private lateinit var repo: FinancialRepository
    private lateinit var engine: AssistantCommandEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        network = AssistantTestNetworkProvider(initialOnline = false)
        cloud = AssistantTestCloudTransport()
        repo = FinancialRepository(
            roomDb = db,
            cloudTransport = cloud,
            networkProvider = network,
            uidProvider = { currentUid },
            emailProvider = { "hamzaelhelaly15@gmail.com" }
        )
        engine = AssistantCommandEngine(repo)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `unauthorized session cannot execute assistant read or write commands`() = runBlocking {
        currentUid = null
        val outcome = engine.processPrompt(
            prompt = "اعرض رصيد الخزينة",
            pendingAction = null,
            isOnline = false
        )
        assertTrue(outcome is AssistantExecutionOutcome.Unauthorized)
    }

    @Test
    fun `treasury balance query returns actual Room database balances for company and personal scopes`() = runBlocking {
        repo.saveAccount(
            FinancialAccount(
                name = "خزينة الشركة الرئيسية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 250_000L // 2,500.00 EGP
            )
        ).getOrThrow()

        repo.saveAccount(
            FinancialAccount(
                name = "محفظتي الشخصية",
                accountType = AccountType.WALLET.name,
                scope = FinancialScope.PERSONAL.name,
                openingBalanceMinor = 45_000L // 450.00 EGP
            )
        ).getOrThrow()

        val outcome = engine.processPrompt("اعرض رصيد الخزينة", pendingAction = null, isOnline = false)
        val reply = outcome as AssistantExecutionOutcome.Reply
        assertTrue(reply.text.contains("خزينة الشركة الرئيسية"))
        assertTrue(reply.text.contains("2,500.00"))
        assertTrue(reply.text.contains("محفظتي الشخصية"))
        assertTrue(reply.text.contains("450.00"))
    }

    @Test
    fun `recent transactions query returns exact latest 5 records from Room database`() = runBlocking {
        val accId = repo.saveAccount(
            FinancialAccount(
                name = "خزينة التشغيل",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 500_000L
            )
        ).getOrThrow()

        val baseTime = 1_760_000_000_000L
        var existing = emptyList<TransactionRecord>()
        for (i in 1..6) {
            repo.recordTransaction(
                TransactionRecord(
                    txDateMillis = baseTime + i * 60_000L,
                    scope = TxScope.COMPANY.name,
                    txType = TransactionType.EXPENSE.name,
                    category = "تشغيل",
                    accountId = accId,
                    accountName = "خزينة التشغيل",
                    amountMinor = i * 1_000L,
                    currency = "EGP",
                    exchangeRateScaled = 10_000L,
                    egpEquivalentMinor = i * 1_000L,
                    paymentMethod = PaymentMethod.CASH.name,
                    description = "عملية رقم $i",
                    status = TransactionStatus.POSTED.name
                ),
                existingTransactions = existing
            ).getOrThrow()
            existing = repo.loadLiveSnapshot().transactions
        }

        val outcome = engine.processPrompt("اعرض آخر 5 معاملات", pendingAction = null, isOnline = false)
        val reply = outcome as AssistantExecutionOutcome.Reply
        assertTrue(reply.text.contains("عملية رقم 6"))
        assertTrue(reply.text.contains("عملية رقم 5"))
        assertTrue(reply.text.contains("عملية رقم 2"))
        assertFalse(reply.text.contains("عملية رقم 1"))
    }

    @Test
    fun `end to end 10 EGP test expense extracts validates asks confirmation persists to Room and updates balance`() = runBlocking {
        val accId = repo.saveAccount(
            FinancialAccount(
                name = "خزينة الشركة الرئيسية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 100_000L // 1,000.00 EGP
            )
        ).getOrThrow()

        // Step 1: Natural Arabic prompt creates pending confirmation without mutating DB yet
        val draftOutcome = engine.processPrompt(
            prompt = "سجّل مصروف اختبار بقيمة 10 جنيهات",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply

        val pending = draftOutcome.pendingAction as? PendingAssistantAction.CreateTransaction
        assertNotNull(pending)
        assertEquals(TransactionType.EXPENSE, pending!!.txType)
        assertEquals(1_000L, pending.amountMinor) // 10.00 EGP
        assertEquals(accId, pending.account.id)
        assertTrue(draftOutcome.text.contains("10.00"))

        val beforeConfirm = repo.loadLiveSnapshot()
        assertEquals(0, beforeConfirm.transactions.size)
        assertEquals(100_000L, beforeConfirm.accounts.first { it.id == accId }.currentBalanceMinor)

        // Step 2: Confirm execution -> persists in Room & verifies updated balance from Room
        val confirmedOutcome = engine.confirmPendingAction(pending) as AssistantExecutionOutcome.Reply
        assertTrue(confirmedOutcome.actionSucceeded)
        assertTrue(confirmedOutcome.text.contains("990.00"))
        assertTrue(confirmedOutcome.text.contains("TX-"))

        // Step 3: Re-read directly from Room to confirm real persistence
        val afterConfirm = repo.loadLiveSnapshot()
        assertEquals(1, afterConfirm.transactions.size)
        val savedTx = afterConfirm.transactions.first()
        assertEquals(1_000L, savedTx.amountMinor)
        assertEquals(TransactionType.EXPENSE.name, savedTx.txType)
        assertEquals(99_000L, afterConfirm.accounts.first { it.id == accId }.currentBalanceMinor)
    }

    @Test
    fun `income creation edit and delete recalculate Room balances accurately`() = runBlocking {
        val accId = repo.saveAccount(
            FinancialAccount(
                name = "حساب البنك الأهلي",
                accountType = AccountType.BANK.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 100_000L // 1,000.00 EGP
            )
        ).getOrThrow()

        // 1. Income 250 EGP
        val incomeDraft = (engine.processPrompt(
            prompt = "سجّل إيراد توريد أغذية بقيمة 250 جنيه على البنك",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply).pendingAction!!

        val incomeRes = engine.confirmPendingAction(incomeDraft) as AssistantExecutionOutcome.Reply
        assertTrue(incomeRes.actionSucceeded)
        assertEquals(125_000L, repo.loadLiveSnapshot().accounts.first { it.id == accId }.currentBalanceMinor)

        // 2. Edit latest transaction to 50 EGP
        val editDraft = (engine.processPrompt(
            prompt = "عدّل آخر معاملة إلى 50 جنيه",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.EditTransaction

        val editRes = engine.confirmPendingAction(editDraft) as AssistantExecutionOutcome.Reply
        assertTrue(editRes.actionSucceeded)
        assertEquals(105_000L, repo.loadLiveSnapshot().accounts.first { it.id == accId }.currentBalanceMinor)

        // 3. Delete latest transaction and reverse balance back to 1,000.00 EGP
        val deleteDraft = (engine.processPrompt(
            prompt = "احذف آخر معاملة",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.DeleteTransaction

        val deleteRes = engine.confirmPendingAction(deleteDraft) as AssistantExecutionOutcome.Reply
        assertTrue(deleteRes.actionSucceeded)
        val finalSnapshot = repo.loadLiveSnapshot()
        assertEquals(0, finalSnapshot.transactions.size)
        assertEquals(100_000L, finalSnapshot.accounts.first { it.id == accId }.currentBalanceMinor)
    }

    @Test
    fun `contacts query period report and ambiguous expense clarification behave accurately`() = runBlocking {
        val accId = repo.saveAccount(
            FinancialAccount(
                name = "خزينة التغذية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 200_000L
            )
        ).getOrThrow()

        repo.saveContact(
            ContactRecord(
                name = "مزارع الدلتا للتصدير",
                contactType = ContactType.SUPPLIER.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = -75_000L,
                remainingBalanceMinor = -75_000L
            )
        ).getOrThrow()

        repo.recordTransaction(
            TransactionRecord(
                txDateMillis = System.currentTimeMillis(),
                scope = TxScope.COMPANY.name,
                txType = TransactionType.INCOME.name,
                category = "توريد",
                accountId = accId,
                accountName = "خزينة التغذية",
                amountMinor = 80_000L,
                currency = "EGP",
                exchangeRateScaled = 10_000L,
                egpEquivalentMinor = 80_000L,
                paymentMethod = PaymentMethod.CASH.name,
                description = "دفعة تغذية مدرسية",
                status = TransactionStatus.POSTED.name
            ),
            existingTransactions = emptyList()
        ).getOrThrow()

        val contactsReply = engine.processPrompt(
            prompt = "اعرض حسابات العملاء والموردين",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        assertTrue(contactsReply.text.contains("مزارع الدلتا للتصدير"))
        assertTrue(contactsReply.text.contains("750.00"))

        val reportReply = engine.processPrompt(
            prompt = "استخرج تقريراً مالياً لهذا الشهر",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        assertTrue(reportReply.text.contains("800.00"))
        assertTrue(reportReply.text.contains("التقرير المالي"))

        val ambiguousReply = engine.processPrompt(
            prompt = "سجّل مصروف",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        assertNull(ambiguousReply.pendingAction)
        assertEquals(1, repo.loadLiveSnapshot().transactions.size)
    }

    @Test
    fun `liability 2000 EGP command asks missing details completes persists in Room updates liabilities without altering cash`() = runBlocking {
        repo.saveAccount(
            FinancialAccount(
                name = "خزينة الشركة الرئيسية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 500_000L // 5,000.00 EGP
            )
        ).getOrThrow()

        // Step 1: Natural Arabic liability command
        val step1 = engine.processPrompt(
            prompt = "سجل لي التزام مالي بقيمة 2000 جنيه",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply

        val draft1 = step1.pendingAction as? PendingAssistantAction.CreateLiability
        assertNotNull(draft1)
        assertEquals(200_000L, draft1!!.originalAmountMinor)
        assertEquals("EGP", draft1.currency)
        assertTrue(draft1.needsMissingDetails)
        assertTrue(step1.text.contains("2,000.00"))
        assertTrue(step1.text.contains("الدائن") || step1.text.contains("بيان"))

        // Nothing saved before confirmation
        assertEquals(0, repo.loadLiveSnapshot().liabilities.size)

        // Step 2: Provide missing creditor + scope via natural follow-up
        val step2 = engine.processPrompt(
            prompt = "مورد توريدات مدرسية - الشركة",
            pendingAction = draft1,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply

        val ready = step2.pendingAction as? PendingAssistantAction.CreateLiability
        assertNotNull(ready)
        assertFalse(ready!!.needsMissingDetails)
        assertEquals(FinancialScope.COMPANY, ready.scope)
        assertTrue(ready.isReadyToPersist)

        // Step 3: Confirm & persist to Room
        val step3 = engine.confirmPendingAction(ready) as AssistantExecutionOutcome.Reply
        assertTrue(step3.actionSucceeded)
        assertTrue(step3.text.contains("2,000.00"))

        val snap = repo.loadLiveSnapshot()
        assertEquals(1, snap.liabilities.size)
        val saved = snap.liabilities.first()
        assertEquals(200_000L, saved.originalAmountMinor)
        assertEquals(200_000L, saved.remainingAmountMinor)
        assertEquals(FinancialScope.COMPANY.name, saved.scope)

        // Overview totals updated accurately: liabilities == 2000 EGP, cash & expenses untouched
        val overview = com.example.domain.FinancialEngine.computeCombinedOverview(
            snap.accounts, snap.assets, snap.liabilities, snap.transactions
        )
        assertEquals(200_000L, overview.totalLiabilitiesMinor)
        assertEquals(200_000L, overview.company.totalLiabilitiesMinor)
        assertEquals(0L, overview.personal.totalLiabilitiesMinor)
        assertEquals(500_000L, overview.totalCashAvailableMinor)
        assertEquals(0L, overview.company.operationalExpenseMinor)

        // Assistant queries liabilities accurately right after persistence
        val listReply = engine.processPrompt(
            prompt = "اعرض الالتزامات",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        assertTrue(listReply.text.contains("2,000.00"))
        assertTrue(listReply.text.contains(saved.creditorName))
    }

    @Test
    fun `expense 1500 EGP and income 5000 EGP update real balances accurately`() = runBlocking {
        val accId = repo.saveAccount(
            FinancialAccount(
                name = "خزينة التشغيل",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 100_000L // 1,000.00 EGP
            )
        ).getOrThrow()

        val expenseDraft = (engine.processPrompt(
            prompt = "سجّل مصروف 1500 جنيه نقل مواد غذائية",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.CreateTransaction
        val expenseRes = engine.confirmPendingAction(expenseDraft) as AssistantExecutionOutcome.Reply
        assertTrue(expenseRes.actionSucceeded)

        val incomeDraft = (engine.processPrompt(
            prompt = "سجّل إيراد 5000 جنيه دفعة عقد تغذية",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.CreateTransaction
        val incomeRes = engine.confirmPendingAction(incomeDraft) as AssistantExecutionOutcome.Reply
        assertTrue(incomeRes.actionSucceeded)

        val snap = repo.loadLiveSnapshot()
        assertEquals(2, snap.transactions.size)
        // 1,000 - 1,500 + 5,000 = 4,500.00 EGP (450,000 minor)
        assertEquals(450_000L, snap.accounts.first { it.id == accId }.currentBalanceMinor)

        val overview = com.example.domain.FinancialEngine.computeCombinedOverview(
            snap.accounts, snap.assets, snap.liabilities, snap.transactions
        )
        assertEquals(500_000L, overview.company.operationalIncomeMinor)
        assertEquals(150_000L, overview.company.operationalExpenseMinor)
        assertEquals(450_000L, overview.totalCashAvailableMinor)
    }

    @Test
    fun `closing and reopening file-backed Room database preserves liabilities transactions and assistant queries`() = runBlocking {
        val dbFile = java.io.File(context.cacheDir, "reopen_persistence_test.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val repo1 = FinancialRepository(
            roomDb = db1,
            cloudTransport = cloud,
            networkProvider = network,
            uidProvider = { currentUid },
            emailProvider = { "hamzaelhelaly15@gmail.com" }
        )
        val engine1 = AssistantCommandEngine(repo1)

        repo1.saveAccount(
            FinancialAccount(
                name = "الخزينة الرئيسية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 200_000L // 2,000 EGP
            )
        ).getOrThrow()

        // Record 2,000 EGP liability
        val liabStep1 = (engine1.processPrompt("سجل لي التزام مالي بقيمة 2000 جنيه", null, false)
            as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.CreateLiability
        val liabReady = (engine1.processPrompt("التزام مورد حبوب - الشركة", liabStep1, false)
            as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.CreateLiability
        assertTrue((engine1.confirmPendingAction(liabReady) as AssistantExecutionOutcome.Reply).actionSucceeded)

        // Record 1,500 EGP expense & 5,000 EGP income
        val expPending = (engine1.processPrompt("سجّل مصروف 1500 جنيه شحن", null, false)
            as AssistantExecutionOutcome.Reply).pendingAction!!
        assertTrue((engine1.confirmPendingAction(expPending) as AssistantExecutionOutcome.Reply).actionSucceeded)

        val incPending = (engine1.processPrompt("سجّل إيراد 5000 جنيه توريد", null, false)
            as AssistantExecutionOutcome.Reply).pendingAction!!
        assertTrue((engine1.confirmPendingAction(incPending) as AssistantExecutionOutcome.Reply).actionSucceeded)

        db1.close()

        // Reopen completely new Room instance & repository & assistant engine
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val repo2 = FinancialRepository(
                roomDb = db2,
                cloudTransport = cloud,
                networkProvider = network,
                uidProvider = { currentUid },
                emailProvider = { "hamzaelhelaly15@gmail.com" }
            )
            val engine2 = AssistantCommandEngine(repo2)

            val persisted = repo2.loadLiveSnapshot()
            assertEquals(1, persisted.liabilities.size)
            assertEquals(200_000L, persisted.liabilities.first().remainingAmountMinor)
            assertEquals(2, persisted.transactions.size)
            assertEquals(550_000L, persisted.accounts.first().currentBalanceMinor) // 2,000 - 1,500 + 5,000

            val treasuryAfterRestart = engine2.processPrompt("اعرض رصيد الخزينة", null, false) as AssistantExecutionOutcome.Reply
            assertTrue(treasuryAfterRestart.text.contains("5,500.00"))

            val liabilitiesAfterRestart = engine2.processPrompt("اعرض الالتزامات", null, false) as AssistantExecutionOutcome.Reply
            assertTrue(liabilitiesAfterRestart.text.contains("2,000.00"))
        } finally {
            db2.close()
            dbFile.delete()
        }
    }

    @Test
    fun `assistant idempotency and repository duplicate guard prevent double execution`() = runBlocking {
        repo.saveAccount(
            FinancialAccount(
                name = "خزينة الاختبار",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 300_000L
            )
        ).getOrThrow()

        val txPending = (engine.processPrompt(
            prompt = "سجّل مصروف 500 جنيه صيانة",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply).pendingAction as PendingAssistantAction.CreateTransaction

        val firstConfirm = engine.confirmPendingAction(txPending) as AssistantExecutionOutcome.Reply
        assertTrue(firstConfirm.actionSucceeded)

        // Repeating the exact same actionId must not mutate Room a second time
        val secondConfirm = engine.confirmPendingAction(txPending) as AssistantExecutionOutcome.Reply
        assertFalse(secondConfirm.actionSucceeded)
        assertEquals(1, repo.loadLiveSnapshot().transactions.size)
        assertEquals(250_000L, repo.loadLiveSnapshot().accounts.first().currentBalanceMinor)

        // Direct repository duplicate liability save within 60 seconds is rejected
        val liab = LiabilityRecord(
            title = "شيك مورد ألبان",
            creditorName = "شركة الألبان",
            scope = FinancialScope.COMPANY.name,
            originalAmountMinor = 200_000L,
            remainingAmountMinor = 200_000L
        )
        assertTrue(repo.saveLiability(liab).isSuccess)
        val duplicateSave = repo.saveLiability(liab)
        assertTrue(duplicateSave.isFailure)
        assertEquals(1, repo.loadLiveSnapshot().liabilities.size)
    }

    @Test
    fun `interactive gemini intent router forwards multi-turn history and enforces confirmation before saving`() = runBlocking {
        repo.saveAccount(
            FinancialAccount(
                name = "خزينة التشغيل",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 200_000L
            )
        ).getOrThrow()

        var capturedHistory: List<AiConversationTurn> = emptyList()
        val fakeAi = object : AiFinancialAssistantService() {
            override suspend fun analyzeConversationalCommand(
                userPrompt: String,
                history: List<AiConversationTurn>,
                financialContext: String
            ): AiInteractiveIntentResult {
                capturedHistory = history
                return AiInteractiveIntentResult(
                    intentType = AiInteractiveIntentType.CREATE_TRANSACTION,
                    txType = "EXPENSE",
                    scope = "COMPANY",
                    amountMinor = 30_000L, // 300.00 EGP
                    currency = "EGP",
                    category = "صيانة",
                    description = "صيانة شاحنة التبريد",
                    assistantMessage = "جهزت مسودة المصروف."
                )
            }
        }
        val interactiveEngine = AssistantCommandEngine(repo, fakeAi)
        val history = listOf(
            AiConversationTurn(fromUser = true, text = "هل يوجد بند صيانة للشاحنة؟"),
            AiConversationTurn(fromUser = false, text = "نعم، اذكر المبلغ المطلوب وسأجهز القيد للتأكيد.")
        )

        val outcome = interactiveEngine.processPrompt(
            prompt = "خلاص سجلها بتلتميت جنيه لصيانة شاحنة التبريد",
            pendingAction = null,
            isOnline = true,
            conversationHistory = history
        ) as AssistantExecutionOutcome.Reply

        assertEquals(2, capturedHistory.size)
        val pending = outcome.pendingAction as? PendingAssistantAction.CreateTransaction
        assertNotNull(pending)
        assertEquals(30_000L, pending!!.amountMinor)
        // Must NOT write to Room prior to confirmation
        assertEquals(0, repo.loadLiveSnapshot().transactions.size)

        val confirmed = interactiveEngine.confirmPendingAction(pending) as AssistantExecutionOutcome.Reply
        assertTrue(confirmed.actionSucceeded)
        assertEquals(1, repo.loadLiveSnapshot().transactions.size)
        assertEquals(170_000L, repo.loadLiveSnapshot().accounts.first().currentBalanceMinor)
    }

    @Test
    fun `interactive gemini chat fallback streams with history and asks when amount is missing`() = runBlocking {
        var streamedHistorySize = 0
        val fakeAi = object : AiFinancialAssistantService() {
            override suspend fun analyzeConversationalCommand(
                userPrompt: String,
                history: List<AiConversationTurn>,
                financialContext: String
            ): AiInteractiveIntentResult {
                return if (userPrompt.contains("بكم")) {
                    AiInteractiveIntentResult(
                        intentType = AiInteractiveIntentType.CREATE_TRANSACTION,
                        txType = "EXPENSE",
                        amountMinor = null,
                        assistantMessage = "كم قيمة المصروف المطلوب تسجيله؟"
                    )
                } else {
                    AiInteractiveIntentResult(intentType = AiInteractiveIntentType.CHAT_OR_ANALYSIS)
                }
            }

            override fun streamFinancialAnswer(
                question: String,
                financialContext: String,
                history: List<AiConversationTurn>
            ): Flow<String> {
                streamedHistorySize = history.size
                return flowOf("الوضع مستقر بناءً على الأرصدة المسجلة.")
            }
        }

        val interactiveEngine = AssistantCommandEngine(repo, fakeAi)
        val priorHistory = listOf(
            AiConversationTurn(fromUser = true, text = "صباح الخير"),
            AiConversationTurn(fromUser = false, text = "أهلاً بك، كيف أساعدك مالياً اليوم؟")
        )

        val chatOutcome = interactiveEngine.processPrompt(
            prompt = "قيّم لي الوضع الحالي باختصار",
            pendingAction = null,
            isOnline = true,
            conversationHistory = priorHistory
        ) as AssistantExecutionOutcome.NeedsGeminiStream

        assertEquals(2, chatOutcome.history.size)
        val streamedChunks = fakeAi.streamFinancialAnswer(
            chatOutcome.question,
            chatOutcome.context,
            chatOutcome.history
        ).toList()
        assertEquals(2, streamedHistorySize)
        assertTrue(streamedChunks.last().contains("الوضع مستقر"))

        val missingAmtOutcome = interactiveEngine.processPrompt(
            prompt = "عاوز أخلص بند الشحن ده لكن بكم؟",
            pendingAction = null,
            isOnline = true,
            conversationHistory = priorHistory
        ) as AssistantExecutionOutcome.Reply

        assertNull(missingAmtOutcome.pendingAction)
        assertTrue(missingAmtOutcome.text.contains("كم قيمة المصروف"))
        assertEquals(0, repo.loadLiveSnapshot().transactions.size)
    }

    @Test
    fun `colloquial incoming prompt records locally without FirebaseApp initialized`() = runBlocking {
        val accId = repo.saveAccount(
            FinancialAccount(
                name = "خزينة الشركة الرئيسية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 100_000L // 1,000.00 EGP
            )
        ).getOrThrow()

        val draftOutcome = engine.processPrompt(
            prompt = "تسجيل 2250 داخلين من الالمانيه لصالح شريف جبر",
            pendingAction = null,
            isOnline = true
        ) as AssistantExecutionOutcome.Reply

        val pending = draftOutcome.pendingAction as? PendingAssistantAction.CreateTransaction
        assertNotNull(pending)
        assertEquals(TransactionType.INCOME, pending!!.txType)
        assertEquals(225_000L, pending.amountMinor) // 2,250.00 EGP
        assertEquals(accId, pending.account.id)

        val confirmed = engine.confirmPendingAction(pending) as AssistantExecutionOutcome.Reply
        assertTrue(confirmed.actionSucceeded)
        val snap = repo.loadLiveSnapshot()
        assertEquals(1, snap.transactions.size)
        assertEquals(325_000L, snap.accounts.first { it.id == accId }.currentBalanceMinor)
    }

    @Test
    fun `ai service and firestore helpers never throw Default FirebaseApp is not initialized when uninitialized`() = runBlocking {
        val service = AiFinancialAssistantService()
        assertFalse(service.isCloudAiAvailable())

        val intent = service.analyzeConversationalCommand(
            userPrompt = "مرحبا",
            history = emptyList(),
            financialContext = "رصيد الخزينة 0"
        )
        assertEquals(AiInteractiveIntentType.CHAT_OR_ANALYSIS, intent.intentType)

        val streamed = service.streamFinancialAnswer(
            question = "ما هو الرصيد؟",
            financialContext = "السيولة النقدية: 1,000.00 ج.م",
            history = emptyList()
        ).toList()
        assertTrue(streamed.isNotEmpty())
        assertFalse(streamed.last().contains("Default FirebaseApp is not initialized"))

        val transport = com.example.data.sync.FirestoreCloudTransport(firestore = null, auth = null)
        assertFalse(transport.isAuthenticatedAndVerifiedFor("owner_uid"))
        transport.upsertDocument("owner_uid", "transactions", "doc1", "{}")
        transport.deleteDocument("owner_uid", "transactions", "doc1")
        assertTrue(transport.fetchCollection("owner_uid", "transactions").isEmpty())

        val errJson = com.example.data.firebase.handleFirestoreError(
            IllegalStateException("Simulated local error"),
            com.example.data.firebase.OperationType.WRITE,
            "users/owner/transactions"
        )
        assertTrue(errJson.contains("Simulated local error"))
    }

    @Test
    fun `spoken Arabic numbers work on empty DB auto-create treasury and classify incoming outgoing debts and receivables`() = runBlocking {
        // 1. Bare spoken number ("سجل لي خمسة") on completely empty DB auto-creates "الخزينة الرئيسية"
        val bareRes = engine.processPrompt(
            prompt = "سجل لي خمسة",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        val choicePending = bareRes.pendingAction as? PendingAssistantAction.ChooseTransactionKind
        assertNotNull(choicePending)
        assertEquals(500L, choicePending!!.amountMinor)
        assertEquals("الخزينة الرئيسية", choicePending.account.name)

        // Confirm as incoming ("اللي داخل")
        val confirmedIn = engine.confirmPendingAction(choicePending.copy(selectedChoice = "INCOME")) as AssistantExecutionOutcome.Reply
        assertTrue(confirmedIn.actionSucceeded)
        assertEquals(500L, repo.loadLiveSnapshot().accounts.first().currentBalanceMinor)

        // 2. Spoken expense ("صرفت خمس آلاف نقل")
        val expRes = engine.processPrompt(
            prompt = "صرفت خمس آلاف نقل",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        val expPending = expRes.pendingAction as? PendingAssistantAction.CreateTransaction
        assertNotNull(expPending)
        assertEquals(TransactionType.EXPENSE, expPending!!.txType)
        assertEquals(500_000L, expPending.amountMinor)

        // 3. Spoken receivable ("لينا عند سالم الفين جنيه")
        val recRes = engine.processPrompt(
            prompt = "لينا عند سالم الفين جنيه",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        val recPending = recRes.pendingAction as? PendingAssistantAction.CreateReceivable
        assertNotNull(recPending)
        assertEquals(200_000L, recPending!!.amountMinor)
        assertTrue(recPending.partyName.contains("سالم"))
        val recConfirmed = engine.confirmPendingAction(recPending) as AssistantExecutionOutcome.Reply
        assertTrue(recConfirmed.actionSucceeded)
        assertTrue(repo.loadLiveSnapshot().contacts.any { it.name.contains("سالم") && it.remainingBalanceMinor == 200_000L })

        // 4. Spoken liability ("عليا خمسمية لمحمد")
        val liabRes = engine.processPrompt(
            prompt = "عليا خمسمية لمحمد",
            pendingAction = null,
            isOnline = false
        ) as AssistantExecutionOutcome.Reply
        val liabPending = liabRes.pendingAction as? PendingAssistantAction.CreateLiability
        assertNotNull(liabPending)
        assertEquals(50_000L, liabPending!!.originalAmountMinor)
        assertEquals("محمد", liabPending.creditorName)
    }

    @Test
    fun `dual owner emails local sync visual state and fresh empty-account alert suppression behave cleanly`() {
        assertTrue(com.example.data.auth.OwnerLockValidator.isAuthorizedEmail("elhelaly16016@gmail.com"))
        assertTrue(com.example.data.auth.OwnerLockValidator.isAuthorizedEmail("hamzaelhelaly15@gmail.com"))
        assertFalse(com.example.data.auth.OwnerLockValidator.isAuthorizedEmail("stranger@gmail.com"))

        val localStatus = com.example.data.sync.SyncStatusSummary(
            pendingCount = 3,
            isOnline = false,
            isCloudLinked = false
        )
        assertEquals(com.example.data.sync.SyncVisualState.LOCAL_ONLY, localStatus.visualState)

        val freshAccount = FinancialAccount(
            id = "acc_default",
            name = "الخزينة الرئيسية",
            scope = FinancialScope.COMPANY.name,
            openingBalanceMinor = 0L,
            currentBalanceMinor = 0L
        )
        val alertsOnFresh = com.example.domain.FinancialEngine.generateAlerts(
            accounts = listOf(freshAccount),
            liabilities = emptyList(),
            projects = emptyList(),
            transactions = emptyList(),
            inventoryItems = emptyList(),
            productionRuns = emptyList(),
            contacts = emptyList(),
            settings = com.example.data.model.UserSettings()
        )
        assertFalse(alertsOnFresh.any { it.id == "low_cash" })
    }

    @Test
    fun `analytical followups and app help questions route to Gemini stream instead of static templates`() = runBlocking {
        val promptsToVerify = listOf(
            "أين هو الزر الموجود جوه المساعد الذكي",
            "حلل السيولة والمخاطر",
            "اقترح خطة تقليل المصروفات",
            "رتّب أولوية سداد الديون",
            "كيف أرفع ملف PDF؟"
        )
        val fakeAi = object : AiFinancialAssistantService() {
            override suspend fun analyzeConversationalCommand(
                userPrompt: String,
                history: List<AiConversationTurn>,
                financialContext: String
            ): AiInteractiveIntentResult {
                return AiInteractiveIntentResult(intentType = AiInteractiveIntentType.CHAT_OR_ANALYSIS)
            }
        }
        val interactiveEngine = AssistantCommandEngine(repo, fakeAi)
        for (prompt in promptsToVerify) {
            val outcome = interactiveEngine.processPrompt(
                prompt = prompt,
                pendingAction = null,
                isOnline = true
            )
            assertTrue("Expected NeedsGeminiStream for: $prompt", outcome is AssistantExecutionOutcome.NeedsGeminiStream)
        }
    }
}

