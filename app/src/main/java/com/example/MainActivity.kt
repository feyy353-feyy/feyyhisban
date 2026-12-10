package com.example

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.HisbanRepository
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.admin.AdminAccessScreen
import com.example.ui.attendance.AttendanceScreen
import com.example.ui.auth.HisbanLoginScreen
import com.example.ui.auth.HisbanSplashScreen
import com.example.ui.auth.PendingApprovalScreen
import com.example.ui.auth.signOut
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.finance.FinanceScreen
import com.example.ui.letters.LettersScreen
import com.example.ui.members.MembersScreen
import com.example.ui.theme.HisbanLirboyoTheme
import com.example.ui.viewmodel.HisbanViewModel
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class HisbanDestination(val label: String, val icon: ImageVector, val tag: String) {
    DASHBOARD("HISBAN", Icons.Filled.Dashboard, "nav_dashboard"),
    MEMBERS("HIMASAL", Icons.Filled.Badge, "nav_members"),
    ATTENDANCE("Absensi", Icons.Filled.Nfc, "nav_attendance"),
    FINANCE("Keuangan", Icons.Filled.AccountBalanceWallet, "nav_finance"),
    LETTERS("Surat", Icons.Filled.Description, "nav_letters"),
    ADMIN("Akses", Icons.Filled.AdminPanelSettings, "nav_admin")
}

class MainActivity : ComponentActivity() {

    private var nfcAdapter: NfcAdapter? = null
    private val _nfcTagFlow = MutableSharedFlow<Tag>(extraBufferCapacity = 4)
    private val nfcTagFlow: SharedFlow<Tag> = _nfcTagFlow.asSharedFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching { NotificationHelper.ensureChannel(this) }
        nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(this) }.getOrNull()
        runCatching { handleNfcIntent(intent) }

        setContent {
            HisbanLirboyoTheme {
                AppContent(nfcTagFlow = nfcTagFlow)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val adapter = nfcAdapter ?: return
        runCatching {
            if (adapter.isEnabled) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                adapter.enableForegroundDispatch(this, pendingIntent, null, null)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            nfcAdapter?.disableForegroundDispatch(this)
        } catch (_: Exception) {
            // Ignore
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNfcIntent(intent)
    }

    private fun handleNfcIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action == NfcAdapter.ACTION_NDEF_DISCOVERED ||
            action == NfcAdapter.ACTION_TECH_DISCOVERED ||
            action == NfcAdapter.ACTION_TAG_DISCOVERED
        ) {
            val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            }
            if (tag != null) {
                _nfcTagFlow.tryEmit(tag)
            }
        }
    }
}

private fun isFirebaseReady(context: Context): Boolean {
    return try {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    } catch (_: Exception) {
        false
    }
}

