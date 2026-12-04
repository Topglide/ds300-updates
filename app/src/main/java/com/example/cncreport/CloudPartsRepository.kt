package com.example.cncreport

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class BrigadeComment(
    val id: String = "",
    val monthKey: String = "",
    val parentId: String = "",
    val author: String = "",
    val linkNumber: Int = 0,
    val text: String = "",
    val resolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

class CloudPartsRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val partsCollection = db.collection("parts")
    private val shiftsCollection = db.collection("shift_entries")
    private val plansCollection = db.collection("month_plans")
    private val settingsCollection = db.collection("app_settings")
    private val commentsCollection = db.collection("brigade_comments")

    suspend fun ensureAnonymousSignIn(): Result<Unit> = runCatching {
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
        }
        Unit
    }

    suspend fun signInBrigadier(email: String, password: String): Result<Unit> = runCatching {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Unit
    }

    fun signOut() {
        auth.signOut()
    }

    fun observeAppTitle(defaultTitle: String = "DS 300"): Flow<String> = callbackFlow {
        val reg = settingsCollection.document("general")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(defaultTitle)
                    return@addSnapshotListener
                }
                val title = snap?.getString("appTitle")?.trim().orEmpty()
                trySend(title.ifEmpty { defaultTitle })
            }
        awaitClose { reg.remove() }
    }

    suspend fun setAppTitle(title: String): Result<Unit> = runCatching {
        val clean = title.trim().ifEmpty { "DS 300" }
        settingsCollection.document("general")
            .set(mapOf("appTitle" to clean))
            .await()
        Unit
    }

    fun observeAllParts(): Flow<List<PartEntity>> = callbackFlow {
        val reg = partsCollection
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val name = doc.getString("name")?.trim().orEmpty()
                    if (name.isEmpty()) return@mapNotNull null
                    PartEntity(
                        id = doc.id,
                        name = name,
                        pieceTimeMin = doc.getDouble("pieceTimeMin") ?: 0.0,
                        setupTimeMin = doc.getDouble("setupTimeMin") ?: 0.0
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addPart(name: String, pieceTimeMin: Double, setupTimeMin: Double): Result<Unit> = runCatching {
        val data = mapOf(
            "name" to name.trim(),
            "pieceTimeMin" to pieceTimeMin,
            "setupTimeMin" to setupTimeMin,
            "createdAt" to FieldValue.serverTimestamp()
        )
        partsCollection.add(data).await()
        Unit
    }

    suspend fun updatePart(part: PartEntity): Result<Unit> = runCatching {
        require(part.id.isNotBlank()) { "Не указан ID детали" }
        val data = mapOf(
            "name" to part.name.trim(),
            "pieceTimeMin" to part.pieceTimeMin,
            "setupTimeMin" to part.setupTimeMin
        )
        partsCollection.document(part.id).update(data).await()
        Unit
    }

    suspend fun deletePart(partId: String): Result<Unit> = runCatching {
        require(partId.isNotBlank()) { "Не указан ID детали" }
        partsCollection.document(partId).delete().await()
        Unit
    }

    fun observeMonthlyPlanHours(monthKey: String, defaultHours: Double = 675.0): Flow<Double> = callbackFlow {
        val reg = plansCollection.document(monthKey)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(defaultHours)
                    return@addSnapshotListener
                }
                val hours = snap?.getDouble("planHours") ?: defaultHours
                trySend(hours)
            }
        awaitClose { reg.remove() }
    }

    suspend fun setMonthlyPlanHours(monthKey: String, hours: Double): Result<Unit> = runCatching {
        plansCollection.document(monthKey)
            .set(mapOf("monthKey" to monthKey, "planHours" to hours))
            .await()
        Unit
    }

    fun observeShiftEntriesForMonth(monthKey: String): Flow<List<ShiftEntry>> = callbackFlow {
        val reg = shiftsCollection
            .whereEqualTo("monthKey", monthKey)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val withOrder = snap?.documents?.mapNotNull { doc ->
                    val rawItems = doc.get("items") as? List<*>
                    val parsedItems = rawItems?.mapNotNull { raw ->
                        val m = raw as? Map<*, *> ?: return@mapNotNull null
                        val pName = (m["partName"] as? String)?.trim().orEmpty()
                        if (pName.isEmpty()) return@mapNotNull null
                        ShiftItemRecord(
                            partName = pName,
                            pieceTimeMin = (m["pieceTimeMin"] as? Number)?.toDouble() ?: 0.0,
                            setupTimeMin = (m["setupTimeMin"] as? Number)?.toDouble() ?: 0.0,
                            pieceCount = (m["pieceCount"] as? Number)?.toDouble() ?: 0.0,
                            setupCount = (m["setupCount"] as? Number)?.toDouble() ?: 0.0
                        )
                    }.orEmpty()

                    val entry = ShiftEntry(
                        id = doc.id,
                        monthKey = doc.getString("monthKey") ?: monthKey,
                        dateLabel = doc.getString("dateLabel") ?: "",
                        linkNumber = (doc.getLong("linkNumber") ?: 1L).toInt(),
                        shiftHours = doc.getDouble("shiftHours") ?: 11.25,
                        itemsSummary = doc.getString("itemsSummary") ?: "",
                        items = parsedItems,
                        totalPieceMin = doc.getDouble("totalPieceMin") ?: 0.0,
                        totalSetupMin = doc.getDouble("totalSetupMin") ?: 0.0
                    )
                    val createdAt = doc.getLong("createdAt") ?: 0L
                    createdAt to entry
                }?.sortedBy { it.first }?.map { it.second } ?: emptyList()

                trySend(withOrder)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addShiftEntry(entry: ShiftEntry): Result<Unit> = runCatching {
        val data = mapOf(
            "monthKey" to entry.monthKey,
            "dateLabel" to entry.dateLabel,
            "linkNumber" to entry.linkNumber,
            "shiftHours" to entry.shiftHours,
            "itemsSummary" to entry.itemsSummary,
            "items" to entry.items.map { item ->
                mapOf(
                    "partName" to item.partName,
                    "pieceTimeMin" to item.pieceTimeMin,
                    "setupTimeMin" to item.setupTimeMin,
                    "pieceCount" to item.pieceCount,
                    "setupCount" to item.setupCount
                )
            },
            "totalPieceMin" to entry.totalPieceMin,
            "totalSetupMin" to entry.totalSetupMin,
            "createdAt" to System.currentTimeMillis()
        )
        shiftsCollection.add(data).await()
        Unit
    }

    suspend fun updateShiftEntry(entry: ShiftEntry): Result<Unit> = runCatching {
        require(entry.id.isNotBlank()) { "Не указан ID смены" }
        val data = mapOf(
            "monthKey" to entry.monthKey,
            "dateLabel" to entry.dateLabel,
            "linkNumber" to entry.linkNumber,
            "shiftHours" to entry.shiftHours,
            "itemsSummary" to entry.itemsSummary,
            "items" to entry.items.map { item ->
                mapOf(
                    "partName" to item.partName,
                    "pieceTimeMin" to item.pieceTimeMin,
                    "setupTimeMin" to item.setupTimeMin,
                    "pieceCount" to item.pieceCount,
                    "setupCount" to item.setupCount
                )
            },
            "totalPieceMin" to entry.totalPieceMin,
            "totalSetupMin" to entry.totalSetupMin
        )
        shiftsCollection.document(entry.id).update(data).await()
        Unit
    }

    suspend fun deleteShiftEntry(entryId: String): Result<Unit> = runCatching {
        require(entryId.isNotBlank()) { "Не указан ID смены" }
        shiftsCollection.document(entryId).delete().await()
        Unit
    }

    suspend fun clearMonthEntries(entries: List<ShiftEntry>): Result<Unit> = runCatching {
        for (entry in entries) {
            if (entry.id.isNotBlank()) {
                shiftsCollection.document(entry.id).delete().await()
            }
        }
        Unit
    }

    fun observeBrigadeComments(monthKey: String, limit: Long = 150): Flow<List<BrigadeComment>> = callbackFlow {
        val reg = commentsCollection
            .whereEqualTo("monthKey", monthKey)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.e("BrigadeChat", "Ошибка чтения чата: ${err.message}", err)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val text = doc.getString("text")?.trim().orEmpty()
                    if (text.isEmpty()) return@mapNotNull null
                    BrigadeComment(
                        id = doc.id,
                        monthKey = doc.getString("monthKey") ?: monthKey,
                        parentId = doc.getString("parentId") ?: "",
                        author = doc.getString("author") ?: "Участник",
                        linkNumber = (doc.getLong("linkNumber") ?: 0L).toInt(),
                        text = text,
                        resolved = doc.getBoolean("resolved") ?: false,
                        createdAt = doc.getLong("createdAt") ?: 0L
                    )
                }
                    ?.sortedBy { it.createdAt }
                    ?.takeLast(limit.toInt().coerceAtLeast(1))
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addBrigadeComment(comment: BrigadeComment): Result<Unit> = runCatching {
        val cleanText = comment.text.trim()
        require(cleanText.isNotEmpty()) { "Комментарий не может быть пустым" }
        val data = mapOf(
            "monthKey" to comment.monthKey,
            "parentId" to comment.parentId.trim(),
            "author" to comment.author.trim().ifEmpty { "Бригада" },
            "linkNumber" to comment.linkNumber,
            "text" to cleanText,
            "resolved" to false,
            "createdAt" to System.currentTimeMillis()
        )
        commentsCollection.add(data).await()
        Unit
    }

    suspend fun toggleBrigadeCommentResolved(commentId: String, resolved: Boolean): Result<Unit> = runCatching {
        commentsCollection.document(commentId)
            .update("resolved", resolved)
            .await()
        Unit
    }

    suspend fun deleteBrigadeComment(commentId: String): Result<Unit> = runCatching {
        commentsCollection.document(commentId).delete().await()
        Unit
    }
}