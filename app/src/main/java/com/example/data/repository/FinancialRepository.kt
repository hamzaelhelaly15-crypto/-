package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.R
import com.example.core.MeasurementUnit
import com.example.core.MoneyMath
import com.example.core.UnitConverter
import com.example.data.auth.EncryptedSessionStore
import com.example.data.local.AppDatabase
import com.example.data.local.CollectionNames
import com.example.data.local.LocalJsonCodec
import com.example.data.local.LocalRecordEntity
import com.example.data.local.LocalSyncStatus
import com.example.data.local.OutboxOpType
import com.example.data.local.OutboxStatus
import com.example.data.local.SyncOutboxEntity
import com.example.data.model.AssetRecord
import com.example.data.model.AuditAction
import com.example.data.model.AuditLog
import com.example.data.model.CateringCosting
import com.example.data.model.ContactRecord
import com.example.data.model.ExportCosting
import com.example.data.model.FinancialAccount
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityRecord
import com.example.data.model.LiabilityStatus
import com.example.data.model.ProductionRun
import com.example.data.model.ProjectRecord
import com.example.data.model.RecipeRecord
import com.example.data.model.StockMovement
import com.example.data.model.StockMovementType
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserSettings
import com.example.data.security.CryptoBox
import com.example.data.sync.CloudTransport
import com.example.data.sync.ConnectivityObserver
import com.example.data.sync.FirestoreCloudTransport
import com.example.data.sync.NetworkStatusProvider
import com.example.data.sync.SyncEngine
import com.example.data.sync.SyncStatusSummary
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