@Composable
fun AppContent(nfcTagFlow: SharedFlow<Tag>) {
    val context = LocalContext.current
    val firebaseReady = remember(context) { isFirebaseReady(context) }
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember {
        mutableStateOf<FirebaseUser?>(
            if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose { }
        } else {
            val auth = runCatching { Firebase.auth }.getOrNull()
            if (auth == null) {
                onDispose { }
            } else {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }
        }
    }

    if (showSplash) {
        HisbanSplashScreen(onFinished = { showSplash = false })
        return
    }

    val user = currentUser
    if (user == null) {
        HisbanLoginScreen(
            firebaseReady = firebaseReady,
            onAuthSuccess = {
                currentUser = if (firebaseReady) {
                    runCatching { Firebase.auth.currentUser }.getOrNull()
                } else {
                    null
                }
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedHisbanHost(
                currentUserId = uid,
                currentUserEmail = user.email ?: "",
                currentUserName = user.displayName ?: (user.email?.substringBefore("@") ?: "Pengurus HISBAN"),
                nfcTagFlow = nfcTagFlow
            )
        }
    }
}

@Composable
private fun AuthenticatedHisbanHost(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    nfcTagFlow: SharedFlow<Tag>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HisbanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = HisbanRepository.createConfiguredFirestore(databaseId)
                HisbanViewModel(
                    repository = HisbanRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserName = currentUserName
                )
            }
        }
    )

    val myAccountState by viewModel.myAccount.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val state = myAccountState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            PendingApprovalScreen(
                account = UserAccount(
                    uid = currentUserId,
                    email = currentUserEmail,
                    displayName = currentUserName
                ),
                onSignOut = performSignOut
            )
        }
        is UiState.Success -> {
            val account = state.data
            if (account == null || !account.approvedStaff) {
                PendingApprovalScreen(
                    account = account ?: UserAccount(
                        uid = currentUserId,
                        email = currentUserEmail,
                        displayName = currentUserName
                    ),
                    onSignOut = performSignOut
                )
            } else {
                HisbanMainShell(
                    viewModel = viewModel,
                    myAccount = account,
                    nfcTagFlow = nfcTagFlow,
                    onSignOut = performSignOut
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HisbanMainShell(
    viewModel: HisbanViewModel,
    myAccount: UserAccount,
    nfcTagFlow: SharedFlow<Tag>,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val isOnline by remember(context) { NotificationHelper.observeOnlineStatus(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val syncStatus by viewModel.globalSyncStatus.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var destination by remember { mutableStateOf(HisbanDestination.DASHBOARD) }
    var memberKabupatenFilter by remember { mutableStateOf<String?>(null) }
    var himasalInitialTab by remember { mutableIntStateOf(0) }
    var attendanceEventId by remember { mutableStateOf<String?>(null) }
    var nfcWriterMemberId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // BackHandler returns to Beranda from secondary tabs
    BackHandler(enabled = destination != HisbanDestination.DASHBOARD) {
        destination = HisbanDestination.DASHBOARD
    }

    val primaryTabs = listOf(
        HisbanDestination.DASHBOARD,
        HisbanDestination.MEMBERS,
        HisbanDestination.ATTENDANCE,
        HisbanDestination.FINANCE,
        HisbanDestination.LETTERS
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (destination) {
                                HisbanDestination.DASHBOARD -> "HISBAN Lirboyo"
                                HisbanDestination.MEMBERS -> "HIMASAL • Data Induk & Alumni"
                                HisbanDestination.ATTENDANCE -> "Absensi NFC & Barcode"
                                HisbanDestination.FINANCE -> "Keuangan & Tanggungan"
                                HisbanDestination.LETTERS -> "Surat Menyurat A/B/C"
                                HisbanDestination.ADMIN -> "Profil & Kelola Akses"
                            },
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { destination = HisbanDestination.ADMIN },
                            modifier = Modifier.testTag("top_bar_access_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "Profil dan Kelola Akses User",
                                tint = if (destination == HisbanDestination.ADMIN) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.navigationBarsPadding(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        primaryTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = destination == tab,
                                onClick = { destination = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        (primaryTabs + HisbanDestination.ADMIN).forEach { tab ->
                            NavigationRailItem(
                                selected = destination == tab,
                                onClick = { destination = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (destination) {
                        HisbanDestination.DASHBOARD -> DashboardScreen(
                            viewModel = viewModel,
                            myAccount = myAccount,
                            isOnline = isOnline,
                            sync = syncStatus,
                            onNavigateMembersByKabupaten = { kab ->
                                memberKabupatenFilter = kab
                                himasalInitialTab = 0
                                destination = HisbanDestination.MEMBERS
                            },
                            onNavigateHimasalAgenda = {
                                memberKabupatenFilter = null
                                himasalInitialTab = 1
                                destination = HisbanDestination.MEMBERS
                            },
                            onNavigateAttendanceForEvent = { evtId ->
                                attendanceEventId = evtId
                                nfcWriterMemberId = null
                                destination = HisbanDestination.ATTENDANCE
                            },
                            onNavigateFinance = { destination = HisbanDestination.FINANCE },
                            onOpenAdminPanel = { destination = HisbanDestination.ADMIN }
                        )

                        HisbanDestination.MEMBERS -> MembersScreen(
                            viewModel = viewModel,
                            myAccount = myAccount,
                            initialKabupatenFilter = memberKabupatenFilter,
                            initialTab = himasalInitialTab,
                            onJumpToNfcWriter = { memberId ->
                                nfcWriterMemberId = memberId
                                destination = HisbanDestination.ATTENDANCE
                            },
                            onNavigateAttendanceForEvent = { evtId ->
                                attendanceEventId = evtId
                                nfcWriterMemberId = null
                                destination = HisbanDestination.ATTENDANCE
                            }
                        )

                        HisbanDestination.ATTENDANCE -> AttendanceScreen(
                            viewModel = viewModel,
                            myAccount = myAccount,
                            nfcTagFlow = nfcTagFlow,
                            initialEventId = attendanceEventId,
                            initialNfcWriterMemberId = nfcWriterMemberId
                        )

                        HisbanDestination.FINANCE -> FinanceScreen(
                            viewModel = viewModel,
                            myAccount = myAccount,
                            isOnline = isOnline,
                            sync = syncStatus
                        )

                        HisbanDestination.LETTERS -> LettersScreen(
                            viewModel = viewModel,
                            myAccount = myAccount
                        )

                        HisbanDestination.ADMIN -> AdminAccessScreen(
                            viewModel = viewModel,
                            myAccount = myAccount,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}
