package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.bigpapituna.sharpears.analytics.Events
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.extras.Extras

/**
 * cook-hello: a cook session opened on [recipeId] for [profileId] (ui/Subjects.kt's SubjectStage, before the session draws):
 * cook_started once, kept in saved state so a dark-mode flip, the camera trip or a process death is the same cook. Talk level and
 * Cooking together are read as CookSession reads them. Opted-in only (Events, Tester.track).
 */
@Composable
internal fun CookStartedEvent(recipeId: String, profileId: String) {
    val context = LocalContext.current
    rememberSaveable(recipeId) {
        val r = Recipes.find(recipeId)
        val kitchen = KitchenStore(context, profileId)
        Events.cookStarted(recipeId, r?.category, r?.skill == true, kitchen.talk.name, kitchen.together && Extras.together())
        true
    }
}