class FinancialRepository(
    private val roomDb: AppDatabase,
    private val cloudTransport: CloudTransport,
    private val networkProvider: NetworkStatusProvider,
    private val uidProvider: () -> String?,
    private val emailProvider: () -> String
) {
    constructor(
        context: Context,
        networkProvider: NetworkStatusProvider? = null
    ) : this(
        roomDb = AppDatabase.getInstance(context.applicationContext),
        cloudTransport = FirestoreCloudTransport(
            firestore = FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            ),
            auth = Firebase.auth
        ),
        networkProvider = networkProvider ?: ConnectivityObserver(context.applicationContext),
        uidProvider = {
            Firebase.auth.currentUser?.uid ?: EncryptedSessionStore(context.applicationContext).loadSession()?.uid
        },
        emailProvider = {
            Firebase.auth.currentUser?.email
                ?: EncryptedSessionStore(context.applicationContext).loadSession()?.email
                ?: "owner"
        }
    )

    private val financialDao = roomDb.financialDao()
    private val outboxDao = roomDb.syncOutboxDao()
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncEngine = SyncEngine(
        financialDao = financialDao,
        outboxDao = outboxDao,
        transport = cloudTransport,
        networkProvider = networkProvider
    )

    private fun requireUserId(): String =
        uidProvider()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب المالك أولاً.")

    private fun userEmail(): String =
        emailProvider().ifBlank { "owner" }

    private fun newId(): String =
        UUID.randomUUID().toString().replace("-", "").take(20)

    private fun nowTimestamp(): Timestamp {
        val ms = System.currentTimeMillis()
        return Timestamp(ms / 1000L, ((ms % 1000L) * 1_000_000L).toInt())
    }

    fun observeSyncStatus(uid: String): Flow<SyncStatusSummary> =
        syncEngine.observeStatus(uid)

    suspend fun syncNow(uid: String): Result<Int> =
        syncEngine.syncNow(uid, userEmail())

    private fun triggerBackgroundSync(uid: String) {
        if (networkProvider.isOnline.value && cloudTransport.isAuthenticatedAndVerifiedFor(uid)) {
            syncScope.launch {
                runCatching { syncEngine.syncNow(uid, userEmail()) }
            }
        }
    }

    private suspend fun upsertOfflineInTx(
        uid: String,
        collection: String,
        docId: String,
        plainJson: String,
        createdAtMillis: Long? = null
    ) {
        val now = System.currentTimeMillis()
        val existing = financialDao.getRecord(uid, collection, docId)
        val encrypted = CryptoBox.encrypt(plainJson)
        financialDao.upsertRecord(
            LocalRecordEntity(
                userId = uid,
                collectionName = collection,
                docId = docId,
                encryptedPayload = encrypted,
                syncStatus = LocalSyncStatus.PENDING_SYNC,
                deleted = false,
                createdAtMillis = existing?.createdAtMillis ?: createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
        outboxDao.removeStalePendingForDoc(uid, collection, docId)
        outboxDao.enqueue(
            SyncOutboxEntity(
                clientOpId = UUID.randomUUID().toString(),
                userId = uid,
                collectionName = collection,
                docId = docId,
                opType = OutboxOpType.UPSERT,
                encryptedPayload = encrypted,
                status = OutboxStatus.PENDING,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    private suspend fun deleteOfflineInTx(
        uid: String,
        collection: String,
        docId: String
    ) {
        val now = System.currentTimeMillis()
        val existing = financialDao.getRecord(uid, collection, docId)
        if (existing != null) {
            financialDao.upsertRecord(
                existing.copy(
                    deleted = true,
                    syncStatus = LocalSyncStatus.PENDING_SYNC,
                    updatedAtMillis = now
                )
            )
        }
        outboxDao.removeStalePendingForDoc(uid, collection, docId)
        outboxDao.enqueue(
            SyncOutboxEntity(
                clientOpId = UUID.randomUUID().toString(),
                userId = uid,
                collectionName = collection,
                docId = docId,
                opType = OutboxOpType.DELETE,
                encryptedPayload = null,
                status = OutboxStatus.PENDING,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    private suspend fun appendAuditInTx(
        uid: String,
        action: AuditAction,
        entityType: String,
        entityId: String,
        summary: String,
        beforeSnapshot: String? = null,
        afterSnapshot: String? = null
    ) {
        val logId = "aud_${newId()}"
        val log = AuditLog(
            id = logId,
            userId = uid,
            action = action.name,
            entityType = entityType,
            entityId = entityId.ifBlank { logId },
            summary = summary,
            beforeSnapshot = beforeSnapshot,
            afterSnapshot = afterSnapshot,
            performedByEmail = userEmail(),
            createdAt = nowTimestamp()
        )
        upsertOfflineInTx(
            uid = uid,
            collection = CollectionNames.AUDIT_LOGS,
            docId = logId,
            plainJson = LocalJsonCodec.encodeAuditLog(log)
        )
    }

    private fun <T> observeLocalCollection(
        uid: String,
        collection: String,
        decoder: (String) -> T
    ): Flow<List<T>> = financialDao.observeCollection(uid, collection).map { rows ->
        rows.mapNotNull { row ->
            runCatching {
                val plain = CryptoBox.decrypt(row.encryptedPayload)
                decoder(plain)
            }.onFailure { err ->
                Log.w(TAG, "Skipping unreadable local record ${row.collectionName}/${row.docId}: ${err.message}")
            }.getOrNull()
        }
    }.flowOn(Dispatchers.Default)

    fun observeAccounts(uid: String): Flow<List<FinancialAccount>> =
        observeLocalCollection(uid, CollectionNames.ACCOUNTS, LocalJsonCodec::decodeAccount)

    fun observeAssets(uid: String): Flow<List<AssetRecord>> =
        observeLocalCollection(uid, CollectionNames.ASSETS, LocalJsonCodec::decodeAsset)

    fun observeLiabilities(uid: String): Flow<List<LiabilityRecord>> =
        observeLocalCollection(uid, CollectionNames.LIABILITIES, LocalJsonCodec::decodeLiability)

    fun observeContacts(uid: String): Flow<List<ContactRecord>> =
        observeLocalCollection(uid, CollectionNames.CONTACTS, LocalJsonCodec::decodeContact)

    fun observeProjects(uid: String): Flow<List<ProjectRecord>> =
        observeLocalCollection(uid, CollectionNames.PROJECTS, LocalJsonCodec::decodeProject)

    fun observeTransactions(uid: String): Flow<List<TransactionRecord>> =
        observeLocalCollection(uid, CollectionNames.TRANSACTIONS, LocalJsonCodec::decodeTransaction)

    fun observeInventoryItems(uid: String): Flow<List<InventoryItem>> =
        observeLocalCollection(uid, CollectionNames.INVENTORY_ITEMS, LocalJsonCodec::decodeInventoryItem)

    fun observeStockMovements(uid: String): Flow<List<StockMovement>> =
        observeLocalCollection(uid, CollectionNames.STOCK_MOVEMENTS, LocalJsonCodec::decodeStockMovement)

    fun observeRecipes(uid: String): Flow<List<RecipeRecord>> =
        observeLocalCollection(uid, CollectionNames.RECIPES, LocalJsonCodec::decodeRecipe)

    fun observeProductionRuns(uid: String): Flow<List<ProductionRun>> =
        observeLocalCollection(uid, CollectionNames.PRODUCTION_RUNS, LocalJsonCodec::decodeProductionRun)

    fun observeCateringCostings(uid: String): Flow<List<CateringCosting>> =
        observeLocalCollection(uid, CollectionNames.CATERING_COSTINGS, LocalJsonCodec::decodeCateringCosting)

    fun observeExportCostings(uid: String): Flow<List<ExportCosting>> =
        observeLocalCollection(uid, CollectionNames.EXPORT_COSTINGS, LocalJsonCodec::decodeExportCosting)

    fun observeAuditLogs(uid: String): Flow<List<AuditLog>> =
        observeLocalCollection(uid, CollectionNames.AUDIT_LOGS, LocalJsonCodec::decodeAuditLog)

    fun observeSettings(uid: String): Flow<UserSettings> =
        observeLocalCollection(uid, CollectionNames.SETTINGS, LocalJsonCodec::decodeSettings)
            .map { list -> list.firstOrNull { it.id == SETTINGS_DOC_ID } ?: list.firstOrNull() ?: UserSettings(userId = uid) }

    suspend fun logAudit(
        action: AuditAction,
        entityType: String,
        entityId: String,
        summary: String,
        beforeSnapshot: String? = null,
        afterSnapshot: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            roomDb.withTransaction {
                appendAuditInTx(uid, action, entityType, entityId, summary, beforeSnapshot, afterSnapshot)
            }
            triggerBackgroundSync(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: UserSettings): Result<Unit> {
        return try {
            val uid = requireUserId()
            val now = nowTimestamp()
            val existing = financialDao.getRecord(uid, CollectionNames.SETTINGS, SETTINGS_DOC_ID)
                ?.let { runCatching { LocalJsonCodec.decodeSettings(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            val clean = settings.copy(
                id = SETTINGS_DOC_ID,
                userId = uid,
                lowCashAlertThresholdMinor = settings.lowCashAlertThresholdMinor.coerceAtLeast(0L),
                upcomingDueDays = settings.upcomingDueDays.coerceAtLeast(1L),
                wasteAlertPercentBps = settings.wasteAlertPercentBps.coerceAtLeast(0L),
                createdAt = existing?.createdAt ?: settings.createdAt ?: now,
                updatedAt = now
            )
            roomDb.withTransaction {
                upsertOfflineInTx(
                    uid = uid,
                    collection = CollectionNames.SETTINGS,
                    docId = SETTINGS_DOC_ID,
                    plainJson = LocalJsonCodec.encodeSettings(clean)
                )
                appendAuditInTx(uid, AuditAction.UPDATE, "Settings", SETTINGS_DOC_ID, "تحديث إعدادات التنبيهات والعملة")
            }
            triggerBackgroundSync(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Accounts (Cashboxes, Banks, Wallets) ---
    suspend fun saveAccount(account: FinancialAccount): Result<String> {
        return try {
            val uid = requireUserId()
            require(account.name.isNotBlank()) { "اسم الحساب مطلوب" }
            val isNew = account.id.isBlank()
            val docId = if (isNew) newId() else account.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.ACCOUNTS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeAccount(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val prepared = account.copy(
                id = docId,
                userId = uid,
                name = account.name.trim().take(120),
                currentBalanceMinor = if (isNew) account.openingBalanceMinor else account.currentBalanceMinor,
                bankName = account.bankName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                accountNumberLast4 = account.accountNumberLast4?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
                notes = account.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: account.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.ACCOUNTS, docId, LocalJsonCodec.encodeAccount(prepared))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Account",
                    entityId = docId,
                    summary = if (isNew) {
                        "إضافة حساب: ${prepared.name} برصيد ${MoneyMath.formatMoney(prepared.openingBalanceMinor, prepared.currency)}"
                    } else {
                        "تعديل حساب: ${prepared.name}"
                    }
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(collection: String, docId: String, entityLabel: String, summary: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "معرف السجل غير صالح" }
            roomDb.withTransaction {
                deleteOfflineInTx(uid, collection, docId)
                appendAuditInTx(uid, AuditAction.DELETE, entityLabel, docId, summary)
            }
            triggerBackgroundSync(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Assets ---
    suspend fun saveAsset(asset: AssetRecord): Result<String> {
        return try {
            val uid = requireUserId()
            require(asset.name.isNotBlank()) { "اسم الأصل مطلوب" }
            val isNew = asset.id.isBlank()
            val docId = if (isNew) newId() else asset.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.ASSETS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeAsset(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val prepared = asset.copy(
                id = docId,
                userId = uid,
                name = asset.name.trim().take(150),
                valueMinor = asset.valueMinor.coerceAtLeast(0L),
                locationOrAccount = asset.locationOrAccount.trim().ifEmpty { "غير محدد" }.take(150),
                attachmentRef = asset.attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                notes = asset.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: asset.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.ASSETS, docId, LocalJsonCodec.encodeAsset(prepared))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Asset",
                    entityId = docId,
                    summary = if (isNew) {
                        "إضافة أصل: ${prepared.name} بقيمة ${MoneyMath.formatMoney(prepared.valueMinor, prepared.currency)}"
                    } else {
                        "تعديل أصل: ${prepared.name}"
                    }
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Liabilities ---
    suspend fun saveLiability(liability: LiabilityRecord): Result<String> {
        return try {
            val uid = requireUserId()
            require(liability.title.isNotBlank() && liability.creditorName.isNotBlank()) { "بيانات الالتزام والدائن مطلوبة" }
            val isNew = liability.id.isBlank()
            val docId = if (isNew) newId() else liability.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.LIABILITIES, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeLiability(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val orig = liability.originalAmountMinor.coerceAtLeast(0L)
            val paid = liability.paidAmountMinor.coerceAtLeast(0L)
            val remaining = (orig - paid).coerceAtLeast(0L)
            val computedStatus = when {
                remaining == 0L && orig > 0L -> LiabilityStatus.SETTLED.name
                liability.dueDateMillis > 0L && liability.dueDateMillis < System.currentTimeMillis() && remaining > 0L ->
                    LiabilityStatus.OVERDUE.name
                paid > 0L && remaining > 0L -> LiabilityStatus.PARTIAL.name
                else -> liability.status
            }
            val clean = liability.copy(
                id = docId,
                userId = uid,
                title = liability.title.trim().take(150),
                creditorName = liability.creditorName.trim().take(150),
                originalAmountMinor = orig,
                paidAmountMinor = paid,
                remainingAmountMinor = remaining,
                penaltyRateBps = liability.penaltyRateBps.coerceAtLeast(0L),
                status = computedStatus,
                attachmentRef = liability.attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                notes = liability.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: liability.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.LIABILITIES, docId, LocalJsonCodec.encodeLiability(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Liability",
                    entityId = docId,
                    summary = if (isNew) {
                        "تسجيل التزام: ${clean.title} للدائن ${clean.creditorName} بقيمة ${MoneyMath.formatMoney(clean.originalAmountMinor, clean.currency)}"
                    } else {
                        "تعديل التزام: ${clean.title}"
                    }
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Atomically updates local encrypted Liability, source Account, Transaction, and AuditLog
     * inside a single Room transaction and queues all 4 operations for cloud sync.
     */
    suspend fun recordLiabilityPayment(
        liability: LiabilityRecord,
        account: FinancialAccount,
        paymentMinor: Long,
        paymentMethod: String,
        notes: String?
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(paymentMinor > 0L) { "مبلغ السداد يجب أن يكون أكبر من الصفر" }
            require(paymentMinor <= liability.remainingAmountMinor) { "مبلغ السداد يتجاوز الرصيد المتبقي" }
            val txId = newId()
            val txNumber = "TX-${System.currentTimeMillis() % 1_000_000}-${UUID.randomUUID().toString().take(4).uppercase()}"
            val now = nowTimestamp()

            roomDb.withTransaction {
                val liveLiab = financialDao.getRecord(uid, CollectionNames.LIABILITIES, liability.id)
                    ?.let { LocalJsonCodec.decodeLiability(CryptoBox.decrypt(it.encryptedPayload)) }
                    ?: liability
                val liveAcc = financialDao.getRecord(uid, CollectionNames.ACCOUNTS, account.id)
                    ?.let { LocalJsonCodec.decodeAccount(CryptoBox.decrypt(it.encryptedPayload)) }
                    ?: account

                val newPaid = liveLiab.paidAmountMinor + paymentMinor
                val newRemaining = (liveLiab.originalAmountMinor - newPaid).coerceAtLeast(0L)
                val newStatus = if (newRemaining == 0L) LiabilityStatus.SETTLED.name else LiabilityStatus.PARTIAL.name

                val updatedLiab = liveLiab.copy(
                    paidAmountMinor = newPaid,
                    remainingAmountMinor = newRemaining,
                    status = newStatus,
                    updatedAt = now
                )
                val updatedAcc = liveAcc.copy(
                    currentBalanceMinor = liveAcc.currentBalanceMinor - paymentMinor,
                    updatedAt = now
                )
                val tx = TransactionRecord(
                    id = txId,
                    userId = uid,
                    txNumber = txNumber,
                    txDateMillis = System.currentTimeMillis(),
                    scope = liveLiab.scope,
                    txType = TransactionType.LOAN_REPAYMENT.name,
                    category = "سداد التزامات وديون",
                    accountId = liveAcc.id,
                    accountName = liveAcc.name,
                    liabilityId = liveLiab.id,
                    amountMinor = paymentMinor,
                    currency = liveAcc.currency,
                    exchangeRateScaled = MoneyMath.QTY_SCALE,
                    egpEquivalentMinor = paymentMinor,
                    paymentMethod = paymentMethod,
                    description = "سداد التزام: ${liveLiab.title} (${liveLiab.creditorName})",
                    status = TransactionStatus.POSTED.name,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = now,
                    updatedAt = now
                )

                upsertOfflineInTx(uid, CollectionNames.LIABILITIES, updatedLiab.id, LocalJsonCodec.encodeLiability(updatedLiab))
                upsertOfflineInTx(uid, CollectionNames.ACCOUNTS, updatedAcc.id, LocalJsonCodec.encodeAccount(updatedAcc))
                upsertOfflineInTx(uid, CollectionNames.TRANSACTIONS, tx.id, LocalJsonCodec.encodeTransaction(tx))
                appendAuditInTx(
                    uid = uid,
                    action = AuditAction.UPDATE,
                    entityType = "Liability",
                    entityId = updatedLiab.id,
                    summary = "سداد ${MoneyMath.formatMoney(paymentMinor, liveAcc.currency)} من التزام ${liveLiab.title} عبر ${liveAcc.name}"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Contacts ---
    suspend fun saveContact(contact: ContactRecord): Result<String> {
        return try {
            val uid = requireUserId()
            require(contact.name.isNotBlank()) { "الاسم مطلوب" }
            val isNew = contact.id.isBlank()
            val docId = if (isNew) newId() else contact.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.CONTACTS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeContact(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val remaining = contact.openingBalanceMinor + contact.totalInvoicedMinor - contact.totalPaidMinor
            val clean = contact.copy(
                id = docId,
                userId = uid,
                name = contact.name.trim().take(150),
                phone = contact.phone?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                email = contact.email?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                address = contact.address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                attachmentRef = contact.attachmentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                notes = contact.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                remainingBalanceMinor = remaining,
                createdAt = existing?.createdAt ?: contact.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.CONTACTS, docId, LocalJsonCodec.encodeContact(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Contact",
                    entityId = docId,
                    summary = if (isNew) "إضافة جهة تعامل: ${clean.name}" else "تعديل جهة تعامل: ${clean.name}"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Projects ---
    suspend fun saveProject(project: ProjectRecord): Result<String> {
        return try {
            val uid = requireUserId()
            require(project.name.isNotBlank()) { "اسم المشروع مطلوب" }
            val isNew = project.id.isBlank()
            val docId = if (isNew) newId() else project.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.PROJECTS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeProject(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val clean = project.copy(
                id = docId,
                userId = uid,
                name = project.name.trim().take(160),
                clientName = project.clientName.trim().ifEmpty { "غير محدد" }.take(150),
                contractValueMinor = project.contractValueMinor.coerceAtLeast(0L),
                directCostBudgetMinor = project.directCostBudgetMinor.coerceAtLeast(0L),
                indirectCostBudgetMinor = project.indirectCostBudgetMinor.coerceAtLeast(0L),
                clientContactId = project.clientContactId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                contractReference = project.contractReference?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                documentRef = project.documentRef?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                notes = project.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: project.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.PROJECTS, docId, LocalJsonCodec.encodeProject(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Project",
                    entityId = docId,
                    summary = if (isNew) "إضافة مشروع: ${clean.name}" else "تعديل مشروع: ${clean.name}"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Transactions (duplicate guard + atomic local account/contact updates) ---
    suspend fun recordTransaction(
        tx: TransactionRecord,
        existingTransactions: List<TransactionRecord>
    ): Result<String> {
        return try {
            val uid = requireUserId()
            require(tx.amountMinor > 0L) { "المبلغ يجب أن يكون أكبر من الصفر" }
            require(tx.accountId.isNotBlank()) { "يرجى اختيار الحساب أو الخزينة" }
            val type = TransactionType.safeValueOf(tx.txType)
            val isTransfer = type == TransactionType.INTERNAL_TRANSFER ||
                type == TransactionType.OWNER_CONTRIBUTION ||
                type == TransactionType.OWNER_WITHDRAWAL
            if (isTransfer) {
                require(!tx.targetAccountId.isNullOrBlank() && tx.targetAccountId != tx.accountId) {
                    "يرجى اختيار حساب مستلم مختلف للتحويل"
                }
            }

            val isNew = tx.id.isBlank()
            val docId = if (isNew) newId() else tx.id
            val finalNumber = tx.txNumber.ifBlank {
                "TX-${System.currentTimeMillis() % 1_000_000}-${UUID.randomUUID().toString().take(4).uppercase()}"
            }
            val egpEq = MoneyMath.convertToEgpMinor(tx.amountMinor, tx.exchangeRateScaled)
            val now = nowTimestamp()

            val localRows = financialDao.getAllInCollection(uid, CollectionNames.TRANSACTIONS).mapNotNull {
                runCatching { LocalJsonCodec.decodeTransaction(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull()
            }
            val allExisting = (existingTransactions + localRows).distinctBy { it.id }

            val duplicate = allExisting.any { old ->
                old.id != docId &&
                    old.status != TransactionStatus.VOIDED.name &&
                    ((tx.txNumber.isNotBlank() && old.txNumber == tx.txNumber) ||
                        (old.accountId == tx.accountId &&
                            old.txType == tx.txType &&
                            old.amountMinor == tx.amountMinor &&
                            old.description.trim() == tx.description.trim() &&
                            kotlin.math.abs(old.txDateMillis - tx.txDateMillis) < 60_000L))
            }
            if (duplicate) {
                return Result.failure(
                    IllegalStateException("تم رصد معاملة مكررة بنفس الرقم أو البيانات والتوقيت. تم منع التكرار لحماية دقة الحسابات.")
                )
            }

            val prepared = tx.copy(
                id = docId,
                userId = uid,
                txNumber = finalNumber,
                egpEquivalentMinor = egpEq,
                category = tx.category.trim().take(100),
                description = tx.description.trim().take(300),
                notes = tx.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                projectId = tx.projectId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
                projectName = tx.projectName?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                updatedAt = now
            )

            roomDb.withTransaction {
                if (isNew) {
                    val txToStore = prepared.copy(createdAt = prepared.createdAt ?: now)
                    if (txToStore.status != TransactionStatus.VOIDED.name && txToStore.status != TransactionStatus.PENDING.name) {
                        val sourceAcc = financialDao.getRecord(uid, CollectionNames.ACCOUNTS, txToStore.accountId)
                            ?.let { LocalJsonCodec.decodeAccount(CryptoBox.decrypt(it.encryptedPayload)) }
                        if (sourceAcc != null) {
                            val sourceDelta = when (type) {
                                TransactionType.INCOME,
                                TransactionType.COLLECTION,
                                TransactionType.CUSTOMER_PAYMENT,
                                TransactionType.CASH_DEPOSIT,
                                TransactionType.LOAN_RECEIVED,
                                TransactionType.REFUND -> txToStore.amountMinor

                                TransactionType.EXPENSE,
                                TransactionType.SUPPLIER_PAYMENT,
                                TransactionType.CASH_WITHDRAWAL,
                                TransactionType.INTERNAL_TRANSFER,
                                TransactionType.OWNER_CONTRIBUTION,
                                TransactionType.OWNER_WITHDRAWAL,
                                TransactionType.LOAN_REPAYMENT -> -txToStore.amountMinor

                                TransactionType.ADJUSTMENT -> txToStore.amountMinor
                            }
                            upsertOfflineInTx(
                                uid,
                                CollectionNames.ACCOUNTS,
                                sourceAcc.id,
                                LocalJsonCodec.encodeAccount(
                                    sourceAcc.copy(
                                        currentBalanceMinor = sourceAcc.currentBalanceMinor + sourceDelta,
                                        updatedAt = now
                                    )
                                )
                            )
                        }

                        if (isTransfer && !txToStore.targetAccountId.isNullOrBlank()) {
                            val targetAcc = financialDao.getRecord(uid, CollectionNames.ACCOUNTS, txToStore.targetAccountId)
                                ?.let { LocalJsonCodec.decodeAccount(CryptoBox.decrypt(it.encryptedPayload)) }
                            if (targetAcc != null) {
                                upsertOfflineInTx(
                                    uid,
                                    CollectionNames.ACCOUNTS,
                                    targetAcc.id,
                                    LocalJsonCodec.encodeAccount(
                                        targetAcc.copy(
                                            currentBalanceMinor = targetAcc.currentBalanceMinor + txToStore.amountMinor,
                                            updatedAt = now
                                        )
                                    )
                                )
                            }
                        }

                        if (!txToStore.contactId.isNullOrBlank()) {
                            val contact = financialDao.getRecord(uid, CollectionNames.CONTACTS, txToStore.contactId)
                                ?.let { LocalJsonCodec.decodeContact(CryptoBox.decrypt(it.encryptedPayload)) }
                            if (contact != null) {
                                var invoiced = contact.totalInvoicedMinor
                                var paid = contact.totalPaidMinor
                                when (type) {
                                    TransactionType.CUSTOMER_PAYMENT, TransactionType.COLLECTION -> paid += txToStore.egpEquivalentMinor
                                    TransactionType.SUPPLIER_PAYMENT -> paid += txToStore.egpEquivalentMinor
                                    TransactionType.INCOME -> invoiced += txToStore.egpEquivalentMinor
                                    TransactionType.EXPENSE -> invoiced -= txToStore.egpEquivalentMinor
                                    else -> {}
                                }
                                upsertOfflineInTx(
                                    uid,
                                    CollectionNames.CONTACTS,
                                    contact.id,
                                    LocalJsonCodec.encodeContact(
                                        contact.copy(
                                            totalInvoicedMinor = invoiced,
                                            totalPaidMinor = paid,
                                            remainingBalanceMinor = contact.openingBalanceMinor + invoiced - paid,
                                            updatedAt = now
                                        )
                                    )
                                )
                            }
                        }
                    }
                    upsertOfflineInTx(uid, CollectionNames.TRANSACTIONS, docId, LocalJsonCodec.encodeTransaction(txToStore))
                } else {
                    val existingTx = financialDao.getRecord(uid, CollectionNames.TRANSACTIONS, docId)
                        ?.let { runCatching { LocalJsonCodec.decodeTransaction(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
                    val updatedTx = (existingTx ?: prepared).copy(
                        txDateMillis = prepared.txDateMillis,
                        category = prepared.category,
                        paymentMethod = prepared.paymentMethod,
                        description = prepared.description,
                        status = prepared.status,
                        notes = prepared.notes,
                        projectId = prepared.projectId,
                        projectName = prepared.projectName,
                        updatedAt = now
                    )
                    upsertOfflineInTx(uid, CollectionNames.TRANSACTIONS, docId, LocalJsonCodec.encodeTransaction(updatedTx))
                }

                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Transaction",
                    entityId = docId,
                    summary = "${type.arabicLabel}: ${prepared.description} (${MoneyMath.formatMoney(prepared.amountMinor, prepared.currency)})"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionAndReverseBalance(tx: TransactionRecord): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(tx.id.isNotBlank())
            val type = TransactionType.safeValueOf(tx.txType)
            val isTransfer = type == TransactionType.INTERNAL_TRANSFER ||
                type == TransactionType.OWNER_CONTRIBUTION ||
                type == TransactionType.OWNER_WITHDRAWAL
            val now = nowTimestamp()

            roomDb.withTransaction {
                if (tx.status != TransactionStatus.VOIDED.name && tx.status != TransactionStatus.PENDING.name) {
                    val sourceAcc = financialDao.getRecord(uid, CollectionNames.ACCOUNTS, tx.accountId)
                        ?.let { LocalJsonCodec.decodeAccount(CryptoBox.decrypt(it.encryptedPayload)) }
                    if (sourceAcc != null) {
                        val sourceReverse = when (type) {
                            TransactionType.INCOME,
                            TransactionType.COLLECTION,
                            TransactionType.CUSTOMER_PAYMENT,
                            TransactionType.CASH_DEPOSIT,
                            TransactionType.LOAN_RECEIVED,
                            TransactionType.REFUND -> -tx.amountMinor

                            TransactionType.EXPENSE,
                            TransactionType.SUPPLIER_PAYMENT,
                            TransactionType.CASH_WITHDRAWAL,
                            TransactionType.INTERNAL_TRANSFER,
                            TransactionType.OWNER_CONTRIBUTION,
                            TransactionType.OWNER_WITHDRAWAL,
                            TransactionType.LOAN_REPAYMENT -> tx.amountMinor

                            TransactionType.ADJUSTMENT -> -tx.amountMinor
                        }
                        upsertOfflineInTx(
                            uid,
                            CollectionNames.ACCOUNTS,
                            sourceAcc.id,
                            LocalJsonCodec.encodeAccount(
                                sourceAcc.copy(
                                    currentBalanceMinor = sourceAcc.currentBalanceMinor + sourceReverse,
                                    updatedAt = now
                                )
                            )
                        )
                        if (isTransfer && !tx.targetAccountId.isNullOrBlank()) {
                            val targetAcc = financialDao.getRecord(uid, CollectionNames.ACCOUNTS, tx.targetAccountId)
                                ?.let { LocalJsonCodec.decodeAccount(CryptoBox.decrypt(it.encryptedPayload)) }
                            if (targetAcc != null) {
                                upsertOfflineInTx(
                                    uid,
                                    CollectionNames.ACCOUNTS,
                                    targetAcc.id,
                                    LocalJsonCodec.encodeAccount(
                                        targetAcc.copy(
                                            currentBalanceMinor = targetAcc.currentBalanceMinor - tx.amountMinor,
                                            updatedAt = now
                                        )
                                    )
                                )
                            }
                        }
                    }

                    if (!tx.contactId.isNullOrBlank()) {
                        val contact = financialDao.getRecord(uid, CollectionNames.CONTACTS, tx.contactId)
                            ?.let { LocalJsonCodec.decodeContact(CryptoBox.decrypt(it.encryptedPayload)) }
                        if (contact != null) {
                            var invoiced = contact.totalInvoicedMinor
                            var paid = contact.totalPaidMinor
                            when (type) {
                                TransactionType.CUSTOMER_PAYMENT, TransactionType.COLLECTION -> paid -= tx.egpEquivalentMinor
                                TransactionType.SUPPLIER_PAYMENT -> paid -= tx.egpEquivalentMinor
                                TransactionType.INCOME -> invoiced -= tx.egpEquivalentMinor
                                TransactionType.EXPENSE -> invoiced += tx.egpEquivalentMinor
                                else -> {}
                            }
                            upsertOfflineInTx(
                                uid,
                                CollectionNames.CONTACTS,
                                contact.id,
                                LocalJsonCodec.encodeContact(
                                    contact.copy(
                                        totalInvoicedMinor = invoiced,
                                        totalPaidMinor = paid,
                                        remainingBalanceMinor = contact.openingBalanceMinor + invoiced - paid,
                                        updatedAt = now
                                    )
                                )
                            )
                        }
                    }

                    if (!tx.liabilityId.isNullOrBlank()) {
                        val liab = financialDao.getRecord(uid, CollectionNames.LIABILITIES, tx.liabilityId)
                            ?.let { LocalJsonCodec.decodeLiability(CryptoBox.decrypt(it.encryptedPayload)) }
                        if (liab != null) {
                            val newPaid = (liab.paidAmountMinor - tx.amountMinor).coerceAtLeast(0L)
                            val newRemaining = (liab.originalAmountMinor - newPaid).coerceAtLeast(0L)
                            val newStatus = when {
                                newRemaining == 0L && liab.originalAmountMinor > 0L -> LiabilityStatus.SETTLED.name
                                liab.dueDateMillis > 0L && liab.dueDateMillis < System.currentTimeMillis() && newRemaining > 0L ->
                                    LiabilityStatus.OVERDUE.name
                                newPaid > 0L -> LiabilityStatus.PARTIAL.name
                                else -> LiabilityStatus.ACTIVE.name
                            }
                            upsertOfflineInTx(
                                uid,
                                CollectionNames.LIABILITIES,
                                liab.id,
                                LocalJsonCodec.encodeLiability(
                                    liab.copy(
                                        paidAmountMinor = newPaid,
                                        remainingAmountMinor = newRemaining,
                                        status = newStatus,
                                        updatedAt = now
                                    )
                                )
                            )
                        }
                    }
                }

                deleteOfflineInTx(uid, CollectionNames.TRANSACTIONS, tx.id)
                appendAuditInTx(
                    uid = uid,
                    action = AuditAction.DELETE,
                    entityType = "Transaction",
                    entityId = tx.id,
                    summary = "حذف معاملة ${tx.txNumber}: ${tx.description} (${MoneyMath.formatMoney(tx.amountMinor, tx.currency)}) وعكس أثرها على الرصيد"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- COST CONTROL PRO ---
    suspend fun saveInventoryItem(item: InventoryItem): Result<String> {
        return try {
            val uid = requireUserId()
            require(item.name.isNotBlank()) { "اسم الصنف مطلوب" }
            val isNew = item.id.isBlank()
            val docId = if (isNew) newId() else item.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.INVENTORY_ITEMS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeInventoryItem(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val clean = item.copy(
                id = docId,
                userId = uid,
                name = item.name.trim().take(150),
                currentQtyScaled = item.currentQtyScaled.coerceAtLeast(0L),
                minStockQtyScaled = item.minStockQtyScaled.coerceAtLeast(0L),
                weightedAvgCostMilliMinor = item.weightedAvgCostMilliMinor.coerceAtLeast(0L),
                lastPurchaseCostMilliMinor = item.lastPurchaseCostMilliMinor.coerceAtLeast(0L),
                notes = item.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: item.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.INVENTORY_ITEMS, docId, LocalJsonCodec.encodeInventoryItem(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "InventoryItem",
                    entityId = docId,
                    summary = if (isNew) "إضافة صنف مخزون: ${clean.name}" else "تعديل صنف مخزون: ${clean.name}"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordStockMovement(
        item: InventoryItem,
        movement: StockMovement
    ): Result<String> {
        return try {
            val uid = requireUserId()
            require(movement.quantityInputScaled > 0L) { "الكمية يجب أن تكون أكبر من الصفر" }
            val inputUnit = MeasurementUnit.safeValueOf(movement.inputUnit)
            val baseUnit = MeasurementUnit.safeValueOf(item.baseUnit)
            val convertedBaseQty = UnitConverter.convertScaled(movement.quantityInputScaled, inputUnit, baseUnit)
            val totalCostMinor = MoneyMath.computeLineCostMinor(convertedBaseQty, movement.unitCostMilliMinor)
            val movType = StockMovementType.safeValueOf(movement.movementType)
            val movId = newId()
            val now = nowTimestamp()

            val prepared = movement.copy(
                id = movId,
                userId = uid,
                itemId = item.id,
                itemName = item.name,
                quantityBaseScaled = convertedBaseQty,
                totalCostMinor = totalCostMinor,
                createdAt = now,
                updatedAt = now
            )

            roomDb.withTransaction {
                val liveItem = financialDao.getRecord(uid, CollectionNames.INVENTORY_ITEMS, item.id)
                    ?.let { LocalJsonCodec.decodeInventoryItem(CryptoBox.decrypt(it.encryptedPayload)) }
                    ?: item

                val (newQty, newAvg, newLast) = when (movType) {
                    StockMovementType.PURCHASE -> {
                        val wac = MoneyMath.computeWeightedAverageCostMilliMinor(
                            existingQtyScaled = liveItem.currentQtyScaled,
                            existingAvgMilliMinor = liveItem.weightedAvgCostMilliMinor,
                            addedQtyScaled = convertedBaseQty,
                            addedUnitCostMilliMinor = movement.unitCostMilliMinor
                        )
                        Triple(liveItem.currentQtyScaled + convertedBaseQty, wac, movement.unitCostMilliMinor)
                    }
                    StockMovementType.RETURN -> Triple(
                        liveItem.currentQtyScaled + convertedBaseQty,
                        liveItem.weightedAvgCostMilliMinor,
                        liveItem.lastPurchaseCostMilliMinor
                    )
                    StockMovementType.ISSUE_TO_PRODUCTION,
                    StockMovementType.WASTE -> Triple(
                        (liveItem.currentQtyScaled - convertedBaseQty).coerceAtLeast(0L),
                        liveItem.weightedAvgCostMilliMinor,
                        liveItem.lastPurchaseCostMilliMinor
                    )
                    StockMovementType.ADJUSTMENT -> Triple(
                        convertedBaseQty,
                        liveItem.weightedAvgCostMilliMinor,
                        liveItem.lastPurchaseCostMilliMinor
                    )
                }

                val updatedItem = liveItem.copy(
                    currentQtyScaled = newQty,
                    weightedAvgCostMilliMinor = newAvg,
                    lastPurchaseCostMilliMinor = newLast,
                    updatedAt = now
                )
                upsertOfflineInTx(uid, CollectionNames.INVENTORY_ITEMS, updatedItem.id, LocalJsonCodec.encodeInventoryItem(updatedItem))
                upsertOfflineInTx(uid, CollectionNames.STOCK_MOVEMENTS, movId, LocalJsonCodec.encodeStockMovement(prepared))
                appendAuditInTx(
                    uid = uid,
                    action = AuditAction.CREATE,
                    entityType = "StockMovement",
                    entityId = movId,
                    summary = "${movType.arabicLabel}: ${item.name} (${MoneyMath.formatQty(convertedBaseQty)} ${baseUnit.arabicLabel})"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(movId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveRecipe(recipe: RecipeRecord): Result<String> {
        return try {
            val uid = requireUserId()
            require(recipe.name.isNotBlank()) { "اسم الوصفة مطلوب" }
            val isNew = recipe.id.isBlank()
            val docId = if (isNew) newId() else recipe.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.RECIPES, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeRecipe(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val rev = if (isNew) recipe.revisionNumber.coerceAtLeast(1L) else (recipe.revisionNumber + 1L)
            val clean = recipe.copy(
                id = docId,
                userId = uid,
                name = recipe.name.trim().take(150),
                category = recipe.category.trim().ifEmpty { "وجبات" }.take(100),
                revisionNumber = rev,
                servingsCount = recipe.servingsCount.coerceAtLeast(1L),
                prepLossPercentBps = recipe.prepLossPercentBps.coerceIn(0L, 9900L),
                finalUsableQtyScaled = recipe.finalUsableQtyScaled.coerceAtLeast(1L),
                packagingCostMinor = recipe.packagingCostMinor.coerceAtLeast(0L),
                laborCostMinor = recipe.laborCostMinor.coerceAtLeast(0L),
                energyCostMinor = recipe.energyCostMinor.coerceAtLeast(0L),
                transportCostMinor = recipe.transportCostMinor.coerceAtLeast(0L),
                overheadCostMinor = recipe.overheadCostMinor.coerceAtLeast(0L),
                sellingPricePerServingMinor = recipe.sellingPricePerServingMinor.coerceAtLeast(0L),
                ingredients = recipe.ingredients.take(50),
                revisionNotes = recipe.revisionNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                createdAt = existing?.createdAt ?: recipe.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.RECIPES, docId, LocalJsonCodec.encodeRecipe(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "Recipe",
                    entityId = docId,
                    summary = if (isNew) {
                        "إضافة وصفة: ${clean.name} (إصدار ${clean.revisionNumber})"
                    } else {
                        "تحديث وصفة: ${clean.name} إلى الإصدار $rev"
                    }
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveProductionRun(run: ProductionRun): Result<String> {
        return try {
            val uid = requireUserId()
            require(run.recipeName.isNotBlank()) { "اختر الوصفة" }
            val docId = if (run.id.isBlank()) newId() else run.id
            val now = nowTimestamp()
            val clean = run.copy(
                id = docId,
                userId = uid,
                createdAt = run.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.PRODUCTION_RUNS, docId, LocalJsonCodec.encodeProductionRun(clean))
                appendAuditInTx(uid, AuditAction.CREATE, "ProductionRun", docId, "تسجيل تشغيل إنتاج: ${clean.recipeName}")
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveCateringCosting(costing: CateringCosting): Result<String> {
        return try {
            val uid = requireUserId()
            require(costing.contractTitle.isNotBlank()) { "عنوان عقد الإعاشة مطلوب" }
            val isNew = costing.id.isBlank()
            val docId = if (isNew) newId() else costing.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.CATERING_COSTINGS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeCateringCosting(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val clean = costing.copy(
                id = docId,
                userId = uid,
                contractTitle = costing.contractTitle.trim().take(160),
                beneficiariesCount = costing.beneficiariesCount.coerceAtLeast(0L),
                mealsPerDay = costing.mealsPerDay.coerceAtLeast(0L),
                operatingDays = costing.operatingDays.coerceAtLeast(0L),
                sellingPricePerMealMinor = costing.sellingPricePerMealMinor.coerceAtLeast(0L),
                foodCostPerMealMinor = costing.foodCostPerMealMinor.coerceAtLeast(0L),
                packagingCostPerMealMinor = costing.packagingCostPerMealMinor.coerceAtLeast(0L),
                laborCostTotalMinor = costing.laborCostTotalMinor.coerceAtLeast(0L),
                transportCostTotalMinor = costing.transportCostTotalMinor.coerceAtLeast(0L),
                fuelCostTotalMinor = costing.fuelCostTotalMinor.coerceAtLeast(0L),
                utilitiesCostTotalMinor = costing.utilitiesCostTotalMinor.coerceAtLeast(0L),
                managementOverheadMinor = costing.managementOverheadMinor.coerceAtLeast(0L),
                otherDirectCostMinor = costing.otherDirectCostMinor.coerceAtLeast(0L),
                collectionLagDays = costing.collectionLagDays.coerceAtLeast(0L),
                notes = costing.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: costing.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.CATERING_COSTINGS, docId, LocalJsonCodec.encodeCateringCosting(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "CateringCosting",
                    entityId = docId,
                    summary = "حفظ دراسة تكلفة إعاشة: ${clean.contractTitle}"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveExportCosting(exportCosting: ExportCosting): Result<String> {
        return try {
            val uid = requireUserId()
            require(exportCosting.shipmentName.isNotBlank() && exportCosting.cropName.isNotBlank()) { "اسم الشحنة والمحصول مطلوبان" }
            val isNew = exportCosting.id.isBlank()
            val docId = if (isNew) newId() else exportCosting.id
            val now = nowTimestamp()
            val existing = if (!isNew) {
                financialDao.getRecord(uid, CollectionNames.EXPORT_COSTINGS, docId)
                    ?.let { runCatching { LocalJsonCodec.decodeExportCosting(CryptoBox.decrypt(it.encryptedPayload)) }.getOrNull() }
            } else null

            val clean = exportCosting.copy(
                id = docId,
                userId = uid,
                shipmentName = exportCosting.shipmentName.trim().take(160),
                cropName = exportCosting.cropName.trim().take(120),
                grossPurchasedKgScaled = exportCosting.grossPurchasedKgScaled.coerceAtLeast(0L),
                rejectedKgScaled = exportCosting.rejectedKgScaled.coerceAtLeast(0L),
                purchaseCostMinor = exportCosting.purchaseCostMinor.coerceAtLeast(0L),
                harvestingCostMinor = exportCosting.harvestingCostMinor.coerceAtLeast(0L),
                sortingGradingCostMinor = exportCosting.sortingGradingCostMinor.coerceAtLeast(0L),
                washingTreatmentLabCostMinor = exportCosting.washingTreatmentLabCostMinor.coerceAtLeast(0L),
                packagingCostMinor = exportCosting.packagingCostMinor.coerceAtLeast(0L),
                storageRefrigCostMinor = exportCosting.storageRefrigCostMinor.coerceAtLeast(0L),
                internalTransportCostMinor = exportCosting.internalTransportCostMinor.coerceAtLeast(0L),
                customsClearanceCostMinor = exportCosting.customsClearanceCostMinor.coerceAtLeast(0L),
                shippingCostMinor = exportCosting.shippingCostMinor.coerceAtLeast(0L),
                insuranceCostMinor = exportCosting.insuranceCostMinor.coerceAtLeast(0L),
                bankFeesCostMinor = exportCosting.bankFeesCostMinor.coerceAtLeast(0L),
                exportDocsOtherCostMinor = exportCosting.exportDocsOtherCostMinor.coerceAtLeast(0L),
                exchangeRateToEgpScaled = exportCosting.exchangeRateToEgpScaled.coerceAtLeast(1L),
                sellingPricePerTonForeignMinor = exportCosting.sellingPricePerTonForeignMinor.coerceAtLeast(0L),
                notes = exportCosting.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                createdAt = existing?.createdAt ?: exportCosting.createdAt ?: now,
                updatedAt = now
            )

            roomDb.withTransaction {
                upsertOfflineInTx(uid, CollectionNames.EXPORT_COSTINGS, docId, LocalJsonCodec.encodeExportCosting(clean))
                appendAuditInTx(
                    uid = uid,
                    action = if (isNew) AuditAction.CREATE else AuditAction.UPDATE,
                    entityType = "ExportCosting",
                    entityId = docId,
                    summary = "حفظ دراسة تصدير زراعي (${clean.incoterm}): ${clean.shipmentName}"
                )
            }
            triggerBackgroundSync(uid)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackupPayload(
        accounts: List<FinancialAccount>,
        assets: List<AssetRecord>,
        liabilities: List<LiabilityRecord>,
        contacts: List<ContactRecord>,
        projects: List<ProjectRecord>,
        transactions: List<TransactionRecord>,
        inventoryItems: List<InventoryItem>,
        recipes: List<RecipeRecord>,
        cateringCostings: List<CateringCosting>,
        exportCostings: List<ExportCosting>
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            var count = 0
            val now = nowTimestamp()

            fun resolveId(rawId: String): String =
                rawId.takeIf { it.isNotBlank() && it.matches(VALID_ID_REGEX) } ?: newId()

            roomDb.withTransaction {
                accounts.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.ACCOUNTS, id, LocalJsonCodec.encodeAccount(clean))
                    count++
                }
                assets.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.ASSETS, id, LocalJsonCodec.encodeAsset(clean))
                    count++
                }
                liabilities.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.LIABILITIES, id, LocalJsonCodec.encodeLiability(clean))
                    count++
                }
                contacts.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.CONTACTS, id, LocalJsonCodec.encodeContact(clean))
                    count++
                }
                projects.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.PROJECTS, id, LocalJsonCodec.encodeProject(clean))
                    count++
                }
                transactions.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.TRANSACTIONS, id, LocalJsonCodec.encodeTransaction(clean))
                    count++
                }
                inventoryItems.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.INVENTORY_ITEMS, id, LocalJsonCodec.encodeInventoryItem(clean))
                    count++
                }
                recipes.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.RECIPES, id, LocalJsonCodec.encodeRecipe(clean))
                    count++
                }
                cateringCostings.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.CATERING_COSTINGS, id, LocalJsonCodec.encodeCateringCosting(clean))
                    count++
                }
                exportCostings.forEach { item ->
                    val id = resolveId(item.id)
                    val clean = item.copy(id = id, userId = uid, createdAt = item.createdAt ?: now, updatedAt = now)
                    upsertOfflineInTx(uid, CollectionNames.EXPORT_COSTINGS, id, LocalJsonCodec.encodeExportCosting(clean))
                    count++
                }
                appendAuditInTx(uid, AuditAction.RESTORE, "SystemBackup", "backup", "استعادة نسخة احتياطية كاملة ($count سجل)")
            }
            triggerBackgroundSync(uid)
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "FinancialRepo"
        private const val SETTINGS_DOC_ID = "preferences"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
