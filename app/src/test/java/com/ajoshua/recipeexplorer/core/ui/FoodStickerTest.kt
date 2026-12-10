package com.ajoshua.recipeexplorer.core.ui

import com.ajoshua.recipeexplorer.testutil.recipe
import org.junit.Assert.assertEquals
import org.junit.Test

class FoodStickerTest {

    private fun sticker(name: String) = stickerFor(recipe(1, name = name).copy(tags = emptyList()))

    @Test
    fun `stickers follow the dish`() {
        assertEquals(FoodSticker.PIZZA, sticker("Classic Margherita Pizza"))
        assertEquals(FoodSticker.CURRY, sticker("Chicken Biryani"))
        assertEquals(FoodSticker.SALAD, sticker("Caprese Salad"))
        assertEquals(FoodSticker.COOKIE, sticker("Chocolate Chip Cookies"))
        assertEquals(FoodSticker.DRUMSTICK, sticker("Mango Salsa Chicken"))
    }

    @Test
    fun `pasta wins over chicken`() {
        assertEquals(FoodSticker.BOWL, sticker("Chicken Alfredo Pasta"))
    }

    @Test
    fun `unknown dishes fall back to pizza`() {
        assertEquals(FoodSticker.PIZZA, sticker("Mystery Dish"))
    }
}
