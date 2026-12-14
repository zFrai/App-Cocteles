@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.profile

import com.barcraft.app.ui.motion.coinSpin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.barcraft.app.ui.components.AvatarViewer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barcraft.app.R
import com.barcraft.app.model.ReportSubject
import com.barcraft.app.model.ReportTarget
import com.barcraft.app.ui.social.rememberContentReport
import androidx.compose.material.icons.outlined.Flag
import com.barcraft.app.model.FavoriteSort
import com.barcraft.app.model.FollowState
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.model.UserProfile
import com.barcraft.app.ui.chat.PeopleViewModel
import com.barcraft.app.ui.chat.Person
import com.barcraft.app.ui.components.EmptyState
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.components.LoadingBox
import com.barcraft.app.ui.components.RoleBadge
import com.barcraft.app.ui.components.SectionCard
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.effects.NeonFlashText
import com.barcraft.app.ui.motion.bokehBackground
import com.barcraft.app.ui.motion.neonRing
import com.barcraft.app.ui.effects.userNeon
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.appViewModel

/**
 * Qué se puede ver del perfil de otra persona (#119): una cuenta pública la ve cualquiera con cuenta;
 * una privada, solo quien la sigue (y los Admins, que moderan).
 */
fun canSeeProfile(viewer: UserProfile, person: Person): Boolean =
    !person.profile.privateAccount || person.iFollow == FollowState.FOLLOWING || viewer.isAdmin

/** Perfil de otra persona: foto, descripción, redes, local donde trabaja y sus Favoritos (#119). */
@Composable
fun UserProfileScreen(
    uid: String,
    onBack: () -> Unit,
    onOpenChat: (roomId: String) -> Unit,
    /** Abrir una receta de sus Favoritos (#119). */
    onOpenRecipe: (SharedRecipe) -> Unit = {}
) {
    val me = LocalAppSession.current.profile ?: return
    val vm = appViewModel(key = "people_profile_${me.uid}") { PeopleViewModel(it, me) }
    val people by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    val person = people.byUid(uid)
    val report = rememberContentReport(snackbar, onLogin = {})
    // Favoritos (#119): se leen solo si se puede ver el perfil completo (las reglas también lo exigen).
    val canSee = person != null && !person.blocked && canSeeProfile(me, person)
    val favVm = if (canSee) appViewModel(key = "profile_favs_${uid}_${me.uid}") {
        ProfileFavoritesViewModel(it, uid, me.uid)
    } else null
    val favorites = favVm?.favorites?.collectAsStateWithLifecycle()?.value
    val favSort = favVm?.sort?.collectAsStateWithLifecycle()?.value ?: FavoriteSort.LATEST

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { FitText(person?.profile?.name ?: stringResource(R.string.user_profile_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    // Denunciar el perfil (#116).
                    if (person != null && uid != me.uid) IconButton(onClick = {
                        report(ReportSubject(ReportTarget.USER, uid, uid, person.profile.name, preview = person.profile.bio))
                    }) { Icon(Icons.Outlined.Flag, stringResource(R.string.report_title_user, person.profile.name)) }
                }
            )
        }
    ) { padding ->
        when {
            !people.loaded -> LoadingBox(Modifier.padding(padding))
            // No existe, me ha bloqueado... o la he bloqueado yo: no se muestra nada.
            person == null || person.blocked -> EmptyState(
                Icons.Outlined.PersonOff, stringResource(R.string.user_profile_unavailable_title),
                stringResource(R.string.user_profile_unavailable_message),
                modifier = Modifier.padding(padding)
            )
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { ProfileHeader(person) }
                item { FollowActions(person, vm, onOpenChat) }
                if (canSeeProfile(me, person)) {
                    val p = person.profile
                    if (p.bio.isNotBlank()) item {
                        SectionCard {
                            Text(p.bio, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (!p.links.isEmpty) item {
                        SectionCard { WhereToFindMe(p.links, Modifier.fillMaxWidth()) }
                    }
                    if (p.bio.isBlank() && p.links.isEmpty) item {
                        Text(
                            stringResource(R.string.user_profile_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (favVm != null) profileFavorites(
                        favorites = favorites,
                        sort = favSort,
                        canFilter = FavoriteSort.canFilter(me),
                        onSort = favVm::setSort,
                        onOpen = onOpenRecipe
                    )
                } else item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.user_profile_private),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(person: Person) {
    val p = person.profile
    val neon = userNeon(p.name)
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            // Luces de bar desenfocadas detrás de la cabecera, con el color de esta persona.
            .bokehBackground(listOf(neon, scheme.primary, scheme.tertiary)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Aro de neón girando alrededor del avatar, en todos los perfiles, del color del usuario.
        // #197: al tocar su foto se ve en grande.
        var viewingPhoto by remember { mutableStateOf(false) }
        Box(Modifier.padding(10.dp).neonRing(listOf(neon, scheme.tertiary, neon, scheme.primary))) {
            // Moneda (#204): arrastrar la foto a un lado la hace girar como una moneda.
            UserAvatar(
                p.name, size = 96.dp, uid = p.uid, photoId = p.photoId,
                modifier = Modifier.clip(CircleShape)
                    .clickable(enabled = p.photoId.isNotBlank(), onClickLabel = stringResource(R.string.image_view_full)) { viewingPhoto = true }
                    .coinSpin()
            )
        }
        if (viewingPhoto) AvatarViewer(p.name, uid = p.uid, photoId = p.photoId, onClose = { viewingPhoto = false })
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // El nombre destella en neón (su color) al entrar en el perfil.
            NeonFlashText(p.name, color = userNeon(p.name), style = MaterialTheme.typography.headlineSmall)
            if (p.privateAccount) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.Lock, stringResource(R.string.person_private_account), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (p.handle.isNotBlank()) Text(p.handle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        RoleBadge(p.role, showUser = true)
        val status = when {
            person.mutual -> stringResource(R.string.person_mutual)
            person.followsMe == FollowState.FOLLOWING -> stringResource(R.string.person_follows_you)
            person.followsMe == FollowState.REQUESTED -> stringResource(R.string.person_wants_to_follow)
            else -> null
        }
        if (status != null) {
            Spacer(Modifier.height(4.dp))
            Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FollowActions(person: Person, vm: PeopleViewModel, onOpenChat: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
        when (person.iFollow) {
            FollowState.NONE -> Button(onClick = { vm.follow(person) }) {
                Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                FitText(if (person.profile.privateAccount) stringResource(R.string.person_request) else stringResource(R.string.person_follow))
            }
            FollowState.REQUESTED -> OutlinedButton(onClick = { vm.unfollow(person) }) {
                FitText(stringResource(R.string.person_request_sent))
            }
            FollowState.FOLLOWING -> OutlinedButton(onClick = { vm.unfollow(person) }) {
                FitText(stringResource(R.string.person_unfollow))
            }
        }
        if (person.followsMe == FollowState.REQUESTED) FilledTonalButton(onClick = { vm.acceptFollower(person) }) {
            FitText(stringResource(R.string.person_accept))
        }
        if (person.canChat) FilledTonalButton(onClick = { vm.openChat(person, onOpenChat) }) {
            Icon(Icons.AutoMirrored.Outlined.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
            FitText(stringResource(R.string.person_write))
        }
    }
}
