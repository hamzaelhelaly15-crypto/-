package com.example.data.sync

import com.example.data.local.CollectionNames
import com.example.data.local.FinancialDao
import com.example.data.local.LocalJsonCodec
import com.example.data.local.LocalRecordEntity
import com.example.data.local.LocalSyncStatus
import com.example.data.local.OutboxOpType
import com.example.data.local.OutboxStatus
import com.example.data.local.SyncOutboxDao
import com.example.data.local.SyncOutboxEntity
import com.example.data.model.AuditAction
import com.example.data.model.AuditLog
import com.example.data.security.CryptoBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

enum class SyncVisualState(val arabicLabel: String) {
    LOCAL_ONLY("محفوظ محلياً"),
    OFFLINE("غير متصل"),
    PENDING("في انتظار المزامنة"),
    SYNCING("جاري المزامنة..."),
    SYNCED("متصل • تمت المزامنة"),
    FAILED("فشلت المزامنة")
}

@androidx.compose.runtime.Immutable
data class SyncStatusSummary(
    val isOnline: Boolean = false,
    val isCloudLinked: Boolean = true,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val lastError: String? = null
) {
    val visualState: SyncVisualState
        get() = when {
            isSyncing -> SyncVisualState.SYNCING
            !isCloudLinked -> SyncVisualState.LOCAL_ONLY
            !isOnline -> SyncVisualState.OFFLINE
            failedCount > 0 -> SyncVisualState.FAILED
            pendingCount > 0 -> SyncVisualState.PENDING
            else -> SyncVisualState.SYNCED
        }
}

