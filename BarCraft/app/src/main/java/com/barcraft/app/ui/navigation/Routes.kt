package com.barcraft.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.ui.graphics.vector.ImageVector
import com.barcraft.app.R

object Routes {
    const val RECIPES = "recipes"
    const val COMMUNITY = "community"
    const val CHATS = "chats"
    const val SEARCH = "search"
    /** Favoritos de la Vista Cliente (#123). */
    const val FAVORITES = "favorites"
    const val FAVORITE = "favorite/{authorId}/{recipeId}"
    fun favorite(authorId: String, recipeId: String) = "favorite/$authorId/$recipeId"
    const val ADMIN = "admin"
    const val PROFILE = "profile"
    const val MY_POSTS = "profile/posts"
    const val SAVED = "profile/saved"

    const val COCKTAIL = "cocktail/{id}"
    fun cocktail(id: Long) = "cocktail/$id"

    const val EDITOR = "editor/{id}"
    fun editor(id: Long = 0) = "editor/$id"

    /** Receta compartida en Comunidad: `users/{authorId}/recipes/{recipeId}`. */
    const val SHARED_RECIPE = "shared/{authorId}/{recipeId}"
    fun sharedRecipe(authorId: String, recipeId: String) = "shared/$authorId/$recipeId"

    const val POST = "post/{id}"
    fun post(id: String) = "post/$id"

    const val COMPOSE = "compose?cocktailId={cocktailId}"
    fun compose(cocktailId: Long = 0) = "compose?cocktailId=$cocktailId"

    const val CHAT = "chat/{roomId}"
    fun chat(roomId: String) = "chat/$roomId"

    /** Perfil de otra persona (#119). */
    const val USER = "user/{uid}"
    fun user(uid: String) = "user/$uid"

    /** Elegir chat para enviar una receta (#113). La receta va en PendingRecipeShare. */
    const val SEND_RECIPE = "chat-send-recipe"

    /** Receta que llegó en un mensaje de chat. */
    const val CHAT_RECIPE = "chat/{roomId}/recipe/{messageId}"
    fun chatRecipe(roomId: String, messageId: String) = "chat/$roomId/recipe/$messageId"
}

/** Pestañas de la barra inferior. El panel de Admin se abre desde Perfil. */
enum class TopDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    RECIPES(Routes.RECIPES, R.string.tab_recipes, Icons.Outlined.LocalBar, Icons.Filled.LocalBar),
    COMMUNITY(Routes.COMMUNITY, R.string.tab_community, Icons.Outlined.Public, Icons.Filled.Public),
    FAVORITES(Routes.FAVORITES, R.string.tab_favorites, Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    CHATS(Routes.CHATS, R.string.tab_chats, Icons.Outlined.Forum, Icons.Filled.Forum),
    SEARCH(Routes.SEARCH, R.string.tab_search, Icons.Outlined.PersonSearch, Icons.Filled.PersonSearch),
    PROFILE(Routes.PROFILE, R.string.tab_profile, Icons.Outlined.Person, Icons.Filled.Person);

    companion object {
        /** Barra de cada vista (#123): la de Cliente cambia Recetas por Favoritos. */
        fun forView(view: AppView): List<TopDestination> = when (view) {
            AppView.BARMAN -> listOf(RECIPES, COMMUNITY, CHATS, SEARCH, PROFILE)
            AppView.CLIENTE -> listOf(COMMUNITY, FAVORITES, CHATS, SEARCH, PROFILE)
        }

        /** Pestaña con la que se abre la app en cada vista. */
        fun startFor(view: AppView): TopDestination = forView(view).first()
    }
}
