package com.snk.app.data.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface AnonymousAuthApi {
    @POST("/api/auth/anonymous")
    suspend fun initializeAnonymousUser(
        @Body request: AnonymousAuthRequest,
    ): AnonymousAuthResponse

    @POST("/api/auth/recovery-code")
    suspend fun getOrCreateRecoveryCode(
        @Header("Authorization") authorization: String,
        @Body request: RecoveryCodeRequest,
    ): RecoveryCodeResponse

    @POST("/api/auth/recover")
    suspend fun recoverByCode(
        @Body request: RecoverAccountRequest,
    ): AnonymousAuthResponse
}

@Serializable
data class AnonymousAuthRequest(
    @SerialName("installationId")
    val installationId: String,
)

@Serializable
data class RecoveryCodeRequest(
    @SerialName("userId")
    val userId: Long,
)

@Serializable
data class RecoveryCodeResponse(
    @SerialName("userId")
    val userId: Long,
    @SerialName("recoveryCode")
    val recoveryCode: String,
)

@Serializable
data class RecoverAccountRequest(
    @SerialName("recoveryCode")
    val recoveryCode: String,
    @SerialName("installationId")
    val installationId: String,
)

@Serializable
data class AnonymousAuthResponse(
    @SerialName("userId")
    val userId: Long,
    @SerialName("authProvider")
    val authProvider: String,
    @SerialName("installationId")
    val installationId: String,
    @SerialName("newlyCreated")
    val newlyCreated: Boolean,
    @SerialName("createdAt")
    val createdAt: String,
    @SerialName("lastSeenAt")
    val lastSeenAt: String,
)
