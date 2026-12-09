package com.drestone.drework

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.drestone.drework.auth.authStateFlow
import com.drestone.drework.auth.signOut
import com.drestone.drework.data.DreWorkRepository
import com.drestone.drework.data.DreWorkWorkflowRepository
import com.drestone.drework.data.UserRole
import com.drestone.drework.security.ProductionMonitor
import com.drestone.drework.security.RuntimeHealthMetrics
import com.drestone.drework.security.configureAppCheck
import com.drestone.drework.ui.components.DreWorkCard
import com.drestone.drework.ui.components.EmptyPlaceholderCard
import com.drestone.drework.ui.components.LanguagePickerDialog
import com.drestone.drework.ui.components.PlayDataSafetyDialog
import com.drestone.drework.ui.components.SectionHeading
import com.drestone.drework.ui.components.StatusPill
import com.drestone.drework.ui.screens.CompanyOnboardingScreen
import com.drestone.drework.ui.screens.DreAiScreen
import com.drestone.drework.ui.screens.DreWorkAuthScreen
import com.drestone.drework.ui.screens.EmployeeDashboardScreen
import com.drestone.drework.ui.screens.HrDashboardScreen
import com.drestone.drework.ui.screens.OwnerDashboardScreen
import com.drestone.drework.ui.screens.SuperAdminConsoleScreen
import com.drestone.drework.ui.screens.SupervisorDashboardScreen
import com.drestone.drework.ui.theme.DreCyan
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreNavy
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.ui.theme.DreWhite
import com.drestone.drework.ui.theme.DreWorkTheme
import com.drestone.drework.util.AppLanguage
import com.drestone.drework.util.DreWorkLocalization
import com.drestone.drework.util.ExportUtils
import com.drestone.drework.util.LocalAppLanguage
import com.drestone.drework.util.LocalDreStrings
import com.drestone.drework.viewmodel.DreAiViewModel
import com.drestone.drework.viewmodel.DreWorkViewModel
import com.drestone.drework.viewmodel.DreWorkWorkspaceState
import com.drestone.drework.viewmodel.WorkspaceMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val BOOTSTRAPPED_SUPER_ADMIN_EMAIL = "divakaraggala@gmail.com"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory: Configure App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            var appLanguage by remember { mutableStateOf(DreWorkLocalization.loadSavedLanguage(context)) }
            val strings = remember(appLanguage) { DreWorkLocalization.stringsFor(appLanguage) }
            val layoutDir = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalDreStrings provides strings,
                LocalAppLanguage provides appLanguage,
                LocalLayoutDirection provides layoutDir,
            ) {
                DreWorkTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        AppNavigation(
                            onChangeLanguage = { selected ->
                                appLanguage = selected
                                DreWorkLocalization.saveLanguage(context, selected)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    onChangeLanguage: (AppLanguage) -> Unit = {},
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        DreWorkAuthScreen(onAuthSuccess = {}, onChangeLanguage = onChangeLanguage)
    } else {
        key(user.uid) {
            AuthenticatedDreWorkHost(user = user, onChangeLanguage = onChangeLanguage)
        }
    }
}

@Composable
private fun AuthenticatedDreWorkHost(
    user: FirebaseUser,
    onChangeLanguage: (AppLanguage) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isSuperAdmin = user.isEmailVerified && user.email.equals(BOOTSTRAPPED_SUPER_ADMIN_EMAIL, ignoreCase = true)

    val viewModel: DreWorkViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ProductionMonitor.attachFirestore(db)
                DreWorkViewModel(
                    repo = DreWorkRepository(db),
                    workflowRepo = DreWorkWorkflowRepository(db),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "DreWork Member",
                    userEmail = user.email ?: "",
                    userPhotoUrl = user.photoUrl?.toString(),
                    isSuperAdminUser = isSuperAdmin,
                )
            }
        },
    )

    val aiViewModel: DreAiViewModel = viewModel(
        key = "ai_${user.uid}",
        factory = viewModelFactory {
            initializer { DreAiViewModel() }
        },
    )

    val state by viewModel.workspaceState.collectAsStateWithLifecycle()
    val runtimeMetrics by viewModel.runtimeMetrics.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    var showAddWorkspace by remember { mutableStateOf(false) }
    var showSuperAdminStandalone by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        signOut(credentialManager, scope)
    }

    when {
        state.loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Loading DreWork workspace...", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                }
            }
        }

        showAddWorkspace -> {
            BackHandler { showAddWorkspace = false }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DreNavy)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { showAddWorkspace = false }) {
                        Text("← Back to Workspace", color = DreCyan)
                    }
                }
                CompanyOnboardingScreen(
                    userEmail = user.email ?: "",
                    isBusy = isBusy,
                    bannerMessage = banner,
                    pendingPersonalInvites = state.pendingPersonalInvites,
                    isSuperAdmin = state.isSuperAdmin,
                    onOpenSuperAdminConsole = {
                        showAddWorkspace = false
                        viewModel.selectMode(WorkspaceMode.SUPER_ADMIN)
                    },
                    onChangeLanguage = onChangeLanguage,
                    onClaimPersonalInvite = { inv ->
                        viewModel.claimPersonalInvite(inv)
                        showAddWorkspace = false
                    },
                    onRegisterCompany = { name, type, addr, email, phone, gstin, cc, cur, br, lat, lng, rad, hrs, div, ot, sal ->
                        viewModel.registerCompany(name, type, addr, email, phone, gstin, cc, cur, br, lat, lng, rad, hrs, div, ot, sal)
                        showAddWorkspace = false
                    },
                    onJoinCompany = { code ->
                        viewModel.joinByInviteCode(code)
                        showAddWorkspace = false
                    },
                    onSignOut = handleSignOut,
                )
            }
        }

        state.activeCompany == null && state.isSuperAdmin && showSuperAdminStandalone -> {
            BackHandler { showSuperAdminStandalone = false }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DreNavy)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = { showSuperAdminStandalone = false }) {
                        Text("← Company Onboarding", color = DreCyan)
                    }
                    TextButton(onClick = handleSignOut) {
                        Text("Sign Out", color = DreWhite)
                    }
                }
                Box(modifier = Modifier.weight(1f).padding(14.dp), contentAlignment = Alignment.TopCenter) {
                    Box(modifier = Modifier.widthIn(max = 820.dp).fillMaxSize()) {
                        SuperAdminConsoleScreen(
                            state = state,
                            runtimeMetrics = runtimeMetrics,
                            onToggleCompanyStatus = viewModel::toggleCompanyStatus,
                            onSeedStandardPlans = viewModel::seedStandardPlans,
                            onSaveSaasPlan = { id, name, maxEmp, price, feat ->
                                viewModel.saveSaasPlan(id, name, maxEmp, price, feat, user.displayName ?: "Super Admin")
                            },
                            onVerifyLedgerPayment = viewModel::verifyLedgerPayment,
                            onResolveTicket = viewModel::resolveTicket,
                        )
                    }
                }
            }
        }

        state.activeCompany == null -> {
            CompanyOnboardingScreen(
                userEmail = user.email ?: "",
                isBusy = isBusy,
                bannerMessage = banner,
                pendingPersonalInvites = state.pendingPersonalInvites,
                isSuperAdmin = state.isSuperAdmin,
                onOpenSuperAdminConsole = { showSuperAdminStandalone = true },
                onChangeLanguage = onChangeLanguage,
                onClaimPersonalInvite = viewModel::claimPersonalInvite,
                onRegisterCompany = viewModel::registerCompany,
                onJoinCompany = viewModel::joinByInviteCode,
                onSignOut = handleSignOut,
            )
        }

        else -> {
            MainWorkspaceShell(
                user = user,
                state = state,
                runtimeMetrics = runtimeMetrics,
                selectedMode = selectedMode,
                availableModes = viewModel.availableModes(state),
                isBusy = isBusy,
                banner = banner,
                onClearBanner = viewModel::clearBanner,
                onSelectMode = viewModel::selectMode,
                onChangeLanguage = onChangeLanguage,
                onOpenNewWorkspace = { showAddWorkspace = true },
                onSignOut = handleSignOut,
                viewModel = viewModel,
                aiViewModel = aiViewModel,
            )
        }
    }
}

