package com.barcraft.app.ui.cocktails

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barcraft.app.R
import com.barcraft.app.data.local.entity.CocktailEntity
import com.barcraft.app.data.local.entity.CocktailWithDetails
import com.barcraft.app.repository.CocktailDraft
import com.barcraft.app.repository.CocktailRepository
import com.barcraft.app.repository.IngredientDraft
import com.barcraft.app.utils.ImageUrlResolver
import com.barcraft.app.utils.ImageUtils
import com.barcraft.app.utils.IncomingShare
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.barcraft.app.utils.Txt
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────────────
//  Lista
// ─────────────────────────────────────────────────────────────────────

data class CocktailListState(
    val all: List<CocktailWithDetails> = emptyList(),
    val visible: List<CocktailWithDetails> = emptyList(),
    val query: String = "",
    val category: String? = null,
    val favoritesOnly: Boolean = false,
    /** Filtro "Cubata" (#225): solo las recetas marcadas como cubata. */
    val cubataOnly: Boolean = false,
    val loaded: Boolean = false
)

class CocktailListViewModel(private val repo: CocktailRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<String?>(null)
    private val favoritesOnly = MutableStateFlow(false)
    private val cubataOnly = MutableStateFlow(false)

    val state: StateFlow<CocktailListState> =
        combine(repo.observeAll(), query, category, favoritesOnly, cubataOnly) { all, q, cat, fav, cubata ->
            val needle = q.trim()
            CocktailListState(
                all = all,
                visible = all.filter { c ->
                    (!fav || c.cocktail.isFavorite) &&
                        (!cubata || c.cocktail.isCubata) &&
                        (cat == null || c.cocktail.category == cat) &&
                        (needle.isEmpty() ||
                            c.cocktail.name.contains(needle, true) ||
                            c.cocktail.description.contains(needle, true) ||
                            c.ingredients.any { it.name.contains(needle, true) })
                },
                query = q,
                category = cat,
                favoritesOnly = fav,
                cubataOnly = cubata,
                loaded = true
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CocktailListState())

    fun setQuery(value: String) { query.value = value }
    fun setCategory(value: String?) { category.value = value }
    fun toggleFavoritesOnly() { favoritesOnly.update { !it } }
    fun toggleCubataOnly() { cubataOnly.update { !it } }

    fun toggleFavorite(c: CocktailEntity) = viewModelScope.launch { repo.setFavorite(c.id, !c.isFavorite) }

    /** Receta recién borrada: la lista enseña un Snackbar con "Deshacer". */
    val recentlyDeleted: StateFlow<CocktailWithDetails?> = repo.recentlyDeleted

    /** La foto se borra cuando ya no se puede deshacer ([finishDelete]). */
    fun delete(c: CocktailEntity, onDeleted: () -> Unit = {}) = viewModelScope.launch {
        repo.delete(c)
        onDeleted()
    }

    fun undoDelete(onRestored: (CocktailWithDetails) -> Unit = {}) = viewModelScope.launch {
        repo.undoDelete()?.let(onRestored)
    }

    fun finishDelete() = repo.finishDelete()
}

// ─────────────────────────────────────────────────────────────────────
//  Detalle
// ─────────────────────────────────────────────────────────────────────

class CocktailDetailViewModel(
    private val repo: CocktailRepository,
    cocktailId: Long,
    /** Con cuenta: quita la copia de Comunidad al borrar la receta. Null sin cuenta. */
    private val unshare: ((Long) -> Unit)? = null
) : ViewModel() {

    val cocktail: StateFlow<CocktailWithDetails?> =
        repo.observe(cocktailId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleFavorite() = viewModelScope.launch {
        cocktail.value?.cocktail?.let { repo.setFavorite(it.id, !it.isFavorite) }
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        cocktail.value?.cocktail?.let {
            repo.delete(it) // la lista ofrece "Deshacer"; la foto se borra después
            if (it.visibility != "private") unshare?.invoke(it.id)
        }
        onDone()
    }
}

// ─────────────────────────────────────────────────────────────────────
//  Editor
// ─────────────────────────────────────────────────────────────────────

/** Estado de la URL de imagen que se ha pegado en el editor. */
enum class ImageUrlStatus { IDLE, SEARCHING, NOT_FOUND, INVALID }

class CocktailEditorViewModel(
    private val repo: CocktailRepository,
    private val cocktailId: Long,
    /** Con cuenta: sube/quita la copia en Comunidad según la visibilidad. Null sin cuenta. */
    private val share: ((CocktailWithDetails) -> Unit)? = null
) : ViewModel() {

    private val _draft = MutableStateFlow(CocktailDraft())
    val draft: StateFlow<CocktailDraft> = _draft.asStateFlow()

    private val _loading = MutableStateFlow(cocktailId > 0)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Cómo estaba el cóctel al abrir el editor, para saber si hay cambios sin guardar. */
    private val original = MutableStateFlow(CocktailDraft())

    /** ¿Hay cambios sin guardar? Al salir con cambios se pregunta "¿Descartar cambios?". */
    val hasChanges: StateFlow<Boolean> = combine(_draft, original) { d, o -> d != o }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    val isEditing: Boolean get() = cocktailId > 0

    /** Texto del campo "pega la URL de una imagen". */
    private val _imageUrlInput = MutableStateFlow("")
    val imageUrlInput: StateFlow<String> = _imageUrlInput.asStateFlow()

    private val _imageUrlStatus = MutableStateFlow(ImageUrlStatus.IDLE)
    val imageUrlStatus: StateFlow<ImageUrlStatus> = _imageUrlStatus.asStateFlow()

    private var resolveJob: Job? = null

    init {
        if (cocktailId > 0) viewModelScope.launch {
            repo.get(cocktailId)?.let { d ->
                val c = d.cocktail
                _draft.value = CocktailDraft(
                    id = c.id,
                    name = c.name,
                    description = c.description,
                    imageUri = c.imageUri,
                    category = c.category,
                    difficulty = c.difficulty,
                    prepTimeMinutes = c.prepTimeMinutes,
                    hasSmoke = c.hasSmoke,
                    isCubata = c.isCubata,
                    hasGarnish = c.hasGarnish,
                    garnishDescription = c.garnishDescription,
                    isFavorite = c.isFavorite,
                    visibility = c.visibility,
                    ingredients = d.sortedIngredients.map { IngredientDraft(it.name, it.amount, it.type) },
                    steps = d.sortedSteps.map { it.instruction }
                )
                original.value = _draft.value
                if (ImageUtils.isRemote(c.imageUri)) _imageUrlInput.value = c.imageUri
            }
            _loading.value = false
        }
    }

    /** Recoge lo que otra app compartió con BarCraft (solo en un cóctel nuevo). */
    fun takeIncomingShare(context: Context) {
        if (isEditing) return
        when (val item = IncomingShare.consume()) {
            is IncomingShare.Item.Link -> setImageUrl(item.text, immediately = true)
            is IncomingShare.Item.Photo -> pickImage(context, item.uri)
            null -> Unit
        }
    }

    /**
     * Se escribe o pega una URL: se espera a que deje de escribir y se busca la imagen
     * (la URL directa, la original de Google Imágenes o la vista previa de una página).
     */
    fun setImageUrl(text: String, immediately: Boolean = false) {
        _imageUrlInput.value = text
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            if (!immediately) delay(600)
            if (text.isBlank()) {
                // Campo vacío: se quita la imagen de URL (las fotos de la galería se quedan).
                if (ImageUtils.isRemote(_draft.value.imageUri)) update { copy(imageUri = "") }
                _imageUrlStatus.value = ImageUrlStatus.IDLE
                return@launch
            }
            if (ImageUrlResolver.extractUrl(text) == null) {
                _imageUrlStatus.value = ImageUrlStatus.INVALID
                return@launch
            }
            _imageUrlStatus.value = ImageUrlStatus.SEARCHING
            val image = ImageUrlResolver.resolve(text)
            if (image == null) {
                _imageUrlStatus.value = ImageUrlStatus.NOT_FOUND
            } else {
                update { copy(imageUri = image) }
                _imageUrlStatus.value = ImageUrlStatus.IDLE
            }
        }
    }

    fun update(change: CocktailDraft.() -> CocktailDraft) = _draft.update(change)

    fun addIngredient(ingredient: IngredientDraft) = update { copy(ingredients = ingredients + ingredient) }
    fun updateIngredient(index: Int, ingredient: IngredientDraft) =
        update { copy(ingredients = ingredients.toMutableList().also { it[index] = ingredient }) }
    fun removeIngredient(index: Int) =
        update { copy(ingredients = ingredients.toMutableList().also { it.removeAt(index) }) }

    fun addStep(text: String) = update { copy(steps = steps + text) }
    fun updateStep(index: Int, text: String) = update { copy(steps = steps.toMutableList().also { it[index] = text }) }
    fun removeStep(index: Int) = update { copy(steps = steps.toMutableList().also { it.removeAt(index) }) }
    fun moveStep(from: Int, to: Int) = update {
        if (to !in steps.indices) this
        else copy(steps = steps.toMutableList().also { list -> list.add(to, list.removeAt(from)) })
    }

    fun pickImage(context: Context, uri: Uri) = viewModelScope.launch {
        val stored = ImageUtils.copyToAppStorage(context, uri)
        if (stored == null) _errors.emit(Txt.get(R.string.editor_error_copy_image)) else update { copy(imageUri = stored) }
    }

    /** Se sale sin guardar: se borra la foto copiada a la app si no es la que ya tenía el cóctel. */
    fun discard() {
        val image = _draft.value.imageUri
        if (image != original.value.imageUri) ImageUtils.deleteLocal(image)
        _draft.value = original.value
    }

    fun save(onSaved: (Long) -> Unit) = viewModelScope.launch {
        val d = _draft.value
        when {
            d.name.isBlank() -> _errors.emit(Txt.get(R.string.editor_error_name_required))
            d.ingredients.isEmpty() -> _errors.emit(Txt.get(R.string.editor_error_ingredient_required))
            else -> {
                val id = repo.save(d)
                share?.let { publish -> repo.get(id)?.let(publish) }
                onSaved(id)
            }
        }
    }
}
