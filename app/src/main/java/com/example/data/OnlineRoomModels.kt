package com.example.data

import androidx.annotation.Keep
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ProRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val status: String = "waiting", // "waiting", "playing", "finished"
    val playerUids: List<String> = emptyList(),
    val playerNames: Map<String, String> = emptyMap(),
    val playerInitials: Map<String, String> = emptyMap(),
    val roundNumber: Long = 1L,
    val dealtDeck: List<String> = emptyList(),
    val readyUids: List<String> = emptyList(),
    val arrangedHands: Map<String, List<String>> = emptyMap(),
    val scores: Map<String, Long> = emptyMap(),
    val championUid: String? = null,
    val roomType: String = "free", // "free" or "bet"
    val betUsdt: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Reconstructs a PlayingCard from its canonical ID (e.g., "SPADES_ACE").
 */
fun cardFromId(cardId: String): PlayingCard? {
    val parts = cardId.split("_")
    if (parts.size != 2) return null
    val suit = Suit.entries.firstOrNull { it.name == parts[0] } ?: return null
    val rank = Rank.entries.firstOrNull { it.name == parts[1] } ?: return null
    return PlayingCard(id = cardId, suit = suit, rank = rank)
}
