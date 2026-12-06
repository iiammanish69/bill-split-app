package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AuthManager
import com.example.data.FirestoreSplitUpRepository
import com.example.data.LocalDemoRepository
import com.example.data.SplitUpAiService
import com.example.data.configureAppCheck
import com.example.domain.ApprovalStatus
import com.example.domain.ExpenseRecord
import com.example.domain.SettlementStatus
import com.example.domain.SettlementSuggestion
import com.example.domain.ThemeMode
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AddExpenseScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.ExpenseDetailDialog
import com.example.ui.screens.GroupDetailScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettlementUpiDialog
import com.example.ui.theme.SplitUpColors
import com.example.ui.theme.SplitUpTheme
import com.example.viewmodel.SplitUpViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth

enum class SplitUpTab(
    val route: String,
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    GROUPS("groups", "Groups", Icons.Filled.Groups, Icons.Outlined.Groups),
    ADD("add", "Add", Icons.Filled.Add, Icons.Filled.Add),
    ACTIVITY("activity", "Activity", Icons.Filled.History, Icons.Outlined.History),
    PROFILE("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

sealed interface OverlayRoute {
    data object None : OverlayRoute
    data class GroupDetail(val groupId: String) : OverlayRoute
    data object Analytics : OverlayRoute
    data object AiAssistant : OverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            SplitUpRoot()
        }
    }
}

@Composable
private fun SplitUpRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val auth = remember(context) {
        FirebaseApp.getApps(context)
            .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            ?.let { FirebaseAuth.getInstance(it) }
    }
    var currentUser by remember(auth) { mutableStateOf(auth?.currentUser) }
    var authChecked by remember(auth) { mutableStateOf(auth == null || auth.currentUser != null) }
    var exploreLocalDemo by remember { mutableStateOf(false) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                exploreLocalDemo = false
            }
        }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }

    LaunchedEffect(auth) {
        if (auth != null && currentUser == null) {
            AuthManager.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = auth?.currentUser
                    authChecked = true
                },
                onUnauthenticated = {
                    authChecked = true
                },
                scope = scope
            )
        }
    }

    val user = currentUser
    when {
        !authChecked -> {
            SplitUpTheme {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            }
        }
        user != null -> {
            // Strictly key authenticated session by UID so listeners & ViewModels tear down cleanly on account switch
            val uid = user.uid
            key(uid) {
                val vm: SplitUpViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            SplitUpViewModel(
                                repository = FirestoreSplitUpRepository(context.applicationContext),
                                aiService = SplitUpAiService(),
                                defaultDisplayName = user.displayName ?: "You"
                            )
                        }
                    }
                )
                SplitUpShell(
                    viewModel = vm,
                    userEmail = user.email,
                    onSignOut = {
                        AuthManager.signOut(credentialManager, scope) {
                            currentUser = null
                        }
                    },
                    onRequestSignInFromDemo = {}
                )
            }
        }
        exploreLocalDemo -> {
            // Strictly in-memory Demo workspace (ZERO Firestore calls or listeners!)
            key("local_demo_session") {
                val vm: SplitUpViewModel = viewModel(
                    key = "local_demo_session",
                    factory = viewModelFactory {
                        initializer {
                            SplitUpViewModel(
                                repository = LocalDemoRepository(),
                                aiService = SplitUpAiService(),
                                defaultDisplayName = "Demo Account"
                            )
                        }
                    }
                )
                SplitUpShell(
                    viewModel = vm,
                    userEmail = null,
                    onSignOut = { exploreLocalDemo = false },
                    onRequestSignInFromDemo = { exploreLocalDemo = false }
                )
            }
        }
        else -> {
            SplitUpTheme {
                OnboardingAuthScreen(
                    onAuthSuccess = {
                        currentUser = auth?.currentUser
                        exploreLocalDemo = false
                    },
                    onExploreDemo = {
                        exploreLocalDemo = true
                    }
                )
            }
        }
    }
}

