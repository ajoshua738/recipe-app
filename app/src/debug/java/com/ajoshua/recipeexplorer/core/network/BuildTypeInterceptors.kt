package com.ajoshua.recipeexplorer.core.network

import okhttp3.Interceptor
import okhttp3.logging.HttpLoggingInterceptor

/** Debug builds log request lines and bodies to Logcat. */
fun buildTypeInterceptors(): List<Interceptor> =
    listOf(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
