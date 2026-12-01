package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerArray = JSONArray()
    currentUser?.providerData?.forEach { profile ->
        providerArray.put(
            JSONObject().apply {
                put("providerId", profile.providerId)
                put("displayName", profile.displayName)
                put("email", profile.email)
                put("photoUrl", profile.photoUrl?.toString())
            }
        )
    }

    val payload = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.value)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", currentUser?.uid)
                put("email", currentUser?.email)
                put("emailVerified", currentUser?.isEmailVerified)
                put("isAnonymous", currentUser?.isAnonymous)
                put("tenantId", currentUser?.tenantId)
                put("providerInfo", providerArray)
            }
        )
    }

    Log.e("FirestoreError", payload.toString(), error)
}
