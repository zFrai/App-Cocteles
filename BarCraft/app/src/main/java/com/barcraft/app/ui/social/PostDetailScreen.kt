@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.social

import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.ui.components.FitText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barcraft.app.model.Comment
import com.barcraft.app.ui.motion.FloatingBubbles
import com.barcraft.app.ui.motion.rememberFloatingBubblesState
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.appViewModel

@Composable
fun PostDetailScreen(postId: String, onBack: () -> Unit) {
    val session = LocalAppSession.current
    val me = session.profile ?: return
    val vm = appViewModel(key = "post_$postId") { PostDetailViewModel(it.socialRepository, postId) }
    val post by vm.post.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var text by rememberSaveable { mutableStateOf("") }
    val bubbles = rememberFloatingBubblesState()

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    // Comentarios de otros que llegan mientras miras la publicación: suben flotando, como en un directo.
    // Solo los posteriores a abrir la pantalla (los antiguos ya están en la lista).
    val openedAt = remember { System.currentTimeMillis() - 2_000 }
    val floated = remember { mutableSetOf<String>() }
    LaunchedEffect(comments) {
        comments.filter { it.authorId != me.uid && it.createdAt > openedAt && floated.add(it.id) }
            .forEach { bubbles.launch(it.text, mine = false, emoji = it.text.isQuickReaction()) }
    }

    fun send(message: String) {
        vm.comment(me, message)
        bubbles.launch(message, mine = true, emoji = message.isQuickReaction())
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { FitText(stringResource(R.string.post_detail_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.imePadding()) {
              Column {
                // Reacciones rápidas: se publican como comentario y salen flotando.
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QuickReactions.forEach { emoji ->
                        TextButton(onClick = { send(emoji) }) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it },
                        placeholder = { Text(stringResource(R.string.post_comment_hint)) },
                        maxLines = 4,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = { send(text); text = "" },
                        enabled = text.isNotBlank()
                    ) { Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.action_send)) }
                }
              }
            }
        }
    ) { padding ->
        val p = post
        if (p == null) { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        Box(Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
              Column {
                PostCard(
                    post = p,
                    myUid = me.uid,
                    canModerate = session.isAdmin,
                    onOpen = null,
                    onLike = { vm.toggleLike(me.uid) },
                    onDelete = { vm.deletePost(onBack) },
                    onMessage = null,
                    expandedText = true
                )
                Spacer(Modifier.padding(8.dp))
                Text(stringResource(R.string.post_comments_count, comments.size), style = MaterialTheme.typography.titleSmall)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
              }
            }
            if (comments.isEmpty()) item {
                Text(
                    stringResource(R.string.post_no_comments),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            items(comments, key = { it.id }) { c ->
                // animateItem: los comentarios nuevos entran deslizándose y los borrados se desvanecen.
                Box(Modifier.animateItem()) {
                    CommentRow(
                        comment = c,
                        canDelete = c.authorId == me.uid || session.isAdmin,
                        onDelete = { vm.deleteComment(c) }
                    )
                }
            }
        }
        FloatingBubbles(bubbles, Modifier.fillMaxSize())
        }
    }
}

/** Emojis de reacción rápida bajo el campo de comentario. */
private val QuickReactions = listOf("🍸", "🔥", "👏", "😍", "🥂")

private fun String.isQuickReaction() = trim() in QuickReactions

@Composable
private fun CommentRow(comment: Comment, canDelete: Boolean, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        UserAvatar(comment.authorName, size = 34.dp, uid = comment.authorId)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(8.dp))
                Text(
                    DateUtils.relative(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
        }
        if (canDelete) IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, stringResource(R.string.post_delete_comment), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
