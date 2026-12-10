package com.ajoshua.recipeexplorer.core.ui

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe

/** Cartoon stand-ins shown while a photo loads or if it fails. */
enum class FoodSticker(@DrawableRes val drawable: Int, @ColorRes val tile: Int) {
    PIZZA(R.drawable.ic_food_pizza, R.color.tile_pizza),
    CURRY(R.drawable.ic_food_curry, R.color.tile_curry),
    SALAD(R.drawable.ic_food_salad, R.color.tile_salad),
    COOKIE(R.drawable.ic_food_cookie, R.color.tile_cookie),
    BOWL(R.drawable.ic_food_bowl, R.color.tile_bowl),
    DRUMSTICK(R.drawable.ic_food_drumstick, R.color.tile_drumstick),
}

// Checked in order: "Chicken Alfredo Pasta" is a bowl before it's a drumstick.
private val KEYWORDS: List<Pair<FoodSticker, List<String>>> = listOf(
    FoodSticker.PIZZA to listOf("pizza", "flatbread"),
    FoodSticker.CURRY to listOf("curry", "biryani", "karahi", "tagine", "stew", "soup", "keema", "masala", "saag", "chili", "moussaka"),
    FoodSticker.SALAD to listOf("salad", "quinoa", "avocado", "caprese", "bruschetta", "vegetable", "salsa verde"),
    FoodSticker.COOKIE to listOf("cookie", "cake", "dessert", "brownie", "tiramisu", "pancake", "muffin", "pie", "lassi", "smoothie", "sweet"),
    FoodSticker.BOWL to listOf("pasta", "noodle", "ramen", "stir-fry", "stir fry", "rice", "bibimbap", "udon", "pad thai", "risotto"),
    FoodSticker.DRUMSTICK to listOf("chicken", "beef", "kebab", "steak", "meat", "lamb", "shrimp", "fish", "salmon", "pork", "kofta"),
)

fun stickerFor(recipe: Recipe): FoodSticker {
    val haystack = (recipe.name + " " + recipe.tags.joinToString(" ")).lowercase()
    return KEYWORDS.firstOrNull { (_, words) -> words.any { it in haystack } }?.first ?: FoodSticker.PIZZA
}
