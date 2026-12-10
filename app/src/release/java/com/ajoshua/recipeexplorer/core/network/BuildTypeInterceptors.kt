package com.ajoshua.recipeexplorer.core.network

import okhttp3.Interceptor

/** Release builds never log network traffic. */
fun buildTypeInterceptors(): List<Interceptor> = emptyList()
