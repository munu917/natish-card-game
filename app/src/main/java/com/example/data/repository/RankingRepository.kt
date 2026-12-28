package com.example.data.repository

import com.example.data.model.PlayerRankingDoc
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Read-only access to server-authoritative rankings (`rankings/{uid}`).
 * Client writes are strictly denied by Firestore security rules.
 */
class RankingRepository(private val db: FirebaseFirestore) {

    fun observeRanking(uid: String): Flow<PlayerRankingDoc> = callbackFlow {
        val reg = db.collection("rankings").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(PlayerRankingDoc(uid = uid))
                return@addSnapshotListener
            }
            val parsed = snap?.toObject(PlayerRankingDoc::class.java) ?: PlayerRankingDoc(uid = uid)
            trySend(parsed)
        }
        awaitClose { reg.remove() }
    }
}
