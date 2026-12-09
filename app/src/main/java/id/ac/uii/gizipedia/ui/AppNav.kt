package id.ac.uii.gizipedia.ui

import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.Crossfade
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.ac.uii.gizipedia.R
import id.ac.uii.gizipedia.container
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.ui.account.AuthScreen
import id.ac.uii.gizipedia.ui.account.ContributeScreen
import id.ac.uii.gizipedia.ui.account.ContributionsScreen
import id.ac.uii.gizipedia.ui.account.DeleteAccountScreen
import id.ac.uii.gizipedia.ui.admin.ModerationScreen
import id.ac.uii.gizipedia.ui.encyclopedia.EncyclopediaScreen
import id.ac.uii.gizipedia.ui.encyclopedia.IngredientScreen
import id.ac.uii.gizipedia.ui.history.HistoryScreen
import id.ac.uii.gizipedia.ui.home.HomeScreen
import id.ac.uii.gizipedia.ui.onboarding.OnboardingScreen
import id.ac.uii.gizipedia.ui.profile.AboutScreen
import id.ac.uii.gizipedia.ui.profile.ProfileScreen
import id.ac.uii.gizipedia.ui.components.softShadow
import id.ac.uii.gizipedia.ui.result.LabelScreen
import id.ac.uii.gizipedia.ui.result.ProductScreen
import id.ac.uii.gizipedia.ui.scan.rememberBarcodeScan
import id.ac.uii.gizipedia.ui.theme.LocalGizi
import id.ac.uii.gizipedia.ui.unlabeled.FoodPhotoScreen
import id.ac.uii.gizipedia.ui.unlabeled.UnlabeledDetailScreen
import id.ac.uii.gizipedia.ui.unlabeled.UnlabeledListScreen
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val ENCYCLOPEDIA = "encyclopedia"
    const val PROFILE = "profile"
    const val PRODUCT = "product/{barcode}"
    const val LABEL = "label?barcode={barcode}&history={history}"
    const val UNLABELED = "unlabeled"
    const val UNLABELED_DETAIL = "unlabeled/{id}"
    const val FOOD_PHOTO = "food-photo"
    const val INGREDIENT = "ingredient/{id}"
    const val AUTH = "auth"
    const val DELETE_ACCOUNT = "delete-account"
    const val CONTRIBUTE = "contribute?barcode={barcode}"
    const val CONTRIBUTIONS = "contributions"
    const val MODERATION = "moderation"
    const val ABOUT = "about"

    fun product(barcode: String) = "product/$barcode"
    fun label(barcode: String? = null, history: Long? = null) =
        "label?barcode=${barcode.orEmpty()}&history=${history ?: -1}"
    fun unlabeled(id: String) = "unlabeled/${Uri.encode(id)}"
    fun ingredient(id: String) = "ingredient/${Uri.encode(id)}"
    fun contribute(barcode: String?) = "contribute?barcode=${barcode.orEmpty()}"
}

private data class Tab(val route: String, val label: Int, val icon: @Composable () -> Painter)

/** Opening while local data loads, then onboarding until the disclaimer is accepted, then the app. */
@Composable
fun AppRoot() {
    val c = LocalContext.current.container
    val scope = rememberCoroutineScope()
    val onboarded by produceState<Boolean?>(null) { c.prefs.onboarded.collect { value = it } }
    val rulesReady by c.rules.ready.collectAsStateWithLifecycle()
    var minShown by remember { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(1_100); minShown = true }
    val steps = listOf(onboarded != null, rulesReady, minShown)
    val ready = steps.all { it }
    LaunchedEffect(ready) {
        if (ready) {
            delay(300) // let the bar reach the end
            opened = true
        }
    }
    Crossfade(opened, label = "opening") { done ->
        when {
            !done -> OpeningScreen(steps.count { it } / steps.size.toFloat())
            onboarded == null -> Box(Modifier.fillMaxSize().background(LocalGizi.current.ground))
            onboarded == false -> OnboardingScreen(onDone = { scope.launch { c.prefs.setOnboarded(true) } })
            else -> MainNav()
        }
    }
}