@Composable
private fun MainWorkspaceShell(
    user: FirebaseUser,
    state: DreWorkWorkspaceState,
    runtimeMetrics: RuntimeHealthMetrics,
    selectedMode: WorkspaceMode,
    availableModes: List<WorkspaceMode>,
    isBusy: Boolean,
    banner: String?,
    onClearBanner: () -> Unit,
    onSelectMode: (WorkspaceMode) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onOpenNewWorkspace: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: DreWorkViewModel,
    aiViewModel: DreAiViewModel,
) {
    val strings = LocalDreStrings.current
    var bottomTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val unreadNotifs = remember(state.notifications) { state.notifications.count { it.unread } }

    LaunchedEffect(availableModes, selectedMode) {
        if (selectedMode !in availableModes && availableModes.isNotEmpty()) {
            onSelectMode(availableModes.first())
        }
    }

    LaunchedEffect(banner) {
        if (!banner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(banner)
            onClearBanner()
        }
    }

    if (bottomTab != 0) {
        BackHandler { bottomTab = 0 }
    }

    val activeRole = when (selectedMode) {
        WorkspaceMode.EMPLOYEE -> UserRole.EMPLOYEE
        WorkspaceMode.SUPERVISOR -> UserRole.SUPERVISOR
        WorkspaceMode.HR -> UserRole.HR
        WorkspaceMode.OWNER, WorkspaceMode.SUPER_ADMIN -> UserRole.OWNER
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DreNavy)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DreWork • ${state.activeCompany?.companyName ?: "DreStone AI Labs"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = DreWhite,
                            )
                            Text(
                                text = "${selectedMode.label} ${strings.navWorkspace}",
                                style = MaterialTheme.typography.labelMedium,
                                color = DreCyan,
                            )
                        }
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = DreCyan,
                                strokeWidth = 2.dp,
                            )
                        }
                    }

                    if (availableModes.size > 1 && bottomTab == 0) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableModes.forEach { mode ->
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = { onSelectMode(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DreElectricBlue,
                                        selectedLabelColor = DreWhite,
                                        labelColor = DreWhite.copy(alpha = 0.8f),
                                    ),
                                    modifier = Modifier.testTag("role_chip_${mode.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        NavigationBarItem(
                            selected = bottomTab == 0,
                            onClick = { bottomTab = 0 },
                            icon = { Icon(Icons.Default.Dashboard, contentDescription = strings.navWorkspace) },
                            label = { Text(strings.navWorkspace) },
                            modifier = Modifier.testTag("nav_workspace"),
                        )
                        NavigationBarItem(
                            selected = bottomTab == 1,
                            onClick = { bottomTab = 1 },
                            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = strings.navDreAi) },
                            label = { Text(strings.navDreAi) },
                            modifier = Modifier.testTag("nav_dreai"),
                        )
                        NavigationBarItem(
                            selected = bottomTab == 2,
                            onClick = { bottomTab = 2 },
                            icon = {
                                BadgedBox(badge = { if (unreadNotifs > 0) Badge { Text("$unreadNotifs") } }) {
                                    Icon(Icons.Default.Notifications, contentDescription = strings.navAlerts)
                                }
                            },
                            label = { Text(strings.navAlerts) },
                            modifier = Modifier.testTag("nav_alerts"),
                        )
                        NavigationBarItem(
                            selected = bottomTab == 3,
                            onClick = { bottomTab = 3 },
                            icon = { Icon(Icons.Default.AccountCircle, contentDescription = strings.navAccount) },
                            label = { Text(strings.navAccount) },
                            modifier = Modifier.testTag("nav_account"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWide) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        NavigationRailItem(
                            selected = bottomTab == 0,
                            onClick = { bottomTab = 0 },
                            icon = { Icon(Icons.Default.Dashboard, contentDescription = strings.navWorkspace) },
                            label = { Text(strings.navWorkspace) },
                        )
                        NavigationRailItem(
                            selected = bottomTab == 1,
                            onClick = { bottomTab = 1 },
                            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = strings.navDreAi) },
                            label = { Text(strings.navDreAi) },
                        )
                        NavigationRailItem(
                            selected = bottomTab == 2,
                            onClick = { bottomTab = 2 },
                            icon = { Icon(Icons.Default.Notifications, contentDescription = strings.navAlerts) },
                            label = { Text(strings.navAlerts) },
                        )
                        NavigationRailItem(
                            selected = bottomTab == 3,
                            onClick = { bottomTab = 3 },
                            icon = { Icon(Icons.Default.AccountCircle, contentDescription = strings.navAccount) },
                            label = { Text(strings.navAccount) },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = Modifier.widthIn(max = 820.dp).fillMaxSize()) {
                        when (bottomTab) {
                            0 -> {
                                val company = state.activeCompany!!
                                val emp = state.currentEmployee
                                when (selectedMode) {
                                    WorkspaceMode.EMPLOYEE -> EmployeeDashboardScreen(
                                        state = state,
                                        isBusy = isBusy,
                                        currentUid = user.uid,
                                        onCheckIn = { branch, lat, lng, acc, mock, thumb ->
                                            if (emp != null) {
                                                viewModel.performCheckIn(company, emp, branch, lat, lng, acc, mock, thumb) {}
                                            }
                                        },
                                        onCheckOut = { _, branch, lat, lng, mock, thumb ->
                                            val today = state.attendance.firstOrNull {
                                                it.employeeUid == user.uid && it.checkOutIso.isNullOrBlank()
                                            }
                                            if (today != null) {
                                                viewModel.performCheckOut(company, today, branch, lat, lng, mock, thumb) {}
                                            }
                                        },
                                        onSubmitRequest = { type, date, leaveType, mins, reason, ctx ->
                                            if (emp != null) {
                                                viewModel.submitRequest(company, emp, type, date, null, leaveType, mins, reason, ctx)
                                            }
                                        },
                                        onSubmitTicket = { cat, subj, desc ->
                                            viewModel.submitTicket(company, emp?.fullName ?: user.displayName ?: "Member", cat, subj, desc)
                                        },
                                        onShowMessage = viewModel::showBanner,
                                    )

                                    WorkspaceMode.SUPERVISOR -> SupervisorDashboardScreen(
                                        state = state,
                                        onReviewRequest = { req, approve, note ->
                                            viewModel.reviewRequest(company, req, emp?.fullName ?: "Supervisor", UserRole.SUPERVISOR, approve, note)
                                        },
                                        onVerifyAttendance = { rec ->
                                            viewModel.verifyAttendance(company, rec, emp?.fullName ?: "Supervisor")
                                        },
                                        onPostAnnouncement = { brId, title, msg ->
                                            viewModel.postAnnouncement(company, brId, title, msg, emp?.fullName ?: "Supervisor", "SUPERVISOR")
                                        },
                                    )

                                    WorkspaceMode.HR -> HrDashboardScreen(
                                        state = state,
                                        isBusy = isBusy,
                                        onSaveEmployee = { existingId, name, email, phone, dept, team, desig, role, branch, shiftName, salary, pf, esi ->
                                            viewModel.saveEmployee(
                                                company = company,
                                                currentStaffCount = state.employees.size,
                                                existingId = existingId,
                                                fullName = name,
                                                email = email,
                                                phone = phone,
                                                department = dept,
                                                team = team,
                                                designation = desig,
                                                role = role,
                                                branch = branch,
                                                shiftName = shiftName,
                                                monthlySalary = salary,
                                                pfApplicable = pf,
                                                esiApplicable = esi,
                                            )
                                        },
                                        onIssueInvite = { staff ->
                                            viewModel.issueInviteForStaff(company, staff)
                                        },
                                        onRevokeInvite = viewModel::revokeInvite,
                                        onReviewRequest = { req, approve, note ->
                                            viewModel.reviewRequest(company, req, emp?.fullName ?: "HR", UserRole.HR, approve, note)
                                        },
                                        onRunPayrollHrVerify = {
                                            viewModel.runPayroll(company, state.employees, state.attendance, state.requests, false, emp?.fullName ?: "HR")
                                        },
                                        onReplyTicket = viewModel::resolveTicket,
                                        onShowMessage = viewModel::showBanner,
                                    )

                                    WorkspaceMode.OWNER -> OwnerDashboardScreen(
                                        state = state,
                                        isBusy = isBusy,
                                        onSaveBranch = { brId, name, addr, lat, lng, rad, strict ->
                                            viewModel.saveBranch(company, brId, name, addr, lat, lng, rad, strict)
                                        },
                                        onCreateShift = { name, type, start, end, overnight, brk, grc ->
                                            viewModel.createShift(company, name, type, start, end, overnight, brk, grc)
                                        },
                                        onAddHoliday = { title, date, type ->
                                            viewModel.addHoliday(company, title, date, type)
                                        },
                                        onUpdatePolicy = { div, ot, grace ->
                                            viewModel.updatePayrollPolicy(company, div, ot, grace)
                                        },
                                        onAuthorizeAndLockPayroll = {
                                            viewModel.runPayroll(company, state.employees, state.attendance, state.requests, true, emp?.fullName ?: "Owner")
                                        },
                                        onSyncManagers = {
                                            viewModel.syncCompanyManagers(company, state.employees)
                                        },
                                        onCheckoutPlan = { plan, cycle, method, txRef, gstin ->
                                            viewModel.checkoutPlan(company, plan, cycle, method, txRef, gstin)
                                        },
                                        onReplyTicket = viewModel::resolveTicket,
                                        onShowMessage = viewModel::showBanner,
                                    )

                                    WorkspaceMode.SUPER_ADMIN -> SuperAdminConsoleScreen(
                                        state = state,
                                        runtimeMetrics = runtimeMetrics,
                                        onToggleCompanyStatus = viewModel::toggleCompanyStatus,
                                        onSeedStandardPlans = viewModel::seedStandardPlans,
                                        onSaveSaasPlan = { id, name, maxEmp, price, feat ->
                                            viewModel.saveSaasPlan(id, name, maxEmp, price, feat, user.displayName ?: "Super Admin")
                                        },
                                        onVerifyLedgerPayment = viewModel::verifyLedgerPayment,
                                        onResolveTicket = viewModel::resolveTicket,
                                    )
                                }
                            }

                            1 -> DreAiScreen(
                                aiViewModel = aiViewModel,
                                workspaceState = state,
                                activeRole = activeRole,
                            )

                            2 -> NotificationsTab(
                                state = state,
                                onMarkRead = { nId ->
                                    state.activeCompany?.id?.let { viewModel.markNotificationRead(it, nId) }
                                },
                            )

                            3 -> AccountTab(
                                user = user,
                                state = state,
                                onSelectCompany = viewModel::selectCompany,
                                onChangeLanguage = onChangeLanguage,
                                onOpenNewWorkspace = onOpenNewWorkspace,
                                onRequestAccountDeletion = {
                                    state.activeCompany?.let { cmp ->
                                        viewModel.submitTicket(
                                            company = cmp,
                                            employeeName = state.currentEmployee?.fullName ?: user.displayName ?: "Member",
                                            category = "GENERAL",
                                            subject = "Account & Data Deletion Request",
                                            description = "Requested deletion of DreWork account (${user.email}) and associated personal data per Google Play Data Safety.",
                                        )
                                    }
                                },
                                onSignOut = onSignOut,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsTab(
    state: DreWorkWorkspaceState,
    onMarkRead: (String) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { SectionHeading("Notifications & Alerts", trailing = "${state.notifications.size}") }
        if (state.notifications.isEmpty()) {
            item {
                EmptyPlaceholderCard("All Caught Up", "Check-in alerts, approval updates, and payroll notifications appear here.")
            }
        } else {
            items(state.notifications, key = { it.id }) { n ->
                DreWorkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(n.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusPill(if (n.unread) "UNREAD" else n.category)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(n.body, style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    if (n.unread) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = { onMarkRead(n.id) }) {
                            Text("Mark Read")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountTab(
    user: FirebaseUser,
    state: DreWorkWorkspaceState,
    onSelectCompany: (String) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onOpenNewWorkspace: () -> Unit,
    onRequestAccountDeletion: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalDreStrings.current
    val currentLanguage = LocalAppLanguage.current
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showDataSafety by remember { mutableStateOf(false) }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            selectedLanguage = currentLanguage,
            onSelect = onChangeLanguage,
            onDismiss = { showLanguagePicker = false },
        )
    }

    if (showDataSafety) {
        PlayDataSafetyDialog(
            onDismiss = { showDataSafety = false },
            onRequestDeletion = if (state.activeCompany != null) {
                {
                    onRequestAccountDeletion()
                    showDataSafety = false
                }
            } else null,
        )
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            DreWorkCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = DreElectricBlue, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(user.displayName ?: "DreWork Member", style = MaterialTheme.typography.titleLarge)
                        Text(user.email ?: "", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                        Text(
                            "Role: ${state.currentEmployee?.role ?: state.account?.role ?: "MEMBER"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DreElectricBlue,
                        )
                    }
                }
            }
        }

        item {
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = DreElectricBlue)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(strings.languageRegion, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${currentLanguage.nativeName} – ${currentLanguage.englishName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DreTextMuted,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showLanguagePicker = true },
                        modifier = Modifier.testTag("language_selector_btn"),
                    ) {
                        Text("Change")
                    }
                }
            }
        }

        item {
            SectionHeading(strings.myWorkspaces, trailing = "${state.companies.size}")
        }
        items(state.companies, key = { it.id }) { cmp ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Business, contentDescription = null, tint = DreElectricBlue)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(cmp.companyName, style = MaterialTheme.typography.titleMedium)
                            Text("Invite: ${cmp.inviteCode} • ${cmp.subscriptionPlan}", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                        }
                    }
                    if (cmp.id == state.activeCompany?.id) {
                        StatusPill("ACTIVE")
                    } else {
                        OutlinedButton(onClick = { onSelectCompany(cmp.id) }) { Text("Switch") }
                    }
                }
            }
        }

        state.activeCompany?.let { active ->
            item {
                OutlinedButton(
                    onClick = {
                        ExportUtils.shareEmployeeInvite(
                            context = context,
                            companyName = active.companyName,
                            inviteCodeOrToken = active.inviteCode,
                            roleLabel = "Employee",
                            branchName = state.branches.firstOrNull()?.name ?: "Head Office",
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_share_invite_btn"),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share Company Invite Code (${active.inviteCode})")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenNewWorkspace,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_new_workspace_button"),
            ) {
                Text("Register Another Company / Join via Invite")
            }
        }

        item {
            OutlinedButton(
                onClick = { showDataSafety = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("data_safety_btn"),
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Privacy, Data Safety & Account Deletion")
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = DreRose),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.Default.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut)
            }
        }
    }
}
