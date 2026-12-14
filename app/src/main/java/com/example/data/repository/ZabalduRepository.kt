package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Campaign
import com.example.data.model.CampaignStatus
import com.example.data.model.CampaignVisibility
import com.example.data.model.CauseCategory
import com.example.data.model.Contribution
import com.example.data.model.CoverPreset
import com.example.data.model.Donation
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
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

class ZabalduRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "La sesión activa cambió." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Persona solidaria")
                .take(80)
            val safePhoto = user.photoUrl?.toString()?.takeIf { it.length <= 500 }

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) {
                    updates["photoUrl"] = safePhoto
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "El identificador de usuario es obligatorio." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observePublicCampaigns(userId: String): Flow<List<Campaign>> = flow {
        require(userId.isNotBlank()) { "Se requiere sesión iniciada." }
        val path = "campaigns"
        emitAll(
            db.collection("campaigns")
                .whereEqualTo("visibility", CampaignVisibility.PUBLIC.code)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Campaign::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyCampaigns(userId: String): Flow<List<Campaign>> = flow {
        require(userId.isNotBlank()) { "Se requiere sesión iniciada." }
        val path = "campaigns"
        emitAll(
            db.collection("campaigns")
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Campaign::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCampaign(campaignId: String, userId: String): Flow<Campaign?> = flow {
        require(campaignId.isNotBlank()) { "Identificador de campaña no válido." }
        val path = "campaigns/$campaignId"
        emitAll(
            db.collection("campaigns").document(campaignId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        Campaign::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeCampaignDonations(campaignId: String, userId: String): Flow<List<Donation>> = flow {
        require(campaignId.isNotBlank()) { "Identificador de campaña no válido." }
        val path = "campaigns/$campaignId/donations"
        emitAll(
            db.collection("campaigns").document(campaignId)
                .collection("donations")
                .whereEqualTo("campaignVisibility", CampaignVisibility.PUBLIC.code)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Donation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyContributions(userId: String): Flow<List<Contribution>> = flow {
        require(userId.isNotBlank()) { "Se requiere sesión iniciada." }
        val path = "users/$userId/contributions"
        emitAll(
            db.collection("users").document(userId)
                .collection("contributions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Contribution::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createCampaign(
        ownerName: String,
        title: String,
        summary: String,
        story: String,
        category: CauseCategory,
        location: String,
        coverPreset: CoverPreset,
        goalCents: Long
    ): Result<String> {
        var docPath = "campaigns"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanSummary = summary.trim()
            val cleanStory = story.trim()
            val cleanLocation = location.trim()
            val cleanOwner = ownerName.trim().ifBlank { "Persona solidaria" }.take(80)

            require(cleanTitle.length in 5..100) { "El título debe tener entre 5 y 100 caracteres." }
            require(cleanSummary.length in 10..200) { "El resumen debe tener entre 10 y 200 caracteres." }
            require(cleanStory.length in 20..3000) { "La historia debe tener entre 20 y 3000 caracteres." }
            require(cleanLocation.length in 2..80) { "La localidad debe tener entre 2 y 80 caracteres." }
            require(goalCents in 1000L..100000000L) { "La meta debe estar entre 10 € y 1.000.000 €." }

            val docRef = db.collection("campaigns").document()
            docPath = docRef.path

            val payload = mapOf(
                "ownerId" to uid,
                "ownerName" to cleanOwner,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "story" to cleanStory,
                "category" to category.code,
                "location" to cleanLocation,
                "coverPreset" to coverPreset.code,
                "goalCents" to goalCents,
                "raisedCents" to 0L,
                "supportersCount" to 0L,
                "visibility" to CampaignVisibility.PUBLIC.code,
                "status" to CampaignStatus.ACTIVE.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCampaignDetails(
        campaignId: String,
        title: String,
        summary: String,
        story: String,
        category: CauseCategory,
        location: String,
        coverPreset: CoverPreset,
        goalCents: Long
    ): Result<Unit> {
        val docPath = "campaigns/$campaignId"
        return try {
            requireUserId()
            require(campaignId.isNotBlank()) { "Campaña no encontrada." }
            val cleanTitle = title.trim()
            val cleanSummary = summary.trim()
            val cleanStory = story.trim()
            val cleanLocation = location.trim()

            require(cleanTitle.length in 5..100) { "El título debe tener entre 5 y 100 caracteres." }
            require(cleanSummary.length in 10..200) { "El resumen debe tener entre 10 y 200 caracteres." }
            require(cleanStory.length in 20..3000) { "La historia debe tener entre 20 y 3000 caracteres." }
            require(cleanLocation.length in 2..80) { "La localidad debe tener entre 2 y 80 caracteres." }
            require(goalCents in 1000L..100000000L) { "La meta debe estar entre 10 € y 1.000.000 €." }

            db.collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "summary" to cleanSummary,
                        "story" to cleanStory,
                        "category" to category.code,
                        "location" to cleanLocation,
                        "coverPreset" to coverPreset.code,
                        "goalCents" to goalCents,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setCampaignVisibility(campaignId: String, visibility: CampaignVisibility): Result<Unit> {
        val docPath = "campaigns/$campaignId"
        return try {
            requireUserId()
            db.collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "visibility" to visibility.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeCampaign(campaignId: String): Result<Unit> {
        val docPath = "campaigns/$campaignId"
        return try {
            requireUserId()
            db.collection("campaigns").document(campaignId)
                .update(
                    mapOf(
                        "status" to CampaignStatus.CLOSED.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEmptyCampaign(campaign: Campaign): Result<Unit> {
        val docPath = "campaigns/${campaign.id}"
        return try {
            val uid = requireUserId()
            check(campaign.ownerId == uid) { "Solo la persona creadora puede eliminar esta campaña." }
            require(campaign.raisedCents == 0L) { "No se pueden eliminar campañas con aportaciones registradas." }
            db.collection("campaigns").document(campaign.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun donateToCampaign(
        campaign: Campaign,
        donorName: String,
        amountCents: Long,
        message: String?,
        anonymousDonor: Boolean
    ): Result<Unit> {
        val docPath = "campaigns/${campaign.id}/donations"
        return try {
            val uid = requireUserId()
            require(campaign.id.isNotBlank()) { "Campaña inválida." }
            require(campaign.statusEnum != CampaignStatus.CLOSED) { "Esta campaña ya ha finalizado." }
            require(campaign.visibilityEnum == CampaignVisibility.PUBLIC) { "Esta campaña está pausada temporalmente." }
            require(amountCents in 100L..10000000L) { "La aportación debe ser de 1 € a 100.000 €." }

            val cleanMessage = message?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanMessage != null) {
                require(cleanMessage.length <= 280) { "El mensaje solidario no puede superar los 280 caracteres." }
            }
            val cleanDonorName = if (anonymousDonor) {
                "Apoyo anónimo"
            } else {
                donorName.trim().ifBlank { "Persona solidaria" }.take(80)
            }
            val cleanCampaignTitle = campaign.title.take(100)

            val campaignRef = db.collection("campaigns").document(campaign.id)
            val donationRef = campaignRef.collection("donations").document()
            val contributionRef = db.collection("users").document(uid)
                .collection("contributions").document(donationRef.id)

            val nextStatus = if (campaign.raisedCents + amountCents >= campaign.goalCents) {
                CampaignStatus.FUNDED.code
            } else {
                campaign.status
            }

            val campaignUpdates = mapOf(
                "raisedCents" to FieldValue.increment(amountCents),
                "supportersCount" to FieldValue.increment(1L),
                "status" to nextStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val donationPayload = mapOf(
                "campaignId" to campaign.id,
                "campaignTitle" to cleanCampaignTitle,
                "donorId" to uid,
                "donorName" to cleanDonorName,
                "anonymousDonor" to anonymousDonor,
                "amountCents" to amountCents,
                "platformFeeCents" to 0L,
                "message" to cleanMessage,
                "campaignVisibility" to campaign.visibility,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val contributionPayload = mapOf(
                "userId" to uid,
                "campaignId" to campaign.id,
                "campaignTitle" to cleanCampaignTitle,
                "amountCents" to amountCents,
                "platformFeeCents" to 0L,
                "message" to cleanMessage,
                "anonymousDonor" to anonymousDonor,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.batch().apply {
                update(campaignRef, campaignUpdates)
                set(donationRef, donationPayload)
                set(contributionRef, contributionPayload)
            }.commit().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(displayName: String, bio: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val cleanName = displayName.trim()
            require(cleanName.length in 1..80) { "El nombre debe tener entre 1 y 80 caracteres." }
            val cleanBio = bio?.trim()?.take(300) ?: ""

            db.collection("users").document(activeUid)
                .update(
                    mapOf(
                        "displayName" to cleanName,
                        "bio" to cleanBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUserId: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == expectedUserId) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
