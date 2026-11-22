package com.fenji.scoretrace.data.repository

import android.content.Context
import android.util.Base64
import cn.authing.guard.AuthCallback
import cn.authing.guard.Authing
import cn.authing.guard.data.UserInfo
import cn.authing.guard.network.AuthClient
import com.fenji.scoretrace.BuildConfig
import com.fenji.scoretrace.data.local.UserPreferences
import com.fenji.scoretrace.data.model.AuthUser
import com.fenji.scoretrace.util.AppLogger
import com.fenji.scoretrace.util.isOnline
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** 账号相关错误：携带 Authing 返回的错误码 [code] 与提示 [message]。 */
class AuthException(val code: Int?, override val message: String) : Exception(message)

/**
 * 账号仓库：把 Authing Guard SDK 的回调式 `AuthClient` 封装成 suspend API。
 *
 * 登录态真源是 [UserPreferences] 里持久化的 [AuthUser]（登录写入、退出/注销清空），
 * 这样进程重启后 UI 也能立即恢复登录态，无需等待 SDK 的 `autoLogin`。
 * Token 由 SDK 自身以加密方式持久化，本仓库只额外镜像一份 access token 供续期判断使用。
 *
 * SDK 的磁盘缓存不区分 App ID，因此会话额外用 [BuildConfig.AUTHING_APP_ID] 做指纹：
 * 换了 Authing 用户池后旧会话自动作废，避免拿旧池的 token 冒充登录态。
 */
interface AuthRepository {

    /** 当前登录用户；null 表示未登录。登录/退出后通过 Flow 即时刷新。 */
    fun observeCurrentUser(): Flow<AuthUser?>

    /** 本地是否存在当前用户池的登录态（读 SDK 从磁盘恢复的用户，不发起网络请求）。 */
    fun isLoggedIn(): Boolean

    /**
     * 清掉不属于当前 Authing 用户池的历史会话。
     * SDK 的磁盘缓存不区分 App ID，换池后旧 token 对新池无效，必须先作废再让用户重新登录。
     */
    suspend fun dropStaleSession()

    /** access token 过期时用 refresh_token 续期；续期失败（refresh_token 也失效）则清空登录态。 */
    suspend fun refreshSessionIfNeeded()

    suspend fun sendSmsCode(phone: String): Result<Unit>

    suspend fun sendEmailCode(email: String): Result<Unit>

    suspend fun registerByPhoneCode(phone: String, code: String, password: String): Result<AuthUser>

    /** Authing 的邮箱验证码注册不接受密码（密码后续单独设置），故不带 password 参数。 */
    suspend fun registerByEmailCode(email: String, code: String): Result<AuthUser>

    suspend fun loginByPhoneCode(phone: String, code: String): Result<AuthUser>

    suspend fun loginByEmailCode(email: String, code: String): Result<AuthUser>

    suspend fun loginByPassword(account: String, password: String): Result<AuthUser>

    suspend fun logout(): Result<Unit>

    suspend fun deleteAccount(): Result<Unit>
}

