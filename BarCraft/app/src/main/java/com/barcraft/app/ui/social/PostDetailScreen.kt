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
import androidx.compose.material.icons.outlined.Flag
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
import androidx.compose.runtime.DisposableEffect
import com.barcraft.app.notifications.NotificationRoute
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
import com.barcraft.app.ui.motion.QuickReactions
import com.barcraft.app.ui.motion.isQuickReaction
import com.barcraft.app.ui.motion.rememberFloatingBubblesState
import com.barcraft.app.model.ReportSubject
import com.barcraft.app.model.ReportTarget
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.rememberLoginPrompt
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.appViewModel

@Composable
fun PostDetailScreen(postId: String, onBack: () -> Unit, onLogin: () -> Unit = {}) {
    val session = LocalAppSession.current
    // Invitado (#123): lee la publicación y sus comentarios; para comentar o dar me gusta, inicia sesión.
    val me = session.profile
    val askLogin = rememberLoginPrompt(onLogin)
    val likeAction = stringResource(R.string.login_action_like)
    val vm = appViewModel(key = "post_$postId") { PostDetailViewModel(it.socialRepository, postId) }
    val post by vm.post.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val report = rememberContentReport(snackbar, onLogin)
    var text by rememberSaveable { mutableStateOf("") }
    val bubbles = rememberFloatingBubblesState()

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // Mientras se ve la publicación no se avisa de sus comentarios (#115).
    DisposableEffect(postId) {
        NotificationRoute.openPostId = postId
        onDispose { if (NotificationRoute.openPostId == postId) NotificationRoute.openPostId = null }
    }

    // Comentarios de otros que llegan mientras miras la publicación: suben flotando, como en un directo.
    // Solo los posteriores a abrir la pantalla (los antiguos ya están en la lista).
    val openedAt = remember { System.currentTimeMillis() - 2_000 }
    val floated = remember { mutableSetOf<String>() }
    LaunchedEffect(comments) {
        incomingComments(comments, me?.uid, openedAt, floated)
            .forEach { bubbles.launch(it.text, mine = false, emoji = it.text.isQuickReaction()) }
    }

    fun send(message: String) {
        val author = me ?: return
        vm.comment(author, message)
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
            if (me == null) Surface(tonalElevation = 3.dp) {
                TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    FitText(stringResource(R.string.login_to_comment))
                }
            } else Surface(tonalElevation = 3.dp, modifier = Modifier.imePadding()) {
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
                    myUid = me?.uid.orEmpty(),
                    canModerate = session.isAdmin,
                    onOpen = null,
                    onLike = { if (me == null) askLogin(likeAction) else vm.toggleLike(me.uid) },
                    onDelete = { vm.deletePost(onBack) },
                    onMessage = null,
                    expandedText = true,
                    onReport = { report(p.reportSubject()) }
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
                        canDelete = (me != null && c.authorId == me.uid) || session.isAdmin,
                        onDelete = { vm.deleteComment(c) },
                        onReport = if (c.authorId != me?.uid) ({
                            report(
                                ReportSubject(
                                    ReportTarget.COMMENT, c.id, c.authorId, c.authorName,
                                    postId = postId, preview = c.text
                                )
                            )
                        }) else null
                    )
                }
            }
        }
        FloatingBubbles(bubbles, Modifier.fillMaxSize())
        }
    }
}

/**
 * Comentarios que deben subir flotando: los de otras personas escritos después de abrir la
 * publicación y que aún no han flotado. Marca en [floated] los que devuelve, para no repetirlos.
 */
internal fun incomingComments(comments: List<Comment>, myUid: String?, openedAt: Long, floated: MutableSet<String>): List<Comment> =
    comments.filter { it.authorId != myUid && it.createdAt > openedAt && floated.add(it.id) }

@Composable
private fun CommentRow(comment: Comment, canDelete: Boolean, onDelete: () -> Unit, onReport: (() -> Unit)? = null) {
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
        if (onReport != null) IconButton(onClick = onReport) {
            Icon(Icons.Outlined.Flag, stringResource(R.string.report_title_comment), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
