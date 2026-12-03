package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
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

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("emailMasked", maskEmailForLogs(provider.email))
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("emailMasked", maskEmailForLogs(currentUser?.email))
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val sanitizedError = redactSensitivePii(rootError.message ?: rootError.toString())
    val errorInfoJson = JSONObject().apply {
        put("error", sanitizedError)
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

private val PAN_REGEX = Regex("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b")
private val AADHAAR_REGEX = Regex("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b")
private val IFSC_REGEX = Regex("\\b[A-Z]{4}0[A-Z0-9]{6}\\b")
private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}")
private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")

internal fun maskEmailForLogs(email: String?): String? {
    val clean = email?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val at = clean.indexOf('@')
    if (at <= 1) return "***"
    val local = clean.substring(0, at)
    val domain = clean.substring(at)
    return "${local.first()}***${local.last()}$domain"
}

internal fun redactSensitivePii(raw: String): String {
    return raw
        .replace(JWT_REGEX, "[REDACTED_TOKEN]")
        .replace(PAN_REGEX, "[REDACTED_PAN]")
        .replace(AADHAAR_REGEX, "[REDACTED_AADHAAR]")
        .replace(IFSC_REGEX, "[REDACTED_IFSC]")
        .replace(EMAIL_REGEX) { match -> maskEmailForLogs(match.value) ?: "[REDACTED_EMAIL]" }
}
