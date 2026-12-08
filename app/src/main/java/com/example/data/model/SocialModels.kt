package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SocialNetwork(
    val displayName: String,
    val packageName: String?,
    val maxChars: Int?,
    val shortCode: String
) {
    INSTAGRAM("Instagram", "com.instagram.android", 2200, "IG"),
    X_TWITTER("X (Twitter)", "com.twitter.android", 280, "X"),
    FACEBOOK("Facebook", "com.facebook.katana", 63206, "FB"),
    TIKTOK("TikTok", "com.zhiliaoapp.musically", 2200, "TT"),
    LINKEDIN("LinkedIn", "com.linkedin.android", 3000, "IN"),
    WHATSAPP("WhatsApp", "com.whatsapp", null, "WA"),
    TELEGRAM("Telegram", "org.telegram.messenger", 4096, "TG"),
    SHARE_ALL("Todas (Selector)", null, null, "SYS")
}

enum class PlanTier(
    val id: String,
    val title: String,
    val monthlyQuota: Int,
    val maxNetworksPerPost: Int,
    val priceLabel: String,
    val usdAmount: String,
    val description: String
) {
    FREE(
        id = "FREE",
        title = "Plan Gratuito",
        monthlyQuota = 5,
        maxNetworksPerPost = 2,
        priceLabel = "Gratis",
        usdAmount = "0.00",
        description = "5 publicaciones al mes • Hasta 2 redes por envío"
    ),
    PRO(
        id = "PRO",
        title = "Creador Pro",
        monthlyQuota = 50,
        maxNetworksPerPost = 5,
        priceLabel = "4.99 USD",
        usdAmount = "4.99",
        description = "50 publicaciones al mes • Hasta 5 redes por envío"
    ),
    AGENCY(
        id = "AGENCY",
        title = "Estudio / Agencia",
        monthlyQuota = 250,
        maxNetworksPerPost = 8,
        priceLabel = "14.99 USD",
        usdAmount = "14.99",
        description = "250 publicaciones al mes • Todas las redes disponibles"
    ),
    OWNER_UNLIMITED(
        id = "OWNER_UNLIMITED",
        title = "Propietario Ilimitado",
        monthlyQuota = Int.MAX_VALUE,
        maxNetworksPerPost = Int.MAX_VALUE,
        priceLabel = "Ilimitado",
        usdAmount = "0.00",
        description = "Uso sin límites y gestión de apps y bots"
    );

    companion object {
        fun fromId(raw: String?): PlanTier =
            entries.firstOrNull { it.id == raw } ?: FREE
    }
}

enum class CreditPack(
    val id: String,
    val title: String,
    val extraPosts: Int,
    val priceLabel: String,
    val usdAmount: String
) {
    PACK_15("PACK_15", "+15 Publicaciones", 15, "1.99 USD", "1.99"),
    PACK_50("PACK_50", "+50 Publicaciones", 50, "4.49 USD", "4.49"),
    PACK_150("PACK_150", "+150 Publicaciones", 150, "9.99 USD", "9.99")
}

enum class CryptoAsset(val code: String, val label: String) {
    USDT("USDT", "USDT"),
    TON("TON", "TON"),
    USDC("USDC", "USDC")
}

data class PendingCryptoInvoice(
    val invoiceId: Long,
    val itemId: String,
    val itemTitle: String,
    val isPlanUpgrade: Boolean,
    val asset: CryptoAsset,
    val usdAmount: String,
    val payUrl: String
)

enum class LinkCategory(val id: String, val label: String) {
    BOT("BOT", "Bot"),
    APP("APP", "App"),
    WEB("WEB", "Web / Herramienta");

    companion object {
        fun fromId(raw: String?): LinkCategory =
            entries.firstOrNull { it.id == raw } ?: BOT
    }
}

enum class PostStatus(val id: String, val label: String) {
    PUBLISHED("PUBLISHED", "Publicado"),
    DRAFT("DRAFT", "Borrador");

    companion object {
        fun fromId(raw: String?): PostStatus =
            entries.firstOrNull { it.id == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val displayName: String = "",
    val planTier: String = PlanTier.FREE.id,
    val postsUsedThisMonth: Long = 0L,
    val bonusCredits: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPostDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val caption: String = "",
    val hashtags: String = "",
    val networks: List<String> = emptyList(),
    val attachedImagePath: String? = null,
    val attachedLinkUrl: String? = null,
    val status: String = PostStatus.DRAFT.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppBotLinkDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val url: String = "",
    val category: String = LinkCategory.BOT.id,
    val featured: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class UserSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val isOwnerAdmin: Boolean,
    val isPreviewingPublicMode: Boolean = false,
    val planTier: PlanTier,
    val postsUsedThisMonth: Int,
    val bonusCredits: Int
) {
    val isEffectiveUnlimited: Boolean
        get() = isOwnerAdmin && !isPreviewingPublicMode

    val totalAvailableQuota: Int
        get() = if (isEffectiveUnlimited) Int.MAX_VALUE else planTier.monthlyQuota + bonusCredits

    val remainingPosts: Int
        get() = if (isEffectiveUnlimited) Int.MAX_VALUE else (totalAvailableQuota - postsUsedThisMonth).coerceAtLeast(0)

    val canPublish: Boolean
        get() = isEffectiveUnlimited || remainingPosts > 0

    val maxNetworksAllowed: Int
        get() = if (isEffectiveUnlimited) SocialNetwork.entries.size else planTier.maxNetworksPerPost
}
