@file:OptIn(ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.profile

import com.barcraft.app.ui.motion.coinSpin
import com.barcraft.app.ui.motion.headerShine
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.barcraft.app.BuildConfig
import com.barcraft.app.R
import com.barcraft.app.ui.components.rememberPhotoPicker
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import com.barcraft.app.ui.components.FitText
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.barcraft.app.ui.components.AvatarViewer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.os.Build
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.barcraft.app.notifications.openNotificationSettings
import com.barcraft.app.utils.appContainer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barcraft.app.data.local.LockStore
import com.barcraft.app.model.NotificationPrefs
import com.barcraft.app.model.Permissions
import com.barcraft.app.model.UserProfile
import com.barcraft.app.ui.components.RoleBadge
import com.barcraft.app.ui.lock.biometricAvailable
import com.barcraft.app.ui.components.SectionCard
import com.barcraft.app.ui.components.UserAvatar
import com.barcraft.app.ui.effects.NeonFlashText
import com.barcraft.app.ui.effects.userNeon
import com.barcraft.app.ui.motion.animatedCount
import com.barcraft.app.ui.motion.bokehBackground
import com.barcraft.app.ui.motion.neonRing
import com.barcraft.app.ui.motion.staggeredEnter
import com.barcraft.app.ui.navigation.AppView
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.ui.qr.MyQrDialog
import com.barcraft.app.ui.theme.AppTheme
import com.barcraft.app.utils.DateUtils
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.flowOf

@Composable
fun ProfileScreen(
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMyPosts: () -> Unit,
    onOpenSaved: () -> Unit
) {
    val session = LocalAppSession.current
    val me = session.profile
    val vm = appViewModel { ProfileViewModel(it) }
    val theme by vm.theme.collectAsStateWithLifecycle()
    val solidity by vm.solidity.collectAsStateWithLifecycle()
    val solidityEnabled by vm.solidityEnabled.collectAsStateWithLifecycle()
    val dynamicProfile by vm.dynamicProfile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notifier = appContainer().notifier
    var notificationsAllowed by remember { mutableStateOf(notifier.canNotify()) }
    // Al volver de los ajustes de Android se comprueba otra vez.
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = notifier.canNotify()
        onPauseOrDispose { }
    }
    val snackbar = remember { SnackbarHostState() }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importJson(context, uri)
    }
    var editing by remember { mutableStateOf(false) }
    var editingLinks by remember { mutableStateOf(false) }
    var showingQr by remember { mutableStateOf(false) }
    // Fuera de la lista: así el listener de Firestore no se crea de nuevo cada vez que el bloque entra en pantalla.
    val prefs by remember(me?.uid) { me?.let { vm.notificationPrefs(it.uid) } ?: flowOf(NotificationPrefs()) }
        .collectAsStateWithLifecycle(NotificationPrefs())

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    val uploadingPhoto by vm.uploadingPhoto.collectAsStateWithLifecycle()
    // La foto elegida pasa primero por la pantalla de recorte (círculo).
    var cropSource by rememberSaveable { mutableStateOf<String?>(null) }
    val photoPicker = rememberPhotoPicker { uri -> cropSource = uri.toString() }
    cropSource?.let { source ->
        AvatarCropScreen(
            source = Uri.parse(source),
            onCancel = { cropSource = null },
            onConfirm = { crop ->
                cropSource = null
                me?.let { vm.setPhoto(it, Uri.parse(source), crop) }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { TopAppBar(modifier = Modifier.headerShine(), title = { FitText(stringResource(R.string.profile_title)) }) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            // #191: algo menos de aire entre tarjetas para que el perfil no sea tan largo.
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Cabecera ──────────────────────────────────────────────
            item {
                SectionCard {
                    val scheme = MaterialTheme.colorScheme
                    Column(
                        Modifier
                            .fillMaxWidth()
                            // Luces de bar desenfocadas moviéndose despacio detrás de la cabecera.
                            .bokehBackground(listOf(scheme.primary, scheme.tertiary, scheme.secondary)),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.padding(8.dp).staggeredEnter(0)) {
                            if (me != null) {
                                // Aro de neón: sello de las cuentas profesionales (barman y admin).
                                val ring = if (Permissions.canPublishPosts(me.role)) {
                                    Modifier.neonRing(listOf(scheme.primary, scheme.tertiary, scheme.secondary))
                                } else Modifier
                                Box(ring) {
                                    ProfilePhoto(
                                        me = me,
                                        uploading = uploadingPhoto,
                                        onChange = { photoPicker.choose() },
                                        onRemove = { vm.removePhoto(me) }
                                    )
                                }
                            } else {
                                UserAvatar(stringResource(R.string.profile_guest), size = 84.dp, modifier = Modifier.coinSpin())
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        // El nombre destella en neón (su color) al entrar en el perfil.
                        val myName = me?.name ?: stringResource(R.string.profile_guest)
                        NeonFlashText(
                            myName,
                            color = userNeon(myName),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.staggeredEnter(1)
                        )
                        if (me != null) {
                            val statsFlow = remember(me.uid) { vm.stats(me.uid) }
                            val stats by statsFlow.collectAsStateWithLifecycle(ProfileStats())
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth().staggeredEnter(2),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileStat(stats.posts, stringResource(R.string.profile_stat_posts))
                                ProfileStat(stats.followers, stringResource(R.string.profile_stat_followers))
                                ProfileStat(stats.following, stringResource(R.string.profile_stat_following))
                            }
                            Spacer(Modifier.height(10.dp))
                            if (me.handle.isNotBlank()) {
                                // Su identificador único: lo pueden usar otros para encontrarle en la pestaña Buscar.
                                // #203: copiar el @nombre#code y el QR juntos y centrados.
                                val clipboard = LocalClipboardManager.current
                                val scope = rememberCoroutineScope()
                                val copiedMsg = stringResource(R.string.profile_handle_copied, me.handle)
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(me.handle))
                                            // Desde Android 13 el propio sistema avisa de que se ha copiado.
                                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) scope.launch { snackbar.showSnackbar(copiedMsg) }
                                        },
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, stringResource(R.string.profile_copy_handle, me.handle))
                                        Spacer(Modifier.width(6.dp))
                                        FitText(me.handle, style = MaterialTheme.typography.titleMedium)
                                    }
                                    TextButton(onClick = { showingQr = true }) {
                                        Icon(Icons.Outlined.QrCode2, null)
                                        Spacer(Modifier.width(6.dp))
                                        FitText(stringResource(R.string.profile_my_qr))
                                    }
                                }
                                Text(
                                    stringResource(R.string.profile_share_handle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.staggeredEnter(3)) { RoleBadge(me.role, showUser = true) }
                            if (me.bio.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    me.bio,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.staggeredEnter(4)
                                )
                            }
                            if (!me.links.isEmpty) {
                                Spacer(Modifier.height(12.dp))
                                WhereToFindMe(me.links)
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { editing = true }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.Edit, null)
                                    Spacer(Modifier.width(8.dp))
                                    FitText(stringResource(R.string.profile_edit))
                                }
                                OutlinedButton(onClick = { editingLinks = true }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.Place, null)
                                    Spacer(Modifier.width(8.dp))
                                    FitText(stringResource(R.string.profile_where_to_find_me))
                                }
                            }
                        } else {
                            Text(
                                if (session.firebaseEnabled) stringResource(R.string.profile_guest_mode)
                                else stringResource(R.string.profile_local_mode),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (session.firebaseEnabled) {
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = onLogin) {
                                    Icon(Icons.AutoMirrored.Outlined.Login, null)
                                    Spacer(Modifier.width(8.dp))
                                    FitText(stringResource(R.string.profile_login))
                                }
                            }
                        }
                    }
                }
            }

            // ── Soy barman (#125): solicitud que revisa un Admin ──────
            if (me != null && !me.isAdmin) item {
                BarmanRequestSection(me, snackbar) { r ->
                    vm.updateLinks(me.uid, me.links.copy(placeName = r.local, placeAddress = r.localAddress))
                }
            }

            // ── Vista Barman / Vista Cliente (#123) ───────────────────
            if (session.canSwitchView) item {
                val clientView = session.view == AppView.CLIENTE
                SectionCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.profile_client_view)) },
                        supportingContent = {
                            Text(
                                if (clientView) stringResource(R.string.profile_client_view_on)
                                else stringResource(R.string.profile_client_view_off)
                            )
                        },
                        leadingContent = { Icon(Icons.Outlined.SwapHoriz, null) },
                        trailingContent = { Switch(checked = clientView, onCheckedChange = null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        // Toda la fila es el interruptor: TalkBack lo lee como uno solo (#112).
                        modifier = Modifier.toggleable(clientView, role = Role.Switch, onValueChange = vm::setClientView)
                    )
                }
            }

            // ── Mis publicaciones y Guardados ─────────────────────────
            if (me != null) item {
                val savedVm = appViewModel(key = "saved_${me.uid}") { SavedPostsViewModel(it, me) }
                val updated by savedVm.updatedCount.collectAsStateWithLifecycle()
                val itemColors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                SectionCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    Column {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_my_posts)) },
                            supportingContent = { Text(stringResource(R.string.profile_my_posts_desc)) },
                            leadingContent = { Icon(Icons.Outlined.Forum, null) },
                            colors = itemColors,
                            modifier = Modifier.clickable(onClick = onOpenMyPosts)
                        )
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_saved)) },
                            supportingContent = {
                                Text(
                                    if (updated > 0) pluralStringResource(R.plurals.profile_saved_updated, updated, updated)
                                    else stringResource(R.string.profile_saved_desc)
                                )
                            },
                            leadingContent = { Icon(Icons.Outlined.BookmarkBorder, null) },
                            trailingContent = { if (updated > 0) Badge { Text("$updated") } },
                            colors = itemColors,
                            modifier = Modifier.clickable(onClick = onOpenSaved)
                        )
                    }
                }
            }

            // ── Configuración: privacidad y avisos (plegada, #191) ────
            if (me != null) item {
                val itemColors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                CollapsibleSection(
                    title = stringResource(R.string.profile_section_settings),
                    summary = stringResource(R.string.profile_section_settings_summary),
                    icon = Icons.Outlined.Settings
                ) {
                        Column {
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.profile_private_account)) },
                                supportingContent = {
                                    Text(
                                        if (me.privateAccount) stringResource(R.string.profile_private_on)
                                        else stringResource(R.string.profile_private_off)
                                    )
                                },
                                leadingContent = { Icon(if (me.privateAccount) Icons.Outlined.Lock else Icons.Outlined.Public, null) },
                                trailingContent = { Switch(checked = me.privateAccount, onCheckedChange = null) },
                                colors = itemColors,
                                modifier = Modifier.toggleable(me.privateAccount, role = Role.Switch) { vm.setPrivateAccount(me.uid, it) }
                            )
                            // Sin permiso de Android no llega ningún aviso: se ofrece activarlo (#115).
                            if (!notificationsAllowed) ListItem(
                                headlineContent = { Text(stringResource(R.string.profile_notify_blocked)) },
                                supportingContent = { Text(stringResource(R.string.profile_notify_blocked_hint)) },
                                leadingContent = { Icon(Icons.Outlined.NotificationsOff, null) },
                                modifier = Modifier.clickable { openNotificationSettings(context) },
                                colors = itemColors
                            )
                            NotificationSwitch(stringResource(R.string.profile_notify_comments), prefs.comments, itemColors) {
                                vm.setNotificationPref(me.uid, NotificationPrefs.COMMENTS, it)
                            }
                            NotificationSwitch(stringResource(R.string.profile_notify_messages), prefs.messages, itemColors) {
                                vm.setNotificationPref(me.uid, NotificationPrefs.MESSAGES, it)
                            }
                            NotificationSwitch(stringResource(R.string.profile_notify_followers), prefs.followers, itemColors) {
                                vm.setNotificationPref(me.uid, NotificationPrefs.FOLLOWERS, it)
                            }
                            Text(
                                stringResource(R.string.profile_notify_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                }
            }

            // ── Administración (solo Admin; antes era una pestaña) ────
            if (me?.isAdmin == true) item {
                SectionCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.profile_admin_panel)) },
                        supportingContent = { Text(stringResource(R.string.profile_admin_panel_desc)) },
                        leadingContent = { Icon(Icons.Outlined.AdminPanelSettings, null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.clickable(onClick = onOpenAdmin)
                    )
                }
            }

            // ── Tema ──────────────────────────────────────────────────
            // Todos los usuarios eligen su tema, también los comensales.
            item {
                ThemePicker(
                    current = theme,
                    onApply = vm::setTheme,
                    solidity = solidity,
                    onSolidityChange = vm::setSolidity,
                    solidityEnabled = solidityEnabled,
                    onSolidityEnabledChange = vm::setSolidityEnabled,
                    // Solo en la Vista Barman: en la de Cliente las animaciones van siempre.
                    dynamicProfile = if (session.view == AppView.BARMAN) dynamicProfile else null,
                    onDynamicProfileChange = vm::setDynamicProfile
                )
            }

            // ── Seguridad y almacenamiento ────────────────────────────
            if (me != null) item {
                var bio by remember { mutableStateOf(vm.isBiometricEnabled(me.uid)) }
                var downloads by remember { mutableStateOf(vm.downloadsBytes()) }
                val hasBiometric = remember { context.biometricAvailable() }
                CollapsibleSection(
                    title = stringResource(R.string.profile_section_security),
                    summary = stringResource(R.string.profile_section_security_summary),
                    icon = Icons.Outlined.Security
                ) {
                        Column {
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.profile_fingerprint)) },
                                supportingContent = {
                                    Text(if (hasBiometric) stringResource(R.string.profile_fingerprint_desc, LockStore.PIN_EVERY) else stringResource(R.string.profile_fingerprint_unavailable))
                                },
                                leadingContent = { Icon(Icons.Outlined.Fingerprint, null) },
                                trailingContent = {
                                    Switch(checked = bio && hasBiometric, enabled = hasBiometric, onCheckedChange = null)
                                },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.toggleable(bio && hasBiometric, enabled = hasBiometric, role = Role.Switch) {
                                    vm.setBiometric(me.uid, it); bio = it
                                }
                            )
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.profile_change_pin)) },
                                leadingContent = { Icon(Icons.Outlined.Password, null) },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.clickable { vm.changePin(me.uid) }
                            )
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.profile_lock_now)) },
                                leadingContent = { Icon(Icons.Outlined.Lock, null) },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.clickable { vm.lockNow() }
                            )
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.profile_downloads)) },
                                supportingContent = { Text(stringResource(R.string.profile_downloads_desc, formatBytes(downloads))) },
                                leadingContent = { Icon(Icons.Outlined.CleaningServices, null) },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.clickable { vm.clearDownloads(); downloads = vm.downloadsBytes() }
                            )
                        }
                }
            }

            // ── Datos y cuenta (plegada, #191) ────────────────────────
            item {
                CollapsibleSection(
                    title = stringResource(R.string.profile_section_data),
                    summary = stringResource(R.string.profile_section_data_summary),
                    icon = Icons.Outlined.Storage
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_export)) },
                            supportingContent = { Text(stringResource(R.string.profile_export_desc)) },
                            leadingContent = { Icon(Icons.Outlined.FileDownload, null) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.clickable {
                                vm.exportJson { json ->
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.profile_export_subject))
                                        putExtra(Intent.EXTRA_TEXT, json)
                                    }
                                    context.startActivity(Intent.createChooser(send, context.getString(R.string.profile_export_chooser)))
                                }
                            }
                        )
                        // Importar una copia (#75): solo en la Vista Barman, que es la que tiene recetas.
                        if (session.canCreateRecipes) ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_import)) },
                            supportingContent = { Text(stringResource(R.string.profile_import_desc)) },
                            leadingContent = { Icon(Icons.Outlined.FileUpload, null) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.clickable {
                                runCatching { importPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                            }
                        )
                        if (!session.firebaseEnabled) ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_firebase_off)) },
                            supportingContent = { Text(stringResource(R.string.profile_firebase_off_desc)) },
                            leadingContent = { Icon(Icons.Outlined.CloudOff, null) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        )
                        if (me != null) ListItem(
                            headlineContent = { Text(stringResource(R.string.profile_member_since)) },
                            supportingContent = { Text(DateUtils.date(me.createdAt)) },
                            leadingContent = { Icon(Icons.Outlined.Info, null) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        )
                    }
                }
            }

            // Cerrar sesión siempre a la vista, fuera de los bloques plegados.
            if (me != null) item {
                SectionCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.profile_logout), color = MaterialTheme.colorScheme.error) },
                        leadingContent = { Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.clickable(onClick = onLogout)
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.profile_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (editing && me != null) {
        var name by rememberSaveable { mutableStateOf(me.name) }
        var bio by rememberSaveable { mutableStateOf(me.bio) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(stringResource(R.string.profile_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.profile_edit_name)) }, singleLine = true)
                    OutlinedTextField(
                        bio, { bio = it.take(UserProfile.BIO_MAX) },
                        label = { Text(stringResource(R.string.profile_edit_bio)) },
                        supportingText = { Text(stringResource(R.string.profile_edit_bio_counter, bio.length, UserProfile.BIO_MAX)) },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = { vm.updateProfile(me.uid, name, bio); editing = false }) { FitText(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { FitText(stringResource(R.string.action_cancel)) } }
        )
    }

    if (showingQr && me != null) {
        MyQrDialog(me, onDismiss = { showingQr = false })
    }

    if (editingLinks && me != null) {
        EditLinksDialog(
            initial = me.links,
            onDismiss = { editingLinks = false },
            onSave = { vm.updateLinks(me.uid, it); editingLinks = false }
        )
    }
}

