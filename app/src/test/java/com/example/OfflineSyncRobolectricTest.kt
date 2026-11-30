package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.MeasurementUnit
import com.example.core.MoneyMath
import com.example.data.auth.EncryptedSessionStore
import com.example.data.auth.OwnerAuthProvider
import com.example.data.auth.OwnerLockValidator
import com.example.data.auth.OwnerSession
import com.example.data.local.AppDatabase
import com.example.data.local.CollectionNames
import com.example.data.local.LocalSyncStatus
import com.example.data.local.OutboxStatus
import com.example.data.model.AccountType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.PaymentMethod
import com.example.data.model.RiskLevel
import com.example.data.model.StockMovement
import com.example.data.model.StockMovementType
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.data.repository.FinancialRepository
import com.example.data.security.CryptoBox
import com.example.data.sync.CloudTransport
import com.example.data.sync.NetworkStatusProvider
import com.example.data.sync.RemoteDocumentRecord
import com.example.data.sync.SyncVisualState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.ConcurrentHashMap

private class FakeNetworkProvider(initialOnline: Boolean) : NetworkStatusProvider {
    val mutableOnline = MutableStateFlow(initialOnline)
    override val isOnline: StateFlow<Boolean> = mutableOnline
}

private class FakeCloudTransport(
    private val authorizedUid: String,
    var verified: Boolean = true,
    var failUpserts: Boolean = false
) : CloudTransport {
    val store = ConcurrentHashMap<String, MutableMap<String, RemoteDocumentRecord>>()

    override fun isAuthenticatedAndVerifiedFor(uid: String): Boolean =
        verified && uid == authorizedUid

    override suspend fun upsertDocument(uid: String, collection: String, docId: String, jsonPayload: String) {
        if (failUpserts) {
            throw IllegalStateException("انقطاع مؤقت في خادم المزامنة")
        }
        val colMap = store.getOrPut("$uid/$collection") { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        colMap[docId] = RemoteDocumentRecord(
            docId = docId,
            jsonPayload = jsonPayload,
            updatedAtMillis = now,
            createdAtMillis = colMap[docId]?.createdAtMillis ?: now
        )
    }

    override suspend fun deleteDocument(uid: String, collection: String, docId: String) {
        if (failUpserts) {
            throw IllegalStateException("انقطاع مؤقت أثناء الحذف")
        }
        store["$uid/$collection"]?.remove(docId)
    }

    override suspend fun fetchCollection(uid: String, collection: String): List<RemoteDocumentRecord> {
        return store["$uid/$collection"]?.values?.toList().orEmpty()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OfflineSyncRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var network: FakeNetworkProvider
    private lateinit var cloud: FakeCloudTransport
    private lateinit var repo: FinancialRepository
    private val ownerUid = "owner_uid_001"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        network = FakeNetworkProvider(initialOnline = false)
        cloud = FakeCloudTransport(authorizedUid = ownerUid, verified = true)
        repo = FinancialRepository(
            roomDb = db,
            cloudTransport = cloud,
            networkProvider = network,
            uidProvider = { ownerUid },
            emailProvider = { "owner@nationallogistics.eg" }
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `crypto box encrypts with random IV and decrypts losslessly`() {
        val secretJson = """{"name":"خزينة الشركة اللوجستية","amount":150000}"""
        val cipher1 = CryptoBox.encrypt(secretJson)
        val cipher2 = CryptoBox.encrypt(secretJson)

        assertNotEquals(cipher1, cipher2)
        assertFalse(cipher1.contains("خزينة"))
        assertFalse(cipher1.contains("150000"))
        assertEquals(secretJson, CryptoBox.decrypt(cipher1))
    }

    @Test
    fun `full offline financial workflow stores encrypted room records and syncs reliably without data loss`() = runBlocking {
        // 1. Offline mode: create Personal & Company accounts
        val personalId = repo.saveAccount(
            FinancialAccount(
                name = "محفظتي الشخصية",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.PERSONAL.name,
                openingBalanceMinor = 1_000_000L // 10,000 EGP
            )
        ).getOrThrow()

        val companyId = repo.saveAccount(
            FinancialAccount(
                name = "الخزينة الرئيسية للشركة",
                accountType = AccountType.CASHBOX.name,
                scope = FinancialScope.COMPANY.name,
                openingBalanceMinor = 5_000_000L // 50,000 EGP
            )
        ).getOrThrow()

        // Verify local Room ciphertext does not leak plaintext Arabic names
        val rawAccounts = db.financialDao().getAllInCollection(ownerUid, CollectionNames.ACCOUNTS)
        assertEquals(2, rawAccounts.size)
        assertTrue(rawAccounts.all { it.syncStatus == LocalSyncStatus.PENDING_SYNC })
        assertTrue(rawAccounts.none { it.encryptedPayload.contains("الخزينة الرئيسية") })

        // 2. Record offline income (+5,000 EGP), expense (-2,000 EGP), and internal transfer (Company -> Personal 1,000 EGP)
        repo.recordTransaction(
            TransactionRecord(
                txDateMillis = System.currentTimeMillis(),
                scope = TxScope.COMPANY.name,
                txType = TransactionType.INCOME.name,
                category = "توريد تغذية",
                accountId = companyId,
                accountName = "الخزينة الرئيسية للشركة",
                amountMinor = 500_000L,
                description = "دفعة عقد مدرسي",
                status = TransactionStatus.POSTED.name
            ),
            existingTransactions = emptyList()
        ).getOrThrow()

        repo.recordTransaction(
            TransactionRecord(
                txDateMillis = System.currentTimeMillis() + 100L,
                scope = TxScope.COMPANY.name,
                txType = TransactionType.EXPENSE.name,
                category = "نقل وتبريد",
                accountId = companyId,
                accountName = "الخزينة الرئيسية للشركة",
                amountMinor = 200_000L,
                description = "شحن بضاعة",
                status = TransactionStatus.POSTED.name
            ),
            existingTransactions = emptyList()
        ).getOrThrow()

        repo.recordTransaction(
            TransactionRecord(
                txDateMillis = System.currentTimeMillis() + 200L,
                scope = TxScope.INTER_ACCOUNT.name,
                txType = TransactionType.OWNER_WITHDRAWAL.name,
                category = "تحويل داخلي",
                accountId = companyId,
                accountName = "الخزينة الرئيسية للشركة",
                targetAccountId = personalId,
                targetAccountName = "محفظتي الشخصية",
                amountMinor = 100_000L,
                description = "سحب للمالك",
                status = TransactionStatus.POSTED.name
            ),
            existingTransactions = emptyList()
        ).getOrThrow()

        // 3. Record liability (8,000 EGP) and partial payment (3,000 EGP) offline
        val liabId = repo.saveLiability(
            LiabilityRecord(
                title = "رصيد مورد خضار",
                creditorName = "مزارع الدلتا",
                category = LiabilityCategory.SUPPLIER_BALANCE.name,
                scope = FinancialScope.COMPANY.name,
                originalAmountMinor = 800_000L,
                riskLevel = RiskLevel.HIGH_LEGAL.name,
                dueDateMillis = System.currentTimeMillis() + 86_400_000L
            )
        ).getOrThrow()

        val savedLiab = repo.observeLiabilities(ownerUid).first().first { it.id == liabId }
        val savedCompany = repo.observeAccounts(ownerUid).first().first { it.id == companyId }

        repo.recordLiabilityPayment(
            liability = savedLiab,
            account = savedCompany,
            paymentMinor = 300_000L,
            paymentMethod = PaymentMethod.CASH.name,
            notes = "سداد جزئي أول"
        ).getOrThrow()

        // 4. Record inventory item & purchase movement offline -> verify WAC calculation
        val itemId = repo.saveInventoryItem(
            InventoryItem(
                name = "دقيق فاخر",
                baseUnit = MeasurementUnit.KILOGRAM.name,
                currentQtyScaled = 100_000L, // 10 kg
                weightedAvgCostMilliMinor = MoneyMath.unitPriceMinorToMilliMinor(2_000L), // 20 EGP/kg
                lastPurchaseCostMilliMinor = MoneyMath.unitPriceMinorToMilliMinor(2_000L)
            )
        ).getOrThrow()
        val savedItem = repo.observeInventoryItems(ownerUid).first().first { it.id == itemId }
        repo.recordStockMovement(
            savedItem,
            StockMovement(
                movementType = StockMovementType.PURCHASE.name,
                quantityInputScaled = 100_000L, // +10 kg
                inputUnit = MeasurementUnit.KILOGRAM.name,
                unitCostMilliMinor = MoneyMath.unitPriceMinorToMilliMinor(3_000L), // 30 EGP/kg
                movementDateMillis = System.currentTimeMillis()
            )
        ).getOrThrow()

        // Assert computed local balances while offline
        val accountsNow = repo.observeAccounts(ownerUid).first()
        val personalAfter = accountsNow.first { it.id == personalId }
        val companyAfter = accountsNow.first { it.id == companyId }
        val liabAfter = repo.observeLiabilities(ownerUid).first().first { it.id == liabId }
        val invAfter = repo.observeInventoryItems(ownerUid).first().first { it.id == itemId }

        assertEquals(1_100_000L, personalAfter.currentBalanceMinor) // 11,000.00 EGP
        assertEquals(4_900_000L, companyAfter.currentBalanceMinor)  // 49,000.00 EGP
        assertEquals(500_000L, liabAfter.remainingAmountMinor)      // 5,000.00 EGP
        assertEquals(200_000L, invAfter.currentQtyScaled)           // 20.0000 kg
        assertEquals(MoneyMath.unitPriceMinorToMilliMinor(2_500L), invAfter.weightedAvgCostMilliMinor) // 25.00 EGP/kg

        val offlineStatus = repo.observeSyncStatus(ownerUid).first()
        assertFalse(offlineStatus.isOnline)
        assertEquals(SyncVisualState.OFFLINE, offlineStatus.visualState)
        assertTrue(offlineStatus.pendingCount > 0)

        // 5. Simulate online sync failure -> must mark FAILED, keep outbox & NEVER delete local records
        network.mutableOnline.value = true
        cloud.failUpserts = true
        val failedResult = repo.syncNow(ownerUid)
        assertTrue(failedResult.isFailure)

        val failedQueue = db.syncOutboxDao().getPendingOrFailed(ownerUid)
        assertTrue(failedQueue.isNotEmpty())
        assertTrue(failedQueue.all { it.status == OutboxStatus.FAILED && !it.lastError.isNullOrBlank() })
        assertEquals(2, repo.observeAccounts(ownerUid).first().size)
        assertEquals(4, repo.observeTransactions(ownerUid).first().size)

        // 6. Recover transport -> sync succeeds, outbox drains, local records marked SYNCED, second sync is idempotent
        cloud.failUpserts = false
        val firstSuccess = repo.syncNow(ownerUid)
        assertTrue(firstSuccess.isSuccess)
        assertTrue(firstSuccess.getOrThrow() > 0)

        val postSyncStatus = repo.observeSyncStatus(ownerUid).first()
        assertEquals(SyncVisualState.SYNCED, postSyncStatus.visualState)
        assertEquals(0, postSyncStatus.pendingCount)
        assertEquals(0, postSyncStatus.failedCount)

        val remoteTxCount1 = cloud.store["$ownerUid/${CollectionNames.TRANSACTIONS}"]?.size ?: 0
        assertEquals(4, remoteTxCount1)

        val secondSuccess = repo.syncNow(ownerUid)
        assertEquals(0, secondSuccess.getOrThrow())
        val remoteTxCount2 = cloud.store["$ownerUid/${CollectionNames.TRANSACTIONS}"]?.size ?: 0
        assertEquals(4, remoteTxCount2)
    }

    @Test
    fun `single owner lock and encrypted session store enforce security rules`() {
        assertFalse(OwnerLockValidator.isStrongPassword("1234567"))
        assertFalse(OwnerLockValidator.isStrongPassword("abcdefgh"))
        assertFalse(OwnerLockValidator.isStrongPassword("12345678"))
        assertTrue(OwnerLockValidator.isStrongPassword("Owner2026"))

        // Unverified accounts are always rejected
        assertFalse(OwnerLockValidator.isAuthorizedOwner(claimedOwnerUid = null, candidateUid = "u1", emailVerified = false))
        // First verified account can claim ownership
        assertTrue(OwnerLockValidator.isAuthorizedOwner(claimedOwnerUid = null, candidateUid = "u1", emailVerified = true))
        // Different verified user is rejected once owner claimed
        assertFalse(OwnerLockValidator.isAuthorizedOwner(claimedOwnerUid = "u1", candidateUid = "u2", emailVerified = true))
        assertTrue(OwnerLockValidator.isAuthorizedOwner(claimedOwnerUid = "u1", candidateUid = "u1", emailVerified = true))

        val sessionStore = EncryptedSessionStore(context)
        sessionStore.clearSession()
        assertNull(sessionStore.loadSession())

        val session = OwnerSession(
            uid = "u_owner_99",
            email = "director@nationallogistics.eg",
            displayName = "المدير العام",
            authProvider = OwnerAuthProvider.PASSWORD,
            emailVerified = true,
            mustChangePassword = true,
            lastVerifiedAtMillis = 1_700_000_000_000L
        )
        sessionStore.saveSession(session)

        // Ensure raw SharedPreferences string does not expose email/uid in plaintext
        val rawPref = context.getSharedPreferences("nl_owner_session_enc", Context.MODE_PRIVATE)
            .getString("owner_session_v1", "") ?: ""
        assertFalse(rawPref.contains("director@nationallogistics.eg"))
        assertFalse(rawPref.contains("u_owner_99"))

        val loaded = sessionStore.loadSession()
        assertNotNull(loaded)
        assertEquals("u_owner_99", loaded?.uid)
        assertTrue(loaded?.mustChangePassword == true)

        sessionStore.updateMustChangePassword(false)
        assertFalse(sessionStore.loadSession()!!.mustChangePassword)
    }
}
