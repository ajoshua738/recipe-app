package com.ajoshua.recipeexplorer.testutil

import com.ajoshua.recipeexplorer.core.network.RecipeApi
import com.ajoshua.recipeexplorer.core.network.RecipesPageDto
import kotlinx.coroutines.CompletableDeferred
import java.io.IOException

/** Serves [total] numbered recipes; can fail, or hold calls until [gate] completes. */
class FakeRecipeApi(var total: Int = 25) : RecipeApi {

    val feedCalls = mutableListOf<Int>()
    val searchCalls = mutableListOf<Pair<String, Int>>()
    var failWith: Exception? = null
    var gate: CompletableDeferred<Unit>? = null
    var searchIndex: (String) -> List<Int> = { q -> (1..total).filter { "recipe $it".contains(q.lowercase()) } }

    override suspend fun getRecipes(limit: Int, skip: Int): RecipesPageDto {
        feedCalls += skip
        gate?.await()
        failWith?.let { throw it }
        val ids = (skip + 1..minOf(skip + limit, total)).toList()
        return RecipesPageDto(recipes = ids.map { dto(it) }, total = total, skip = skip, limit = ids.size)
    }

    override suspend fun searchRecipes(query: String, limit: Int, skip: Int): RecipesPageDto {
        searchCalls += query to skip
        failWith?.let { throw it }
        val matches = searchIndex(query)
        val page = matches.drop(skip).take(limit)
        return RecipesPageDto(recipes = page.map { dto(it) }, total = matches.size, skip = skip, limit = page.size)
    }

    companion object {
        fun offline() = IOException("offline")
    }
}