class SyncEngine(
    private val financialDao: FinancialDao,
    private val outboxDao: SyncOutboxDao,
    private val transport: CloudTransport,
    private val networkProvider: NetworkStatusProvider
) {
    private val syncMutex = Mutex()
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncedAtMillis = MutableStateFlow<Long?>(null)
    private val _lastSyncError = MutableStateFlow<String?>(null)

    fun observeStatus(uid: String): Flow<SyncStatusSummary> = combine(
        networkProvider.isOnline,
        outboxDao.observePendingCount(uid),
        outboxDao.observeFailedCount(uid),
        _isSyncing,
        combine(_lastSyncedAtMillis, _lastSyncError, outboxDao.observeLatestError(uid)) { lastAt, err, dbErr ->
            Triple(lastAt, err ?: dbErr, Unit)
        }
    ) { online, pending, failed, syncing, meta ->
        val cloudLinked = runCatching { transport.isAuthenticatedAndVerifiedFor(uid) }.getOrDefault(false)
        SyncStatusSummary(
            isOnline = online,
            isCloudLinked = cloudLinked,
            pendingCount = pending,
            failedCount = failed,
            isSyncing = syncing,
            lastSyncedAtMillis = meta.first,
            lastError = if (cloudLinked) meta.second else null
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Flushes all local outbox operations FIFO to cloud transport, then pulls remote updates
     * safely without overwriting unsynced local changes or deleting failed items.
     */
    suspend fun syncNow(uid: String, ownerEmail: String = "owner"): Result<Int> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
        if (!networkProvider.isOnline.value) {
            return@withLock Result.failure(IllegalStateException("لا يوجد اتصال بالإنترنت حالياً. البيانات محفوظة ومشفرة محلياً."))
        }
        if (!transport.isAuthenticatedAndVerifiedFor(uid)) {
            return@withLock Result.failure(IllegalStateException("يتطلب التزامن اتصالاً موثقاً بحساب المالك."))
        }

        _isSyncing.value = true
        _lastSyncError.value = null
        var syncedOps = 0
        var lastFailure: Throwable? = null

        try {
            // Step 1: Push pending & failed outbox items FIFO
            val queue = outboxDao.getPendingOrFailed(uid)
            for (item in queue) {
                val now = System.currentTimeMillis()
                outboxDao.updateStatus(item.id, OutboxStatus.IN_PROGRESS, item.retryCount, null, now)
                try {
                    when (item.opType) {
                        OutboxOpType.UPSERT -> {
                            val encrypted = item.encryptedPayload
                            if (!encrypted.isNullOrBlank()) {
                                val plainJson = CryptoBox.decrypt(encrypted)
                                transport.upsertDocument(uid, item.collectionName, item.docId, plainJson)
                            }
                            financialDao.updateSyncStatus(uid, item.collectionName, item.docId, LocalSyncStatus.SYNCED)
                        }

                        OutboxOpType.DELETE -> {
                            transport.deleteDocument(uid, item.collectionName, item.docId)
                            financialDao.hardDelete(uid, item.collectionName, item.docId)
                        }
                    }
                    // Delete outbox row ONLY AFTER remote call succeeds
                    outboxDao.deleteById(item.id)
                    syncedOps++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastFailure = e
                    val msg = e.localizedMessage ?: "تعذر المزامنة مع السحابة"
                    outboxDao.updateStatus(
                        id = item.id,
                        status = OutboxStatus.FAILED,
                        retryCount = item.retryCount + 1,
                        lastError = msg,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    financialDao.updateSyncStatus(uid, item.collectionName, item.docId, LocalSyncStatus.FAILED)
                }
            }

            // Step 2: Pull remote collections without losing unsynced local records
            var pullFailure: Exception? = null
            for (col in CollectionNames.allUserCollections) {
                try {
                    val remoteDocs = transport.fetchCollection(uid, col)
                    val toInsert = mutableListOf<LocalRecordEntity>()
                    for (remote in remoteDocs) {
                        val activeOutbox = outboxDao.countActiveForDoc(uid, col, remote.docId)
                        if (activeOutbox > 0) {
                            // Never overwrite local pending/failed edits
                            continue
                        }
                        val existing = financialDao.getRecord(uid, col, remote.docId)
                        if (existing != null && existing.deleted) {
                            continue
                        }
                        if (existing != null && existing.updatedAtMillis > remote.updatedAtMillis + 2_000L &&
                            col != CollectionNames.AUDIT_LOGS && col != CollectionNames.SETTINGS
                        ) {
                            // Local record has a newer timestamp; keep local and record conflict audit log
                            recordConflictAudit(uid, col, remote.docId, ownerEmail)
                            continue
                        }
                        val encrypted = CryptoBox.encrypt(remote.jsonPayload)
                        toInsert += LocalRecordEntity(
                            userId = uid,
                            collectionName = col,
                            docId = remote.docId,
                            encryptedPayload = encrypted,
                            syncStatus = LocalSyncStatus.SYNCED,
                            deleted = false,
                            createdAtMillis = remote.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                            updatedAtMillis = remote.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    }
                    if (toInsert.isNotEmpty()) {
                        financialDao.upsertAll(toInsert)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    pullFailure = e
                }
            }

            val err = lastFailure ?: pullFailure
            if (err != null) {
                _lastSyncError.value = err.localizedMessage ?: "بعض السجلات بانتظار إعادة المزامنة"
                Result.failure(err)
            } else {
                _lastSyncedAtMillis.value = System.currentTimeMillis()
                Result.success(syncedOps)
            }
        } finally {
            _isSyncing.value = false
        }
        }
    }

    private suspend fun recordConflictAudit(uid: String, collection: String, docId: String, email: String) {
        val now = System.currentTimeMillis()
        val logId = "conflict_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val log = AuditLog(
            id = logId,
            userId = uid,
            action = AuditAction.UPDATE.name,
            entityType = "SyncConflict",
            entityId = docId,
            summary = "تعارض مزامنة في ($collection/$docId): تم الاحتفاظ بالنسخة الأحدث زمنياً دون فقدان أي بيانات.",
            performedByEmail = email
        )
        val encrypted = CryptoBox.encrypt(LocalJsonCodec.encodeAuditLog(log))
        financialDao.upsertRecord(
            LocalRecordEntity(
                userId = uid,
                collectionName = CollectionNames.AUDIT_LOGS,
                docId = logId,
                encryptedPayload = encrypted,
                syncStatus = LocalSyncStatus.PENDING_SYNC,
                deleted = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        outboxDao.enqueue(
            SyncOutboxEntity(
                clientOpId = UUID.randomUUID().toString(),
                userId = uid,
                collectionName = CollectionNames.AUDIT_LOGS,
                docId = logId,
                opType = OutboxOpType.UPSERT,
                encryptedPayload = encrypted,
                status = OutboxStatus.PENDING,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }
}
