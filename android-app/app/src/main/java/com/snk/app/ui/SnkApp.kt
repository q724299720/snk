package com.snk.app.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.snk.app.SnkApplication
import com.snk.app.data.auth.AnonymousSessionResult
import com.snk.app.data.draft.DraftSyncStatus
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.record.FoodRecordHistoryItem
import com.snk.app.data.record.FoodRecordSyncResult
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.WarmCream
import kotlinx.coroutines.launch

private sealed class SnkDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    data object SnackBook : SnkDestination("snack_book", "零食本", Icons.Outlined.Book)
    data object Discover : SnkDestination("discover", "发现", Icons.Outlined.Explore)
    data object Profile : SnkDestination("profile", "我的", Icons.Outlined.Person)
}

private val destinations = listOf(
    SnkDestination.SnackBook,
    SnkDestination.Discover,
    SnkDestination.Profile,
)

@Composable
fun SnkApp() {
    val application = LocalContext.current.applicationContext as SnkApplication
    val coroutineScope = rememberCoroutineScope()

    var retryToken by remember { mutableIntStateOf(0) }
    var sessionState by remember { mutableStateOf<SessionUiState>(SessionUiState.Loading) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncStatusText by remember { mutableStateOf<String?>(null) }

    // Navigation transient payloads
    var quickRecordExistingFood by remember { mutableStateOf<FoodSearchItem?>(null) }
    var quickRecordInitialName by remember { mutableStateOf("") }
    var quickRecordInitialBarcode by remember { mutableStateOf("") }
    var quickRecordInitialPhoto by remember { mutableStateOf<Uri?>(null) }
    var pendingScannedBarcode by remember { mutableStateOf<String?>(null) }
    var selectedDetailFoodId by remember { mutableLongStateOf(0L) }
    var selectedEditRecord by remember { mutableStateOf<FoodRecordHistoryItem?>(null) }

    val drafts by application.container.draftRecordRepository
        .observeDrafts()
        .collectAsState(initial = emptyList())
    val pendingDraftCount = remember(drafts) {
        drafts.count { it.syncStatus != DraftSyncStatus.SYNCED }
    }

    fun triggerSync(userId: Long, forceFull: Boolean = false) {
        if (isSyncing || userId <= 0L) return
        coroutineScope.launch {
            isSyncing = true
            when (application.container.snackBookRepository.syncNow(userId, forceFull)) {
                is FoodRecordSyncResult.Success -> {
                    syncStatusText = "已同步云端最新记录"
                }

                is FoodRecordSyncResult.Failure -> {
                    syncStatusText = "当前离线，使用本地缓存"
                }
            }
            isSyncing = false
        }
    }

    // Zero-blocking startup: restore cached userId immediately (<50ms), then refresh remote + sync silently!
    LaunchedEffect(retryToken) {
        val cached = application.container.anonymousSessionRepository.getCachedSessionFast()
        if (cached != null) {
            sessionState = SessionUiState.Cached(cached, "正在后台连接云端...")
        }
        val result = application.container.anonymousSessionRepository.ensureSession()
        sessionState = when (result) {
            is AnonymousSessionResult.Remote -> SessionUiState.Remote(result.session)
            is AnonymousSessionResult.Cached -> SessionUiState.Cached(result.session, result.reason)
            is AnonymousSessionResult.Failure -> SessionUiState.Failure(result.reason)
        }
        val activeUserId = sessionState.userIdOrNull()
        if (activeUserId != null) {
            triggerSync(activeUserId, forceFull = false)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry = navController.currentBackStackEntryAsState().value
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute == SnkDestination.SnackBook.route ||
        currentRoute == SnkDestination.Discover.route ||
        currentRoute == SnkDestination.Profile.route

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openQuickRecord(existing: FoodSearchItem?, seedName: String, seedBarcode: String, photoUri: Uri?) {
        quickRecordExistingFood = existing
        quickRecordInitialName = seedName
        quickRecordInitialBarcode = seedBarcode
        quickRecordInitialPhoto = photoUri
        navController.navigate("quick_record")
    }

    Scaffold(
        containerColor = WarmCream,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = CardWhite) {
                    destinations.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(destination.route) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Terracotta,
                                selectedTextColor = Terracotta,
                                indicatorColor = SoftBeige,
                                unselectedIconColor = MutedBrown,
                                unselectedTextColor = MutedBrown,
                            ),
                            icon = {
                                if (destination == SnkDestination.Profile && pendingDraftCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = Terracotta) {
                                                Text(pendingDraftCount.toString(), color = Color.White)
                                            }
                                        },
                                    ) {
                                        Icon(destination.icon, contentDescription = destination.label)
                                    }
                                } else {
                                    Icon(destination.icon, contentDescription = destination.label)
                                }
                            },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WarmCream)
                .padding(innerPadding),
        ) {
            NavHost(
                navController = navController,
                startDestination = SnkDestination.SnackBook.route,
            ) {
                composable(SnkDestination.SnackBook.route) {
                    SnackBookScreen(
                        sessionState = sessionState,
                        isSyncing = isSyncing,
                        pendingScannedBarcode = pendingScannedBarcode,
                        onScannedBarcodeConsumed = { pendingScannedBarcode = null },
                        onOpenBarcodeScanner = { navController.navigate("barcode_scanner") },
                        onRequestSync = {
                            sessionState.userIdOrNull()?.let { triggerSync(it, forceFull = true) }
                        },
                        onOpenSnackDetail = { foodId ->
                            selectedDetailFoodId = foodId
                            navController.navigate("snack_detail")
                        },
                        onQuickRecordExisting = { item, ocrPhoto ->
                            openQuickRecord(item, item.name, item.barcode.orEmpty(), ocrPhoto)
                        },
                        onQuickRecordNew = { seedName, seedBarcode, ocrPhoto ->
                            openQuickRecord(null, seedName, seedBarcode, ocrPhoto)
                        },
                        onOpenProfileDrafts = {
                            navigateToTab(SnkDestination.Profile.route)
                        },
                    )
                }

                composable(SnkDestination.Discover.route) {
                    DiscoverScreen(
                        sessionUserId = sessionState.userIdOrNull(),
                        onQuickRecordFood = { item ->
                            openQuickRecord(item, item.name, item.barcode.orEmpty(), null)
                        },
                    )
                }

                composable(SnkDestination.Profile.route) {
                    ProfileScreen(
                        sessionState = sessionState,
                        onRetry = { retryToken++ },
                        isSyncing = isSyncing,
                        syncStatusText = syncStatusText,
                        onForceFullSync = {
                            sessionState.userIdOrNull()?.let { triggerSync(it, forceFull = true) }
                        },
                        onAccountRecovered = { recoveredSession ->
                            sessionState = SessionUiState.Remote(recoveredSession)
                            triggerSync(recoveredSession.userId, forceFull = true)
                        },
                    )
                }

                composable("barcode_scanner") {
                    BarcodeScannerScreen(
                        onBarcodeDetected = { code ->
                            pendingScannedBarcode = code
                            navController.popBackStack()
                        },
                        onClose = { navController.popBackStack() },
                    )
                }

                composable("quick_record") {
                    QuickRecordScreen(
                        existingFood = quickRecordExistingFood,
                        initialName = quickRecordInitialName,
                        initialBarcode = quickRecordInitialBarcode,
                        initialPhotoUri = quickRecordInitialPhoto,
                        sessionState = sessionState,
                        onClose = { navController.popBackStack() },
                        onSaved = { _ ->
                            navController.popBackStack()
                        },
                    )
                }

                composable("snack_detail") {
                    SnackDetailScreen(
                        foodItemId = selectedDetailFoodId,
                        sessionUserId = sessionState.userIdOrNull(),
                        onBack = { navController.popBackStack() },
                        onRecordAgain = { item ->
                            openQuickRecord(item, item.name, item.barcode.orEmpty(), null)
                        },
                        onEditRecord = { record ->
                            selectedEditRecord = record
                            navController.navigate("record_edit")
                        },
                        onMergedToTarget = { targetId ->
                            selectedDetailFoodId = targetId
                        },
                    )
                }

                composable("record_edit") {
                    val record = selectedEditRecord
                    if (record == null) {
                        LaunchedEffect(Unit) { navController.popBackStack() }
                    } else {
                        RecordEditScreen(
                            record = record,
                            onBack = { navController.popBackStack() },
                            onUpdated = { updated ->
                                selectedEditRecord = updated
                            },
                        )
                    }
                }
            }
        }
    }
}
