package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.SessionStore
import com.example.data.CheckInMethod
import com.example.data.FitLedgerDatabase
import com.example.data.FitLedgerRepository
import com.example.data.Member
import com.example.ui.AddEditMemberDialog
import com.example.ui.AttendanceScreen
import com.example.ui.CheckInConfirmationDialog
import com.example.ui.DashboardScreen
import com.example.ui.DigitalIdCardDialog
import com.example.ui.FeesScreen
import com.example.ui.FitLedgerDestination
import com.example.ui.FitLedgerNavigationRail
import com.example.ui.FitLedgerViewModel
import com.example.ui.MembersScreen
import com.example.ui.QrScannerDialog
import com.example.ui.RenewOrPaymentDialog
import com.example.ui.SidebarDrawerContent
import com.example.ui.theme.FitLedgerTheme
import kotlinx.coroutines.launch

private const val SESSION_LOADING = "__LOADING__"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FitLedgerTheme {
                AppRootContent()
            }
        }
    }
}

@Composable
fun AppRootContent() {
    val context = LocalContext.current
    val sessionStore = remember(context) { SessionStore(context.applicationContext) }
    val activePhone by sessionStore.activePhoneFlow.collectAsStateWithLifecycle(initialValue = SESSION_LOADING)
    val savedPhones by sessionStore.savedPhonesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    when (val phone = activePhone) {
        SESSION_LOADING -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        null -> {
            AuthScreen(
                savedPhones = savedPhones,
                onContinueWithPhone = { rawPhone ->
                    sessionStore.signInWithMobileNumber(rawPhone)
                }
            )
        }
        else -> {
            key(phone) {
                FitLedgerAuthenticatedShell(
                    currentUserId = phone,
                    sessionStore = sessionStore
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitLedgerAuthenticatedShell(
    currentUserId: String,
    sessionStore: SessionStore
) {
    val scope = rememberCoroutineScope()

    val viewModel: FitLedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dao = FitLedgerDatabase.getInstance(app).fitLedgerDao()
                FitLedgerViewModel(
                    repository = FitLedgerRepository(dao = dao, currentUserId = currentUserId)
                )
            }
        }
    )

    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val checkInConfirmation by viewModel.checkInConfirmation.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: FitLedgerDestination.DASHBOARD.route
    val currentDestination = FitLedgerDestination.entries.firstOrNull { it.route == currentRoute }
        ?: FitLedgerDestination.DASHBOARD

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    // Modal Dialog States
    var showAddEditMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var idCardMember by remember { mutableStateOf<Member?>(null) }
    var renewTargetMember by remember { mutableStateOf<Member?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val navigateTo: (FitLedgerDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(FitLedgerDestination.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val performSignOut: () -> Unit = {
        scope.launch {
            sessionStore.signOut()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val usePermanentRail = maxWidth >= 840.dp

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentDestination.label,
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            if (!usePermanentRail) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_sidebar_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = "Open navigation sidebar"
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showQrScanner = true },
                                modifier = Modifier.testTag("topbar_qr_scan_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = "Scan Member QR"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = FitLedgerDestination.DASHBOARD.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(FitLedgerDestination.DASHBOARD.route) {
                        DashboardScreen(
                            membersState = membersState,
                            attendanceState = attendanceState,
                            onNavigate = navigateTo,
                            onAddMemberClick = {
                                editingMember = null
                                showAddEditMemberDialog = true
                            },
                            onScanQrClick = { showQrScanner = true },
                            onRenewMemberClick = { member -> renewTargetMember = member },
                            onFeedback = { viewModel.showFeedback(it) }
                        )
                    }
                    composable(FitLedgerDestination.MEMBERS.route) {
                        MembersScreen(
                            membersState = membersState,
                            onAddMemberClick = {
                                editingMember = null
                                showAddEditMemberDialog = true
                            },
                            onEditMemberClick = { member ->
                                editingMember = member
                                showAddEditMemberDialog = true
                            },
                            onViewIdCardClick = { member -> idCardMember = member },
                            onRenewMemberClick = { member -> renewTargetMember = member },
                            onDeleteMemberClick = { member -> viewModel.deleteMember(member) }
                        )
                    }
                    composable(FitLedgerDestination.FEES.route) {
                        FeesScreen(
                            membersState = membersState,
                            paymentsState = paymentsState,
                            onRenewOrPayMember = { member -> renewTargetMember = member },
                            onFeedback = { viewModel.showFeedback(it) }
                        )
                    }
                    composable(FitLedgerDestination.ATTENDANCE.route) {
                        AttendanceScreen(
                            membersState = membersState,
                            attendanceState = attendanceState,
                            isSaving = isSaving,
                            onMarkPresentClick = { member ->
                                viewModel.checkInMember(member, CheckInMethod.SEARCH)
                            },
                            onScanQrClick = { showQrScanner = true },
                            onFeedback = { viewModel.showFeedback(it) }
                        )
                    }
                }
            }
        }

        if (usePermanentRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                FitLedgerNavigationRail(
                    currentDestination = currentDestination,
                    onSelectDestination = navigateTo,
                    onSignOut = performSignOut
                )
                mainScaffold()
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    SidebarDrawerContent(
                        currentDestination = currentDestination,
                        userEmail = currentUserId,
                        onSelectDestination = { dest ->
                            scope.launch { drawerState.close() }
                            navigateTo(dest)
                        },
                        onSignOut = {
                            scope.launch { drawerState.close() }
                            performSignOut()
                        }
                    )
                }
            ) {
                mainScaffold()
            }
        }
    }

    // Dialogs
    if (showAddEditMemberDialog) {
        AddEditMemberDialog(
            editingMember = editingMember,
            isSaving = isSaving,
            onDismiss = {
                showAddEditMemberDialog = false
                editingMember = null
            },
            onSave = { fullName, phone, planType, startDateMs, totalFee, amountPaid, paymentMode, photoBase64, notes ->
                viewModel.saveMember(
                    editingMember = editingMember,
                    fullName = fullName,
                    phone = phone,
                    planType = planType,
                    startDateEpochMs = startDateMs,
                    totalFee = totalFee,
                    amountPaid = amountPaid,
                    paymentMode = paymentMode,
                    photoBase64 = photoBase64,
                    notes = notes,
                    onSuccess = {
                        showAddEditMemberDialog = false
                        editingMember = null
                    }
                )
            }
        )
    }

    if (idCardMember != null) {
        DigitalIdCardDialog(
            member = idCardMember!!,
            onDismiss = { idCardMember = null },
            onFeedback = { viewModel.showFeedback(it) }
        )
    }

    if (renewTargetMember != null) {
        val target = renewTargetMember!!
        RenewOrPaymentDialog(
            member = target,
            isSaving = isSaving,
            onDismiss = { renewTargetMember = null },
            onSubmit = { isRenewal, planType, startDateMs, totalFee, amountPaidNow, paymentMode, note ->
                viewModel.logRenewalOrPayment(
                    member = target,
                    isRenewal = isRenewal,
                    planType = planType,
                    startDateEpochMs = startDateMs,
                    totalFee = totalFee,
                    amountPaidNow = amountPaidNow,
                    paymentMode = paymentMode,
                    note = note,
                    onSuccess = { renewTargetMember = null }
                )
            }
        )
    }

    if (showQrScanner) {
        QrScannerDialog(
            onQrDetected = { rawQr ->
                showQrScanner = false
                viewModel.checkInByQrCode(rawQr)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    if (checkInConfirmation != null) {
        CheckInConfirmationDialog(
            confirmation = checkInConfirmation!!,
            onDismiss = { viewModel.dismissCheckInConfirmation() },
            onRenewMember = { member -> renewTargetMember = member }
        )
    }
}
