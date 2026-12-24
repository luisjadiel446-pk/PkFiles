package com.luisjadiel.pkfiles.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.data.RestrictedPaths
import com.luisjadiel.pkfiles.data.ViewerKind
import com.luisjadiel.pkfiles.ui.browser.BrowserScreen
import com.luisjadiel.pkfiles.ui.categories.CategoriesScreen
import com.luisjadiel.pkfiles.ui.categories.CategoryFilesScreen
import com.luisjadiel.pkfiles.ui.cleanup.CleanupScreen
import com.luisjadiel.pkfiles.ui.cleanup.TrashScreen
import com.luisjadiel.pkfiles.ui.components.ProgressBanner
import com.luisjadiel.pkfiles.ui.home.HomeScreen
import com.luisjadiel.pkfiles.ui.recents.RecentsScreen
import com.luisjadiel.pkfiles.ui.settings.SettingsScreen
import com.luisjadiel.pkfiles.ui.viewers.ViewerHost
import java.io.File
import kotlinx.coroutines.delay

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AppNav(app: PkFilesApp, settings: SettingsHolder, openRequest: String? = null, onOpened: () -> Unit = {}) {
    val nav = rememberNavController()
    val vm: MainViewModel = viewModel(factory = viewModelFactory { initializer { MainViewModel(app) } })
    val snackbar = remember { SnackbarHostState() }
    val ops by app.ops.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }

    val tabs = remember {
        listOf(
            Tab("home", "Inicio", Icons.Outlined.Home),
            Tab("categories", "Categorías", Icons.Outlined.Category),
            Tab("cleanup", "Limpieza", Icons.Outlined.CleaningServices),
            Tab("recents", "Recientes", Icons.Outlined.History),
            Tab("settings", "Ajustes", Icons.Outlined.Settings)
        )
    }

    fun openRestricted(path: String) {
        nav.navigate("restricted?path=${Uri.encode(path)}")
    }

    fun openBrowser(path: String, query: String = "") {
        // Android/data y obb no se pueden leer de la forma normal.
        if (query.isEmpty() && RestrictedPaths.isAllowed(path)) openRestricted(path)
        else nav.navigate("browser?path=${Uri.encode(path)}&q=${Uri.encode(query)}")
    }

    // Imágenes, video, audio, texto, código y ZIP se abren dentro de la app.
    fun openFile(file: File) {
        val kind = ViewerKind.of(file)
        if (kind == ViewerKind.EXTERNAL) FileActions.open(context, file)
        else nav.navigate("view/${kind.name}?path=${Uri.encode(file.path)}")
    }

    LaunchedEffect(message) {
        val current = message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            current.text, actionLabel = if (current.canUndo) "Deshacer" else null, duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) vm.undo()
        vm.consumeMessage()
    }
    LaunchedEffect(ops) {
        val state = ops
        if (state != null && state.finished && state.error == null) {
            delay(2500)
            app.ops.dismiss()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label, maxLines = 1, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            NavHost(navController = nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        vm = vm, settings = settings, root = app.root,
                        onOpenFolder = { openBrowser(it.path) },
                        onOpenCategory = { key ->
                            if (key == "DOWNLOADS") openBrowser(File(app.root, "Download").path) else nav.navigate("category/$key")
                        },
                        onSearch = { openBrowser(app.root.path, it) },
                        volumes = app.volumes,
                        onOpenRestricted = { openRestricted("") },
                        onOpenSettings = { nav.navigate("settings") { launchSingleTop = true } }
                    )
                }
                composable("categories") {
                    CategoriesScreen(
                        onOpenCategory = { key ->
                            if (key == "DOWNLOADS") openBrowser(File(app.root, "Download").path) else nav.navigate("category/$key")
                        },
                        onOpenTrash = { nav.navigate("trash") }
                    )
                }
                composable(
                    "restricted?path={path}",
                    arguments = listOf(navArgument("path") { type = NavType.StringType; defaultValue = "" })
                ) { back ->
                    RestrictedScreen(
                        app = app, startPath = back.arguments?.getString("path") ?: "",
                        onExit = { nav.popBackStack() }, onOpenFile = ::openFile
                    )
                }
                composable("cleanup") { CleanupScreen(vm, app.root, onOpenTrash = { nav.navigate("trash") }) }
                composable("recents") { RecentsScreen(vm, onOpenFolder = { openBrowser(it.path) }, onOpenFile = ::openFile) }
                composable("settings") { SettingsScreen(settings, version) }
                composable("category/{key}", arguments = listOf(navArgument("key") { type = NavType.StringType })) { back ->
                    CategoryFilesScreen(
                        key = back.arguments?.getString("key") ?: "IMAGES", vm = vm,
                        onBack = { nav.popBackStack() }, onOpenFolder = { openBrowser(it.path) }, onOpenFile = ::openFile
                    )
                }
                composable("trash") { TrashScreen(vm, settings.trashRetentionDays, onBack = { nav.popBackStack() }) }
                composable(
                    "browser?path={path}&q={q}",
                    arguments = listOf(
                        navArgument("path") { type = NavType.StringType; defaultValue = "" },
                        navArgument("q") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { back ->
                    BrowserScreen(
                        app = app,
                        startPath = back.arguments?.getString("path") ?: "",
                        initialQuery = back.arguments?.getString("q") ?: "",
                        settings = settings,
                        onExit = { nav.popBackStack() },
                        onOpenFile = ::openFile,
                        onOpenRestricted = ::openRestricted
                    )
                }
                composable(
                    "view/{kind}?path={path}",
                    arguments = listOf(
                        navArgument("kind") { type = NavType.StringType },
                        navArgument("path") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { back ->
                    val file = File(back.arguments?.getString("path") ?: "")
                    val kind = ViewerKind.values().firstOrNull { it.name == back.arguments?.getString("kind") } ?: ViewerKind.TEXT
                    ViewerHost(app, kind, file, onBack = { nav.popBackStack() }, onOpenFile = ::openFile)
                }
            }
            LaunchedEffect(openRequest) {
                if (openRequest != null) {
                    openBrowser(openRequest)
                    onOpened()
                }
            }
            ops?.let { state ->
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)) {
                    ProgressBanner(state, onCancel = { app.ops.cancel() }, onDismiss = { app.ops.dismiss() })
                }
            }
        }
    }
}
