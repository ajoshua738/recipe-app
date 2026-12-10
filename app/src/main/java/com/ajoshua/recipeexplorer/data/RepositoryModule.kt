package com.ajoshua.recipeexplorer.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun recipeRepository(impl: OfflineFirstRecipeRepository): RecipeRepository

    @Binds
    abstract fun clock(impl: SystemClock): Clock
}