@Singleton
class DefaultAuthRepository @Inject constructor(
    private val userPreferences: UserPreferences,
    private val gson: Gson,
    @param:ApplicationContext private val appContext: Context,
) : AuthRepository {

    /** 记录签发当前会话的 App ID（DataStore 读取是挂起的，首帧判断需要同步读）。 */
    private val sessionMarker =
        appContext.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)

    override fun observeCurrentUser(): Flow<AuthUser?> = userPreferences.authUserInfo.map { json ->
        json?.let { runCatching { gson.fromJson(it, AuthUser::class.java) }.getOrNull() }
    }

    override fun isLoggedIn(): Boolean =
        sessionBelongsToCurrentPool() && Authing.getCurrentUser() != null

    override suspend fun dropStaleSession() {
        if (sessionBelongsToCurrentPool()) return
        clearSession()
        AppLogger.i(TAG, "dropped session of previous authing app")
    }

    override suspend fun refreshSessionIfNeeded() {
        if (!isLoggedIn()) return
        val token = userPreferences.authToken.first()
        if (token != null && !isTokenExpired(token)) return
        // 离线时保留本地登录态：refresh 必然失败，踢回登录页反而让用户无法进入 App
        if (!appContext.isOnline()) return
        val refreshed = callAuth<UserInfo> { callback -> Authing.autoLogin(callback) }.getOrNull()
        if (refreshed == null) {
            AppLogger.w(TAG, "token refresh failed, sign out")
            clearSession()
            return
        }
        persistSession(refreshed.toAuthUser(), refreshed.getAccessToken() ?: token)
    }

    private fun sessionBelongsToCurrentPool(): Boolean =
        sessionMarker.getString(KEY_APP_ID, null) == BuildConfig.AUTHING_APP_ID

    /**
     * access token（JWT）本地解 exp 判断是否过期，提前 [TOKEN_EXPIRY_SKEW_MS] 续期避免请求途中断裂；
     * 解析失败按过期处理，宁多一次续期请求。
     */
    private fun isTokenExpired(token: String): Boolean {
        val payload = token.split('.').getOrNull(1) ?: return true
        val json = runCatching {
            String(
                Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP),
            )
        }.getOrNull() ?: return true
        val exp = runCatching { JSONObject(json).optLong("exp", 0L) }.getOrDefault(0L)
        return exp == 0L || exp * 1000L - TOKEN_EXPIRY_SKEW_MS <= System.currentTimeMillis()
    }

    override suspend fun sendSmsCode(phone: String): Result<Unit> =
        callAuth<Any> { callback -> AuthClient.sendSms(phone, callback) }.map { }

    override suspend fun sendEmailCode(email: String): Result<Unit> =
        callAuth<JSONObject> { callback -> AuthClient.sendEmail(email, EMAIL_SCENE, callback) }.map { }

    override suspend fun registerByPhoneCode(phone: String, code: String, password: String): Result<AuthUser> =
        loginSession { callback -> AuthClient.registerByPhoneCode(phone, code, password, callback) }

    override suspend fun registerByEmailCode(email: String, code: String): Result<AuthUser> =
        loginSession { callback -> AuthClient.registerByEmailCode(email, code, callback) }

    override suspend fun loginByPhoneCode(phone: String, code: String): Result<AuthUser> =
        loginSession { callback -> AuthClient.loginByPhoneCode(phone, code, callback) }

    override suspend fun loginByEmailCode(email: String, code: String): Result<AuthUser> =
        loginSession { callback -> AuthClient.loginByEmailCode(email, code, callback) }

    override suspend fun loginByPassword(account: String, password: String): Result<AuthUser> =
        loginSession { callback -> AuthClient.loginByAccount(account, password, callback) }

    /** 退出登录：无论 SDK 调用成败（如离线）都清空本地登录态，保证用户一定能退出。 */
    override suspend fun logout(): Result<Unit> {
        val result = callAuth<Any> { callback -> AuthClient.logout(callback) }.map { }
        clearSession()
        return result
    }

    /** 注销账号：成功后清空本地登录态（SDK 侧的用户已被删除）。 */
    override suspend fun deleteAccount(): Result<Unit> {
        val result = callAuth<JSONObject> { callback -> AuthClient.deleteAccount(callback) }.map { }
        if (result.isSuccess) clearSession()
        return result
    }

    /** 登录/注册共用：成功后落地登录态并返回领域用户。 */
    private suspend fun loginSession(block: (AuthCallback<UserInfo>) -> Unit): Result<AuthUser> =
        callAuth(block).mapCatching { userInfo ->
            val user = (userInfo ?: throw AuthException(null, "未获取到用户信息")).toAuthUser()
            persistSession(user, userInfo.getAccessToken())
            AppLogger.i(TAG, "login success userId=${user.id}")
            user
        }

    private suspend fun persistSession(user: AuthUser, token: String?) {
        userPreferences.setAuthToken(token)
        userPreferences.setAuthUserId(user.id)
        userPreferences.setAuthUserInfo(gson.toJson(user))
        sessionMarker.edit().putString(KEY_APP_ID, BuildConfig.AUTHING_APP_ID).apply()
    }

    private suspend fun clearSession() {
        userPreferences.clearAuth()
        sessionMarker.edit().clear().apply()
    }

    private fun UserInfo.toAuthUser(): AuthUser = AuthUser(
        id = getId() ?: getSub() ?: "",
        nickname = AuthUser.clean(getNickname() ?: getName() ?: getUsername()),
        phone = AuthUser.clean(getPhone_number()),
        email = AuthUser.clean(getEmail()),
        photo = AuthUser.clean(getPhoto() ?: getPicture()),
        createdAt = getCreated_at(),
    )

    /** 回调式 API → suspend。成功（code == 200）时返回 data（发送验证码等操作的 data 可能为 null）。 */
    private suspend fun <T> callAuth(block: (AuthCallback<T>) -> Unit): Result<T?> =
        suspendCancellableCoroutine { continuation ->
            block(object : AuthCallback<T> {
                override fun call(code: Int, message: String?, data: T?) {
                    if (!continuation.isActive) return
                    if (code == CODE_SUCCESS) {
                        continuation.resume(Result.success(data))
                    } else {
                        continuation.resume(
                            Result.failure(AuthException(code, errorText(code, message))),
                        )
                    }
                }
            })
        }

    private fun errorText(code: Int, message: String?): String =
        message?.takeIf { it.isNotBlank() } ?: "操作失败（错误码 $code）"

    private companion object {
        const val TAG = "Auth"
        const val CODE_SUCCESS = 200

        const val SESSION_PREFS = "auth_session"
        const val KEY_APP_ID = "authing_app_id"

        /** 续期提前量：access token 有效期 2 小时，剩 5 分钟即换新。 */
        const val TOKEN_EXPIRY_SKEW_MS = 5 * 60 * 1000L

        /** 邮箱验证码场景，与 Guard 内置 `GetEmailCodeButton` 的默认值一致。 */
        const val EMAIL_SCENE = "VERIFY_CODE"
    }
}
