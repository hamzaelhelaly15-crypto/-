package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.ui.components.SyncStatusBadge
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
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LossRed
import com.example.ui.theme.NationalLogisticsTheme
import com.example.ui.theme.PearlOutline
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
import com.example.ui.viewmodel.DataLoadState
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel

private enum class TopDestination(
    val baseRoute: String,
    val titleAr: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "الرئيسية", Icons.Default.Dashboard),
    TRANSACTIONS("transactions", "المعاملات", Icons.Default.ReceiptLong),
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
    const val SETTINGS = "settings"

    fun transactions(openAdd: Boolean = false) = "transactions?openAdd=$openAdd"
    fun debts(tab: Int = 0) = "debts?tab=$tab"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)

        setContent {
            NationalLogisticsTheme(darkTheme = false) {
                val appContext = LocalContext.current.applicationContext
                val connectivityObserver = remember { ConnectivityObserver(appContext) }
                val ownerAuthManager = remember { OwnerAuthManager(appContext) }
                val isOnline by connectivityObserver.isOnline.collectAsStateWithLifecycle()

                DisposableEffect(connectivityObserver) {
                    onDispose { connectivityObserver.unregister() }
                }

                var isBootstrapping by remember { mutableStateOf(true) }
                var activeSession by remember { mutableStateOf<OwnerSession?>(null) }
                var gateOutcome by remember { mutableStateOf<OwnerAuthOutcome?>(null) }

                LaunchedEffect(Unit) {
                    val cached = ownerAuthManager.loadCachedSession()
                    if (cached != null && cached.emailVerified && !cached.mustChangePassword) {
                        // Immediate local start (offline or before network check completes)
                        activeSession = cached
                        isBootstrapping = false
                        if (isOnline) {
                            val verifiedOutcome = ownerAuthManager.resolveInitialSession(isOnline = true)
                            if (verifiedOutcome is OwnerAuthOutcome.RejectedNotOwner ||
                                verifiedOutcome is OwnerAuthOutcome.NeedsEmailVerification ||
                                verifiedOutcome is OwnerAuthOutcome.NeedsPasswordChange
                            ) {
                                activeSession = null
                                gateOutcome = verifiedOutcome
                            } else if (verifiedOutcome is OwnerAuthOutcome.Verified) {
                                activeSession = verifiedOutcome.session
                            }
                        }
                    } else {
                        val initialOutcome = ownerAuthManager.resolveInitialSession(isOnline = isOnline)
                        when (initialOutcome) {
                            is OwnerAuthOutcome.Verified -> activeSession = initialOutcome.session
                            else -> gateOutcome = initialOutcome
                        }
                        isBootstrapping = false
                    }
                }

                when {
                    isBootstrapping -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_company_logo),
                                    contentDescription = "شعار الشركة الوطنية اللوجستية",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(92.dp)
                                )
                                CircularProgressIndicator(color = RoyalPurple)
                                Text("جاري تهيئة الخزينة المشفرة...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    activeSession == null -> {
                        AuthScreen(
                            ownerAuthManager = ownerAuthManager,
                            isOnline = isOnline,
                            initialOutcome = gateOutcome,
                            onAuthenticated = { session ->
                                gateOutcome = null
                                activeSession = session
                            }
                        )
                    }

                    else -> {
                        val session = activeSession!!
                        key(session.uid) {
                            AuthenticatedFinanceApp(
                                session = session,
                                connectivityObserver = connectivityObserver,
                                ownerAuthManager = ownerAuthManager,
                                onSignedOut = {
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
    val repository = remember(session.uid) { FinancialRepository(context, connectivityObserver) }
    val viewModel: FinanceViewModel = viewModel(
        key = session.uid,
        factory = remember(session.uid, repository) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FinanceViewModel(repository, session.uid) as T
                }
            }
        }
    )

    val loadState by viewModel.state.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showInitialInventoryDialog by remember { mutableStateOf(false) }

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

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(AppRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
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
                                navigateTop(target)
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.titleAr) },
                            label = { Text(dest.titleAr, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isTopLevel) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_company_logo),
                                            contentDescription = "شعار الشركة",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = pageTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RoyalPurpleDeep,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                if (!isTopLevel) {
                                    IconButton(
                                        onClick = { navController.popBackStack() },
                                        modifier = Modifier.testTag("top_back_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "رجوع"
                                        )
                                    }
                                }
                            },
                            actions = {
                                SyncStatusBadge(
                                    syncStatus = syncStatus,
                                    onClick = { viewModel.triggerManualSync() },
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                IconButton(
                                    onClick = { navController.navigate(AppRoutes.AI_ASSISTANT) { launchSingleTop = true } },
                                    modifier = Modifier.testTag("top_ai_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "المساعد الذكي",
                                        tint = ElectricBlue
                                    )
                                }
                                IconButton(
                                    onClick = { navController.navigate(AppRoutes.ALERTS) { launchSingleTop = true } },
                                    modifier = Modifier.testTag("top_alerts_btn")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (bundle.alerts.isNotEmpty()) {
                                                Badge(containerColor = LossRed) {
                                                    Text(bundle.alerts.size.toString(), color = Color.White)
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = "التنبيهات المالية",
                                            tint = RoyalPurple
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        HorizontalDivider(color = PearlOutline)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TopDestination.entries.forEach { dest ->
                                val selected = when (dest) {
                                    TopDestination.DASHBOARD -> currentRoute == AppRoutes.DASHBOARD
                                    TopDestination.TRANSACTIONS -> currentRoute.startsWith("transactions")
                                    TopDestination.DEBTS -> currentRoute.startsWith("debts")
                                    TopDestination.COST_CONTROL -> currentRoute == AppRoutes.COST_CONTROL
                                    TopDestination.SECTIONS -> currentRoute == AppRoutes.SECTIONS || !isTopLevel
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        val target = when (dest) {
                                            TopDestination.TRANSACTIONS -> AppRoutes.transactions(false)
                                            TopDestination.DEBTS -> AppRoutes.debts(0)
                                            else -> dest.baseRoute
                                        }
                                        navigateTop(target)
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.titleAr) },
                                    label = { Text(dest.titleAr, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_${dest.baseRoute}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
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
                                Button(onClick = { navController.navigate(AppRoutes.SETTINGS) }) {
                                    Text("فتح الإعدادات أو النسخ الاحتياطي")
                                }
                            }
                        }

                        is DataLoadState.Ready -> {
                            NavHost(
                                navController = navController,
                                startDestination = AppRoutes.DASHBOARD
                            ) {
                                composable(AppRoutes.DASHBOARD) {
                                    DashboardScreen(
                                        bundle = state.data,
                                        onOpenInitialInventory = { showInitialInventoryDialog = true },
                                        onAddTransaction = { navController.navigate(AppRoutes.transactions(openAdd = true)) },
                                        onOpenDebts = { navController.navigate(AppRoutes.debts(tab = 0)) },
                                        onOpenAiAssistant = { navController.navigate(AppRoutes.AI_ASSISTANT) },
                                        onOpenAlerts = { navController.navigate(AppRoutes.ALERTS) },
                                        onOpenCostControl = { navController.navigate(AppRoutes.COST_CONTROL) }
                                    )
                                }

                                composable(
                                    route = AppRoutes.TRANSACTIONS,
                                    arguments = listOf(navArgument("openAdd") {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    })
                                ) { entry ->
                                    val openAdd = entry.arguments?.getBoolean("openAdd") ?: false
                                    TransactionsScreen(
                                        bundle = state.data,
                                        viewModel = viewModel,
                                        openEditorInitially = openAdd
                                    )
                                }

                                composable(
                                    route = AppRoutes.DEBTS,
                                    arguments = listOf(navArgument("tab") {
                                        type = NavType.IntType
                                        defaultValue = 0
                                    })
                                ) { entry ->
                                    val tab = entry.arguments?.getInt("tab") ?: 0
                                    DebtsAndRestructuringScreen(
                                        bundle = state.data,
                                        viewModel = viewModel,
                                        initialTab = tab
                                    )
                                }

                                composable(AppRoutes.COST_CONTROL) {
                                    CostControlProScreen(
                                        bundle = state.data,
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.SECTIONS) {
                                    AllSectionsHubScreen(
                                        bundle = state.data,
                                        onNavigate = { route ->
                                            navController.navigate(route) { launchSingleTop = true }
                                        },
                                        onOpenInitialInventory = { showInitialInventoryDialog = true }
                                    )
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
                                        viewModel = viewModel
                                    )
                                }

                                composable(AppRoutes.ALERTS) {
                                    AlertsScreen(
                                        bundle = state.data,
                                        onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) }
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
                tint = RoyalPurpleDeep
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
                subtitle = "تحليل فوري + صوت مصري",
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
                route = AppRoutes.SETTINGS,
                title = "الإعدادات والمزامنة",
                subtitle = "النسخ، الأمان، التوزيع، التدقيق",
                icon = Icons.Default.Settings,
                tint = RoyalPurpleDeep
            )
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(sections, key = { it.route }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(item.route) }
                    .testTag("hub_${item.route}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, PearlOutline),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = item.tint,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenInitialInventory)
                    .testTag("hub_initial_inventory"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "معالج الجرد الأولي",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "إدخال الخزائن والأصول والديون من الصفر",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
