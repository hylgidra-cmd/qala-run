package com.dontstop.qalarun.data.auth

import okhttp3.Interceptor
import okhttp3.Response

interface TokenSource {
    val token: String?
}

class AuthInterceptor(
    private val tokens: () -> TokenSource,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = tokens().token
        if (token.isNullOrBlank() || request.header("Authorization") != null) {
            return chain.proceed(request)
        }
        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build(),
        )
    }
}
