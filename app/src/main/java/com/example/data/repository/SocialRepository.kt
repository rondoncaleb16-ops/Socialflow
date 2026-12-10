package com.example.data.repository

import com.example.data.model.AppBotLinkDoc
import com.example.data.model.CreditPack
import com.example.data.model.LinkCategory
import com.example.data.model.PlanTier
import com.example.data.model.PostStatus
import com.example.data.model.SocialNetwork
import com.example.data.model.SocialPostDoc
import com.example.data.model.UserAccountDoc
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val OWNER_ADMIN_EMAIL = "rondoncaleb16@gmail.com"
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun isCurrentUserVerifiedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun ensureUserAccountInitialized(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("User not authenticated"))
        val uid = user.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val isAdmin = user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
                val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "Creador").take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "email" to user.email?.take(200),
                    "displayName" to displayName,
                    "planTier" to if (isAdmin) PlanTier.OWNER_UNLIMITED.id else PlanTier.FREE.id,
                    "postsUsedThisMonth" to 0L,
                    "bonusCredits" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else if (isCurrentUserVerifiedAdmin()) {
                val currentTier = snapshot.getString("planTier")
                if (currentTier != PlanTier.OWNER_UNLIMITED.id) {
                    docRef.update(
                        mapOf(
                            "planTier" to PlanTier.OWNER_UNLIMITED.id,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccountDoc?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserAccountDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePosts(userId: String): Flow<List<SocialPostDoc>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/posts"
        emitAll(
            db.collection("users").document(userId).collection("posts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SocialPostDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAppBotLinks(isAdmin: Boolean): Flow<List<AppBotLinkDoc>> = flow {
        val uid = requireUserId()
        val path = "app_bot_links"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppBotLinkDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<AppBotLinkDoc> { it.featured }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePost(
        userId: String,
        title: String,
        caption: String,
        hashtags: String,
        networks: Set<SocialNetwork>,
        attachedImagePath: String?,
        attachedLinkUrl: String?,
        status: PostStatus,
        existingId: String? = null
    ): Result<String> {
        var docPath = "users/$userId/posts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeTitle = title.trim().ifBlank { "Publicación" }.take(80)
            val safeCaption = caption.trim().take(5000)
            val safeHashtags = hashtags.trim().take(500)
            val networkList = networks.map { it.name }.ifEmpty { listOf(SocialNetwork.INSTAGRAM.name) }.take(8)
            val safeImage = attachedImagePath?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val safeLink = attachedLinkUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            val collectionRef = db.collection("users").document(uid).collection("posts")
            if (!existingId.isNullOrBlank()) {
                val docRef = collectionRef.document(existingId)
                docPath = docRef.path
                val updateMap = mutableMapOf<String, Any>(
                    "title" to safeTitle,
                    "caption" to safeCaption,
                    "hashtags" to safeHashtags,
                    "networks" to networkList,
                    "status" to status.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeImage != null) updateMap["attachedImagePath"] = safeImage
                if (safeLink != null) updateMap["attachedLinkUrl"] = safeLink
                docRef.update(updateMap).await()
                Result.success(existingId)
            } else {
                val docRef = collectionRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "caption" to safeCaption,
                    "hashtags" to safeHashtags,
                    "networks" to networkList,
                    "attachedImagePath" to safeImage,
                    "attachedLinkUrl" to safeLink,
                    "status" to status.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(userId: String, postId: String): Result<Unit> {
        val docPath = "users/$userId/posts/$postId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(postId.isNotBlank()) { "postId must not be blank" }
            db.collection("users").document(uid).collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementUsageCount(userId: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            db.collection("users").document(uid).update(
                mapOf(
                    "postsUsedThisMonth" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun activatePlan(userId: String, tier: PlanTier): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            require(tier != PlanTier.OWNER_UNLIMITED) { "Cannot self-assign owner plan." }
            db.collection("users").document(uid).update(
                mapOf(
                    "planTier" to tier.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purchaseCreditPack(userId: String, pack: CreditPack): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            db.collection("users").document(uid).update(
                mapOf(
                    "bonusCredits" to FieldValue.increment(pack.extraPosts.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordVerifiedCryptoPayment(
        userId: String,
        invoiceId: Long,
        itemId: String,
        isPlanUpgrade: Boolean,
        asset: String,
        amount: String,
        preserveOwnerTier: Boolean = false
    ): Result<Unit> {
        val paymentDocPath = "users/$userId/payments/$invoiceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val userRef = db.collection("users").document(uid)
            val paymentRef = userRef.collection("payments").document(invoiceId.toString())

            val existingPayment = paymentRef.get().await()
            if (existingPayment.exists()) {
                return Result.failure(IllegalStateException("Esta factura ya fue acreditada anteriormente."))
            }

            val safeAsset = asset.uppercase().takeIf { it in listOf("USDT", "TON", "USDC") } ?: "USDT"
            val batch = db.batch()
            batch.set(
                paymentRef,
                mapOf(
                    "userId" to uid,
                    "invoiceId" to invoiceId,
                    "itemId" to itemId.take(40),
                    "asset" to safeAsset,
                    "amount" to amount.take(20),
                    "status" to "paid",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            if (isPlanUpgrade) {
                val tier = PlanTier.fromId(itemId)
                require(tier != PlanTier.OWNER_UNLIMITED) { "Cannot self-assign owner plan." }
                if (!preserveOwnerTier) {
                    batch.update(
                        userRef,
                        mapOf(
                            "planTier" to tier.id,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else if (!preserveOwnerTier) {
                val pack = CreditPack.entries.firstOrNull { it.id == itemId }
                    ?: throw IllegalArgumentException("Paquete desconocido: $itemId")
                batch.update(
                    userRef,
                    mapOf(
                        "bonusCredits" to FieldValue.increment(pack.extraPosts.toLong()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, paymentDocPath)
            Result.failure(e)
        }
    }

    suspend fun upsertAppBotLink(
        name: String,
        description: String,
        url: String,
        category: LinkCategory,
        featured: Boolean,
        active: Boolean = true,
        existingId: String? = null
    ): Result<Unit> {
        var docPath = "app_bot_links"
        return try {
            val uid = requireUserId()
            require(isCurrentUserVerifiedAdmin()) { "Admin privileges required." }
            val safeName = name.trim().take(80)
            val safeDesc = description.trim().take(300)
            val safeUrl = normalizeUrl(url).take(500)
            require(safeName.isNotEmpty() && safeUrl.length >= 5) { "Nombre y enlace válidos requeridos." }

            val col = db.collection("app_bot_links")
            if (!existingId.isNullOrBlank()) {
                val docRef = col.document(existingId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "description" to safeDesc,
                        "url" to safeUrl,
                        "category" to category.id,
                        "featured" to featured,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "name" to safeName,
                        "description" to safeDesc,
                        "url" to safeUrl,
                        "category" to category.id,
                        "featured" to featured,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLinkActive(link: AppBotLinkDoc): Result<Unit> {
        val docPath = "app_bot_links/${link.id}"
        return try {
            require(link.id.isNotBlank()) { "link.id required" }
            require(isCurrentUserVerifiedAdmin()) { "Admin privileges required." }
            db.collection("app_bot_links").document(link.id).update(
                mapOf(
                    "active" to !link.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLinkFeatured(link: AppBotLinkDoc): Result<Unit> {
        val docPath = "app_bot_links/${link.id}"
        return try {
            require(link.id.isNotBlank()) { "link.id required" }
            require(isCurrentUserVerifiedAdmin()) { "Admin privileges required." }
            db.collection("app_bot_links").document(link.id).update(
                mapOf(
                    "featured" to !link.featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAppBotLink(linkId: String): Result<Unit> {
        val docPath = "app_bot_links/$linkId"
        return try {
            require(linkId.isNotBlank()) { "linkId required" }
            require(isCurrentUserVerifiedAdmin()) { "Admin privileges required." }
            db.collection("app_bot_links").document(linkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("tg://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
