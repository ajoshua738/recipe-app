package com.ajoshua.recipeexplorer.core.database

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Converters {
    private val listSerializer = ListSerializer(String.serializer())

    @TypeConverter
    fun fromList(value: List<String>): String = Json.encodeToString(listSerializer, value)

    @TypeConverter
    fun toList(value: String): List<String> =
        runCatching { Json.decodeFromString(listSerializer, value) }.getOrDefault(emptyList())
}
