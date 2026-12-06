package com.example.data

import com.example.model.CosmeticsCatalog
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(defaultName: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val cleanName = defaultName.trim().take(20).ifBlank { "Crewmate_${uid.take(4)}" }.let {
                if (it.length < 2) "Crew_${uid.take(4)}" else it
            }
            val colorIdx = kotlin.math.abs(uid.hashCode()) % CosmeticsCatalog.colors.size
            val initialColor = CosmeticsCatalog.colors[colorIdx].id
            val payload = mapOf(
                "userId" to uid,
                "username" to cleanName,
                "level" to 1L,
                "xp" to 0L,
                "colorId" to initialColor,
                "hatId" to "none",
                "skinId" to "standard",
                "petId" to "none",
                "accessoryId" to "none",
                "nameplateId" to "default",
                "gamesPlayed" to 0L,
                "crewmateWins" to 0L,
                "impostorWins" to 0L,
                "tasksCompleted" to 0L,
                "eliminations" to 0L,
                "meetingsCalled" to 0L,
                "votesReceived" to 0L,
                "playtimeSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(userId = uid, username = cleanName, colorId = initialColor)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCosmetics(
        username: String,
        colorId: String,
        hatId: String,
        skinId: String,
        petId: String,
        accessoryId: String,
        nameplateId: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid)
        return try {
            val cleanName = username.trim().take(24)
            require(cleanName.length >= 2) { "Callsign must be at least 2 characters." }
            docRef.update(
                mapOf(
                    "username" to cleanName,
                    "colorId" to colorId,
                    "hatId" to hatId,
                    "skinId" to skinId,
                    "petId" to petId,
                    "accessoryId" to accessoryId,
                    "nameplateId" to nameplateId,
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

    suspend fun recordMatchStats(
        wonAsCrewmate: Boolean,
        wonAsImpostor: Boolean,
        tasksDone: Int,
        kills: Int,
        meetings: Int,
        votes: Int,
        playtimeSec: Long,
        xpEarned: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            val currentXp = snap.getLong("xp") ?: 0L
            val newXp = currentXp + xpEarned.coerceAtLeast(0)
            val newLevel = CosmeticsCatalog.levelForXp(newXp.toInt()).toLong()
            docRef.update(
                mapOf(
                    "gamesPlayed" to FieldValue.increment(1L),
                    "crewmateWins" to FieldValue.increment(if (wonAsCrewmate) 1L else 0L),
                    "impostorWins" to FieldValue.increment(if (wonAsImpostor) 1L else 0L),
                    "tasksCompleted" to FieldValue.increment(tasksDone.toLong().coerceAtLeast(0L)),
                    "eliminations" to FieldValue.increment(kills.toLong().coerceAtLeast(0L)),
                    "meetingsCalled" to FieldValue.increment(meetings.toLong().coerceAtLeast(0L)),
                    "votesReceived" to FieldValue.increment(votes.toLong().coerceAtLeast(0L)),
                    "playtimeSeconds" to FieldValue.increment(playtimeSec.coerceAtLeast(0L)),
                    "xp" to newXp,
                    "level" to newLevel,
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
}
