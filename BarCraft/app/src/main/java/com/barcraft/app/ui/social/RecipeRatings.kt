package com.barcraft.app.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.RatingStats
import com.barcraft.app.model.RecipeRating
import com.barcraft.app.model.UserProfile
import com.barcraft.app.repository.AlreadyRatedException
import com.barcraft.app.repository.RatingGoneException
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.components.SectionCard
import com.barcraft.app.ui.components.StarRating
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.Txt
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────────────
//  Valoraciones de Comunidad (#120): privadas, una por persona, con media pública.
// ─────────────────────────────────────────────────────────────────────

/** Media y mi valoración de una receta de otra persona (pantalla de Comunidad). */
class RecipeRatingViewModel(
    container: AppContainer,
    private val authorId: String,
    private val recipeId: String,
    /** null sin cuenta: se ve la media, pero no se puede valorar. */
    private val me: UserProfile?
) : ViewModel() {
    private val ratings = container.recipeRatingRepository

    val stats: StateFlow<RatingStats> =
        ratings.observeStats(authorId, recipeId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RatingStats())

    val mine: StateFlow<RecipeRating?> =
        (if (me != null) ratings.observeMine(authorId, recipeId, me.uid) else flowOf<RecipeRating?>(null))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    fun rate(stars: Int, comment: String) {
        val me = me ?: return
        viewModelScope.launch {
            runCatching { ratings.rate(me, authorId, recipeId, stars, comment) }
                .onSuccess { _messages.emit(Txt.get(R.string.msg_rating_sent)) }
                .onFailure { e ->
                    _messages.emit(
                        if (e is AlreadyRatedException) Txt.get(R.string.msg_rating_already)
                        else Txt.get(R.string.msg_rating_failed)
                    )
                }
        }
    }

    /** Cambia mi valoración (#62); la media se recalcula. */
    fun edit(stars: Int, comment: String) {
        val me = me ?: return
        viewModelScope.launch {
            runCatching { ratings.edit(me, authorId, recipeId, stars, comment) }
                .onSuccess { _messages.emit(Txt.get(R.string.msg_rating_edited)) }
                .onFailure { e ->
                    _messages.emit(
                        if (e is RatingGoneException) Txt.get(R.string.msg_rating_gone)
                        else Txt.get(R.string.msg_rating_edit_failed)
                    )
                }
        }
    }
}

/** Valoraciones recibidas en una receta mía (las ve solo su autor). */
class ReceivedRatingsViewModel(
    container: AppContainer,
    private val authorId: String,
    private val recipeId: String
) : ViewModel() {
    private val ratings = container.recipeRatingRepository

    val stats: StateFlow<RatingStats> =
        ratings.observeStats(authorId, recipeId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RatingStats())

    /** null mientras carga. */
    val all: StateFlow<List<RecipeRating>?> =
        ratings.observeAll(authorId, recipeId).map<List<RecipeRating>, List<RecipeRating>?> { it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    fun delete(r: RecipeRating) = launchSafely(_messages, Txt.get(R.string.msg_rating_delete_failed)) {
        ratings.delete(authorId, recipeId, r.voterId)
    }
}

/**
 * Tarjeta de valoraciones en el detalle de una receta de Comunidad: la media, mi valoración si ya
 * la hice, o el botón para valorar. [onRate] es null si no puedo valorar (sin cuenta, mi receta...).
 * [onEdit] abre el diálogo para cambiar mi valoración (#62); null si no se puede.
 */
@Composable
fun CommunityRatingCard(
    stats: RatingStats,
    mine: RecipeRating?,
    authorName: String,
    signedIn: Boolean,
    onRate: (() -> Unit)?,
    onEdit: (() -> Unit)? = null
) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RatingAverageRow(stats)
            when {
                mine != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.rating_yours), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        StarRating(mine.stars.toFloat(), starSize = 16.dp)
                        Spacer(Modifier.weight(1f))
                        if (onEdit != null) TextButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, null)
                            Spacer(Modifier.width(6.dp))
                            FitText(stringResource(R.string.rating_edit))
                        }
                    }
                    if (mine.comment.isNotBlank()) Text(mine.comment, style = MaterialTheme.typography.bodyMedium)
                    PrivateNote(stringResource(R.string.rating_private_note, authorName))
                }
                onRate != null -> {
                    FilledTonalButton(onClick = onRate) {
                        Icon(Icons.Outlined.StarOutline, null)
                        Spacer(Modifier.width(8.dp))
                        FitText(stringResource(R.string.detail_rate))
                    }
                    PrivateNote(stringResource(R.string.rating_private_note, authorName))
                }
                !signedIn -> PrivateNote(stringResource(R.string.rating_sign_in))
            }
        }
    }
}

@Composable
fun RatingAverageRow(stats: RatingStats) {
    if (stats.count == 0) {
        Text(
            stringResource(R.string.rating_none_yet),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.detail_average, stats.average), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.width(16.dp))
        Column {
            StarRating(stats.average, starSize = 20.dp)
            Text(pluralStringResource(R.plurals.detail_average_of, stats.count, stats.count), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PrivateNote(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, null, Modifier.padding(end = 6.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Una valoración recibida, con su nombre y comentario (solo la ve el autor de la receta). */
@Composable
fun ReceivedRatingRow(r: RecipeRating, onDelete: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        UserAvatar(r.voterName, size = 36.dp, uid = r.voterId)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.voterName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (r.createdAt > 0) Text(
                    if (r.editedAt > 0) stringResource(R.string.rating_edited_on, DateUtils.date(r.editedAt))
                    else DateUtils.date(r.createdAt),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            StarRating(r.stars.toFloat(), starSize = 14.dp)
            if (r.comment.isNotBlank()) Text(r.comment, style = MaterialTheme.typography.bodyMedium)
        }
        if (onDelete != null) IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, stringResource(R.string.detail_delete_rating), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Diálogo para valorar: estrellas y comentario. El nombre sale del perfil.
 * Con [editing] se abre con mi valoración para cambiarla (#62).
 */
@Composable
fun RateRecipeDialog(
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String) -> Unit,
    editing: RecipeRating? = null
) {
    var stars by rememberSaveable { mutableIntStateOf(editing?.stars ?: 5) }
    var comment by rememberSaveable { mutableStateOf(editing?.comment ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.StarOutline, null) },
        title = { Text(stringResource(if (editing != null) R.string.rating_edit_title else R.string.rating_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    StarRating(stars.toFloat(), starSize = 34.dp, onRate = { stars = it })
                    Text(stringResource(R.string.rating_stars_of, stars, RecipeRating.MAX_STARS), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(RecipeRating.MAX_COMMENT) },
                    label = { Text(stringResource(R.string.rating_comment)) },
                    minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(if (editing != null) R.string.rating_edit_note else R.string.rating_once_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(stars, comment) }) {
                FitText(stringResource(if (editing != null) R.string.action_save else R.string.action_send))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { FitText(stringResource(R.string.action_cancel)) } }
    )
}
