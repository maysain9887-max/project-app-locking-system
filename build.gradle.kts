package com.geolock.ai.data.remote

import com.geolock.ai.data.model.GeofenceZone
import com.geolock.ai.data.model.GeofenceZoneDto
import com.geolock.ai.data.model.UserSettings
import com.geolock.ai.data.model.toDto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remote data source for Firebase Auth and Firestore operations.
 */
@Singleton
class FirebaseDataSource @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {

    // ==================== AUTH ====================

    val currentUser get() = auth.currentUser
    val isAuthenticated get() = auth.currentUser != null

    /**
     * Sign in with email and password.
     */
    suspend fun signInWithEmail(email: String, password: String): Result<String> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            Result.success(result.user?.uid ?: "")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Register with email and password.
     */
    suspend fun registerWithEmail(email: String, password: String): Result<String> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            Result.success(result.user?.uid ?: "")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sign in with Google ID token.
     */
    suspend fun signInWithGoogle(idToken: String): Result<String> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            Result.success(result.user?.uid ?: "")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() = auth.signOut()

    // ==================== GEOFENCE ZONES ====================

    private fun zonesCollection(userId: String) =
        firestore.collection("users").document(userId).collection("zones")

    /**
     * Observe zones from Firestore in real-time.
     */
    fun observeZones(userId: String): Flow<List<GeofenceZone>> = callbackFlow {
        val listener = zonesCollection(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val zones = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(GeofenceZoneDto::class.java)?.toGeofenceZone()
                } ?: emptyList()
                trySend(zones)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Save or update a zone in Firestore.
     */
    suspend fun saveZone(zone: GeofenceZone): Result<Unit> {
        return try {
            zonesCollection(zone.userId)
                .document(zone.id)
                .set(zone.toDto())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Delete a zone from Firestore.
     */
    suspend fun deleteZone(userId: String, zoneId: String): Result<Unit> {
        return try {
            zonesCollection(userId)
                .document(zoneId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== USER SETTINGS ====================

    private fun settingsDoc(userId: String) =
        firestore.collection("users").document(userId).collection("settings").document("main")

    /**
     * Save user settings to Firestore.
     */
    suspend fun saveSettings(settings: UserSettings): Result<Unit> {
        return try {
            settingsDoc(settings.userId).set(settings).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetch user settings from Firestore.
     */
    suspend fun getSettings(userId: String): Result<UserSettings?> {
        return try {
            val doc = settingsDoc(userId).get().await()
            Result.success(doc.toObject(UserSettings::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== REMOTE LOCK ====================

    /**
     * Observe remote lock commands from Firestore.
     * Allows remote lock via another device / web dashboard.
     */
    fun observeRemoteLock(userId: String): Flow<Boolean> = callbackFlow {
        val listener = firestore.collection("users")
            .document(userId)
            .addSnapshotListener { snapshot, _ ->
                val remoteLock = snapshot?.getBoolean("remoteLock") ?: false
                trySend(remoteLock)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Clear remote lock flag after acknowledging.
     */
    suspend fun clearRemoteLock(userId: String) {
        firestore.collection("users")
            .document(userId)
            .update("remoteLock", false)
            .await()
    }
}
