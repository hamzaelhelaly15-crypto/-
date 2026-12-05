package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.configureAppCheck
import com.example.data.auth.OwnerAuthManager
import com.example.data.auth.OwnerAuthOutcome
import com.example.data.auth.OwnerSession
import com.example.data.model.FinancialScope
import com.example.data.repository.FinancialRepository
import com.example.data.sync.ConnectivityObserver
import com.example.ui.auth.AuthScreen
import androidx.compose.foundation.background
import com.example.ui.components.CrispCompanyLogo
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonIconBadge
import com.example.ui.components.NeonScreenBackground
import com.example.ui.components.SyncStatusBadge
import com.example.ui.components.neonOutwardPop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.CostControlProScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtsAndRestructuringScreen
import com.example.ui.screens.GuidedInitialInventoryDialog
import com.example.ui.screens.IdentityFinanceScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsAndBackupScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.TreasuryAccountsScreen
import com.example.ui.screens.PoAndEventsHubScreen
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NationalLogisticsTheme
import com.example.ui.theme.NeonBackground
import com.example.ui.theme.NeonOutline
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.DataLoadState
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel

private enum class TopDestination(
    val baseRoute: String,
    val titleAr: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "الرئيسية", Icons.Default.Dashboard),
    TRANSACTIONS("transactions", "المعاملات", Icons.AutoMirrored.Filled.ReceiptLong),
    DEBTS("debts", "الالتزامات", Icons.Default.AccountBalance),
    COST_CONTROL("cost_control", "التكاليف", Icons.Default.PrecisionManufacturing),
    SECTIONS("sections", "الأقسام", Icons.Default.Apps)
}

