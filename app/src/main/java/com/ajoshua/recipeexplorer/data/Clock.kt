package com.ajoshua.recipeexplorer.data

import javax.inject.Inject

fun interface Clock {
    fun now(): Long
}

class SystemClock @Inject constructor() : Clock {
    override fun now(): Long = System.currentTimeMillis()
}
