package com.example.core

import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Logs structured non-PII diagnostic JSON for Firestore failures in debug builds only.
 * Release builds emit only a minimal operation/error-code marker without UIDs or raw exception payloads.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    if (!BuildConfig.DEBUG) {
        val codeName = (rootError as? FirebaseFirestoreException)?.code?.name
            ?: rootError.javaClass.simpleName
        val releaseSummary = "FirestoreError(op=${operationType.value}, code=$codeName)"
        Log.e("FirestoreError", releaseSummary)
        return releaseSummary
    }

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

enum class UserFacingError {
    NETWORK,
    PERMISSION_DENIED,
    CONFLICT_STATE,
    BACKEND_UNAVAILABLE,
    UNEXPECTED,
}

fun UserFacingError.toStringRes(): Int = when (this) {
    UserFacingError.NETWORK -> R.string.error_network
    UserFacingError.PERMISSION_DENIED -> R.string.error_permission_denied
    UserFacingError.CONFLICT_STATE -> R.string.error_conflict_state
    UserFacingError.BACKEND_UNAVAILABLE -> R.string.error_backend_unavailable
    UserFacingError.UNEXPECTED -> R.string.error_unexpected
}

fun mapThrowableToUserError(throwable: Throwable): UserFacingError {
    val causes = generateSequence(throwable) { it.cause }.toList()

    val functionsException = causes.filterIsInstance<FirebaseFunctionsException>().firstOrNull()
    if (functionsException != null) {
        return when (functionsException.code) {
            FirebaseFunctionsException.Code.UNAVAILABLE,
            FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> UserFacingError.NETWORK
            FirebaseFunctionsException.Code.PERMISSION_DENIED,
            FirebaseFunctionsException.Code.UNAUTHENTICATED -> UserFacingError.PERMISSION_DENIED
            FirebaseFunctionsException.Code.FAILED_PRECONDITION,
            FirebaseFunctionsException.Code.ALREADY_EXISTS -> UserFacingError.CONFLICT_STATE
            FirebaseFunctionsException.Code.NOT_FOUND,
            FirebaseFunctionsException.Code.UNIMPLEMENTED -> UserFacingError.BACKEND_UNAVAILABLE
            else -> UserFacingError.UNEXPECTED
        }
    }

    val firestoreException = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    return when (firestoreException?.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> UserFacingError.NETWORK
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> UserFacingError.PERMISSION_DENIED
        FirebaseFirestoreException.Code.FAILED_PRECONDITION,
        FirebaseFirestoreException.Code.ALREADY_EXISTS -> UserFacingError.CONFLICT_STATE
        else -> UserFacingError.UNEXPECTED
    }
}