private object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions?openAdd={openAdd}"
    const val DEBTS = "debts?tab={tab}"
    const val COST_CONTROL = "cost_control"
    const val SECTIONS = "sections"
    const val PERSONAL = "personal"
    const val COMPANY = "company"
    const val TREASURY = "treasury"
    const val CONTACTS = "contacts"
    const val PROJECTS = "projects"
    const val REPORTS = "reports"
    const val AI_ASSISTANT = "ai_assistant"
    const val ALERTS = "alerts"
    const val PO_EVENTS_HUB = "po_events_hub"
    const val SETTINGS = "settings"

    fun transactions(openAdd: Boolean = false) = "transactions?openAdd=$openAdd"
    fun debts(tab: Int = 0) = "debts?tab=$tab"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { configureAppCheck(this, intent) }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
        }

        setContent {
            NationalLogisticsTheme(darkTheme = false) {
                val appContext = LocalContext.current.applicationContext
                val connectivityObserver = remember { ConnectivityObserver(appContext) }
                val ownerAuthManager = remember { OwnerAuthManager(appContext) }
                val isOnline by connectivityObserver.isOnline.collectAsStateWithLifecycle()

                DisposableEffect(connectivityObserver) {
                    onDispose { runCatching { connectivityObserver.unregister() } }
                }

                var activeSession by remember {
                    mutableStateOf(runCatching { ownerAuthManager.loadCachedSession() }.getOrNull())
                }
                var gateOutcome by remember { mutableStateOf<OwnerAuthOutcome?>(null) }

                LaunchedEffect(Unit) {
                    if (isOnline) {
                        val verifiedOutcome = try {
                            withContext(Dispatchers.IO) {
                                ownerAuthManager.resolveInitialSession(isOnline = true)
                            }
                        } catch (_: Throwable) {
                            null
                        }
                        when (verifiedOutcome) {
                            is OwnerAuthOutcome.RejectedNotOwner -> {
                                activeSession = null
                                gateOutcome = verifiedOutcome
                            }
                            is OwnerAuthOutcome.Verified -> {
                                activeSession = verifiedOutcome.session
                            }
                            else -> {}
                        }
                    }
                }

                val rootFocusManager = LocalFocusManager.current
                val rootKeyboardController = LocalSoftwareKeyboardController.current

                if (activeSession == null) {
                    AuthScreen(
                        ownerAuthManager = ownerAuthManager,
                        isOnline = isOnline,
                        initialOutcome = gateOutcome,
                        onAuthenticated = { session ->
                            runCatching {
                                rootFocusManager.clearFocus(force = true)
                                rootKeyboardController?.hide()
                            }
                            gateOutcome = null
                            activeSession = session
                        }
                    )
                } else {
                    val session = activeSession!!
                    key(session.uid) {
                        AuthenticatedFinanceApp(
                            session = session,
                            connectivityObserver = connectivityObserver,
                            ownerAuthManager = ownerAuthManager,
                            onSignedOut = {
                                runCatching {
                                    rootFocusManager.clearFocus(force = true)
                                    rootKeyboardController?.hide()
                                }
                                activeSession = null
                                gateOutcome = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedFinanceApp(
    session: OwnerSession,
    connectivityObserver: ConnectivityObserver,
    ownerAuthManager: OwnerAuthManager,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val repository = remember(session.uid, session.email) {
        FinancialRepository(
            context = context,
            networkProvider = connectivityObserver,
            fallbackUid = session.uid,
            fallbackEmail = session.email
        )
    }
    val viewModel: FinanceViewModel = viewModel(
        key = session.uid,
        factory = remember(session.uid, repository, context) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FinanceViewModel(
                        repository = repository,
                        currentUserId = session.uid,
                        aiService = com.example.ai.AiFinancialAssistantService(context)
                    ) as T
                }
            }
        }
    )

    val loadState by viewModel.state.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showInitialInventoryDialog by remember { mutableStateOf(false) }
    var pendingAutoMicLaunch by remember { mutableStateOf(false) }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var navHistory by remember { mutableStateOf(listOf(AppRoutes.DASHBOARD)) }
    var historyIndex by remember { mutableIntStateOf(0) }
    val canGoBack = historyIndex > 0
    val canGoForward = historyIndex < navHistory.lastIndex

    fun clearImeFocus() {
        runCatching {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    fun applyNavControllerRoute(route: String) {
        clearImeFocus()
        if (route == AppRoutes.DASHBOARD) {
            val popped = navController.popBackStack(AppRoutes.DASHBOARD, inclusive = false)
            if (!popped) {
                navController.navigate(AppRoutes.DASHBOARD) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
            return
        }
        navController.navigate(route) {
            popUpTo(AppRoutes.DASHBOARD) { saveState = false }
            launchSingleTop = true
            restoreState = false
        }
    }

    fun navigateToRoute(route: String) {
        val activeRoute = navHistory.getOrNull(historyIndex)
        if (activeRoute != route) {
            val updated = navHistory.subList(0, historyIndex + 1) + route
            val bounded = if (updated.size > 40) updated.takeLast(40) else updated
            navHistory = bounded
            historyIndex = bounded.lastIndex
        }
        applyNavControllerRoute(route)
    }

    fun goBackInHistory() {
        if (historyIndex > 0) {
            val targetIndex = historyIndex - 1
            historyIndex = targetIndex
            applyNavControllerRoute(navHistory[targetIndex])
        }
    }

    fun goForwardInHistory() {
        if (historyIndex < navHistory.lastIndex) {
            val targetIndex = historyIndex + 1
            historyIndex = targetIndex
            applyNavControllerRoute(navHistory[targetIndex])
        }
    }

    val dashboardReportPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.attachReportFromUri(
                context = context,
                uri = uri,
                autoAnalyze = true
            )
            navigateToRoute(AppRoutes.AI_ASSISTANT)
        }
    }

    BackHandler(enabled = canGoBack) {
        goBackInHistory()
    }

    val isTopLevel = currentRoute == AppRoutes.DASHBOARD ||
        currentRoute.startsWith("transactions") ||
        currentRoute.startsWith("debts") ||
        currentRoute == AppRoutes.COST_CONTROL ||
        currentRoute == AppRoutes.SECTIONS

    val pageTitle = when {
        currentRoute == AppRoutes.DASHBOARD -> "المدير المالي الذكي"
        currentRoute.startsWith("transactions") -> "المعاملات المالية"
        currentRoute.startsWith("debts") -> "الديون والالتزامات"
        currentRoute == AppRoutes.COST_CONTROL -> "إدارة التكاليف"
        currentRoute == AppRoutes.SECTIONS -> "أقسام النظام"
        currentRoute == AppRoutes.PERSONAL -> "أموالي الشخصية"
        currentRoute == AppRoutes.COMPANY -> "الشركة الوطنية"
        currentRoute == AppRoutes.TREASURY -> "الخزينة والبنوك"
        currentRoute == AppRoutes.CONTACTS -> "العملاء والموردون"
        currentRoute == AppRoutes.PROJECTS -> "المشروعات والعقود"
        currentRoute == AppRoutes.REPORTS -> "التقارير المالية"
        currentRoute == AppRoutes.AI_ASSISTANT -> "المساعد الذكي"
        currentRoute == AppRoutes.ALERTS -> "التنبيهات المالية"
        currentRoute == AppRoutes.PO_EVENTS_HUB -> "أوامر الشراء والفعاليات"
        currentRoute == AppRoutes.SETTINGS -> "الإعدادات والمزامنة"
        else -> "المدير المالي الذكي"
    }

    val bundle = (loadState as? DataLoadState.Ready)?.data ?: FinanceDashboardBundle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    TopDestination.entries.forEach { dest ->
                        val selected = when (dest) {
                            TopDestination.DASHBOARD -> currentRoute == AppRoutes.DASHBOARD
                            TopDestination.TRANSACTIONS -> currentRoute.startsWith("transactions")
                            TopDestination.DEBTS -> currentRoute.startsWith("debts")
                            TopDestination.COST_CONTROL -> currentRoute == AppRoutes.COST_CONTROL
                            TopDestination.SECTIONS -> currentRoute == AppRoutes.SECTIONS || !isTopLevel
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                val target = when (dest) {
                                    TopDestination.TRANSACTIONS -> AppRoutes.transactions(false)
                                    TopDestination.DEBTS -> AppRoutes.debts(0)
                                    else -> dest.baseRoute
                                }
                                navigateToRoute(target)
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.titleAr) },
                            label = { Text(dest.titleAr, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = NeonBackground,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (currentRoute == AppRoutes.DASHBOARD) {
                                        CrispCompanyLogo(size = FinanceDimens.TopBarLogoSize)
                                    }
                                    Text(
                                        text = pageTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NeonTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                Row(
                                    modifier = Modifier.padding(start = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { goBackInHistory() },
                                        enabled = canGoBack,
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (canGoBack) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.03f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (canGoBack) ElectricBlue.copy(alpha = 0.55f) else NeonOutline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .size(FinanceDimens.TopBarButtonSize)
                                            .then(
                                                if (canGoBack) {
                                                    Modifier.neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 4.dp)
                                                } else Modifier
                                            )
                                            .testTag("nav_history_back_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "رجوع للقائمة السابقة",
                                                tint = if (canGoBack) NeonTextPrimary else NeonTextSecondary.copy(alpha = 0.35f),
                                                modifier = Modifier.size(FinanceDimens.TopBarIconSize)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { goForwardInHistory() },
                                        enabled = canGoForward,
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (canGoForward) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.03f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (canGoForward) ElectricBlue.copy(alpha = 0.55f) else NeonOutline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .size(FinanceDimens.TopBarButtonSize)
                                            .then(
                                                if (canGoForward) {
                                                    Modifier.neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 4.dp)
                                                } else Modifier
                                            )
                                            .testTag("nav_history_forward_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = "العودة للقائمة التالية",
                                                tint = if (canGoForward) ElectricBlue else NeonTextSecondary.copy(alpha = 0.35f),
                                                modifier = Modifier.size(FinanceDimens.TopBarIconSize)
                                            )
                                        }
                                    }
                                }
                            },
                            actions = {
                                SyncStatusBadge(
                                    syncStatus = syncStatus,
                                    onClick = { viewModel.triggerManualSync() },
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                Surface(
                                    onClick = { navigateToRoute(AppRoutes.AI_ASSISTANT) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = ElectricBlue.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(FinanceDimens.TopBarButtonSize)
                                        .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 4.dp)
                                        .testTag("top_ai_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "المساعد الذكي",
                                            tint = ElectricBlue,
                                            modifier = Modifier.size(FinanceDimens.TopBarIconSize)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { navigateToRoute(AppRoutes.ALERTS) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = RoyalPurple.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(FinanceDimens.TopBarButtonSize)
                                        .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 4.dp)
                                        .testTag("top_alerts_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        BadgedBox(
                                            badge = {
                                                if (bundle.alerts.isNotEmpty()) {
                                                    Badge(containerColor = LossRed) {
                                                        Text(
                                                            bundle.alerts.size.toString(),
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = "التنبيهات المالية",
                                                tint = RoyalPurple,
                                                modifier = Modifier.size(FinanceDimens.TopBarIconSize)
                                            )
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = NeonSurface
                            )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(RoyalPurple.copy(alpha = 0.6f), ElectricBlue.copy(alpha = 0.8f), RoyalPurple.copy(alpha = 0.6f))
                                    )
                                )
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Surface(
                            color = NeonSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .neonOutwardPop(RoyalPurple, cornerRadius = 0.dp, elevation = 10.dp)
                        ) {
                            Column(modifier = Modifier.navigationBarsPadding()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.5.dp)
                                        .background(
                                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                listOf(ElectricBlue.copy(alpha = 0.7f), RoyalPurple.copy(alpha = 0.85f), ElectricBlue.copy(alpha = 0.7f))
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(FinanceDimens.BottomNavHeight)
                                        .padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TopDestination.entries.forEach { dest ->
                                        val selected = when (dest) {
                                            TopDestination.DASHBOARD -> currentRoute == AppRoutes.DASHBOARD
                                            TopDestination.TRANSACTIONS -> currentRoute.startsWith("transactions")
                                            TopDestination.DEBTS -> currentRoute.startsWith("debts")
                                            TopDestination.COST_CONTROL -> currentRoute == AppRoutes.COST_CONTROL
                                            TopDestination.SECTIONS -> currentRoute == AppRoutes.SECTIONS || !isTopLevel
                                        }
                                        val target = when (dest) {
                                            TopDestination.TRANSACTIONS -> AppRoutes.transactions(false)
                                            TopDestination.DEBTS -> AppRoutes.debts(0)
                                            else -> dest.baseRoute
                                        }
                                        Surface(
                                            onClick = { navigateToRoute(target) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) RoyalPurple.copy(alpha = 0.24f) else Color.Transparent,
                                            border = if (selected) BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)) else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(58.dp)
                                                .minimumInteractiveComponentSize()
                                                .padding(horizontal = 2.dp)
                                                .testTag("nav_${dest.baseRoute}")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(vertical = 5.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = dest.icon,
                                                    contentDescription = dest.titleAr,
                                                    tint = if (selected) ElectricBlue else NeonTextSecondary,
                                                    modifier = Modifier.size(FinanceDimens.BottomNavIconSize)
                                                )
                                                Spacer(modifier = Modifier.height(FinanceDimens.BottomNavIconLabelGap))
                                                Text(
                                                    text = dest.titleAr,
                                                    fontSize = FinanceDimens.BottomNavLabelSize,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) ElectricBlue else NeonTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NeonScreenBackground(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (val state = loadState) {
                        is DataLoadState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = RoyalPurple)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("جاري تحميل السجلات المشفرة...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        is DataLoadState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LossRed
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(onClick = { navigateToRoute(AppRoutes.SETTINGS) }) {
                                    Text("فتح الإعدادات أو النسخ الاحتياطي")
                                }
                            }
                        }

                        is DataLoadState.Ready -> {
                            NavHost(
                                navController = navController,
                                startDestination = AppRoutes.DASHBOARD,
                                enterTransition = { fadeIn(animationSpec = tween(0)) },
                                exitTransition = { fadeOut(animationSpec = tween(0)) },
                                popEnterTransition = { fadeIn(animationSpec = tween(0)) },
                                popExitTransition = { fadeOut(animationSpec = tween(0)) }
                            ) {
                                composable(AppRoutes.DASHBOARD) {
                                    Box(modifier = Modifier.fillMaxSize().testTag("screen_dashboard")) {
                                        DashboardScreen(
                                            bundle = state.data,
                                            onOpenInitialInventory = { showInitialInventoryDialog = true },
                                            onAddTransaction = { navigateToRoute(AppRoutes.transactions(openAdd = true)) },
                                            onOpenDebts = { navigateToRoute(AppRoutes.debts(tab = 0)) },
                                            onOpenAiAssistant = { navigateToRoute(AppRoutes.AI_ASSISTANT) },
                                            onOpenAlerts = { navigateToRoute(AppRoutes.ALERTS) },
                                            onOpenCostControl = { navigateToRoute(AppRoutes.COST_CONTROL) },
                                            onOpenContacts = { navigateToRoute(AppRoutes.CONTACTS) },
                                            onOpenReports = { navigateToRoute(AppRoutes.REPORTS) },
                                            onOpenTransactions = { navigateToRoute(AppRoutes.transactions(openAdd = false)) },
                                            onOpenVoiceMic = {
                                                pendingAutoMicLaunch = true
                                                navigateToRoute(AppRoutes.AI_ASSISTANT)
                                            },
                                            onPickReportFile = {
                                                dashboardReportPickerLauncher.launch(arrayOf("*/*"))
                                            }
                                        )
                                    }
                                }

                                composable(
                                    route = AppRoutes.TRANSACTIONS,
                                    arguments = listOf(navArgument("openAdd") {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    })
                                ) { entry ->
                                    val openAdd = entry.arguments?.getBoolean("openAdd") ?: false
                                    Box(modifier = Modifier.fillMaxSize().testTag("screen_transactions")) {
                                        TransactionsScreen(
                                            bundle = state.data,
                                            viewModel = viewModel,
                                            openEditorInitially = openAdd
                                        )
                                    }
                                }

                                composable(
                                    route = AppRoutes.DEBTS,
                                    arguments = listOf(navArgument("tab") {
                                        type = NavType.IntType
                                        defaultValue = 0
                                    })
                                ) { entry ->
                                    val tab = entry.arguments?.getInt("tab") ?: 0
                                    Box(modifier = Modifier.fillMaxSize().testTag("screen_debts")) {
                                        DebtsAndRestructuringScreen(
                                            bundle = state.data,
                                            viewModel = viewModel,
                                            initialTab = tab
                                        )
                                    }
                                }

                                composable(AppRoutes.COST_CONTROL) {
                                    Box(modifier = Modifier.fillMaxSize().testTag("screen_cost_control")) {
                                        CostControlProScreen(
                                            bundle = state.data,
                                            viewModel = viewModel
                                        )
                                    }
                                }

                                composable(AppRoutes.SECTIONS) {
                                    Box(modifier = Modifier.fillMaxSize().testTag("screen_sections")) {
                                        AllSectionsHubScreen(
                                            bundle = state.data,
                                            onNavigate = { route -> navigateToRoute(route) },
                                            onOpenInitialInventory = { showInitialInventoryDialog = true }
                                        )
                                    }
                                }

                                composable(AppRoutes.PERSONAL) {
                                    IdentityFinanceScreen(
                                        scope = FinancialScope.PERSONAL,
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.COMPANY) {
                                    IdentityFinanceScreen(
                                        scope = FinancialScope.COMPANY,
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.TREASURY) {
                                    TreasuryAccountsScreen(
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.CONTACTS) {
                                    ContactsScreen(
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.PROJECTS) {
                                    ProjectsScreen(
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.REPORTS) {
                                    ReportsScreen(
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.AI_ASSISTANT) {
                                    AiAssistantScreen(
                                        bundle = state.data,
                                        viewModel = viewModel,
                                        autoStartMic = pendingAutoMicLaunch,
                                        onAutoMicConsumed = { pendingAutoMicLaunch = false },
                                        onOpenFilteredTransactions = {
                                            navigateToRoute(AppRoutes.transactions(openAdd = false))
                                        }
                                    )
                                }

                                composable(AppRoutes.ALERTS) {
                                    AlertsScreen(
                                        bundle = state.data,
                                        onOpenSettings = { navigateToRoute(AppRoutes.SETTINGS) }
                                    )
                                }

                                composable(AppRoutes.PO_EVENTS_HUB) {
                                    PoAndEventsHubScreen(
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.SETTINGS) {
                                    SettingsAndBackupScreen(
                                        bundle = state.data,
                                        viewModel = viewModel,
                                        ownerSession = session,
                                        ownerAuthManager = ownerAuthManager,
                                        onSignedOut = onSignedOut
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInitialInventoryDialog) {
        GuidedInitialInventoryDialog(
            viewModel = viewModel,
            onDismiss = { showInitialInventoryDialog = false }
        )
    }
}

private data class HubSectionCard(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
private fun AllSectionsHubScreen(
    bundle: FinanceDashboardBundle,
    onNavigate: (String) -> Unit,
    onOpenInitialInventory: () -> Unit
) {
    val sections = remember(bundle) {
        listOf(
            HubSectionCard(
                route = AppRoutes.PERSONAL,
                title = "أموالي الشخصية",
                subtitle = "حساباتك، أصولك والتزاماتك الخاصة",
                icon = Icons.Default.Person,
                tint = RoyalPurple
            ),
            HubSectionCard(
                route = AppRoutes.COMPANY,
                title = "الشركة اللوجستية",
                subtitle = "حسابات الشركة وتمويلات المالك",
                icon = Icons.Default.Business,
                tint = ElectricBlue
            ),
            HubSectionCard(
                route = AppRoutes.TREASURY,
                title = "الخزينة والبنوك",
                subtitle = "${bundle.accounts.size} حساب • كشوف ومطابقة",
                icon = Icons.Default.AccountBalanceWallet,
                tint = ProfitGreen
            ),
            HubSectionCard(
                route = AppRoutes.CONTACTS,
                title = "العملاء والموردون",
                subtitle = "${bundle.contacts.size} جهة • كشف حساب مستقل",
                icon = Icons.Default.Groups,
                tint = BrightGold
            ),
            HubSectionCard(
                route = AppRoutes.PROJECTS,
                title = "المشروعات والعقود",
                subtitle = "${bundle.projects.size} مشروع • ربحية وموازنة",
                icon = Icons.Default.Work,
                tint = ElectricBlue
            ),
            HubSectionCard(
                route = AppRoutes.REPORTS,
                title = "التقارير المالية",
                subtitle = "11 تقريراً + تصدير Excel وPDF",
                icon = Icons.Default.Summarize,
                tint = RoyalPurple
            ),
            HubSectionCard(
                route = AppRoutes.AI_ASSISTANT,
                title = "المساعد الذكي",
                subtitle = "أوامر فورية + صوت عربي",
                icon = Icons.Default.AutoAwesome,
                tint = ElectricBlue
            ),
            HubSectionCard(
                route = AppRoutes.ALERTS,
                title = "التنبيهات المالية",
                subtitle = "${bundle.alerts.size} تنبيه نشط",
                icon = Icons.Default.NotificationsActive,
                tint = if (bundle.alerts.isNotEmpty()) LossRed else ProfitGreen
            ),
            HubSectionCard(
                route = AppRoutes.PO_EVENTS_HUB,
                title = "أوامر الشراء والفعاليات",
                subtitle = "${bundle.poEvents.size} أمر وشحن وإعاشة",
                icon = Icons.Default.Assignment,
                tint = BrightGold
            ),
            HubSectionCard(
                route = AppRoutes.SETTINGS,
                title = "الإعدادات والمزامنة",
                subtitle = "النسخ، الأمان، التوزيع، التدقيق",
                icon = Icons.Default.Settings,
                tint = NeonTextPrimary
            )
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = FinanceDimens.ScreenHorizontalPadding, vertical = FinanceDimens.ScreenVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        items(sections, key = { it.route }) { item ->
            NeonGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_${item.route}"),
                accentColor = item.tint,
                cornerRadius = FinanceDimens.CardCornerRadius,
                onClick = { onNavigate(item.route) }
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NeonIconBadge(
                        icon = item.icon,
                        tint = item.tint,
                        size = 28.dp,
                        iconSize = 14.dp,
                        cornerRadius = 8.dp
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = NeonTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item {
            NeonGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_initial_inventory"),
                accentColor = BrightGold,
                cornerRadius = FinanceDimens.CardCornerRadius,
                onClick = onOpenInitialInventory
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NeonIconBadge(
                        icon = Icons.Default.AccountBalance,
                        tint = BrightGold,
                        size = 28.dp,
                        iconSize = 14.dp,
                        cornerRadius = 8.dp
                    )
                    Text(
                        text = "معالج الجرد",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BrightGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "إدخال الخزائن والديون",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
