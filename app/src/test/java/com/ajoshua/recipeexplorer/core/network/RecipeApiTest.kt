package com.ajoshua.recipeexplorer.core.network

import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.AppResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class RecipeApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: RecipeApi

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val client = OkHttpClient.Builder().readTimeout(500, TimeUnit.MILLISECONDS).build()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(NetworkModule.json().asConverterFactory("application/json".toMediaType()))
            .build()
            .create(RecipeApi::class.java)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun enqueue(code: Int, body: String = "{}") =
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    @Test
    fun `a page is parsed and paged with limit and skip`() = runTest {
        enqueue(200, """{"recipes":[{"id":1,"name":"Classic Margherita Pizza","mealType":["Dinner"]}],"total":50,"skip":10,"limit":10}""")

        val result = safeApiCall { api.getRecipes(limit = 10, skip = 10) }

        val page = (result as AppResult.Success).data
        assertEquals(50, page.total)
        assertEquals("Classic Margherita Pizza", page.recipes.single().name)
        assertEquals("/recipes?limit=10&skip=10", server.takeRequest().path)
    }

    @Test
    fun `search sends the query encoded`() = runTest {
        enqueue(200, """{"recipes":[],"total":0,"skip":0,"limit":10}""")

        safeApiCall { api.searchRecipes(query = "mac & cheese", limit = 10, skip = 0) }

        assertEquals("/recipes/search?q=mac%20%26%20cheese&limit=10&skip=0", server.takeRequest().path)
    }

    @Test
    fun `404 maps to NotFound`() = runTest {
        enqueue(404, """{"message":"not found"}""")
        assertEquals(AppError.NotFound, failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `429 maps to RateLimited`() = runTest {
        enqueue(429)
        assertEquals(AppError.RateLimited, failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `500 maps to Server with its code`() = runTest {
        enqueue(500)
        assertEquals(AppError.Server(500), failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `malformed JSON maps to BadData`() = runTest {
        enqueue(200, """{"recipes": [ {"id": 1, """)
        assertEquals(AppError.BadData, failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `wrong types map to BadData`() = runTest {
        enqueue(200, """{"recipes":"nope","total":50}""")
        assertEquals(AppError.BadData, failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `no response maps to Timeout`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertEquals(AppError.Timeout, failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `refused connection maps to NoInternet`() = runTest {
        server.shutdown()
        assertEquals(AppError.NoInternet, failure { api.getRecipes(10, 0) })
    }

    @Test
    fun `missing fields and nulls still parse`() = runTest {
        enqueue(200, """{"recipes":[{"id":7,"name":null,"rating":null}]}""")

        val page = (safeApiCall { api.getRecipes(10, 0) } as AppResult.Success).data

        assertEquals(0, page.total)
        assertTrue(page.recipes.single().rating == null)
    }

    private suspend fun failure(block: suspend () -> Any): AppError =
        (safeApiCall(block) as AppResult.Failure).error
}
