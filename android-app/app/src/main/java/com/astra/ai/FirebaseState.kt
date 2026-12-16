package com.astra.ai

import android.content.Context
import com.google.firebase.FirebaseApp

/** google-services.json ke bina Firebase init nahi hota; tab app crash na kare. */
object FirebaseState {
    fun isReady(context: Context): Boolean =
        BuildConfig.FIREBASE_CONFIGURED && runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
}
