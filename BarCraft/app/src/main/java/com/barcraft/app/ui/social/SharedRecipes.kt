@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.social

import com.barcraft.app.ui.motion.cardEnter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.model.ReportSubject
import com.barcraft.app.model.ReportTarget
import androidx.compose.material.icons.outlined.Flag
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.components.rememberLoginPrompt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.model.RatingRules
import com.barcraft.app.model.RecipeVisibility
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.repository.CocktailDraft
import com.barcraft.app.repository.IngredientDraft
import com.barcraft.app.ui.components.CocktailImage
import com.barcraft.app.ui.components.DifficultyDots
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.LoadProblemBanner
import com.barcraft.app.data.remote.LoadProblem
import com.barcraft.app.ui.components.SectionCard
import com.barcraft.app.ui.components.SectionTitle
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.utils.Txt
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** Tarjeta de una receta compartida en Comunidad. */
@Composable
fun SharedRecipeCard(recipe: SharedRecipe, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    ElevatedCard(modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(recipe.authorName, size = 32.dp, uid = recipe.authorId)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(recipe.authorName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (recipe.authorHandle.isNotBlank()) Text(
                        recipe.authorHandle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VisibilityLabel(recipe.visibility)
            }
            if (recipe.imageUrl.isNotBlank()) CocktailImage(
                recipe.imageUrl, recipe.name,
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
            )
            Text(recipe.name, style = MaterialTheme.typography.titleLarge)
            if (recipe.description.isNotBlank()) Text(
                recipe.description, style = MaterialTheme.typography.bodyMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(recipe.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                DifficultyDots(recipe.difficulty)
                Icon(Icons.Outlined.Timer, null, Modifier.size(16.dp))
                Text(stringResource(R.string.shared_minutes, recipe.prepTimeMinutes), style = MaterialTheme.typography.labelMedium)
                Text(pluralStringResource(R.plurals.shared_ingredients_count, recipe.ingredients.size, recipe.ingredients.size), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun VisibilityLabel(visibility: RecipeVisibility) {
    val icon = if (visibility == RecipeVisibility.PUBLIC) Icons.Outlined.Public else Icons.Outlined.Group
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(stringResource(visibility.labelRes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Lista de recetas de Comunidad. */
@Composable
fun SharedRecipeList(
    recipes: List<SharedRecipe>?,
    onOpen: (SharedRecipe) -> Unit,
    modifier: Modifier = Modifier,
    /** Si Firestore ha rechazado la consulta (p. ej. falta el índice), se avisa encima de la lista. */
    problem: LoadProblem? = null
) {
    if (problem != null) {
        Column(modifier.fillMaxSize()) {
            LoadProblemBanner(problem)
            SharedRecipeListContent(recipes, onOpen, Modifier.weight(1f))
        }
    } else {
        SharedRecipeListContent(recipes, onOpen, modifier)
    }
}

@Composable
private fun SharedRecipeListContent(recipes: List<SharedRecipe>?, onOpen: (SharedRecipe) -> Unit, modifier: Modifier) {
    when {
        recipes == null -> LoadingBox(modifier)
        recipes.isEmpty() -> EmptyState(
            icon = Icons.Outlined.LocalBar,
            title = stringResource(R.string.shared_empty_title),
            message = stringResource(R.string.shared_empty_message),
            modifier = modifier
        )
        else -> LazyColumn(
            modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(recipes, key = { _, r -> r.authorId + "/" + r.id }) { index, r ->
                SharedRecipeCard(r, onOpen = { onOpen(r) }, modifier = Modifier.cardEnter(index))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
//  Detalle de una receta compartida
// ─────────────────────────────────────────────────────────────────────

/**
 * Borrador para guardar una receta de otra persona en "Mis recetas": Privada, en el móvil y con el
 * crédito del autor al final de la descripción (Comunidad y chat, #114).
 */
fun SharedRecipe.toPrivateCopy(): CocktailDraft = CocktailDraft(
    name = name,
    description = buildString {
        append(description)
        if (isNotEmpty()) append("\n\n")
        append(
            if (authorHandle.isNotBlank()) Txt.get(R.string.shared_copy_credit_handle, authorName, authorHandle)
            else Txt.get(R.string.shared_copy_credit, authorName)
        )
    },
    imageUri = imageUrl,
    category = category,
    difficulty = difficulty,
    prepTimeMinutes = prepTimeMinutes,
    hasSmoke = hasSmoke,
    isCubata = isCubata,
    hasGarnish = garnishDescription.isNotBlank(),
    garnishDescription = garnishDescription,
    visibility = RecipeVisibility.PRIVATE.id,
    ingredients = ingredients.map { IngredientDraft(it.name, it.amount, it.type) },
    steps = steps
)

class SharedRecipeViewModel(
    private val container: AppContainer,
    authorId: String,
    recipeId: String
) : ViewModel() {

    /** null = cargando; Result.failure = ya no existe o no tienes permiso. */
    val recipe: StateFlow<Result<SharedRecipe>?> =
        container.recipeShareRepository.observe(authorId, recipeId)
            .map<SharedRecipe?, Result<SharedRecipe>?> { r ->
                if (r != null) Result.success(r) else Result.failure(NoSuchElementException())
            }
            .onStart { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    /** Copia la receta a "Mis recetas" (en el móvil, como Privada). */
    fun saveCopy(r: SharedRecipe) = launchSafely(_messages, Txt.get(R.string.msg_recipe_save_failed)) {
        container.cocktailRepository.save(r.toPrivateCopy())
        _messages.emit(Txt.get(R.string.msg_recipe_saved))
    }
}

@Composable
fun SharedRecipeScreen(
    authorId: String,
    recipeId: String,
    onBack: () -> Unit,
    /** Enviar la receta a un chat (#113). Null sin cuenta. */
    onSendByChat: ((SharedRecipe) -> Unit)? = null,
    onLogin: () -> Unit = {}
) {
    val vm = appViewModel(key = "shared_${authorId}_$recipeId") { SharedRecipeViewModel(it, authorId, recipeId) }
    val state by vm.recipe.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    val recipe = state?.getOrNull()

    // Valoraciones (#120)
    val session = LocalAppSession.current
    val me = session.profile
    // Vista Cliente (#123): en lugar de "Guardar en mis recetas", Favoritos. El invitado solo mira.
    val favoriteVm = appViewModel(key = "fav_${me?.uid}_${authorId}_$recipeId") {
        FavoriteViewModel(it, me?.uid, authorId, recipeId)
    }
    val favorite by favoriteVm.favorite.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { favoriteVm.messages.collect { snackbar.showSnackbar(it) } }
    val askLogin = rememberLoginPrompt(onLogin)
    val favoritesAction = stringResource(R.string.login_action_favorites)
    val report = rememberContentReport(snackbar, onLogin)
    val ratingVm = appViewModel(key = "rating_${authorId}_${recipeId}_${me?.uid}") {
        RecipeRatingViewModel(it, authorId, recipeId, me)
    }
    val stats by ratingVm.stats.collectAsStateWithLifecycle()
    val mine by ratingVm.mine.collectAsStateWithLifecycle()
    var rateDialog by rememberSaveable { mutableStateOf(false) }
    var editDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { ratingVm.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { FitText(recipe?.name ?: stringResource(R.string.shared_recipe_fallback)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    if (recipe != null && onSendByChat != null) IconButton(onClick = { onSendByChat(recipe) }) {
                        Icon(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.recipe_send_by_chat))
                    }
                    // Denunciar la receta (#116); las propias no.
                    if (recipe != null && recipe.authorId != me?.uid) IconButton(onClick = {
                        report(ReportSubject(ReportTarget.RECIPE, recipe.id, recipe.authorId, recipe.authorName, preview = recipe.name))
                    }) { Icon(Icons.Outlined.Flag, stringResource(R.string.report_title_recipe)) }
                }
            )
        },
        floatingActionButton = {
            if (recipe != null) {
                if (session.canCreateRecipes) ExtendedFloatingActionButton(
                    onClick = { vm.saveCopy(recipe) },
                    icon = { Icon(Icons.Outlined.SaveAlt, null) },
                    text = { FitText(stringResource(R.string.shared_save_copy)) }
                ) else FavoriteFab(isFavorite = favorite != null) {
                    if (me == null) askLogin(favoritesAction) else favoriteVm.toggle(recipe)
                }
            }
        }
    ) { padding ->
        when {
            state == null -> LoadingBox(Modifier.padding(padding))
            recipe == null -> EmptyState(
                Icons.Outlined.LocalBar, stringResource(R.string.shared_unavailable_title),
                stringResource(R.string.shared_unavailable_message),
                modifier = Modifier.padding(padding)
            )
            else -> SharedRecipeDetails(recipe, Modifier.fillMaxSize().padding(padding)) {
                CommunityRatingCard(
                    stats = stats,
                    mine = mine,
                    authorName = recipe.authorName,
                    signedIn = me != null,
                    onRate = if (RatingRules.canRate(me, authorId, alreadyRated = mine != null)) ({ rateDialog = true }) else null,
                    onEdit = if (RatingRules.canEdit(me, mine)) ({ editDialog = true }) else null
                )
            }
        }
    }

    if (rateDialog) RateRecipeDialog(
        onDismiss = { rateDialog = false },
        onSubmit = { stars, comment -> rateDialog = false; ratingVm.rate(stars, comment) }
    )
    // Editar mi valoración (#62)
    val editing = mine
    if (editDialog && editing != null) RateRecipeDialog(
        editing = editing,
        onDismiss = { editDialog = false },
        onSubmit = { stars, comment -> editDialog = false; ratingVm.edit(stars, comment) }
    )
}


/** Ficha completa de una receta compartida: tarjeta, ingredientes y pasos (Comunidad y chat). */
@Composable
fun SharedRecipeDetails(
    recipe: SharedRecipe,
    modifier: Modifier = Modifier,
    /** Media y botón de valorar (#120); solo en Comunidad, no en el chat. */
    ratings: (@Composable () -> Unit)? = null
) {
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { SharedRecipeCard(recipe, onOpen = {}) }
        if (ratings != null) item { ratings() }
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle(stringResource(R.string.shared_ingredients))
                    recipe.ingredients.forEach { ing ->
                        Row {
                            Text(ing.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text(ing.amount, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (recipe.garnishDescription.isNotBlank()) Text(
                        stringResource(R.string.shared_garnish, recipe.garnishDescription),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (recipe.hasSmoke) Text(
                        stringResource(R.string.shared_smoke),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (recipe.steps.isNotEmpty()) item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.shared_steps))
                    recipe.steps.forEachIndexed { i, step ->
                        Text(stringResource(R.string.shared_step, i + 1, step), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
