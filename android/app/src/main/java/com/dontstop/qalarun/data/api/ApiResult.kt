package com.dontstop.qalarun.data.api

import com.dontstop.qalarun.di.ApiJson
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.HttpException

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val reason: ApiFailure) : ApiResult<Nothing>
}

sealed interface ApiFailure {
    data object Offline : ApiFailure
    data object Unauthorized : ApiFailure
    data object Unavailable : ApiFailure
    data class Rejected(val code: Int, val detail: String?) : ApiFailure
    data object Unexpected : ApiFailure
}

/** Reads FastAPI's error detail whether it is a plain string or a validation list. */
fun detailOf(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val root = runCatching { ApiJson.parseToJsonElement(raw) }.getOrNull() as? JsonObject ?: return null
    return when (val detail = root["detail"]) {
        is JsonPrimitive -> if (detail.isString) detail.contentOrNull else null
        is JsonArray -> detail
            .asSequence()
            .mapNotNull { (it as? JsonObject)?.get("msg") as? JsonPrimitive }
            .firstOrNull { it.isString }
            ?.contentOrNull
        else -> null
    }
}

suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    val failure = when (val code = e.code()) {
        401 -> ApiFailure.Unauthorized
        503 -> ApiFailure.Unavailable
        502, 504 -> ApiFailure.Offline
        in 400..499 -> ApiFailure.Rejected(code, detailOf(body))
        else -> ApiFailure.Unexpected
    }
    ApiResult.Failure(failure)
} catch (_: IOException) {
    ApiResult.Failure(ApiFailure.Offline)
} catch (_: SerializationException) {
    ApiResult.Failure(ApiFailure.Unexpected)
} catch (_: IllegalArgumentException) {
    ApiResult.Failure(ApiFailure.Unexpected)
}
