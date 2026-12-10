package com.ajoshua.recipeexplorer.core.network

import retrofit2.http.GET
import retrofit2.http.Query

/** The two endpoints from the brief. Details read from the local cache, so there's no by-id call. */
interface RecipeApi {

    @GET("recipes")
    suspend fun getRecipes(
        @Query("limit") limit: Int,
        @Query("skip") skip: Int,
    ): RecipesPageDto

    @GET("recipes/search")
    suspend fun searchRecipes(
        @Query("q") query: String,
        @Query("limit") limit: Int,
        @Query("skip") skip: Int,
    ): RecipesPageDto
}
