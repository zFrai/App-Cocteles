@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.barcraft.app.ui.chat

import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.ui.components.ReportDialog
import com.barcraft.app.ui.components.FitText
import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.barcraft.app.model.ChatMessage
import com.barcraft.app.model.MessageType
import com.barcraft.app.model.REACTION_EMOJIS
import com.barcraft.app.model.ReportReason
import com.barcraft.app.ui.components.AudioPlayer
import com.barcraft.app.ui.effects.LiquidBackground
import com.barcraft.app.ui.effects.neonBorder
import com.barcraft.app.ui.effects.rememberNeonIgnition
import com.barcraft.app.ui.effects.userNeon
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.RemoteImage
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.components.formatDuration
import com.barcraft.app.ui.components.rememberPhotoPicker
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.appContainer
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.delay
import com.barcraft.app.ui.theme.LocalSurfaceAlpha
import com.barcraft.app.ui.theme.LocalLiquidEnabled
import com.barcraft.app.ui.theme.LocalDynamicEffects

/** Conversación en tiempo real: texto, fotos, notas de voz, GIFs, stickers y reacciones. */
@Composable
fun ChatScreen(
    roomId: String,
    onBack: () -> Unit,
    onOpenRecipe: (messageId: String) -> Unit = {},
    onOpenProfile: ((uid: String) -> Unit)? = null
) {
    val me = LocalAppSession.current.profile ?: return
    val context = LocalContext.current
    val vm = appViewModel(key = "room_$roomId") { ChatRoomViewModel(it, roomId, me) }
    // Mientras el chat está abierto no se avisa de sus mensajes, y se quita su notificación (#115).
    val notifier = appContainer().notifier
    DisposableEffect(roomId) {
        NotificationRoute.openRoomId = roomId
        notifier.clearChat(roomId)
        onDispose { if (NotificationRoute.openRoomId == roomId) NotificationRoute.openRoomId = null }
    }
    val room by vm.room.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val uploading by vm.uploading.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    /** Panel de emojis (#202): ocupa el sitio del teclado mientras está abierto. */
    var emojiOpen by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val fieldInteraction = remember { MutableInteractionSource() }
    // Tocar el campo vuelve al teclado.
    LaunchedEffect(fieldInteraction) {
        fieldInteraction.interactions.collect { if (it is PressInteraction.Release) emojiOpen = false }
    }
    BackHandler(enabled = emojiOpen) { emojiOpen = false }
    var selected by remember { mutableStateOf<ChatMessage?>(null) }
    var viewer by remember { mutableStateOf<String?>(null) }
    var giphyOpen by remember { mutableStateOf(false) }
    val giphyConfigured = appContainer().giphyRepository.isConfigured
    var menuOpen by remember { mutableStateOf(false) }
    /** Buscar en el chat: null = sin buscar; si no, el texto buscado. */
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    /** Resultado marcado (0 = el más reciente). */
    var searchPos by rememberSaveable { mutableIntStateOf(0) }
    var nicknameOpen by remember { mutableStateOf(false) }
    var confirmRestrict by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    /** Denuncia en curso: null = cerrada. El mensaje dentro es opcional (denuncia de la persona en general). */
    var reporting by remember { mutableStateOf<ReportDraft?>(null) }

    val photoPicker = rememberPhotoPicker { vm.sendImage(it) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startRecording(context)
    }

    LaunchedEffect(Unit) { vm.errors.collect { snackbar.showSnackbar(it) } }

    // Guardar recetas recibidas (#114): solo en la Vista Barman, que es la que tiene "Mis recetas".
    val canSaveRecipes = LocalAppSession.current.canCreateRecipes

    val r = room
    val otherUid = r?.otherId(me.uid)
    val realName = r?.otherName(me.uid).orEmpty()
    // El apodo (privado, solo lo veo yo) sustituye al nombre en toda la conversación.
    val nickname = otherUid?.let { settings.nicknames[it] }.orEmpty()
    val otherName = if (otherUid != null) settings.displayName(otherUid, realName) else realName
    val blocked = r?.isBlocked == true
    val blockedByMe = r?.blockedBy?.contains(me.uid) == true || (otherUid != null && otherUid in settings.blocked)
    val muted = otherUid != null && otherUid in settings.muted
    val restricted = otherUid != null && otherUid in settings.restricted

    // Resultados de la búsqueda, como posiciones en la lista invertida (0 = el mensaje más reciente).
    val reversed = messages?.asReversed().orEmpty()
    val matches = remember(messages, search) { search?.let { searchMatches(reversed, it) }.orEmpty() }
    val highlightedId = matches.getOrNull(searchPos)?.let { reversed[it].id }
    LaunchedEffect(search) { searchPos = 0 }
    LaunchedEffect(highlightedId) {
        matches.getOrNull(searchPos)?.let { listState.animateScrollToItem(it) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    if (search != null) {
                        ChatSearchField(search.orEmpty()) { search = it }
                    } else Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = if (otherUid != null && onOpenProfile != null) Modifier.clickable { onOpenProfile(otherUid) } else Modifier
                    ) {
                        UserAvatar(realName.ifBlank { "?" }, size = 36.dp, uid = otherUid)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f, fill = false)) {
                            FitText(otherName)
                            // Con apodo, debajo va el nombre real en pequeño.
                            if (nickname.isNotBlank()) FitText(realName, style = MaterialTheme.typography.labelSmall)
                        }
                        if (muted) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Outlined.NotificationsOff, stringResource(R.string.chat_muted_icon),
                                modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (search != null) IconButton(onClick = { search = null }) {
                        Icon(Icons.Filled.Close, stringResource(R.string.chat_search_close))
                    } else IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
                },
                actions = {
                    if (search != null) {
                        ChatSearchActions(
                            total = matches.size, current = searchPos, hasQuery = search.orEmpty().isNotBlank(),
                            onOlder = { searchPos++ }, onNewer = { searchPos-- }
                        )
                    } else if (r != null) Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.chat_more_options)) }
                        ChatOptionsMenu(
                            expanded = menuOpen,
                            onDismiss = { menuOpen = false },
                            canOpenProfile = onOpenProfile != null && otherUid != null,
                            hasNickname = nickname.isNotBlank(),
                            muted = muted,
                            restricted = restricted,
                            blockedByMe = blockedByMe,
                            onAction = { action ->
                                when (action) {
                                    ChatMenuAction.PROFILE -> if (otherUid != null) onOpenProfile?.invoke(otherUid)
                                    ChatMenuAction.SEARCH -> search = ""
                                    ChatMenuAction.NICKNAME -> nicknameOpen = true
                                    ChatMenuAction.MUTE -> vm.setMuted(!muted)
                                    ChatMenuAction.RESTRICT -> if (restricted) vm.setRestricted(false) else confirmRestrict = true
                                    ChatMenuAction.REPORT -> reporting = ReportDraft(message = null)
                                    ChatMenuAction.BLOCK -> if (blockedByMe) vm.unblock() else confirmBlock = true
                                }
                            }
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.imePadding()) {
                Column {
                    if (uploading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    when {
                        blocked -> Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Block, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                if (blockedByMe) stringResource(R.string.chat_you_blocked, otherName)
                                else stringResource(R.string.chat_cannot_send),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        recording -> RecordingBar(
                            elapsed = { vm.recordingElapsed() },
                            onCancel = vm::cancelRecording,
                            onSend = vm::stopAndSend
                        )
                        else -> Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            // #202: emojis dentro del campo a la izquierda; foto y GIF dentro a la derecha. El audio, fuera.
                            OutlinedTextField(
                                value = text, onValueChange = { text = it },
                                placeholder = { Text(stringResource(R.string.chat_message_hint)) },
                                maxLines = 5,
                                shape = MaterialTheme.shapes.extraLarge,
                                interactionSource = fieldInteraction,
                                leadingIcon = {
                                    IconButton(onClick = {
                                        if (emojiOpen) {
                                            emojiOpen = false
                                            keyboard?.show()
                                        } else {
                                            keyboard?.hide()
                                            emojiOpen = true
                                        }
                                    }) {
                                        if (emojiOpen) Icon(Icons.Outlined.Keyboard, stringResource(R.string.chat_keyboard))
                                        else Icon(Icons.Outlined.EmojiEmotions, stringResource(R.string.chat_emojis))
                                    }
                                },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // Sin clave de GIPHY (secrets.properties) no se enseña un selector que solo daría error.
                                        if (giphyConfigured) {
                                            IconButton(onClick = { giphyOpen = true }) { Icon(Icons.Outlined.Gif, stringResource(R.string.chat_gifs_and_stickers)) }
                                        }
                                        IconButton(onClick = { photoPicker.choose() }) { Icon(Icons.Outlined.AddPhotoAlternate, stringResource(R.string.chat_photo)) }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            if (text.text.isBlank()) {
                                FilledIconButton(onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                        PackageManager.PERMISSION_GRANTED
                                    if (granted) vm.startRecording(context) else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                }) { Icon(Icons.Filled.Mic, stringResource(R.string.chat_record_voice)) }
                            } else {
                                FilledIconButton(onClick = { vm.sendText(text.text); text = TextFieldValue("") }) {
                                    Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.action_send))
                                }
                            }
                        }
                    }
                    if (emojiOpen && !blocked && !recording) {
                        EmojiPanel(value = text, onValueChange = { text = it })
                    }
                }
            }
        }
    ) { padding ->
        val list = messages
        // Fondo: el mismo cóctel de la barra, que se mueve al inclinar o agitar el móvil.
        // Sin líquido (Solidez apagada o sin animaciones) no se dibuja ni se calcula nada.
        if (LocalLiquidEnabled.current) LiquidBackground(Modifier.fillMaxSize().padding(padding))
        when {
            list == null -> LoadingBox(Modifier.padding(padding))
            list.isEmpty() -> EmptyState(
                Icons.Outlined.Forum, stringResource(R.string.chat_empty_title),
                stringResource(R.string.chat_empty_message, otherName),
                modifier = Modifier.padding(padding)
            )
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                state = listState,
                reverseLayout = true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(reversed, key = { _, m -> m.id }) { _, msg ->
                    MessageItem(
                        message = msg,
                        highlighted = msg.id == highlightedId,
                        mine = msg.senderId == me.uid,
                        myUid = me.uid,
                        onLongPress = { selected = msg },
                        onReactionTap = { emoji -> vm.react(msg, emoji) },
                        onOpenImage = { viewer = it },
                        onOpenRecipe = { onOpenRecipe(msg.id) },
                        onSaveRecipe = if (canSaveRecipes && msg.senderId != me.uid) ({ vm.saveRecipe(msg) }) else null
                    )
                }
            }
        }
    }

    // Reaccionar / borrar
    selected?.let { msg ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(stringResource(R.string.chat_react)) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        REACTION_EMOJIS.forEach { emoji ->
                            val mineSelected = msg.reactions[me.uid] == emoji
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (mineSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { vm.react(msg, emoji); selected = null },
                                contentAlignment = Alignment.Center
                            ) { Text(emoji, style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { FitText(stringResource(R.string.action_close)) } },
            dismissButton = {
                if (msg.senderId == me.uid) TextButton(onClick = { vm.delete(msg); selected = null }) {
                    Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    FitText(stringResource(R.string.chat_delete_for_all), color = MaterialTheme.colorScheme.error)
                } else TextButton(onClick = { reporting = ReportDraft(message = msg); selected = null }) {
                    Icon(Icons.Outlined.Flag, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    FitText(stringResource(R.string.chat_report_message), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    reporting?.let { draft ->
        ReportDialog(
            title = if (draft.message != null) stringResource(R.string.chat_report_message) else stringResource(R.string.chat_report_user, realName),
            reportedName = realName,
            quoted = draft.message?.preview,
            onDismiss = { reporting = null },
            onSend = { reason, details ->
                vm.report(reason, details, draft.message)
                reporting = null
            }
        )
    }

    if (nicknameOpen && otherUid != null) {
        NicknameDialog(
            realName = realName,
            current = nickname,
            onDismiss = { nicknameOpen = false },
            onSave = { vm.setNickname(it); nicknameOpen = false }
        )
    }
    if (confirmRestrict) {
        ConfirmChatAction(
            title = stringResource(R.string.chat_restrict_title, otherName),
            message = stringResource(R.string.chat_restrict_info, otherName),
            confirm = stringResource(R.string.chat_menu_restrict),
            onDismiss = { confirmRestrict = false },
            onConfirm = { vm.setRestricted(true) }
        )
    }
    if (confirmBlock) {
        ConfirmChatAction(
            title = stringResource(R.string.chat_block_title, otherName),
            message = stringResource(R.string.chat_block_info),
            confirm = stringResource(R.string.chat_menu_block),
            onDismiss = { confirmBlock = false },
            onConfirm = { vm.block() }
        )
    }

    viewer?.let { mediaId ->
        ImageViewer(mediaId, onSave = { vm.saveToGallery(mediaId) }, onClose = { viewer = null })
    }

    if (giphyOpen) {
        GiphySheet(
            onDismiss = { giphyOpen = false },
            onPick = { item, kind -> vm.sendGiphy(item, kind); giphyOpen = false }
        )
    }
}

/** Denuncia que se está preparando. [message] = null si se denuncia a la persona en general. */
private data class ReportDraft(val message: ChatMessage?)

@Composable
private fun RecordingBar(elapsed: () -> Long, onCancel: () -> Unit, onSend: () -> Unit) {
    var ms by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) { ms = elapsed(); delay(250) }
    }
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, stringResource(R.string.action_cancel)) }
        Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.chat_recording, formatDuration(ms)), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        FilledIconButton(onClick = onSend) { Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.chat_send_voice)) }
    }
}

