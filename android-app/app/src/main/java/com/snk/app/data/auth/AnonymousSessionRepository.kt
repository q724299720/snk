package com.snk.app.data.auth

import java.io.IOException
import retrofit2.HttpException

class AnonymousSessionRepository(
    private val api: AnonymousAuthApi,
    private val installationIdStore: InstallationIdStoreContract,
    private val hasPendingDrafts: suspend () -> Boolean,
) {
    suspend fun getCachedSessionFast(): AnonymousSession? {
        val installationId = installationIdStore.getOrCreateInstallationId()
        val cachedSession = installationIdStore.getCachedSession()
        return if (cachedSession != null && cachedSession.installationId == installationId) {
            cachedSession
        } else {
            null
        }
    }

    suspend fun ensureSession(): AnonymousSessionResult {
        val installationId = installationIdStore.getOrCreateInstallationId()

        return try {
            val response = api.initializeAnonymousUser(
                AnonymousAuthRequest(installationId = installationId),
            )
            val session = response.toSession()
            installationIdStore.saveSession(session)
            AnonymousSessionResult.Remote(session)
        } catch (exception: Exception) {
            val cachedSession = installationIdStore.getCachedSession()
            if (cachedSession != null && cachedSession.installationId == installationId) {
                AnonymousSessionResult.Cached(
                    session = cachedSession,
                    reason = exception.asUserFacingReason(),
                )
            } else {
                AnonymousSessionResult.Failure(exception.asUserFacingReason())
            }
        }
    }

    suspend fun getOrCreateRecoveryCode(userId: Long): RecoveryCodeResult {
        if (userId <= 0L) return RecoveryCodeResult.Failure("游客身份尚未初始化。")
        return try {
            val response = api.getOrCreateRecoveryCode(
                authorization = "Bearer ${installationIdStore.getOrCreateInstallationId()}",
                request = RecoveryCodeRequest(userId = userId),
            )
            RecoveryCodeResult.Success(response.recoveryCode)
        } catch (exception: HttpException) {
            when (exception.code()) {
                401, 403 -> RecoveryCodeResult.Failure("当前手机无法验证此账号，请在原手机上获取迁移码。")
                404 -> RecoveryCodeResult.Failure("服务端暂未升级到迁移码版本，请先更新服务端。")
                else -> RecoveryCodeResult.Failure("获取迁移码失败，请稍后重试。")
            }
        } catch (_: Exception) {
            RecoveryCodeResult.Failure("网络异常，暂时无法获取迁移码。")
        }
    }

    suspend fun recoverAccountByCode(recoveryCode: String): AnonymousSessionResult {
        val cleaned = recoveryCode.trim()
        if (cleaned.isBlank()) {
            return AnonymousSessionResult.Failure("请输入 8 位迁移码。")
        }
        return try {
            if (hasPendingDrafts()) {
                return AnonymousSessionResult.Failure("本机有待同步的记录或图片，请先在草稿中完成同步，再恢复账号。")
            }
            val installationId = installationIdStore.getOrCreateInstallationId()
            val response = api.recoverByCode(
                RecoverAccountRequest(
                    recoveryCode = cleaned,
                    installationId = installationId,
                ),
            )
            val session = response.toSession()
            installationIdStore.saveSession(session)
            AnonymousSessionResult.Remote(session)
        } catch (exception: HttpException) {
            when (exception.code()) {
                404 -> AnonymousSessionResult.Failure("未找到该迁移码，请检查是否输入有误。")
                400 -> AnonymousSessionResult.Failure("迁移码格式不正确（应为 8 位字母数字）。")
                409 -> AnonymousSessionResult.Failure("本机账号已有数据。请在空白账号的手机上恢复，或联系管理员迁移记录。")
                else -> AnonymousSessionResult.Failure("恢复账号失败，请稍后重试。")
            }
        } catch (_: Exception) {
            AnonymousSessionResult.Failure("无法连接服务端，请检查网络后重试。")
        }
    }
}

sealed interface RecoveryCodeResult {
    data class Success(val code: String) : RecoveryCodeResult
    data class Failure(val message: String) : RecoveryCodeResult
}

data class AnonymousSession(
    val userId: Long,
    val authProvider: String,
    val installationId: String,
    val newlyCreated: Boolean,
    val createdAt: String,
    val lastSeenAt: String,
)

sealed interface AnonymousSessionResult {
    data class Remote(val session: AnonymousSession) : AnonymousSessionResult
    data class Cached(val session: AnonymousSession, val reason: String) : AnonymousSessionResult
    data class Failure(val reason: String) : AnonymousSessionResult
}

private fun AnonymousAuthResponse.toSession(): AnonymousSession = AnonymousSession(
    userId = userId,
    authProvider = authProvider,
    installationId = installationId,
    newlyCreated = newlyCreated,
    createdAt = createdAt,
    lastSeenAt = lastSeenAt,
)

private fun Exception.asUserFacingReason(): String = when (this) {
    is IOException -> "网络不可用，已尝试回退到本地游客身份缓存。"
    is HttpException -> "服务端返回异常状态，已尝试回退到本地游客身份缓存。"
    else -> "游客身份初始化失败。"
}