@Composable
private fun SplitUpShell(
    viewModel: SplitUpViewModel,
    userEmail: String?,
    onSignOut: () -> Unit,
    onRequestSignInFromDemo: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val receiptState by viewModel.receiptState.collectAsStateWithLifecycle()
    val naturalDraftState by viewModel.naturalDraftState.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val assistantLoading by viewModel.assistantLoading.collectAsStateWithLifecycle()
    val assistantError by viewModel.assistantError.collectAsStateWithLifecycle()

    val themeMode = ThemeMode.safeValueOf(state.profile.darkThemeMode)
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var currentTab by remember { mutableStateOf(SplitUpTab.HOME) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var addInitialTab by remember { mutableIntStateOf(0) }
    var addGroupId by remember { mutableStateOf<String?>(null) }
    var addPresetTitle by remember { mutableStateOf<String?>(null) }

    var inspectedExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var activeSettlementSuggestion by remember { mutableStateOf<SettlementSuggestion?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.bannerMessage, state.lastDeletedExpense) {
        val msg = state.bannerMessage
        if (msg != null) {
            val hasUndo = state.lastDeletedExpense != null
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (hasUndo) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed && hasUndo) {
                viewModel.undoLastDelete()
            } else if (hasUndo) {
                viewModel.dismissUndo()
            }
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(state.errorMessage) {
        val err = state.errorMessage
        if (err != null) {
            snackbarHostState.showSnackbar(err, duration = SnackbarDuration.Long)
            viewModel.clearError()
        }
    }

    SplitUpTheme(darkTheme = darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isExpanded && overlay == OverlayRoute.None) {
                        SplitUpBottomBar(
                            currentTab = currentTab,
                            onSelectTab = { tab ->
                                if (tab == SplitUpTab.ADD) {
                                    addInitialTab = 0
                                    addGroupId = null
                                    addPresetTitle = null
                                }
                                currentTab = tab
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded && overlay == OverlayRoute.None) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(Modifier.height(12.dp))
                            SplitUpTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab == SplitUpTab.ADD) {
                                            addInitialTab = 0
                                            addGroupId = null
                                            addPresetTitle = null
                                        }
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            if (selected) tab.filledIcon else tab.outlinedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                        VerticalDivider(color = SplitUpColors.current.hairline)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        ) {
                            when (val ov = overlay) {
                                is OverlayRoute.GroupDetail -> {
                                    val grp = state.groups.firstOrNull { it.id == ov.groupId }
                                    if (grp == null) {
                                        overlay = OverlayRoute.None
                                    } else {
                                        GroupDetailScreen(
                                            group = grp,
                                            expenses = state.expenses.filter { it.groupId == grp.id },
                                            settlements = state.settlements.filter { it.groupId == grp.id },
                                            masked = state.profile.privacyEnabled,
                                            recapText = viewModel.buildGroupRecapShareText(grp),
                                            onBack = { overlay = OverlayRoute.None },
                                            onToggleSimplifyDebts = { viewModel.toggleGroupSimplifyDebts(grp.id, it) },
                                            onAddMember = { viewModel.addMemberToGroup(grp, it) },
                                            onSetArchived = { viewModel.setGroupArchived(grp.id, it) },
                                            onAddGroupExpense = { preset ->
                                                addInitialTab = 0
                                                addGroupId = grp.id
                                                addPresetTitle = preset
                                                overlay = OverlayRoute.None
                                                currentTab = SplitUpTab.ADD
                                            },
                                            onOpenExpenseDetail = { inspectedExpense = it },
                                            onSettleSuggestion = { activeSettlementSuggestion = it }
                                        )
                                    }
                                }
                                is OverlayRoute.Analytics -> {
                                    AnalyticsScreen(
                                        state = state,
                                        onBack = { overlay = OverlayRoute.None }
                                    )
                                }
                                is OverlayRoute.AiAssistant -> {
                                    AiAssistantScreen(
                                        consentGranted = state.profile.aiConsentGranted,
                                        messages = assistantMessages,
                                        loading = assistantLoading,
                                        error = assistantError,
                                        onGrantConsent = { viewModel.grantAiConsent(true) },
                                        onAskQuestion = { viewModel.askFinancialAssistant(it) },
                                        onBack = { overlay = OverlayRoute.None }
                                    )
                                }
                                is OverlayRoute.None -> {
                                    when (currentTab) {
                                        SplitUpTab.HOME -> HomeDashboardScreen(
                                            state = state,
                                            onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                            onOpenSearch = { currentTab = SplitUpTab.ACTIVITY },
                                            onOpenAnalytics = { overlay = OverlayRoute.Analytics },
                                            onOpenAssistant = { overlay = OverlayRoute.AiAssistant },
                                            onOpenAddExpense = { mode ->
                                                addInitialTab = mode
                                                addGroupId = null
                                                addPresetTitle = null
                                                currentTab = SplitUpTab.ADD
                                            },
                                            onOpenQuickCalculator = {
                                                addInitialTab = 3
                                                currentTab = SplitUpTab.ADD
                                            },
                                            onOpenGroup = { overlay = OverlayRoute.GroupDetail(it) },
                                            onOpenGroupsTab = { currentTab = SplitUpTab.GROUPS },
                                            onOpenExpenseDetail = { inspectedExpense = it },
                                            onSettleSuggestion = { activeSettlementSuggestion = it },
                                            onConfirmSettlement = { s ->
                                                viewModel.advanceSettlementStatus(s, SettlementStatus.CONFIRMED, "Confirmed from dashboard")
                                            },
                                            onRequestSignInFromDemo = onRequestSignInFromDemo
                                        )
                                        SplitUpTab.GROUPS -> GroupsScreen(
                                            state = state,
                                            onOpenGroup = { overlay = OverlayRoute.GroupDetail(it) },
                                            onCreateGroup = { name, type, curr, members, budget, simplify, dest, start, end ->
                                                viewModel.createGroup(name, type, curr, members, budget, simplify, dest, start, end)
                                            }
                                        )
                                        SplitUpTab.ADD -> AddExpenseScreen(
                                            state = state,
                                            initialTab = addInitialTab,
                                            preselectedGroupId = addGroupId,
                                            presetTitle = addPresetTitle,
                                            receiptState = receiptState,
                                            naturalDraftState = naturalDraftState,
                                            onScanReceipt = { bmp, members -> viewModel.scanReceiptImage(bmp, members) },
                                            onResetReceipt = { viewModel.resetReceiptScan() },
                                            onParseNaturalText = { viewModel.parseNaturalExpenseInput(it) },
                                            onResetNaturalDraft = { viewModel.resetNaturalDraft() },
                                            onSuggestCategory = { viewModel.suggestCategoryForTitle(it) },
                                            onCheckDuplicate = { t, amt, ts -> viewModel.checkDuplicateExpense(t, amt, ts) },
                                            onSaveExpense = { exp ->
                                                viewModel.saveExpense(exp) {
                                                    addGroupId = null
                                                    addPresetTitle = null
                                                    currentTab = SplitUpTab.HOME
                                                }
                                            }
                                        )
                                        SplitUpTab.ACTIVITY -> ActivityScreen(
                                            state = state,
                                            onOpenGroup = { overlay = OverlayRoute.GroupDetail(it) },
                                            onOpenExpenseDetail = { inspectedExpense = it }
                                        )
                                        SplitUpTab.PROFILE -> ProfileScreen(
                                            state = state,
                                            userEmail = userEmail,
                                            entitlement = viewModel.currentEntitlement,
                                            onSaveProfile = { name, curr, upi, budget, theme, consent ->
                                                viewModel.updateProfileSettings(name, curr, upi, budget, theme, consent)
                                            },
                                            onBuildCsvExport = { viewModel.buildCsvExport() },
                                            onSignOut = onSignOut,
                                            onRequestSignInFromDemo = onRequestSignInFromDemo
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Expense Detail / Approval / Dispute Dialog
            inspectedExpense?.let { exp ->
                ExpenseDetailDialog(
                    expense = exp,
                    masked = state.profile.privacyEnabled,
                    onDismiss = { inspectedExpense = null },
                    onApprove = { viewModel.updateExpenseApproval(exp.id, ApprovalStatus.APPROVED, null) },
                    onDispute = { note -> viewModel.updateExpenseApproval(exp.id, ApprovalStatus.DISPUTED, note) },
                    onDelete = { viewModel.deleteExpenseWithUndo(exp) }
                )
            }

            // Settlement & UPI Dialog
            activeSettlementSuggestion?.let { sug ->
                SettlementUpiDialog(
                    suggestion = sug,
                    savedUpiId = state.profile.upiId,
                    buildUpiUri = { upi, payee, amt, note -> viewModel.buildUpiPaymentUri(upi, payee, amt, note) },
                    onRecordSettlement = { amt, method, upi, status, note ->
                        viewModel.recordSettlement(
                            groupId = sug.groupId,
                            groupName = sug.groupName,
                            fromMember = sug.fromMember,
                            toMember = sug.toMember,
                            amountMinor = amt,
                            currency = sug.currency,
                            method = method,
                            upiId = upi,
                            status = status,
                            note = note
                        )
                    },
                    onDismiss = { activeSettlementSuggestion = null }
                )
            }
        }
    }
}

@Composable
private fun SplitUpBottomBar(
    currentTab: SplitUpTab,
    onSelectTab: (SplitUpTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(color = SplitUpColors.current.hairline, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SplitUpTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    if (tab == SplitUpTab.ADD) {
                        // Prominent yet disciplined center Add button
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable { onSelectTab(tab) }
                                .semantics { contentDescription = "Add Expense" }
                                .testTag("nav_tab_add"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add Expense",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectTab(tab) }
                                .padding(vertical = 8.dp)
                                .testTag("nav_tab_${tab.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) tab.filledIcon else tab.outlinedIcon,
                                contentDescription = tab.label,
                                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
