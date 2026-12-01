package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AssistantCommandEngine
import com.example.ai.AssistantExecutionOutcome
import com.example.ai.PendingAssistantAction
import com.example.data.local.AppDatabase
import com.example.data.model.AccountType
import com.example.data.model.ContactRecord
import com.example.data.model.ContactType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.repository.FinancialRepository
import com.example.data.sync.CloudTransport
import com.example.data.sync.NetworkStatusProvider
import com.example.data.sync.RemoteDocumentRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
}
