package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

enum class CauseCategory(val code: String, val labelEs: String) {
    COMUNIDAD("COMUNIDAD", "Comunidad"),
    SALUD("SALUD", "Salud"),
    EDUCACION("EDUCACION", "Educación"),
    MEDIO_AMBIENTE("MEDIO_AMBIENTE", "Ecología"),
    EMERGENCIA("EMERGENCIA", "Emergencia"),
    CULTURA("CULTURA", "Cultura");

    companion object {
        fun fromCode(raw: String): CauseCategory =
            entries.firstOrNull { it.code == raw } ?: COMUNIDAD
    }
}

enum class CoverPreset(
    val code: String,
    val labelEs: String,
    @DrawableRes val drawableRes: Int
) {
    COMMUNITY("COMMUNITY", "Comunidad y Huerta", R.drawable.img_cause_community),
    HEALTH("HEALTH", "Salud y Cuidados", R.drawable.img_cause_health),
    EDUCATION("EDUCATION", "Educación Abierta", R.drawable.img_cause_education),
    HERO("HERO", "Plaza Solidaria", R.drawable.img_auth_hero);

    companion object {
        fun fromCode(raw: String): CoverPreset =
            entries.firstOrNull { it.code == raw } ?: COMMUNITY
    }
}

enum class CampaignStatus(val code: String, val labelEs: String) {
    ACTIVE("ACTIVE", "Activa"),
    FUNDED("FUNDED", "Meta alcanzada"),
    CLOSED("CLOSED", "Finalizada");

    companion object {
        fun fromCode(raw: String): CampaignStatus =
            entries.firstOrNull { it.code == raw } ?: ACTIVE
    }
}

enum class CampaignVisibility(val code: String, val labelEs: String) {
    PUBLIC("PUBLIC", "Pública"),
    PAUSED("PAUSED", "Pausada");

    companion object {
        fun fromCode(raw: String): CampaignVisibility =
            entries.firstOrNull { it.code == raw } ?: PUBLIC
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val bio: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Campaign(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val title: String = "",
    val summary: String = "",
    val story: String = "",
    val category: String = CauseCategory.COMUNIDAD.code,
    val location: String = "",
    val coverPreset: String = CoverPreset.COMMUNITY.code,
    val goalCents: Long = 100000L,
    val raisedCents: Long = 0L,
    val supportersCount: Long = 0L,
    val visibility: String = CampaignVisibility.PUBLIC.code,
    val status: String = CampaignStatus.ACTIVE.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: CauseCategory
        get() = CauseCategory.fromCode(category)

    val coverPresetEnum: CoverPreset
        get() = CoverPreset.fromCode(coverPreset)

    val statusEnum: CampaignStatus
        get() = CampaignStatus.fromCode(status)

    val visibilityEnum: CampaignVisibility
        get() = CampaignVisibility.fromCode(visibility)

    val progressFraction: Float
        get() = if (goalCents <= 0L) 0f else (raisedCents.toFloat() / goalCents.toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = if (goalCents <= 0L) 0 else ((raisedCents * 100L) / goalCents).toInt().coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class Donation(
    @DocumentId val id: String = "",
    val campaignId: String = "",
    val campaignTitle: String = "",
    val donorId: String = "",
    val donorName: String = "",
    val anonymousDonor: Boolean = false,
    val amountCents: Long = 0L,
    val platformFeeCents: Long = 0L,
    val message: String? = null,
    val campaignVisibility: String = CampaignVisibility.PUBLIC.code,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Contribution(
    @DocumentId val id: String = "",
    val userId: String = "",
    val campaignId: String = "",
    val campaignTitle: String = "",
    val amountCents: Long = 0L,
    val platformFeeCents: Long = 0L,
    val message: String? = null,
    val anonymousDonor: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun formatEuros(cents: Long): String {
    val euros = cents / 100.0
    val localeEs = Locale("es", "ES")
    val formatter = NumberFormat.getNumberInstance(localeEs).apply {
        val hasRemainder = cents % 100L != 0L
        minimumFractionDigits = if (hasRemainder) 2 else 0
        maximumFractionDigits = if (hasRemainder) 2 else 0
    }
    return "${formatter.format(euros)} €"
}
