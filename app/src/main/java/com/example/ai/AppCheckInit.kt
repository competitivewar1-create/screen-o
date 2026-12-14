package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val META_PREFS = "atelier_appcheck_meta"
private const val KEY_HAS_HARNESS_DEBUG_TOKEN = "has_harness_debug_token"
private const val KEY_USE_DEVICE_DEBUG_TOKEN = "use_device_debug_token"
private const val KEY_ACTIVE_PROVIDER_LABEL = "active_provider_label"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PROJECT_ID_RES = "project_id"
private const val GOOGLE_APP_ID_RES = "google_app_id"

data class AppCheckStatusInfo(
    val firebaseInitialized: Boolean,
    val hasGoogleAppId: Boolean,
    val hasRecaptchaKey: Boolean,
    val projectId: String,
    val providerLabel: String,
    val isHarnessToken: Boolean,
    val useDeviceDebugToken: Boolean,
    val deviceDebugToken: String,
)

private fun readStringResource(context: Context, name: String): String {
    val resId = context.resources.getIdentifier(name, "string", context.packageName)
    return if (resId != 0) runCatching { context.getString(resId).trim() }.getOrDefault("") else ""
}

private fun ensureFirebaseApp(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    return if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    } else {
        runCatching { FirebaseApp.getInstance() }.getOrNull()
    }
}

fun getAppCheckStatus(context: Context): AppCheckStatusInfo {
    val appContext = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseApp(appContext)
    val metaPrefs = appContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
    val googleAppId = readStringResource(appContext, GOOGLE_APP_ID_RES)
    val recaptchaKey = readStringResource(appContext, RECAPTCHA_SITE_KEY_RES)
    val projectId = readStringResource(appContext, PROJECT_ID_RES)
    val isHarness = metaPrefs.getBoolean(KEY_HAS_HARNESS_DEBUG_TOKEN, false)
    val useDevice = metaPrefs.getBoolean(KEY_USE_DEVICE_DEBUG_TOKEN, false)
    val token = if (firebaseApp != null) {
        val prefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
            Context.MODE_PRIVATE
        )
        prefs.getString(DEBUG_SECRET_KEY, "").orEmpty()
    } else {
        ""
    }
    val label = metaPrefs.getString(KEY_ACTIVE_PROVIDER_LABEL, "").orEmpty().ifBlank {
        when {
            isHarness -> "Debug (Harness)"
            useDevice -> "Debug (Device Token)"
            recaptchaKey.isNotBlank() -> "reCAPTCHA Enterprise"
            else -> "Debug (Fallback)"
        }
    }
    return AppCheckStatusInfo(
        firebaseInitialized = firebaseApp != null,
        hasGoogleAppId = googleAppId.isNotBlank(),
        hasRecaptchaKey = recaptchaKey.isNotBlank(),
        projectId = projectId,
        providerLabel = label,
        isHarnessToken = isHarness,
        useDeviceDebugToken = useDevice,
        deviceDebugToken = token
    )
}

fun getOrCreateDeviceDebugToken(context: Context): String {
    val appContext = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseApp(appContext) ?: return ""
    val prefs = appContext.getSharedPreferences(
        "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
        Context.MODE_PRIVATE
    )
    val existing = prefs.getString(DEBUG_SECRET_KEY, "").orEmpty().trim()
    if (existing.isNotEmpty()) return existing
    val generated = UUID.randomUUID().toString()
    prefs.edit().putString(DEBUG_SECRET_KEY, generated).commit()
    return generated
}

fun setCustomDeviceDebugToken(context: Context, rawToken: String): Boolean {
    val cleaned = rawToken.trim()
    if (cleaned.isEmpty()) return false
    val appContext = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseApp(appContext) ?: return false
    val prefs = appContext.getSharedPreferences(
        "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
        Context.MODE_PRIVATE
    )
    return prefs.edit().putString(DEBUG_SECRET_KEY, cleaned).commit()
}

fun setUseDeviceDebugTokenMode(context: Context, enabled: Boolean): AppCheckStatusInfo {
    val appContext = context.applicationContext ?: context
    val metaPrefs = appContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
    metaPrefs.edit().putBoolean(KEY_USE_DEVICE_DEBUG_TOKEN, enabled).commit()
    if (enabled) {
        getOrCreateDeviceDebugToken(appContext)
    }
    configureAppCheck(appContext, null)
    return getAppCheckStatus(appContext)
}

suspend fun testAppCheckToken(context: Context): Result<String> {
    val appContext = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseApp(appContext)
        ?: return Result.failure(IllegalStateException("FirebaseApp not initialized (google-services.json missing in APK)."))
    return try {
        withTimeout(12_000L) {
            suspendCancellableCoroutine { cont ->
                FirebaseAppCheck.getInstance(firebaseApp)
                    .getAppCheckToken(true)
                    .addOnSuccessListener { tokenResult ->
                        val tok = tokenResult.token
                        if (cont.isActive) {
                            if (tok.isNotBlank()) {
                                cont.resume(Result.success(tok))
                            } else {
                                cont.resume(Result.failure(IllegalStateException("App Check returned an empty token.")))
                            }
                        }
                    }
                    .addOnFailureListener { exc ->
                        if (cont.isActive) {
                            cont.resume(Result.failure(exc))
                        }
                    }
            }
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appContext = context.applicationContext ?: context
        val firebaseApp = ensureFirebaseApp(appContext)
        if (firebaseApp == null) {
            Log.e(TAG, "FirebaseApp.initializeApp returned null; google_app_id resource is missing from this APK build.")
            return
        }

        val recaptchaSiteKey = readStringResource(appContext, RECAPTCHA_SITE_KEY_RES)
        val metaPrefs = appContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_HAS_HARNESS_DEBUG_TOKEN, true)
                    .putString(KEY_ACTIVE_PROVIDER_LABEL, "Debug (Harness)")
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with harness token.")
            } else if (metaPrefs.getBoolean(KEY_HAS_HARNESS_DEBUG_TOKEN, false)) {
                metaPrefs.edit()
                    .putString(KEY_ACTIVE_PROVIDER_LABEL, "Debug (Harness)")
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with persisted harness token.")
            } else if (metaPrefs.getBoolean(KEY_USE_DEVICE_DEBUG_TOKEN, false)) {
                getOrCreateDeviceDebugToken(appContext)
                metaPrefs.edit()
                    .putString(KEY_ACTIVE_PROVIDER_LABEL, "Debug (Device Token)")
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with device debug token.")
            } else if (recaptchaSiteKey.isNotBlank()) {
                val persistenceKey = firebaseApp.persistenceKey
                appContext.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
                    .edit()
                    .remove(DEBUG_SECRET_KEY)
                    .commit()
                metaPrefs.edit()
                    .putString(KEY_ACTIVE_PROVIDER_LABEL, "reCAPTCHA Enterprise")
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(recaptchaSiteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed (no harness/device token).")
            } else {
                Log.w(TAG, "No debug token or recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
                getOrCreateDeviceDebugToken(appContext)
                metaPrefs.edit()
                    .putString(KEY_ACTIVE_PROVIDER_LABEL, "Debug (Fallback — no reCAPTCHA key)")
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        } else {
            if (recaptchaSiteKey.isNotBlank()) {
                metaPrefs.edit()
                    .putString(KEY_ACTIVE_PROVIDER_LABEL, "reCAPTCHA Enterprise")
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(recaptchaSiteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
