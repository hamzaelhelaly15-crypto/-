package com.example.data.sync

import com.example.data.local.CollectionNames
import com.example.data.local.LocalJsonCodec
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
import com.example.data.model.RecipeRecord
import com.example.data.model.StockMovement
import com.example.data.model.TransactionRecord
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class RemoteDocumentRecord(
    val docId: String,
    val jsonPayload: String,
    val updatedAtMillis: Long,
    val createdAtMillis: Long
)

interface CloudTransport {
    fun isAuthenticatedAndVerifiedFor(uid: String): Boolean
    suspend fun upsertDocument(uid: String, collection: String, docId: String, jsonPayload: String)
    suspend fun deleteDocument(uid: String, collection: String, docId: String)
    suspend fun fetchCollection(uid: String, collection: String): List<RemoteDocumentRecord>
}

class FirestoreCloudTransport(
    private val firestore: FirebaseFirestore?,
    private val auth: FirebaseAuth?
) : CloudTransport {

    private fun isFirebaseReady(): Boolean = runCatching {
        FirebaseApp.getInstance()
        true
    }.getOrDefault(false)

    override fun isAuthenticatedAndVerifiedFor(uid: String): Boolean {
        if (!isFirebaseReady()) return false
        val firebaseAuth = auth ?: return false
        if (firestore == null) return false
        val user = runCatching { firebaseAuth.currentUser }.getOrNull() ?: return false
        return user.uid == uid && user.isEmailVerified
    }

    override suspend fun upsertDocument(uid: String, collection: String, docId: String, jsonPayload: String) {
        if (!isFirebaseReady()) return
        val db = firestore ?: return
        val docRef = db.collection("users").document(uid)
            .collection(collection).document(docId)
        val createMap = LocalJsonCodec.toCreateMap(collection, uid, jsonPayload)
        if (createMap.isEmpty()) return

        val snap = docRef.get().await()
        if (!snap.exists()) {
            docRef.set(createMap).await()
        } else if (collection != CollectionNames.AUDIT_LOGS) {
            val updateMap = createMap.toMutableMap().apply {
                remove("userId")
                remove("createdAt")
            }
            docRef.update(updateMap).await()
        }
    }

    override suspend fun deleteDocument(uid: String, collection: String, docId: String) {
        if (!isFirebaseReady()) return
        if (collection == CollectionNames.AUDIT_LOGS) return
        val db = firestore ?: return
        val docRef = db.collection("users").document(uid)
            .collection(collection).document(docId)
        docRef.delete().await()
    }

    override suspend fun fetchCollection(uid: String, collection: String): List<RemoteDocumentRecord> {
        if (!isFirebaseReady()) return emptyList()
        val db = firestore ?: return emptyList()
        val snap = db.collection("users").document(uid)
            .collection(collection)
            .get()
            .await()
        val b = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return snap.documents.mapNotNull { doc ->
            val createdMillis = (doc.getTimestamp("createdAt")?.seconds ?: 0L) * 1000L
            val updatedMillis = (doc.getTimestamp("updatedAt")?.seconds ?: doc.getTimestamp("createdAt")?.seconds ?: 0L) * 1000L
            val json: String? = when (collection) {
                CollectionNames.ACCOUNTS -> doc.toObject(FinancialAccount::class.java, b)?.let(LocalJsonCodec::encodeAccount)
                CollectionNames.ASSETS -> doc.toObject(AssetRecord::class.java, b)?.let(LocalJsonCodec::encodeAsset)
                CollectionNames.LIABILITIES -> doc.toObject(LiabilityRecord::class.java, b)?.let(LocalJsonCodec::encodeLiability)
                CollectionNames.CONTACTS -> doc.toObject(ContactRecord::class.java, b)?.let(LocalJsonCodec::encodeContact)
                CollectionNames.PROJECTS -> doc.toObject(ProjectRecord::class.java, b)?.let(LocalJsonCodec::encodeProject)
                CollectionNames.TRANSACTIONS -> doc.toObject(TransactionRecord::class.java, b)?.let(LocalJsonCodec::encodeTransaction)
                CollectionNames.INVENTORY_ITEMS -> doc.toObject(InventoryItem::class.java, b)?.let(LocalJsonCodec::encodeInventoryItem)
                CollectionNames.STOCK_MOVEMENTS -> doc.toObject(StockMovement::class.java, b)?.let(LocalJsonCodec::encodeStockMovement)
                CollectionNames.RECIPES -> doc.toObject(RecipeRecord::class.java, b)?.let(LocalJsonCodec::encodeRecipe)
                CollectionNames.PRODUCTION_RUNS -> doc.toObject(ProductionRun::class.java, b)?.let(LocalJsonCodec::encodeProductionRun)
                CollectionNames.CATERING_COSTINGS -> doc.toObject(CateringCosting::class.java, b)?.let(LocalJsonCodec::encodeCateringCosting)
                CollectionNames.EXPORT_COSTINGS -> doc.toObject(ExportCosting::class.java, b)?.let(LocalJsonCodec::encodeExportCosting)
                CollectionNames.AUDIT_LOGS -> doc.toObject(AuditLog::class.java, b)?.let(LocalJsonCodec::encodeAuditLog)
                CollectionNames.SETTINGS -> doc.toObject(UserSettings::class.java, b)?.let(LocalJsonCodec::encodeSettings)
                else -> null
            }
            if (json == null) null else RemoteDocumentRecord(
                docId = doc.id,
                jsonPayload = json,
                updatedAtMillis = updatedMillis,
                createdAtMillis = createdMillis
            )
        }
    }
}
