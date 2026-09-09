package com.ruptr.app.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LeaderboardRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val collection = firestore.collection("leaderboard")

    suspend fun signInAnonymously(): Boolean {
        return try {
            if (auth.currentUser == null) {
                auth.signInAnonymously().await()
            }
            true
        } catch (e: Exception) {
            Log.e("Leaderboard", "Sign in failed", e)
            false
        }
    }

    suspend fun syncStats(streak: Int, totalDiversions: Int, name: String) {
        val user = auth.currentUser ?: return
        val data = hashMapOf(
            "userId" to user.uid,
            "gamifiedName" to name,
            "currentStreak" to streak,
            "totalDiversions" to totalDiversions,
            "lastSync" to System.currentTimeMillis()
        )
        try {
            collection.document(user.uid).set(data).await()
        } catch (e: Exception) {
            Log.e("Leaderboard", "Sync failed", e)
        }
    }

    suspend fun getTopUsers(limit: Int = 50): List<LeaderboardEntry> {
        return try {
            val snapshot = collection
                .orderBy("currentStreak", Query.Direction.DESCENDING)
                .orderBy("totalDiversions", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get()
                .await()
            snapshot.documents.mapNotNull { doc ->
                val name = doc.getString("gamifiedName") ?: return@mapNotNull null
                val streak = doc.getLong("currentStreak")?.toInt() ?: 0
                val diversions = doc.getLong("totalDiversions")?.toInt() ?: 0
                LeaderboardEntry(name, streak, diversions, doc.id == auth.currentUser?.uid)
            }
        } catch (e: Exception) {
            Log.e("Leaderboard", "Fetch failed", e)
            emptyList()
        }
    }

    fun generateGamifiedName(): String {
        val adjectives = listOf("Silent", "Iron", "Swift", "Calm", "Brave", "Noble", "Steadfast", "Ember")
        val nouns = listOf("Wolf", "Phoenix", "Bear", "Hawk", "Lion", "Tiger", "Fox", "Oak")
        val number = (10..99).random()
        return "${adjectives.random()}${nouns.random()}$number"
    }
}

data class LeaderboardEntry(
    val name: String,
    val streak: Int,
    val totalDiversions: Int,
    val isCurrentUser: Boolean
)
