package com.example.data

import android.content.Context
import com.example.R
import com.example.game.HazariEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ProMatchmakingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google Sign-In is required to play Online Pro.")
        }
        return uid
    }

    /**
     * Finds an existing waiting room (< 4 players) and joins it atomically via transaction,
     * OR creates a new waiting room. When the 4th player joins, atomically flips status to
     * "playing" and deals a shuffled 52-card deck so all 4 clients start simultaneously.
     */
    suspend fun findOrCreateProRoom(
        displayName: String,
        avatarInitial: String
    ): Result<String> {
        val safeName = displayName.trim().take(30).ifBlank { "Player" }
        val safeInit = avatarInitial.trim().take(2).ifBlank { safeName.take(1) }
        return try {
            val uid = requireUserId()

            // Query waiting rooms matching firestore.rules `allow list`
            val waitingSnap = db.collection("pro_rooms")
                .whereEqualTo("status", "waiting")
                .limit(30)
                .get()
                .await()

            val freeCandidates = waitingSnap.documents.mapNotNull { doc ->
                val room = doc.toObject(ProRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (room != null && room.roomType == "free" && room.playerUids.size < 4) room else null
            }.sortedByDescending { it.playerUids.size }

            for (room in freeCandidates) {
                val joined = tryJoinRoomTransaction(room.id, uid, safeName, safeInit)
                if (joined) return Result.success(room.id)
            }

            // No joinable room found -> create a brand new waiting room
            val newRoomId = "pro_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val roomRef = db.collection("pro_rooms").document(newRoomId)
            val payload = mapOf(
                "hostUid" to uid,
                "status" to "waiting",
                "roomType" to "free",
                "betUsdt" to 0.0,
                "playerUids" to listOf(uid),
                "playerNames" to mapOf(uid to safeName),
                "playerInitials" to mapOf(uid to safeInit),
                "roundNumber" to 1L,
                "dealtDeck" to emptyList<String>(),
                "readyUids" to emptyList<String>(),
                "arrangedHands" to emptyMap<String, List<String>>(),
                "scores" to mapOf(uid to 0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            Result.success(newRoomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pro_rooms")
            Result.failure(e)
        }
    }

    /**
     * Real-time stream of all open ("waiting") rooms for either "free" or "bet" mode.
     */
    fun observeWaitingRooms(roomType: String): Flow<List<ProRoom>> {
        val query = db.collection("pro_rooms")
            .whereEqualTo("status", "waiting")
            .limit(30)
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ProRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.filter { room ->
                    room.roomType == roomType && room.status == "waiting" && room.playerUids.size < 4
                }.sortedWith(
                    compareByDescending<ProRoom> { it.playerUids.size }
                        .thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "pro_rooms")
                }
                throw error
            }
    }

    /**
     * Creates a new open Free Online table waiting for up to 4 real players.
     */
    suspend fun createFreeRoom(
        displayName: String,
        avatarInitial: String
    ): Result<String> {
        val safeName = displayName.trim().take(30).ifBlank { "Player" }
        val safeInit = avatarInitial.trim().take(2).ifBlank { safeName.take(1) }
        return try {
            val uid = requireUserId()
            val newRoomId = "pro_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val roomRef = db.collection("pro_rooms").document(newRoomId)
            val payload = mapOf(
                "hostUid" to uid,
                "status" to "waiting",
                "roomType" to "free",
                "betUsdt" to 0.0,
                "playerUids" to listOf(uid),
                "playerNames" to mapOf(uid to safeName),
                "playerInitials" to mapOf(uid to safeInit),
                "roundNumber" to 1L,
                "dealtDeck" to emptyList<String>(),
                "readyUids" to emptyList<String>(),
                "arrangedHands" to emptyMap<String, List<String>>(),
                "scores" to mapOf(uid to 0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            Result.success(newRoomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pro_rooms")
            Result.failure(e)
        }
    }

    /**
     * Real-time stream of all open ("waiting") bet tables for browsing and searching.
     */
    fun observeWaitingBetRooms(): Flow<List<ProRoom>> = observeWaitingRooms("bet")

    /**
     * Creates a new open betting table waiting for up to 4 real players.
     */
    suspend fun createBetRoom(
        displayName: String,
        avatarInitial: String,
        betUsdt: Double
    ): Result<String> {
        val safeName = displayName.trim().take(30).ifBlank { "Player" }
        val safeInit = avatarInitial.trim().take(2).ifBlank { safeName.take(1) }
        val safeBet = betUsdt.coerceIn(0.25, 10.0)
        return try {
            val uid = requireUserId()
            val newRoomId = "bet_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val roomRef = db.collection("pro_rooms").document(newRoomId)
            val payload = mapOf(
                "hostUid" to uid,
                "status" to "waiting",
                "roomType" to "bet",
                "betUsdt" to safeBet,
                "playerUids" to listOf(uid),
                "playerNames" to mapOf(uid to safeName),
                "playerInitials" to mapOf(uid to safeInit),
                "roundNumber" to 1L,
                "dealtDeck" to emptyList<String>(),
                "readyUids" to emptyList<String>(),
                "arrangedHands" to emptyMap<String, List<String>>(),
                "scores" to mapOf(uid to 0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            Result.success(newRoomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pro_rooms")
            Result.failure(e)
        }
    }

    /**
     * Atomically joins a specific waiting table (e.g., 3/4 -> 4/4 starts immediately).
     */
    suspend fun joinSpecificRoom(
        roomId: String,
        displayName: String,
        avatarInitial: String
    ): Result<Boolean> {
        val safeName = displayName.trim().take(30).ifBlank { "Player" }
        val safeInit = avatarInitial.trim().take(2).ifBlank { safeName.take(1) }
        return try {
            val uid = requireUserId()
            val joined = tryJoinRoomTransaction(roomId, uid, safeName, safeInit)
            Result.success(joined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pro_rooms/$roomId")
            Result.failure(e)
        }
    }

    /**
     * Auto-Search: finds an open betting table matching betUsdt (preferring 3/4 -> 2/4 -> 1/4)
     * and joins it atomically, or creates a new waiting table if none are available.
     */
    suspend fun findOrCreateBetRoom(
        displayName: String,
        avatarInitial: String,
        betUsdt: Double
    ): Result<String> {
        val safeName = displayName.trim().take(30).ifBlank { "Player" }
        val safeInit = avatarInitial.trim().take(2).ifBlank { safeName.take(1) }
        return try {
            val uid = requireUserId()
            val waitingSnap = db.collection("pro_rooms")
                .whereEqualTo("status", "waiting")
                .limit(30)
                .get()
                .await()

            val candidates = waitingSnap.documents.mapNotNull { doc ->
                val room = doc.toObject(ProRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (room != null && room.roomType == "bet" && kotlin.math.abs(room.betUsdt - betUsdt) < 0.01 && room.playerUids.size < 4) {
                    room
                } else null
            }.sortedByDescending { it.playerUids.size }

            for (room in candidates) {
                val joined = tryJoinRoomTransaction(room.id, uid, safeName, safeInit)
                if (joined) return Result.success(room.id)
            }

            createBetRoom(safeName, safeInit, betUsdt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pro_rooms")
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun tryJoinRoomTransaction(
        roomId: String,
        uid: String,
        displayName: String,
        avatarInitial: String
    ): Boolean {
        val roomRef = db.collection("pro_rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) return@runTransaction false
                val status = snap.getString("status") ?: return@runTransaction false
                val currentUids = (snap.get("playerUids") as? List<String>)?.toMutableList() ?: mutableListOf()
                if (status != "waiting" || currentUids.size >= 4) return@runTransaction false
                if (uid in currentUids) return@runTransaction true

                val names = (snap.get("playerNames") as? Map<String, String>)?.toMutableMap() ?: mutableMapOf()
                val initials = (snap.get("playerInitials") as? Map<String, String>)?.toMutableMap() ?: mutableMapOf()
                val scores = (snap.get("scores") as? Map<String, Any?>)?.entries?.associate {
                    it.key to ((it.value as? Number)?.toLong() ?: 0L)
                }?.toMutableMap() ?: mutableMapOf()

                currentUids.add(uid)
                names[uid] = displayName
                initials[uid] = avatarInitial
                scores[uid] = 0L

                val updates = mutableMapOf<String, Any>(
                    "playerUids" to currentUids,
                    "playerNames" to names,
                    "playerInitials" to initials,
                    "scores" to scores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                // 4th player joined! Start game immediately with a fresh shuffled 52-card deck.
                if (currentUids.size == 4) {
                    updates["status"] = "playing"
                    updates["dealtDeck"] = HazariEngine.createShuffledDeck().map { it.id }
                    updates["readyUids"] = emptyList<String>()
                    updates["arrangedHands"] = emptyMap<String, List<String>>()
                }

                tx.update(roomRef, updates)
                true
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            false
        }
    }

    /**
     * Real-time snapshot listener for an active or waiting Pro room.
     */
    fun observeRoom(roomId: String): Flow<ProRoom?> {
        val docRef = db.collection("pro_rooms").document(roomId)
        return docRef.snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(ProRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    /**
     * Cancels matchmaking cleanly while waiting: deletes room if sole player, else removes UID.
     */
    suspend fun leaveWaitingRoom(roomId: String): Result<Unit> {
        val docRef = db.collection("pro_rooms").document(roomId)
        return try {
            val uid = requireUserId()
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction
                val status = snap.getString("status") ?: return@runTransaction
                if (status != "waiting") return@runTransaction
                @Suppress("UNCHECKED_CAST")
                val uids = (snap.get("playerUids") as? List<String>)?.toMutableList() ?: mutableListOf()
                if (uid !in uids) return@runTransaction
                if (uids.size <= 1) {
                    tx.delete(docRef)
                } else {
                    uids.remove(uid)
                    @Suppress("UNCHECKED_CAST")
                    val names = (snap.get("playerNames") as? Map<String, String>)?.toMutableMap() ?: mutableMapOf()
                    @Suppress("UNCHECKED_CAST")
                    val initials = (snap.get("playerInitials") as? Map<String, String>)?.toMutableMap() ?: mutableMapOf()
                    @Suppress("UNCHECKED_CAST")
                    val scores = (snap.get("scores") as? Map<String, Any?>)?.entries?.associate {
                        it.key to ((it.value as? Number)?.toLong() ?: 0L)
                    }?.toMutableMap() ?: mutableMapOf()
                    names.remove(uid)
                    initials.remove(uid)
                    scores.remove(uid)
                    tx.update(
                        docRef,
                        mapOf(
                            "playerUids" to uids,
                            "playerNames" to names,
                            "playerInitials" to initials,
                            "scores" to scores,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Submits the player's ordered 13-card hand on READY atomically.
     */
    suspend fun submitReadyHand(roomId: String, orderedCardIds: List<String>): Result<Unit> {
        val docRef = db.collection("pro_rooms").document(roomId)
        return try {
            val uid = requireUserId()
            require(orderedCardIds.size == 13) { "Hand must contain exactly 13 cards" }
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction
                if (snap.getString("status") != "playing") return@runTransaction
                @Suppress("UNCHECKED_CAST")
                val ready = (snap.get("readyUids") as? List<String>)?.toMutableList() ?: mutableListOf()
                if (uid !in ready) ready.add(uid)
                @Suppress("UNCHECKED_CAST")
                val hands = (snap.get("arrangedHands") as? Map<String, List<String>>)?.toMutableMap() ?: mutableMapOf()
                hands[uid] = orderedCardIds
                tx.update(
                    docRef,
                    mapOf(
                        "readyUids" to ready,
                        "arrangedHands" to hands,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Host starts the next round with a fresh shuffled deck and updated cumulative scores.
     */
    suspend fun advanceToNextRound(
        roomId: String,
        nextRoundNumber: Long,
        updatedScores: Map<String, Long>
    ): Result<Unit> {
        val docRef = db.collection("pro_rooms").document(roomId)
        return try {
            val uid = requireUserId()
            val deck = HazariEngine.createShuffledDeck().map { it.id }
            docRef.update(
                mapOf(
                    "roundNumber" to nextRoundNumber,
                    "dealtDeck" to deck,
                    "readyUids" to emptyList<String>(),
                    "arrangedHands" to emptyMap<String, List<String>>(),
                    "scores" to updatedScores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Host locks the room as finished when a player reaches 1000+ points.
     */
    suspend fun finishMatch(
        roomId: String,
        championUid: String,
        finalScores: Map<String, Long>
    ): Result<Unit> {
        val docRef = db.collection("pro_rooms").document(roomId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "status" to "finished",
                    "championUid" to championUid,
                    "scores" to finalScores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Streams the live admin announcement shown in the lobby (app_config/lobby_notice).
     */
    fun observeLobbyNotice(): Flow<String?> {
        val docRef = db.collection("app_config").document("lobby_notice")
        return docRef.snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.getString("text")?.trim()?.take(200).orEmpty()
            }
            .catch { e ->
                handleFirestoreError(e as Exception, OperationType.GET, docRef.path)
            }
    }

    /**
     * Publishes or clears the lobby notice (enforced in Firestore rules for verified admin only).
     */
    suspend fun publishLobbyNotice(text: String): Result<Unit> {
        val docRef = db.collection("app_config").document("lobby_notice")
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(200)
            docRef.set(
                mapOf(
                    "text" to clean,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Streams up to the 50 most recent chat messages inside a pro_rooms/{roomId}/messages subcollection
     * ordered oldest-to-newest for display.
     */
    fun observeRoomMessages(roomId: String): Flow<List<RoomChatMessage>> {
        val colRef = db.collection("pro_rooms").document(roomId).collection("messages")
        return colRef
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        RoomChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.reversed()
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, colRef.path)
                throw e
            }
    }

    /**
     * Appends a validated chat message to pro_rooms/{roomId}/messages/{messageId}.
     * Firestore rules enforce room membership, senderUid match, and text length 1..160.
     */
    suspend fun sendRoomMessage(
        roomId: String,
        senderName: String,
        text: String
    ): Result<Unit> {
        val cleanText = text.trim().take(160)
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }
        val cleanName = senderName.trim().take(30).ifBlank { "Player" }
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docRef = db.collection("pro_rooms").document(roomId).collection("messages").document(msgId)
        return try {
            val uid = requireUserId()
            docRef.set(
                mapOf(
                    "senderUid" to uid,
                    "senderName" to cleanName,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
