@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.barcraft.app.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import com.barcraft.app.ui.motion.LocalNavAnimatedScope
import com.barcraft.app.ui.motion.LocalSharedTransitionScope
import com.barcraft.app.ui.motion.NavMotion
import com.barcraft.app.ui.motion.rememberSystemAnimationsOff

import androidx.compose.ui.res.stringResource
import com.barcraft.app.R
import com.barcraft.app.ui.components.FitText
import com.barcraft.app.ui.effects.LiquidOverlay
import com.barcraft.app.ui.effects.LocalLiquidState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import com.barcraft.app.ui.effects.cocktailColors
import com.barcraft.app.ui.effects.liquidDrops
import com.barcraft.app.ui.effects.rememberLiquidState
import com.barcraft.app.ui.effects.tapSparks
import com.barcraft.app.ui.theme.LocalDynamicEffects
import com.barcraft.app.ui.theme.LocalLiquidEnabled
import com.barcraft.app.ui.theme.LocalReduceMotion
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.barcraft.app.ui.admin.AdminScreen
import com.barcraft.app.ui.auth.AuthFlow
import com.barcraft.app.ui.auth.BannedScreen
import com.barcraft.app.ui.auth.SessionLoadingScreen
import com.barcraft.app.ui.chat.ChatListScreen
import com.barcraft.app.ui.chat.ChatRecipeScreen
import com.barcraft.app.ui.chat.ChatScreen
import com.barcraft.app.ui.chat.PendingRecipeShare
import com.barcraft.app.ui.chat.RecipeChatPickerScreen
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.ui.chat.PeopleScreen
import com.barcraft.app.ui.components.AccountRequiredState
import com.barcraft.app.ui.social.FavoriteDetailScreen
import com.barcraft.app.ui.social.FavoritesScreen
import com.barcraft.app.ui.cocktails.CocktailDetailScreen
import com.barcraft.app.ui.cocktails.CocktailEditorScreen
import com.barcraft.app.ui.cocktails.RecipesPane
import com.barcraft.app.ui.lock.LockGate
import com.barcraft.app.ui.profile.MyPostsScreen
import com.barcraft.app.ui.profile.ProfileScreen
import com.barcraft.app.ui.profile.SavedPostsScreen
import com.barcraft.app.ui.profile.UserProfileScreen
import com.barcraft.app.ui.social.ComposePostScreen
import com.barcraft.app.ui.social.FeedScreen
import com.barcraft.app.ui.social.PostDetailScreen
import com.barcraft.app.ui.social.SharedRecipeScreen
import com.barcraft.app.utils.IncomingShare
import com.barcraft.app.notifications.NotificationRoute
import com.barcraft.app.utils.appViewModel
import com.barcraft.app.update.UpdatePrompt

/** Punto de entrada de la interfaz: decide entre login, bloqueo o la app. */
@Composable
fun BarCraftRoot() {
    val sessionVm = appViewModel { SessionViewModel(it) }
    val state by sessionVm.state.collectAsStateWithLifecycle()
    val clientView by sessionVm.clientView.collectAsStateWithLifecycle()
    val dynamicProfile by sessionVm.dynamicProfile.collectAsStateWithLifecycle()
    val solidityOn by sessionVm.solidityEnabled.collectAsStateWithLifecycle()

    // Animaciones decorativas según la vista: siempre en la de Cliente (y en login, bloqueo...),
    // en la de Barman solo con "Perfil dinámico".
    // "Quitar animaciones" de Android (escala 0) manda sobre todo: sin efectos ni transiciones (#124).
    val reduceMotion = rememberSystemAnimationsOff()
    val effects = !reduceMotion && when (val s = state) {
        is SessionState.Local -> dynamicEffectsFor(viewFor(null, clientView, s.firebaseEnabled), dynamicProfile)
        is SessionState.SignedIn -> dynamicEffectsFor(viewFor(s.profile.role, clientView), dynamicProfile)
        else -> true
    }

    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalDynamicEffects provides effects,
        LocalLiquidEnabled provides (effects && solidityOn)
    ) {
    // Chispazo de neón en cada pulsación, en toda la app (login incluido).
    Box(Modifier.fillMaxSize().then(if (effects) Modifier.tapSparks() else Modifier)) {
    when (val s = state) {
        SessionState.Loading -> SessionLoadingScreen(onLogout = sessionVm::logout)
        SessionState.SignedOut -> AuthFlow(onContinueAsGuest = sessionVm::continueAsGuest)
        is SessionState.Banned -> BannedScreen(s.profile, onLogout = sessionVm::logout)
        is SessionState.Local -> MainScaffold(
            session = AppSession(
                profile = null,
                firebaseEnabled = s.firebaseEnabled,
                view = viewFor(null, clientView, s.firebaseEnabled)
            ),
            onLogin = sessionVm::goToLogin,
            onLogout = sessionVm::logout
        )
        is SessionState.SignedIn -> LockGate(s.profile, onLogout = sessionVm::logout) {
            MainScaffold(
                session = AppSession(
                    profile = s.profile,
                    firebaseEnabled = true,
                    view = viewFor(s.profile.role, clientView)
                ),
                onLogin = sessionVm::goToLogin,
                onLogout = sessionVm::logout
            )
        }
    }
    // Aviso de versión nueva en GitHub Releases: en cualquier pantalla y sin cuenta; sin red no sale nada.
    UpdatePrompt()
    }
    }
}

