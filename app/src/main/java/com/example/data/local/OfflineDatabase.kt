package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

object LocalSyncStatus {
    const val PENDING_SYNC = "PENDING_SYNC"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
}

object OutboxOpType {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"
}

object OutboxStatus {
    const val PENDING = "PENDING"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val FAILED = "FAILED"
    const val SYNCED = "SYNCED"
}

@Entity(
    tableName = "encrypted_records",
    primaryKeys = ["userId", "collectionName", "docId"]
)
data class LocalRecordEntity(
    val userId: String,
    val collectionName: String,
    val docId: String,
    val encryptedPayload: String,
    val syncStatus: String,
    val deleted: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val clientOpId: String,
    val userId: String,
    val collectionName: String,
    val docId: String,
    val opType: String,
    val encryptedPayload: String?,
    val status: String,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface FinancialDao {
    @Query(
        "SELECT * FROM encrypted_records WHERE userId = :userId AND collectionName = :collectionName AND deleted = 0 ORDER BY updatedAtMillis DESC"
    )
    fun observeCollection(userId: String, collectionName: String): Flow<List<LocalRecordEntity>>

    @Query("SELECT * FROM encrypted_records WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId LIMIT 1")
    suspend fun getRecord(userId: String, collectionName: String, docId: String): LocalRecordEntity?

    @Query("SELECT * FROM encrypted_records WHERE userId = :userId AND collectionName = :collectionName AND deleted = 0")
    suspend fun getAllInCollection(userId: String, collectionName: String): List<LocalRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: LocalRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<LocalRecordEntity>)

    @Query("UPDATE encrypted_records SET syncStatus = :status WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId")
    suspend fun updateSyncStatus(userId: String, collectionName: String, docId: String, status: String)

    @Query("DELETE FROM encrypted_records WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId")
    suspend fun hardDelete(userId: String, collectionName: String, docId: String)
}

@Dao
interface SyncOutboxDao {
    @Query("SELECT * FROM sync_outbox WHERE userId = :userId AND status IN ('PENDING', 'FAILED') ORDER BY id ASC")
    suspend fun getPendingOrFailed(userId: String): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE userId = :userId AND status IN ('PENDING', 'IN_PROGRESS')")
    fun observePendingCount(userId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE userId = :userId AND status = 'FAILED'")
    fun observeFailedCount(userId: String): Flow<Int>

    @Query("SELECT lastError FROM sync_outbox WHERE userId = :userId AND status = 'FAILED' ORDER BY updatedAtMillis DESC LIMIT 1")
    fun observeLatestError(userId: String): Flow<String?>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId AND status IN ('PENDING', 'IN_PROGRESS', 'FAILED')")
    suspend fun countActiveForDoc(userId: String, collectionName: String, docId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncOutboxEntity): Long

    @Query("UPDATE sync_outbox SET status = :status, retryCount = :retryCount, lastError = :lastError, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, retryCount: Int, lastError: String?, updatedAtMillis: Long)

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sync_outbox WHERE userId = :userId AND collectionName = :collectionName AND docId = :docId AND status = 'PENDING'")
    suspend fun removeStalePendingForDoc(userId: String, collectionName: String, docId: String)
}

@Database(
    entities = [LocalRecordEntity::class, SyncOutboxEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun financialDao(): FinancialDao
    abstract fun syncOutboxDao(): SyncOutboxDao

    companion object {
        private const val DB_NAME = "nl_finance_offline.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
