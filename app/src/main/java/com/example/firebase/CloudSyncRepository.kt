package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.SavedProfile
import com.example.data.StabilizerSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
        auth = Firebase.auth,
    )

    private fun requireOwner(expectedUserId: String): String {
        val currentUid = auth.currentUser?.uid
            ?: throw SecurityException("Oturum açılmadan bulut işlemi yapılamaz")
        check(currentUid == expectedUserId) { "Kullanıcı kimliği eşleşmiyor" }
        return currentUid
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        return cleaned.ifEmpty { UUID.randomUUID().toString().replace("-", "").take(12) }
    }

    fun observeProfiles(userId: String): Flow<List<CloudProfile>> {
        val uid = requireOwner(userId)
        val colRef = db.collection("users").document(uid).collection("profiles")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
        return colRef.snapshots().map { querySnapshot ->
            querySnapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
        }
    }

    fun observePrefs(userId: String): Flow<CloudPrefs?> {
        val uid = requireOwner(userId)
        val docRef = db.collection("users").document(uid).collection("preferences").document("settings")
        return docRef.snapshots().map { snap ->
            if (snap.exists()) {
                snap.toObject(
                    CloudPrefs::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            } else {
                null
            }
        }
    }

    suspend fun saveProfile(
        userId: String,
        profile: SavedProfile,
        gyroBoost500: Boolean,
        gyroBoostTarget: Int,
        targetHz: Int,
    ): Result<Unit> {
        val uid = runCatching { requireOwner(userId) }.getOrElse { return Result.failure(it) }
        val profileId = sanitizeId(profile.id)
        val path = "users/$uid/profiles/$profileId"
        val docRef = db.collection("users").document(uid).collection("profiles").document(profileId)
        val safeName = profile.name.trim().take(30).ifEmpty { "Profil" }

        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "name" to safeName,
            "globalReductionPct" to profile.globalReductionPct.coerceIn(0, 50),
            "tppReductionPct" to profile.tppReductionPct.coerceIn(0, 55),
            "fppReductionPct" to profile.fppReductionPct.coerceIn(0, 55),
            "scopeReductionPct" to profile.scopeReductionPct.coerceIn(0, 60),
            "recoilBalancePct" to profile.recoilBalancePct.coerceIn(0, 50),
            "gyroBoost500" to gyroBoost500,
            "gyroBoostTarget" to gyroBoostTarget.coerceIn(400, 500),
            "targetHz" to targetHz.coerceIn(60, 165),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        return try {
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.CREATE, path) }
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        profileId: String,
        name: String,
        globalReductionPct: Int,
        tppReductionPct: Int,
        fppReductionPct: Int,
        scopeReductionPct: Int,
        recoilBalancePct: Int,
        gyroBoost500: Boolean,
        gyroBoostTarget: Int,
        targetHz: Int,
    ): Result<Unit> {
        val uid = runCatching { requireOwner(userId) }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeId(profileId)
        val path = "users/$uid/profiles/$safeId"
        val docRef = db.collection("users").document(uid).collection("profiles").document(safeId)
        val updates = hashMapOf<String, Any>(
            "name" to name.trim().take(30).ifEmpty { "Profil" },
            "globalReductionPct" to globalReductionPct.coerceIn(0, 50),
            "tppReductionPct" to tppReductionPct.coerceIn(0, 55),
            "fppReductionPct" to fppReductionPct.coerceIn(0, 55),
            "scopeReductionPct" to scopeReductionPct.coerceIn(0, 60),
            "recoilBalancePct" to recoilBalancePct.coerceIn(0, 50),
            "gyroBoost500" to gyroBoost500,
            "gyroBoostTarget" to gyroBoostTarget.coerceIn(400, 500),
            "targetHz" to targetHz.coerceIn(60, 165),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return try {
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }
            Result.failure(e)
        }
    }

    suspend fun deleteProfile(userId: String, profileId: String): Result<Unit> {
        val uid = runCatching { requireOwner(userId) }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeId(profileId)
        val path = "users/$uid/profiles/$safeId"
        val docRef = db.collection("users").document(uid).collection("profiles").document(safeId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.DELETE, path) }
            Result.failure(e)
        }
    }

    suspend fun savePrefs(userId: String, stabilizer: StabilizerSettings): Result<Unit> {
        val uid = runCatching { requireOwner(userId) }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/preferences/settings"
        val docRef = db.collection("users").document(uid).collection("preferences").document("settings")
        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "targetHz" to stabilizer.targetHz.coerceIn(60, 165),
            "lockRefreshRate" to stabilizer.lockRefreshRate,
            "sustainedPerformance" to stabilizer.sustainedPerformance,
            "performanceHintEnabled" to stabilizer.performanceHintEnabled,
            "thermalGuardEnabled" to stabilizer.thermalGuardEnabled,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        return try {
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, path) }
            Result.failure(e)
        }
    }
}