@Composable
private fun MainScaffold(session: AppSession, onLogin: () -> Unit, onLogout: () -> Unit) {
    // Si cambia la vista (un Admin cambia el rol o la persona pasa a la Vista Cliente), se rehace
    // la navegación con la barra y la pestaña inicial de esa vista, sin reiniciar la app (#123).
    key(session.view) { MainScaffoldFor(session, onLogin, onLogout) }
}

@Composable
private fun MainScaffoldFor(session: AppSession, onLogin: () -> Unit, onLogout: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination

    val tabs = TopDestination.forView(session.view)
    val showBottomBar = tabs.any { tab -> current?.hierarchy?.any { it.route == tab.route } == true }

    // Cóctel de la barra inferior: se mueve con el móvil y salpica gotas al agitarlo. Sin líquido
    // (Solidez apagada o sin animaciones) no se crea: ni sensor ni bucle de fotogramas.
    val liquid = if (LocalLiquidEnabled.current) rememberLiquidState(enabled = showBottomBar) else null
    val cocktail = cocktailColors()

    CompositionLocalProvider(LocalAppSession provides session, LocalLiquidState provides liquid) {
        Box(Modifier.fillMaxSize().then(if (liquid != null) Modifier.liquidDrops(liquid, cocktail) else Modifier)) {
        Scaffold(
            // La barra real va por encima (abajo); aquí solo se reserva su hueco, sin fondo ni borde.
            bottomBar = {
                if (showBottomBar) {
                    Spacer(Modifier.fillMaxWidth().navigationBarsPadding().height(CocktailNavBarHeight))
                }
            }
        ) { padding ->
            // Solo se aplica el hueco inferior; cada pantalla dibuja su propia barra superior.
            val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
            Box(Modifier.fillMaxSize().padding(bottom).consumeWindowInsets(bottom)) {
                AppNavHost(nav, session, onLogin, onLogout)
            }
        }
        if (showBottomBar) {
            // Cóctel a pantalla completa: se queda en la parte de abajo de verdad aunque gires el móvil.
            val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            if (liquid != null) LiquidOverlay(liquid, depth = CocktailNavBarHeight + navInset, modifier = Modifier.fillMaxSize())
            CocktailNavBar(
                tabs = tabs,
                isSelected = { tab -> current?.hierarchy?.any { it.route == tab.route } == true },
                onSelect = { tab -> nav.navigateToTab(tab.route) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(CocktailNavBarHeight)
            )
        }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun AppNavHost(
    nav: NavHostController,
    session: AppSession,
    onLogin: () -> Unit,
    onLogout: () -> Unit
) {
    // Una URL o foto compartida desde otra app abre un cóctel nuevo (el editor la recoge).
    val shared by IncomingShare.pending.collectAsStateWithLifecycle()
    LaunchedEffect(shared) {
        // Solo en la Vista Barman, que es la que tiene recetas propias.
        if (shared != null && session.canCreateRecipes) nav.navigate(Routes.editor()) { launchSingleTop = true }
    }
    // Al tocar una notificación se abre su chat, perfil o publicación (#115). Solo con cuenta.
    val fromNotification by NotificationRoute.pending.collectAsStateWithLifecycle()
    LaunchedEffect(fromNotification, session.profile?.uid) {
        if (fromNotification != null && session.profile != null) {
            NotificationRoute.consume()?.let { nav.navigate(it) { launchSingleTop = true } }
        }
    }
    // Enviar una receta por chat (#113): solo con cuenta, porque el chat la necesita.
    val sendByChat: ((SharedRecipe) -> Unit)? = if (session.profile == null) null else { recipe ->
        PendingRecipeShare.recipe = recipe
        nav.navigate(Routes.SEND_RECIPE)
    }
    val reduceMotion = LocalReduceMotion.current
    val motion = remember(reduceMotion) {
        NavMotion(reduceMotion) { route -> TopDestination.entries.any { it.route == route } }
    }
    // SharedTransitionLayout permite que la foto de un cóctel "vuele" de la lista a su detalle.
    SharedTransitionLayout(Modifier.fillMaxSize()) {
    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
    NavHost(
        navController = nav,
        startDestination = TopDestination.startFor(session.view).route,
        enterTransition = motion.enter,
        exitTransition = motion.exit,
        popEnterTransition = motion.popEnter,
        popExitTransition = motion.popExit
    ) {
        // ── Recetas (Room, funciona sin conexión) ─────────────────────
        composable(Routes.RECIPES) {
            CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                // En tablet, lista y detalle lado a lado (#67).
                RecipesPane(
                    onOpen = { nav.navigate(Routes.cocktail(it)) },
                    onEdit = { nav.navigate(Routes.editor(it)) },
                    onCreate = { nav.navigate(Routes.editor()) },
                    onShare = { nav.navigate(Routes.compose(it)) },
                    onSendByChat = sendByChat
                )
            }
        }
        composable(
            Routes.COCKTAIL,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                CocktailDetailScreen(
                    cocktailId = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(Routes.editor(it)) },
                    onShare = { nav.navigate(Routes.compose(it)) },
                    onSendByChat = sendByChat
                )
            }
        }
        composable(
            Routes.EDITOR,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            CocktailEditorScreen(
                cocktailId = entry.arguments?.getLong("id") ?: 0L,
                onDone = { nav.popBackStack() }
            )
        }

        // ── Comunidad (red social) ────────────────────────────────────
        composable(Routes.COMMUNITY) {
            FeedScreen(
                onLogin = onLogin,
                onOpenPost = { nav.navigate(Routes.post(it)) },
                onCompose = { nav.navigate(Routes.compose()) },
                onMessageUser = { roomId -> nav.navigate(Routes.chat(roomId)) },
                onOpenRecipe = { authorId, recipeId -> nav.navigate(Routes.sharedRecipe(authorId, recipeId)) }
            )
        }
        composable(
            Routes.SHARED_RECIPE,
            arguments = listOf(
                navArgument("authorId") { type = NavType.StringType },
                navArgument("recipeId") { type = NavType.StringType }
            )
        ) { entry ->
            SharedRecipeScreen(
                authorId = entry.arguments?.getString("authorId").orEmpty(),
                recipeId = entry.arguments?.getString("recipeId").orEmpty(),
                onBack = { nav.popBackStack() },
                onSendByChat = sendByChat,
                onLogin = onLogin
            )
        }

        // ── Favoritos (Vista Cliente, #123) ───────────────────────────
        composable(Routes.FAVORITES) {
            FavoritesScreen(
                onLogin = onLogin,
                onOpen = { nav.navigate(Routes.favorite(it.authorId, it.id)) }
            )
        }
        composable(
            Routes.FAVORITE,
            arguments = listOf(
                navArgument("authorId") { type = NavType.StringType },
                navArgument("recipeId") { type = NavType.StringType }
            )
        ) { entry ->
            FavoriteDetailScreen(
                authorId = entry.arguments?.getString("authorId").orEmpty(),
                recipeId = entry.arguments?.getString("recipeId").orEmpty(),
                onBack = { nav.popBackStack() }
            )
        }
        composable(Routes.POST, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            PostDetailScreen(
                postId = entry.arguments?.getString("id").orEmpty(),
                onBack = { nav.popBackStack() },
                onLogin = onLogin
            )
        }
        composable(
            Routes.COMPOSE,
            arguments = listOf(navArgument("cocktailId") { type = NavType.LongType; defaultValue = 0L })
        ) { entry ->
            ComposePostScreen(
                initialCocktailId = entry.arguments?.getLong("cocktailId") ?: 0L,
                onDone = {
                    nav.popBackStack()
                    nav.navigateToTab(Routes.COMMUNITY)
                },
                onBack = { nav.popBackStack() }
            )
        }

        // ── Chat entre usuarios ───────────────────────────────────────
        composable(Routes.CHATS) {
            ChatListScreen(
                onLogin = onLogin,
                onOpenRoom = { nav.navigate(Routes.chat(it)) },
                onFindPeople = { nav.navigateToTab(Routes.SEARCH) },
                onOpenProfile = { nav.navigate(Routes.user(it)) }
            )
        }
        composable(Routes.CHAT, arguments = listOf(navArgument("roomId") { type = NavType.StringType })) { entry ->
            val roomId = entry.arguments?.getString("roomId").orEmpty()
            ChatScreen(
                roomId = roomId,
                onBack = { nav.popBackStack() },
                onOpenRecipe = { messageId -> nav.navigate(Routes.chatRecipe(roomId, messageId)) },
                onOpenProfile = { nav.navigate(Routes.user(it)) }
            )
        }
        composable(Routes.SEND_RECIPE) {
            RecipeChatPickerScreen(
                onBack = { nav.popBackStack() },
                onSent = { roomId ->
                    nav.navigate(Routes.chat(roomId)) { popUpTo(Routes.SEND_RECIPE) { inclusive = true } }
                },
                onFindPeople = { nav.navigateToTab(Routes.SEARCH) }
            )
        }
        composable(
            Routes.CHAT_RECIPE,
            arguments = listOf(
                navArgument("roomId") { type = NavType.StringType },
                navArgument("messageId") { type = NavType.StringType }
            )
        ) { entry ->
            ChatRecipeScreen(
                roomId = entry.arguments?.getString("roomId").orEmpty(),
                messageId = entry.arguments?.getString("messageId").orEmpty(),
                onBack = { nav.popBackStack() }
            )
        }

        // ── Buscar personas ───────────────────────────────────────────
        composable(Routes.SEARCH) {
            if (session.profile == null) {
                AccountRequiredState(session, stringResource(R.string.feature_search_people), onLogin)
            } else {
                PeopleScreen(
                    onBack = null,
                    onRoomReady = { roomId -> nav.navigate(Routes.chat(roomId)) },
                    onOpenProfile = { nav.navigate(Routes.user(it)) }
                )
            }
        }
        composable(Routes.USER, arguments = listOf(navArgument("uid") { type = NavType.StringType })) { entry ->
            if (session.profile == null) {
                AccountRequiredState(session, stringResource(R.string.feature_search_people), onLogin)
            } else {
                UserProfileScreen(
                    uid = entry.arguments?.getString("uid").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onOpenChat = { roomId -> nav.navigate(Routes.chat(roomId)) },
                    onOpenRecipe = { nav.navigate(Routes.sharedRecipe(it.authorId, it.id)) }
                )
            }
        }

        // ── Perfil (el panel de Admin cuelga de aquí) ─────────────────
        composable(Routes.PROFILE) {
            ProfileScreen(
                onLogin = onLogin,
                onLogout = onLogout,
                onOpenAdmin = { nav.navigate(Routes.ADMIN) },
                onOpenMyPosts = { nav.navigate(Routes.MY_POSTS) },
                onOpenSaved = { nav.navigate(Routes.SAVED) }
            )
        }
        composable(Routes.MY_POSTS) {
            MyPostsScreen(onBack = { nav.popBackStack() }, onOpenPost = { nav.navigate(Routes.post(it)) })
        }
        composable(Routes.SAVED) {
            SavedPostsScreen(onBack = { nav.popBackStack() }, onOpenPost = { nav.navigate(Routes.post(it)) })
        }
        composable(Routes.ADMIN) {
            if (session.isAdmin) AdminScreen(
                onOpenPost = { nav.navigate(Routes.post(it)) },
                onBack = { nav.popBackStack() },
                onOpenUser = { nav.navigate(Routes.user(it)) },
                onOpenRecipe = { authorId, recipeId -> nav.navigate(Routes.sharedRecipe(authorId, recipeId)) }
            )
        }
    }
    }
    }
}