@Composable
private fun NotificationSwitch(
    title: String,
    checked: Boolean,
    colors: androidx.compose.material3.ListItemColors,
    onChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(if (checked) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = colors,
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024f)
    else -> "%.1f MB".format(bytes / (1024f * 1024f))
}

/** Contador de la cabecera del perfil: cuenta desde cero al abrir la pantalla. */
@Composable
private fun ProfileStat(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "${animatedCount(value)}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Foto de perfil grande de la cabecera (#197): al tocarla se ve en grande; manteniéndola pulsada
 * sale la opción de cambiarla o quitarla. Sin foto, tocarla ya abre el selector para poner una.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfilePhoto(me: UserProfile, uploading: Boolean, onChange: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    val hasPhoto = me.photoId.isNotBlank()
    Box(
        Modifier
            .size(84.dp)
            .combinedClickable(
                enabled = !uploading,
                onClickLabel = stringResource(if (hasPhoto) R.string.image_view_full else R.string.profile_photo_change),
                onLongClickLabel = stringResource(R.string.profile_photo_change),
                onLongClick = { if (hasPhoto) menu = true else onChange() },
                onClick = { if (hasPhoto) viewing = true else onChange() }
            )
    ) {
        // Moneda (#204): arrastrar la foto a un lado la hace girar como una moneda.
        UserAvatar(me.name, size = 84.dp, uid = me.uid, photoId = me.photoId, modifier = Modifier.coinSpin())
        if (uploading) {
            Box(
                Modifier.matchParentSize().clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp, color = Color.White) }
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.align(Alignment.BottomEnd).size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.PhotoCamera, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }

    if (viewing) AvatarViewer(me.name, uid = me.uid, photoId = me.photoId, onClose = { viewing = false })

    if (menu) {
        AlertDialog(
            onDismissRequest = { menu = false },
            title = { Text(stringResource(R.string.profile_photo_title)) },
            text = {
                Column {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.profile_photo_change)) },
                        leadingContent = { Icon(Icons.Outlined.PhotoCamera, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { menu = false; onChange() }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.profile_photo_remove)) },
                        leadingContent = { Icon(Icons.Outlined.Delete, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { menu = false; onRemove() }
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { menu = false }) { FitText(stringResource(R.string.action_cancel)) } }
        )
    }
}