@Composable
private fun MainNav() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val g = LocalGizi.current
    val tabs = listOf(
        Tab(Routes.HOME, R.string.tab_home) { rememberVectorPainter(Icons.Filled.Home) },
        Tab(Routes.HISTORY, R.string.tab_history) { painterResource(R.drawable.ic_history) },
        Tab(Routes.ENCYCLOPEDIA, R.string.tab_encyclopedia) { painterResource(R.drawable.ic_book) },
        Tab(Routes.PROFILE, R.string.tab_profile) { rememberVectorPainter(Icons.Filled.Person) },
    )
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scan = rememberBarcodeScan(onCode = { nav.navigate(Routes.product(it)) }, onError = { scope.launch { snackbar.showSnackbar(it) } })

    Scaffold(
        containerColor = g.ground,
        contentWindowInsets = WindowInsets.navigationBars,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (tabs.any { it.route == route }) BottomBar(tabs, route, onTab = { nav.switchTab(it) }, onScan = scan.camera)
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(padding)) {
            val back: () -> Unit = { nav.popBackStack() }
            val openIngredient: (String) -> Unit = { nav.navigate(Routes.ingredient(it)) }
            val openProfile: () -> Unit = { nav.switchTab(Routes.PROFILE) }

            composable(Routes.HOME) {
                HomeScreen(
                    onProduct = { nav.navigate(Routes.product(it)) },
                    onLabel = { nav.navigate(Routes.label()) },
                    onUnlabeled = { nav.navigate(Routes.UNLABELED) },
                    onSearch = { nav.switchTab(Routes.ENCYCLOPEDIA) },
                    onProfile = openProfile,
                    onHistoryItem = { nav.openHistory(it) },
                    onAllHistory = { nav.switchTab(Routes.HISTORY) },
                )
            }
            composable(Routes.HISTORY) { HistoryScreen(onOpen = { nav.openHistory(it) }, onHome = { nav.switchTab(Routes.HOME) }) }
            composable(Routes.ENCYCLOPEDIA) { EncyclopediaScreen(onOpen = openIngredient) }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    onSignIn = { nav.navigate(Routes.AUTH) },
                    onContributions = { nav.navigate(Routes.CONTRIBUTIONS) },
                    onModeration = { nav.navigate(Routes.MODERATION) },
                    onDeleteAccount = { nav.navigate(Routes.DELETE_ACCOUNT) },
                    onAbout = { nav.navigate(Routes.ABOUT) },
                )
            }
            composable(Routes.PRODUCT, listOf(navArgument("barcode") { type = NavType.StringType })) { e ->
                val barcode = e.arguments?.getString("barcode").orEmpty()
                ProductScreen(
                    barcode = barcode,
                    onBack = back,
                    onIngredient = openIngredient,
                    onProfile = openProfile,
                    onScanLabel = { nav.navigate(Routes.label(barcode)) },
                    onContribute = { nav.navigate(Routes.contribute(barcode)) },
                    onSignIn = { nav.navigate(Routes.AUTH) },
                )
            }
            composable(
                Routes.LABEL,
                listOf(
                    navArgument("barcode") { type = NavType.StringType; defaultValue = "" },
                    navArgument("history") { type = NavType.LongType; defaultValue = -1L },
                ),
            ) { e ->
                LabelScreen(
                    barcode = e.arguments?.getString("barcode")?.ifEmpty { null },
                    historyId = e.arguments?.getLong("history")?.takeIf { it >= 0 },
                    onBack = back,
                    onIngredient = openIngredient,
                    onProfile = openProfile,
                    onContribute = { nav.navigate(Routes.contribute(it)) },
                )
            }
            composable(Routes.UNLABELED) {
                UnlabeledListScreen(onBack = back, onCategory = { nav.navigate(Routes.unlabeled(it)) }, onPhoto = { nav.navigate(Routes.FOOD_PHOTO) })
            }
            composable(Routes.UNLABELED_DETAIL, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                UnlabeledDetailScreen(e.arguments?.getString("id").orEmpty(), onBack = back)
            }
            composable(Routes.FOOD_PHOTO) { FoodPhotoScreen(onBack = back, onCategory = { nav.navigate(Routes.unlabeled(it)) }) }
            composable(Routes.INGREDIENT, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                IngredientScreen(e.arguments?.getString("id").orEmpty(), onBack = back)
            }
            composable(Routes.AUTH) { AuthScreen(onBack = back, onDone = back) }
            composable(Routes.DELETE_ACCOUNT) { DeleteAccountScreen(onBack = back, onDone = back) }
            composable(Routes.CONTRIBUTE, listOf(navArgument("barcode") { type = NavType.StringType; defaultValue = "" })) { e ->
                ContributeScreen(e.arguments?.getString("barcode")?.ifEmpty { null }, onBack = back, onDone = back)
            }
            composable(Routes.CONTRIBUTIONS) { ContributionsScreen(onBack = back) }
            composable(Routes.MODERATION) { ModerationScreen(onBack = back, onProduct = { nav.navigate(Routes.product(it)) }) }
            composable(Routes.ABOUT) { AboutScreen(onBack = back) }
        }
    }
}

/** Floating white pill: two tabs, the black scan button, two tabs. Active tab = orange icon + dot. */
@Composable
private fun BottomBar(tabs: List<Tab>, route: String?, onTab: (String) -> Unit, onScan: () -> Unit) {
    val g = LocalGizi.current
    @Composable
    fun RowScope.item(t: Tab) {
        val selected = route == t.route
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CircleShape)
                .selectable(selected, role = Role.Tab) { onTab(t.route) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(t.icon(), stringResource(t.label), tint = if (selected) g.orange else g.muted, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(5.dp))
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) g.orange else Color.Transparent))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .height(72.dp)
            .softShadow(CircleShape, 18.dp)
            .clip(CircleShape)
            .background(g.panel)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.take(2).forEach { item(it) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(g.band).clickable(role = Role.Button, onClick = onScan),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_scan), stringResource(R.string.home_scan_barcode), tint = g.onBand, modifier = Modifier.size(26.dp))
            }
        }
        tabs.drop(2).forEach { item(it) }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun NavHostController.openHistory(item: HistoryItem) = when (item.type) {
    HistoryType.BARCODE -> navigate(Routes.product(item.ref))
    HistoryType.LABEL -> navigate(Routes.label(history = item.id))
    HistoryType.UNLABELED -> navigate(Routes.unlabeled(item.ref))
}
