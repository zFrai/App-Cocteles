package com.barcraft.app.ui.cocktails

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.barcraft.app.R
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.rememberTwoPane

/**
 * Pestaña Recetas. En pantallas anchas (tablet, #67) la lista y el detalle se ven lado a lado;
 * en el móvil, tocar una receta abre su detalle en otra pantalla, como siempre.
 */
@Composable
fun RecipesPane(
    onOpen: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onCreate: () -> Unit,
    onShare: (Long) -> Unit,
    onSendByChat: ((SharedRecipe) -> Unit)?
) {
    if (!rememberTwoPane()) {
        CocktailListScreen(onOpen = onOpen, onEdit = onEdit, onCreate = onCreate)
        return
    }
    var selected by rememberSaveable { mutableLongStateOf(0L) }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.width(400.dp).fillMaxHeight()) {
            CocktailListScreen(onOpen = { selected = it }, onEdit = onEdit, onCreate = onCreate)
        }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (selected == 0L) {
                EmptyState(
                    Icons.Outlined.LocalBar,
                    stringResource(R.string.recipes_pick_title),
                    stringResource(R.string.recipes_pick_message)
                )
            } else {
                CocktailDetailScreen(
                    cocktailId = selected,
                    onBack = { selected = 0L },
                    onEdit = onEdit,
                    onShare = onShare,
                    onSendByChat = onSendByChat
                )
            }
        }
    }
}
