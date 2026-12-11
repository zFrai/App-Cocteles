@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.chat

import com.barcraft.app.ui.motion.headerShine
import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.ui.components.FitText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import com.barcraft.app.notifications.AskNotificationPermissionOnce
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barcraft.app.ui.components.AccountRequiredState
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.LoadProblemBanner
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.appViewModel

@Composable
fun ChatListScreen(
    onLogin: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onFindPeople: () -> Unit,
    onOpenProfile: ((String) -> Unit)? = null
) {
    val session = LocalAppSession.current
    val me = session.profile
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    if (me != null) AskNotificationPermissionOnce()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(modifier = Modifier.headerShine(), title = { FitText(stringResource(R.string.chats_title)) }) },
        floatingActionButton = {
            if (me != null) ExtendedFloatingActionButton(
                onClick = onFindPeople,
                icon = { Icon(Icons.Outlined.PersonSearch, null) },
                text = { FitText(stringResource(R.string.chats_find_people)) }
            )
        }
    ) { padding ->
        if (me == null) {
            AccountRequiredState(session, stringResource(R.string.feature_chat), onLogin)
            return@Scaffold
        }
        val vm = appViewModel(key = "people_${me.uid}") { PeopleViewModel(it, me) }
        val people by vm.state.collectAsStateWithLifecycle()
        val rooms by vm.rooms.collectAsStateWithLifecycle()
        val problem by vm.problem.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { FitText(stringResource(R.string.chats_tab_chats)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { FitText(stringResource(R.string.chats_tab_followers, people.followers.size)) })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { FitText(stringResource(R.string.chats_tab_following, people.following.size)) })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = {
                    BadgedBox(badge = { if (people.incoming.isNotEmpty()) Badge { Text("${people.incoming.size}") } }) {
                        FitText(stringResource(R.string.chats_tab_requests))
                    }
                })
                Tab(selected = tab == 4, onClick = { tab = 4 }, text = { FitText(stringResource(R.string.chats_tab_blocked)) })
            }

            problem?.let { LoadProblemBanner(it) }
            // La pestaña Chats no espera a la lista de personas: las conversaciones salen en cuanto llegan.
            if (tab != 0 && !people.loaded) { LoadingBox(); return@Column }

            when (tab) {
                0 -> {
                    val list = rooms
                    when {
                        list == null -> LoadingBox()
                        list.isEmpty() -> EmptyState(
                            Icons.Outlined.Forum, stringResource(R.string.chats_empty_title),
                            stringResource(R.string.chats_empty_message),
                            actionLabel = stringResource(R.string.chats_find_people), onAction = onFindPeople
                        )
                        else -> {
                            // Favoritos arriba, luego por último mensaje. Los bloqueados no se muestran aquí
                            // y los restringidos van al final, en su propia sección.
                            val settings = people.settings
                            val sorted = list
                                .filter { people.byUid(it.otherId(me.uid))?.blocked != true }
                                .sortedWith(
                                    compareByDescending<com.barcraft.app.model.ChatRoom> {
                                        people.byUid(it.otherId(me.uid))?.favorite == true
                                    }.thenByDescending { it.updatedAt }
                                )
                            val (restrictedRooms, normalRooms) = sorted.partition { it.otherId(me.uid) in settings.restricted }
                            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                                items(normalRooms, key = { it.id }) { room ->
                                    RoomRow(room, me.uid, people, onOpenRoom)
                                }
                                if (restrictedRooms.isNotEmpty()) {
                                    item(key = "restricted_header") { SubHeader(stringResource(R.string.chats_restricted_section)) }
                                    items(restrictedRooms, key = { it.id }) { room ->
                                        RoomRow(room, me.uid, people, onOpenRoom)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> if (people.followers.isEmpty()) EmptyState(
                    Icons.Outlined.Group, stringResource(R.string.chats_no_followers_title),
                    stringResource(R.string.chats_no_followers_message)
                ) else LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(people.followers, key = { it.profile.uid }) { PersonRow(it, vm, onOpenRoom, onOpenProfile = onOpenProfile) }
                }
                2 -> if (people.following.isEmpty()) EmptyState(
                    Icons.Outlined.Group, stringResource(R.string.chats_no_following_title),
                    stringResource(R.string.chats_no_following_message),
                    actionLabel = stringResource(R.string.chats_find_people), onAction = onFindPeople
                ) else LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(people.following, key = { it.profile.uid }) { PersonRow(it, vm, onOpenRoom, onOpenProfile = onOpenProfile) }
                }
                3 -> if (people.incoming.isEmpty() && people.outgoing.isEmpty()) EmptyState(
                    Icons.Outlined.PersonAdd, stringResource(R.string.chats_no_requests_title),
                    stringResource(R.string.chats_no_requests_message)
                ) else LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    if (people.incoming.isNotEmpty()) item { SubHeader(stringResource(R.string.chats_requests_received)) }
                    items(people.incoming, key = { "in_" + it.profile.uid }) { PersonRow(it, vm, onOpenRoom, onOpenProfile = onOpenProfile) }
                    if (people.outgoing.isNotEmpty()) item { SubHeader(stringResource(R.string.chats_requests_sent)) }
                    items(people.outgoing, key = { "out_" + it.profile.uid }) { PersonRow(it, vm, onOpenRoom, onOpenProfile = onOpenProfile) }
                }
                else -> if (people.blocked.isEmpty()) EmptyState(
                    Icons.Outlined.Block, stringResource(R.string.chats_no_blocked_title), stringResource(R.string.chats_no_blocked_message)
                ) else LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(people.blocked, key = { it.profile.uid }) { p ->
                        ListItem(
                            leadingContent = { UserAvatar(p.profile.name, uid = p.profile.uid, photoId = p.profile.photoId) },
                            headlineContent = { Text(p.profile.name) },
                            supportingContent = { Text(stringResource(R.string.chats_blocked_label)) },
                            trailingContent = {
                                OutlinedButton(onClick = { vm.unblock(p.profile.uid, p.profile.name) }) { FitText(stringResource(R.string.chats_unblock)) }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Una conversación de la lista. Con apodo, se ve el apodo (solo lo ve quien lo puso). */
@Composable
private fun RoomRow(room: com.barcraft.app.model.ChatRoom, myUid: String, people: PeopleState, onOpenRoom: (String) -> Unit) {
    val otherUid = room.otherId(myUid)
    val name = people.settings.displayName(otherUid, room.otherName(myUid))
    val fav = people.byUid(otherUid)?.favorite == true
    val muted = people.settings.isSilenced(otherUid)
    ListItem(
        leadingContent = { UserAvatar(room.otherName(myUid), uid = otherUid) },
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (fav) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.Star, stringResource(R.string.cocktail_favorite), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
                if (muted) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Outlined.NotificationsOff, stringResource(R.string.chat_muted_icon), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
        },
        supportingContent = {
            Text(
                when {
                    room.isBlocked -> stringResource(R.string.chats_room_blocked)
                    room.lastMessage.isBlank() -> stringResource(R.string.chats_say_hi)
                    room.lastSenderId == myUid -> stringResource(R.string.chats_last_message_mine, room.lastMessage)
                    else -> room.lastMessage
                },
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        },
        trailingContent = {
            if (room.lastMessage.isNotBlank()) Text(DateUtils.relative(room.updatedAt), style = MaterialTheme.typography.labelSmall)
        },
        modifier = Modifier.clickable { onOpenRoom(room.id) }
    )
}

@Composable
private fun SubHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}
