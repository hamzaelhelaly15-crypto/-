package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun isFirebaseInitialized(context: Context): Boolean {
    return try {
        val apps = FirebaseApp.getApps(context.applicationContext)
        if (apps.isNotEmpty()) {
            true
        } else {
            FirebaseApp.initializeApp(context.applicationContext) != null
        }
    } catch (t: Throwable) {
        Log.w(TAG, "FirebaseApp unavailable; running in offline-safe mode.", t)
        false
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appContext = context.applicationContext
        if (!isFirebaseInitialized(appContext)) {
            Log.w(TAG, "FirebaseApp not initialized (missing or invalid google-services.json). Skipping App Check.")
            return
        }

        val useDebug = BuildConfig.DEBUG || runCatching {
            val resId = appContext.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", appContext.packageName)
            resId == 0 || appContext.getString(resId).isBlank()
        }.getOrDefault(true)

        if (useDebug) {
            val debugToken = runCatching { intent?.getStringExtra(DEBUG_TOKEN_EXTRA) }.getOrNull()
            if (!debugToken.isNullOrEmpty()) {
                runCatching {
                    val persistenceKey = FirebaseApp.getInstance().persistenceKey
                    val prefs = appContext.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured successfully.")
                }.onFailure {
                    Log.w(TAG, "Skipped storing App Check debug secret.", it)
                }
            }

            runCatching {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed safely.")
            }.onFailure {
                Log.w(TAG, "Debug App Check provider skipped safely.", it)
            }
        } else {
            runCatching {
                val resId = appContext.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", appContext.packageName)
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                }
            }.onFailure {
                Log.w(TAG, "Recaptcha App Check failed to install; falling back to Debug App Check provider.", it)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize Firebase App Check safely; continuing without App Check.", t)
    }
}
