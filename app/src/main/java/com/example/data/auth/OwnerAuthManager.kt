package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface OwnerAuthOutcome {
    data class Verified(val session: OwnerSession) : OwnerAuthOutcome
    data class NeedsEmailVerification(val email: String, val message: String) : OwnerAuthOutcome
    data class NeedsPasswordChange(val session: OwnerSession) : OwnerAuthOutcome
    data class RejectedNotOwner(val message: String) : OwnerAuthOutcome
    data class Cancelled(val message: String) : OwnerAuthOutcome
    data class Failure(val message: String) : OwnerAuthOutcome
}

object OwnerLockValidator {
    fun isStrongPassword(password: String): Boolean {
        if (password.length < 8) return false
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        return hasLetter && hasDigit
    }

    fun isAuthorizedOwner(claimedOwnerUid: String?, candidateUid: String, emailVerified: Boolean): Boolean {
        if (!emailVerified || candidateUid.isBlank()) return false
        return claimedOwnerUid.isNullOrBlank() || claimedOwnerUid == candidateUid
    }
}

class OwnerAuthManager(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val sessionStore: EncryptedSessionStore = EncryptedSessionStore(context)
) {
    private val appContext = context.applicationContext

    private fun ownerDocRef() = firestore.collection("appConfig").document("owner")

    fun loadCachedSession(): OwnerSession? = sessionStore.loadSession()

    /**
     * Resolves whether the owner can immediately open the app (either verified cached offline or online).
     */
    suspend fun resolveInitialSession(isOnline: Boolean): OwnerAuthOutcome? {
        val cached = sessionStore.loadSession()
        val firebaseUser = auth.currentUser

        if (!isOnline) {
            return cached?.let { OwnerAuthOutcome.Verified(it) }
        }

        if (firebaseUser != null) {
            return try {
                runCatching { firebaseUser.reload().await() }
                val provider = if (firebaseUser.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }) {
                    OwnerAuthProvider.GOOGLE
                } else {
                    OwnerAuthProvider.PASSWORD
                }
                claimOrVerifyOwner(firebaseUser, provider)
            } catch (_: Exception) {
                if (cached != null && cached.uid == firebaseUser.uid) {
                    OwnerAuthOutcome.Verified(cached)
                } else {
                    null
                }
            }
        }
        return cached?.let { OwnerAuthOutcome.Verified(it) }
    }

    suspend fun attemptAutoGoogleSignIn(credentialManager: CredentialManager): OwnerAuthOutcome? {
        val existing = auth.currentUser
        if (existing != null) {
            return resolveInitialSession(isOnline = true)
        }
        val clientId = runCatching { appContext.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return null
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return try {
            val cred = credentialManager.getCredential(appContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val res = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                val user = res.user ?: return null
                claimOrVerifyOwner(user, OwnerAuthProvider.GOOGLE)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInWithGoogle(
        activityContext: Context,
        credentialManager: CredentialManager
    ): OwnerAuthOutcome {
        val clientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return OwnerAuthOutcome.Failure("إعدادات Google Sign-In غير مكتملة في المشروع.")
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        return try {
            val activity = activityContext as? Activity
                ?: return OwnerAuthOutcome.Failure("تعذر فتح نافذة تسجيل دخول Google.")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                val user = result.user ?: return OwnerAuthOutcome.Failure("تعذر استرداد بيانات حساب Google.")
                claimOrVerifyOwner(user, OwnerAuthProvider.GOOGLE)
            } else {
                OwnerAuthOutcome.Failure("نوع بيانات اعتماد غير متوقع من Google.")
            }
        } catch (_: GetCredentialCancellationException) {
            OwnerAuthOutcome.Cancelled("تم إلغاء تسجيل الدخول بحساب Google.")
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            OwnerAuthOutcome.Failure(mapAuthError(e))
        }
    }

    suspend fun registerOwnerWithEmail(
        email: String,
        password: String
    ): OwnerAuthOutcome {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return OwnerAuthOutcome.Failure("يرجى إدخال بريد إلكتروني صحيح.")
        }
        if (password.length < 6) {
            return OwnerAuthOutcome.Failure("كلمة المرور يجب أن لا تقل عن 6 أحرف أو أرقام.")
        }
        return try {
            val createResult = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = createResult.user
                ?: return OwnerAuthOutcome.Failure("تعذر إنشاء حساب المالك.")

            val existingOwnerSnap = runCatching { ownerDocRef().get().await() }.getOrNull()
            val claimedUid = existingOwnerSnap?.takeIf { it.exists() }?.getString("ownerUid")
            if (!claimedUid.isNullOrBlank() && claimedUid != user.uid) {
                runCatching { user.delete().await() }
                auth.signOut()
                return OwnerAuthOutcome.RejectedNotOwner(
                    "النظام مقفل لمالك واحد مسجل مسبقاً. لا يُسمح بإنشاء حساب مالك آخر."
                )
            }

            if (!user.isEmailVerified) {
                runCatching { user.sendEmailVerification().await() }
            }
            claimOrVerifyOwner(user, OwnerAuthProvider.PASSWORD)
        } catch (e: Exception) {
            Log.e(TAG, "Email registration failed", e)
            OwnerAuthOutcome.Failure(mapAuthError(e))
        }
    }

    suspend fun signInWithEmail(email: String, password: String): OwnerAuthOutcome {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return OwnerAuthOutcome.Failure("يرجى إدخال البريد الإلكتروني وكلمة المرور.")
        }
        return try {
            val res = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = res.user ?: return OwnerAuthOutcome.Failure("تعذر التحقق من الحساب.")
            runCatching { user.reload().await() }
            claimOrVerifyOwner(user, OwnerAuthProvider.PASSWORD)
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed", e)
            OwnerAuthOutcome.Failure(mapAuthError(e))
        }
    }

    suspend fun refreshVerificationAndContinue(): OwnerAuthOutcome {
        val user = auth.currentUser ?: return OwnerAuthOutcome.Failure("لا توجد جلسة نشطة حالياً.")
        return try {
            user.reload().await()
            val provider = if (user.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }) {
                OwnerAuthProvider.GOOGLE
            } else {
                OwnerAuthProvider.PASSWORD
            }
            claimOrVerifyOwner(user, provider)
        } catch (e: Exception) {
            OwnerAuthOutcome.Failure(mapAuthError(e))
        }
    }

    suspend fun resendVerificationEmail(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("يرجى تسجيل الدخول أولاً."))
        return try {
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthError(e)))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("أدخل البريد الإلكتروني الصحيح لاستعادة كلمة المرور."))
        }
        return try {
            auth.sendPasswordResetEmail(cleanEmail).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthError(e)))
        }
    }

    suspend fun updateOwnerPassword(newPassword: String): OwnerAuthOutcome {
        if (newPassword.length < 6) {
            return OwnerAuthOutcome.Failure("كلمة المرور الجديدة يجب أن لا تقل عن 6 أحرف أو أرقام.")
        }
        val user = auth.currentUser ?: return OwnerAuthOutcome.Failure("يرجى الاتصال بالإنترنت لتحديث كلمة المرور.")
        return try {
            user.updatePassword(newPassword).await()
            val updatedSession = (sessionStore.loadSession() ?: OwnerSession(
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty().ifBlank { "المالك" },
                authProvider = OwnerAuthProvider.PASSWORD,
                emailVerified = user.isEmailVerified,
                mustChangePassword = false,
                lastVerifiedAtMillis = System.currentTimeMillis()
            )).copy(mustChangePassword = false, lastVerifiedAtMillis = System.currentTimeMillis())
            sessionStore.saveSession(updatedSession)
            OwnerAuthOutcome.Verified(updatedSession)
        } catch (e: Exception) {
            OwnerAuthOutcome.Failure(mapAuthError(e))
        }
    }

    private suspend fun claimOrVerifyOwner(
        user: FirebaseUser,
        provider: OwnerAuthProvider
    ): OwnerAuthOutcome {
        val docRef = ownerDocRef()
        return try {
            val snap = runCatching { docRef.get().await() }.getOrNull()
            if (snap != null && snap.exists()) {
                val claimedUid = snap.getString("ownerUid")
                if (!claimedUid.isNullOrBlank() && claimedUid != user.uid) {
                    auth.signOut()
                    sessionStore.clearSession()
                    return OwnerAuthOutcome.RejectedNotOwner(
                        "هذا النظام مخصص لحساب المالك الوحيد فقط (${snap.getString("ownerEmail").orEmpty()}). تم منع الدخول."
                    )
                }
            } else if (user.isEmailVerified) {
                val claimMap = mapOf(
                    "ownerUid" to user.uid,
                    "ownerEmail" to (user.email.orEmpty().ifBlank { "owner@nationallogistics.local" }),
                    "authProvider" to provider.name,
                    "mustChangePassword" to false,
                    "claimedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                runCatching { docRef.set(claimMap).await() }
            }

            val session = OwnerSession(
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty().ifBlank { "المالك" },
                authProvider = provider,
                emailVerified = user.isEmailVerified,
                mustChangePassword = false,
                lastVerifiedAtMillis = System.currentTimeMillis()
            )
            sessionStore.saveSession(session)
            OwnerAuthOutcome.Verified(session)
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                // If cloud rejects due to another claimed owner, verify or allow verified-pending local mode
                if (!user.isEmailVerified) {
                    val session = OwnerSession(
                        uid = user.uid,
                        email = user.email.orEmpty(),
                        displayName = user.displayName.orEmpty().ifBlank { "المالك" },
                        authProvider = provider,
                        emailVerified = false,
                        mustChangePassword = false,
                        lastVerifiedAtMillis = System.currentTimeMillis()
                    )
                    sessionStore.saveSession(session)
                    OwnerAuthOutcome.Verified(session)
                } else {
                    auth.signOut()
                    sessionStore.clearSession()
                    OwnerAuthOutcome.RejectedNotOwner("لا يملك هذا الحساب صلاحية المالك الوحيد للنظام.")
                }
            } else {
                OwnerAuthOutcome.Failure(mapAuthError(e))
            }
        } catch (e: Exception) {
            OwnerAuthOutcome.Failure(mapAuthError(e))
        }
    }

    suspend fun signOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            auth.signOut()
            sessionStore.clearSession()
        }
    }

    private fun mapAuthError(e: Exception): String {
        val authCode = (e as? FirebaseAuthException)?.errorCode
        val msg = e.localizedMessage.orEmpty()
        return when {
            authCode == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "الدخول بالبريد الإلكتروني غير مفعّل في إعدادات Firebase؛ استخدم «الدخول السريع بحساب Google» أو فعّل Email/Password من Firebase Console."
            authCode == "ERROR_EMAIL_ALREADY_IN_USE" ->
                "هذا البريد الإلكتروني مسجل مسبقاً. اضغط «دخول بالبريد» لتسجيل الدخول مباشرة."
            authCode == "ERROR_WRONG_PASSWORD" || authCode == "ERROR_INVALID_CREDENTIAL" ->
                "البريد الإلكتروني أو كلمة المرور غير صحيحة."
            authCode == "ERROR_USER_NOT_FOUND" ->
                "لا يوجد حساب مسجل بهذا البريد؛ يمكنك إنشاء حساب المالك مباشرة."
            authCode == "ERROR_WEAK_PASSWORD" ->
                "كلمة المرور قصيرة جداً. استخدم 6 أحرف أو أرقام على الأقل."
            authCode == "ERROR_REQUIRES_RECENT_LOGIN" ->
                "لأمانك، يرجى تسجيل الدخول مجدداً ثم إعادة تغيير كلمة المرور."
            authCode == "ERROR_NETWORK_REQUEST_FAILED" ->
                "لا يوجد اتصال بالإنترنت حالياً."
            else -> msg.ifBlank { "تعذر إتمام تسجيل الدخول، يرجى المحاولة مجدداً." }
        }
    }

    companion object {
        private const val TAG = "OwnerAuthManager"
    }
}
