package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val globalReductionPct: Int = 12,
    val tppReductionPct: Int = 18,
    val fppReductionPct: Int = 26,
    val scopeReductionPct: Int = 30,
    val recoilBalancePct: Int = 24,
    val gyroBoost500: Boolean = false,
    val gyroBoostTarget: Int = 500,
    val targetHz: Int = 120,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudPrefs(
    val userId: String = "",
    val targetHz: Int = 120,
    val lockRefreshRate: Boolean = true,
    val sustainedPerformance: Boolean = true,
    val performanceHintEnabled: Boolean = true,
    val thermalGuardEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
