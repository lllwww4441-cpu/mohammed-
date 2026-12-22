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
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseNetworkException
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
        val buildConfigId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (buildConfigId.isValidWebClientId()) return buildConfigId
        if (buildConfigId.isNotEmpty()) {
            Log.w(TAG, "Google Sign-In configuration invalid: BuildConfig client ID format")
        }

        val resourceId = runCatching {
            val resourceId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resourceId == 0) "" else context.getString(resourceId).trim()
        }.getOrNull().orEmpty()
        if (resourceId.isValidWebClientId()) return resourceId

        Log.w(TAG, "Google Sign-In configuration missing: no valid web client ID")
        return null
    }

    private fun String.isValidWebClientId(): Boolean =
        endsWith(".apps.googleusercontent.com") &&
            substringBefore(".apps.googleusercontent.com").isNotBlank()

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
        webClientId(context) != null && firebaseAuth(context) != null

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
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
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
            onAuthError("إعداد تسجيل Google غير مكتمل. أضف GOOGLE_WEB_CLIENT_ID صحيحًا أو ملف google-services.json.")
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
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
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