@Composable
private fun MessageItem(
    message: ChatMessage,
    mine: Boolean,
    myUid: String,
    /** Resultado marcado de "Buscar en el chat". */
    highlighted: Boolean = false,
    onLongPress: () -> Unit,
    onReactionTap: (String) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenRecipe: () -> Unit,
    onSaveRecipe: (() -> Unit)? = null
) {
    val shape = if (mine) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    // Con el control de solidez de los temas, las burbujas dejan ver el cóctel del fondo.
    val bubbleColor = when {
        highlighted -> MaterialTheme.colorScheme.tertiaryContainer
        mine -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }.let { it.copy(alpha = it.alpha * LocalSurfaceAlpha.current) }
    val onBubble = when {
        highlighted -> MaterialTheme.colorScheme.onTertiaryContainer
        mine -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        val neon = userNeon(message.senderName)
        val fresh = remember(message.id) { System.currentTimeMillis() - message.createdAt in 0L..8_000L }
        val effects = LocalDynamicEffects.current
        val ignition = rememberNeonIgnition(message.id, animate = fresh && effects)
        val clickable = Modifier.combinedClickable(
            onClick = {
                when (message.type) {
                    MessageType.IMAGE -> onOpenImage(message.mediaId)
                    MessageType.RECIPE -> if (message.recipe != null) onOpenRecipe()
                    else -> Unit
                }
            },
            onLongClick = onLongPress
        )
        when (message.type) {
            MessageType.STICKER -> AsyncImage(
                model = message.gifUrl, contentDescription = message.text,
                modifier = Modifier.size(140.dp).then(clickable)
            )
            else -> Surface(
                shape = shape, color = bubbleColor, contentColor = onBubble,
                // Borde neón del color de quien lo envía; los mensajes recién llegados se "encienden".
                modifier = Modifier.widthIn(max = 300.dp)
                    .neonBorder(neon, shape, intensity = { if (effects) ignition.value else 0f })
                    .clip(shape).then(clickable)
            ) {
                Column(Modifier.padding(if (message.type == MessageType.TEXT || message.type == MessageType.AUDIO) 10.dp else 4.dp)) {
                    when (message.type) {
                        MessageType.IMAGE -> RemoteImage(
                            message.mediaId,
                            Modifier.size(width = 240.dp, height = 240.dp).clip(RoundedCornerShape(14.dp))
                        )
                        MessageType.GIF -> AsyncImage(
                            model = message.gifUrl, contentDescription = message.text,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 220.dp, height = 180.dp).clip(RoundedCornerShape(14.dp))
                        )
                        MessageType.AUDIO -> AudioPlayer(message.mediaId, message.durationMs)
                        MessageType.RECIPE -> message.recipe?.let { RecipeMessageCard(it, onSave = onSaveRecipe) }
                            ?: Text(message.preview, style = MaterialTheme.typography.bodyLarge)
                        else -> Text(message.text, style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        DateUtils.time(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.End).padding(horizontal = 4.dp)
                    )
                }
            }
        }
        if (message.reactions.isNotEmpty()) {
            Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                message.reactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                    val minePick = message.reactions[myUid] == emoji
                    Surface(
                        shape = CircleShape,
                        color = if (minePick) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.clickable { onReactionTap(emoji) }
                    ) {
                        Text(
                            if (count > 1) "$emoji $count" else emoji,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

/** Foto a pantalla completa con opción de guardarla en la galería. */
@Composable
fun ImageViewer(mediaId: String, onSave: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MaterialTheme.colorScheme.scrim, modifier = Modifier.fillMaxSize()) {
            Box {
                RemoteImage(mediaId, Modifier.fillMaxSize(), backdrop = false)
                Row(Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    FilledIconButton(onClick = onSave) { Icon(Icons.Outlined.Download, stringResource(R.string.chat_save_to_gallery)) }
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

