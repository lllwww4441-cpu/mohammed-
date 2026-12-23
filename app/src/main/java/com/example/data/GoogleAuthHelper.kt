package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.google.firebase.FirebaseNetworkException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser?.takeIf {
            !it.email.isNullOrBlank() && it.isEmailVerified
        })
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuth"

    fun isInternetAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun webClientId(context: Context): String? {
        val configuredId = runCatching {
            context.getString(R.string.default_web_client_id).trim()
        }.onFailure {
            Log.w(TAG, "Google Sign-In client ID resource unavailable")
        }.getOrNull()
        if (configuredId.isValidWebClientId()) return configuredId

        val generatedResourceId = runCatching {
            val resourceId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resourceId == 0) null else context.getString(resourceId).trim()
        }.onFailure {
            Log.w(TAG, "Google Services generated client ID resource unavailable")
        }.getOrNull()
        if (generatedResourceId.isValidWebClientId()) return generatedResourceId

        Log.w(TAG, "Google Sign-In configuration missing: no valid web client ID resource")
        return null
    }

    private fun String?.isValidWebClientId(): Boolean {
        val value = this?.trim().orEmpty()
        return value.endsWith(".apps.googleusercontent.com") &&
            value.substringBefore(".apps.googleusercontent.com").isNotBlank()
    }

    private fun firebaseAuth(context: Context): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                Log.w(TAG, "Google Sign-In configuration missing: FirebaseApp is not initialized")
                null
            } else {
                FirebaseAuth.getInstance(FirebaseApp.getInstance())
            }
        } catch (_: IllegalStateException) {
            Log.w(TAG, "Google Sign-In configuration missing: FirebaseApp is not initialized")
            null
        }
    }

    fun authStateFlow(context: Context): Flow<FirebaseUser?> =
        firebaseAuth(context)?.authStateFlow() ?: kotlinx.coroutines.flow.flowOf(null)

    fun isFirebaseConfigured(context: Context): Boolean =
        firebaseAuth(context) != null

    fun isGoogleConfigured(context: Context): Boolean =
        webClientId(context) != null && firebaseAuth(context) != null

    private fun authErrorMessage(error: Exception): String = when {
        error is FirebaseNetworkException || error is IOException ->
            "تعذر الاتصال بخدمة المصادقة. تحقق من الإنترنت ثم أعد المحاولة."
        error is FirebaseAuthException -> when (error.errorCode) {
            "ERROR_INVALID_EMAIL" -> "صيغة البريد الإلكتروني غير صحيحة."
            "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" ->
                "البريد الإلكتروني أو كلمة المرور غير صحيحة."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "هذا البريد مسجّل مسبقًا. سجّل الدخول بدل إنشاء حساب جديد."
            "ERROR_WEAK_PASSWORD" -> "كلمة المرور ضعيفة؛ استخدم 6 أحرف على الأقل."
            "ERROR_TOO_MANY_REQUESTS" -> "محاولات كثيرة. انتظر قليلًا ثم أعد المحاولة."
            else -> "تعذر إكمال المصادقة (${error.errorCode})."
        }
        else -> "تعذر إكمال المصادقة. تحقق من البيانات وحاول مجددًا."
    }

    fun signInWithEmail(
        context: Context,
        scope: CoroutineScope,
        email: String,
        password: String,
        onSuccess: (FirebaseUser) -> Unit,
        onError: (String) -> Unit
    ) {
        val auth = firebaseAuth(context) ?: run {
            onError("Firebase غير مهيأ. أضف google-services.json المطابق للتطبيق.")
            return
        }
        scope.launch {
            try {
                val user = auth.signInWithEmailAndPassword(email.trim(), password).await().user
                if (user == null) {
                    onError("تعذر إكمال تسجيل الدخول.")
                } else if (!hasVerifiedEmail(user)) {
                    try {
                        user.sendEmailVerification().await()
                    } catch (e: CancellationException) {
                        auth.signOut()
                        throw e
                    } catch (e: Exception) {
                        auth.signOut()
                        throw e
                    }
                    auth.signOut()
                    onError("تحقق من بريدك الإلكتروني عبر رابط التفعيل ثم أعد تسجيل الدخول.")
                } else {
                    onSuccess(user)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSignInFailure(e)
                onError(authErrorMessage(e))
            }
        }
    }

    fun createEmailAccount(
        context: Context,
        scope: CoroutineScope,
        email: String,
        password: String,
        onVerificationSent: () -> Unit,
        onError: (String) -> Unit
    ) {
        val auth = firebaseAuth(context) ?: run {
            onError("Firebase غير مهيأ. أضف google-services.json المطابق للتطبيق.")
            return
        }
        scope.launch {
            var accountCreated = false
            try {
                val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user
                    ?: error("تعذر إنشاء الحساب.")
                accountCreated = true
                user.sendEmailVerification().await()
                auth.signOut()
                onVerificationSent()
            } catch (e: CancellationException) {
                if (accountCreated) auth.signOut()
                throw e
            } catch (e: Exception) {
                if (accountCreated) auth.signOut()
                reportSignInFailure(e)
                onError(
                    if (accountCreated) {
                        "أُنشئ الحساب، لكن تعذر إرسال رابط التفعيل. تحقق من الاتصال ثم أعد تسجيل الدخول لإعادة الإرسال."
                    } else {
                        authErrorMessage(e)
                    }
                )
            }
        }
    }

    fun sendPasswordReset(
        context: Context,
        scope: CoroutineScope,
        email: String,
        onSent: () -> Unit,
        onError: (String) -> Unit
    ) {
        val auth = firebaseAuth(context) ?: run {
            onError("Firebase غير مهيأ. أضف google-services.json المطابق للتطبيق.")
            return
        }
        scope.launch {
            try {
                auth.sendPasswordResetEmail(email.trim()).await()
                onSent()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSignInFailure(e)
                onError(authErrorMessage(e))
            }
        }
    }

    private fun reportSignInFailure(error: Exception) {
        when (error) {
            is FirebaseNetworkException, is IOException ->
                Log.w(TAG, "Google Sign-In network failure")
            is FirebaseAuthException ->
                Log.w(TAG, "Google Sign-In token/provider failure: ${error.errorCode}")
            is GetCredentialException ->
                Log.w(TAG, "Google Sign-In credential provider failure: ${error.javaClass.simpleName}")
            else ->
                Log.w(TAG, "Google Sign-In failure: ${error.javaClass.simpleName}")
        }
    }

    private fun hasVerifiedEmail(user: FirebaseUser): Boolean =
        !user.email.isNullOrBlank() && user.isEmailVerified

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val clientId = webClientId(context)
        val auth = firebaseAuth(context)
        if (clientId == null || auth == null) {
            onUnauthenticated()
            return
        }
        val existing = auth.currentUser
        if (existing != null) {
            if (hasVerifiedEmail(existing)) onAuthSuccess(existing) else onUnauthenticated()
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCredential = GoogleIdTokenCredential.createFrom(cred.data)
                    if (googleCredential.id.isBlank()) {
                        onUnauthenticated()
                        return@launch
                    }
                    val token = googleCredential.idToken
                    val result = auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null && hasVerifiedEmail(user)) onAuthSuccess(user) else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSignInFailure(e)
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = webClientId(context)
        if (clientId == null) {
            onAuthError("إعداد تسجيل Google غير مكتمل. تحقق من ملف google-services.json وموارد Google Services.")
            return
        }
        val auth = firebaseAuth(context)
        if (auth == null) {
            onAuthError("Firebase غير مهيأ. أضف google-services.json الصحيح في app/.")
            return
        }
        val activity = context.findActivity() ?: run {
            onAuthError("تعذر فتح نافذة تسجيل الدخول بحساب Google")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCredential = GoogleIdTokenCredential.createFrom(cred.data)
                    if (googleCredential.id.isBlank()) {
                        onAuthError("لم يُرجع Google عنوان البريد الإلكتروني للحساب.")
                        return@launch
                    }
                    val token = googleCredential.idToken
                    val result = auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null && hasVerifiedEmail(user)) {
                        onAuthSuccess(user)
                    } else if (user != null) {
                        auth.signOut()
                        onAuthError("يجب استخدام حساب Google ببريد إلكتروني موثّق.")
                    } else {
                        onAuthError("تعذر إتمام المصادقة بحساب Google")
                    }
                } else {
                    onAuthError("نوع بيانات الاعتماد غير مدعوم")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.i(TAG, "Google Sign-In cancelled by user")
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportSignInFailure(e)
                val message = when (e) {
                    is FirebaseNetworkException, is IOException ->
                        "تعذر الاتصال بخدمة تسجيل الدخول. تحقق من الإنترنت ثم أعد المحاولة."
                    is FirebaseAuthException ->
                        "رفض Firebase رمز الدخول أو إعداد مزود Google (${e.errorCode})."
                    is GetCredentialException ->
                        "تعذر الحصول على بيانات اعتماد Google من الجهاز."
                    else -> "فشل تسجيل الدخول بحساب Google. تحقق من إعدادات Google وFirebase."
                }
                onAuthError(message)
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear Google credential state")
                } finally {
                    runCatching { FirebaseAuth.getInstance().signOut() }
                    onComplete()
                }
            }
        }
    }
}
