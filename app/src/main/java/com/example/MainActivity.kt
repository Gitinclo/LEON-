package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BiometricAuthManager
import com.example.data.BiometricSessionGuard
import com.example.data.FirestoreLoanRepository
import com.example.data.authStateFlow
import com.example.data.findFragmentActivity
import com.example.data.signOutUser
import com.example.domain.FinancialMathEngine
import com.example.ui.LoanAppViewModel
import com.example.ui.components.BiometricProtectedSection
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalculatorApplyScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoansAndLedgerScreen
import com.example.ui.screens.ProfileKycOpsScreen
import com.example.ui.theme.CrestLendTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CrestLendAppRoot()
        }
    }
}

private data class NavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val PrimaryDestinations = listOf(
    NavDestination("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    NavDestination("Calculator", Icons.Filled.Calculate, Icons.Outlined.Calculate, "nav_calculator"),
    NavDestination("Loans", Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance, "nav_loans"),
    NavDestination("KYC & Ops", Icons.Filled.VerifiedUser, Icons.Outlined.VerifiedUser, "nav_kyc_ops")
)

@Composable
fun CrestLendAppRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        CrestLendTheme {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            val viewModel: LoanAppViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        LoanAppViewModel(
                            repository = FirestoreLoanRepository(db),
                            currentUserId = user.uid,
                            currentUserEmail = user.email.orEmpty(),
                            currentUserName = user.displayName.orEmpty()
                        )
                    }
                }
            )
            AuthenticatedCrestLendShell(viewModel = viewModel)
        }
    }
}

@Composable
private fun AuthenticatedCrestLendShell(
    viewModel: LoanAppViewModel
) {
    val selectedTheme by viewModel.selectedTheme.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val loansState by viewModel.loansState.collectAsStateWithLifecycle()
    val adminLoansState by viewModel.adminLoansState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val idempotencyState by viewModel.idempotencyRecordsState.collectAsStateWithLifecycle()
    val kycDocumentsState by viewModel.kycDocumentsState.collectAsStateWithLifecycle()
    val calculatorState by viewModel.calculator.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val statusLookup by viewModel.statusLookupResult.collectAsStateWithLifecycle()
    val lastWebhookKey by viewModel.lastWebhookKey.collectAsStateWithLifecycle()
    val biometricSecurity by viewModel.biometricSecurity.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedLoanId by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var biometricAvailability by remember(context) {
        mutableStateOf(BiometricAuthManager.checkAvailability(context))
    }

    // Auto-lock sensitive screens when backgrounded and refresh biometric enrollment on resume.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    viewModel.lockBiometricSession("Session auto-locked after leaving app.")
                }
                Lifecycle.Event.ON_RESUME -> {
                    biometricAvailability = BiometricAuthManager.checkAvailability(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchBiometricPrompt(
        title: String,
        subtitle: String,
        description: String = context.getString(R.string.biometric_unlock_description),
        onAuthenticated: () -> Unit
    ) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            viewModel.onBiometricAuthError("Unable to attach biometric prompt to host activity.")
            return
        }
        biometricAvailability = BiometricAuthManager.checkAvailability(activity)
        BiometricAuthManager.authenticate(
            activity = activity,
            title = title,
            subtitle = subtitle,
            description = description,
            negativeButtonText = context.getString(R.string.biometric_negative_cancel),
            onSuccess = onAuthenticated,
            onError = { _, message -> viewModel.onBiometricAuthError(message) },
            onFailed = {
                viewModel.onBiometricAuthError("Biometric not recognized. Please try again.")
            }
        )
    }

    fun executeSensitiveFinancialAction(
        title: String,
        subtitle: String,
        action: () -> Unit
    ) {
        if (BiometricSessionGuard.shouldPromptForTransaction(biometricSecurity, biometricAvailability)) {
            launchBiometricPrompt(
                title = title,
                subtitle = subtitle,
                onAuthenticated = {
                    viewModel.onBiometricSessionUnlocked()
                    action()
                }
            )
        } else {
            action()
        }
    }

    LaunchedEffect(banner) {
        val currentBanner = banner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = currentBanner.message,
            duration = SnackbarDuration.Short
        )
        viewModel.dismissBanner()
    }

    CrestLendTheme(themePreset = selectedTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (banner?.isError == true) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.inverseSurface
                            },
                            contentColor = if (banner?.isError == true) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.inverseOnSurface
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar {
                            PrimaryDestinations.forEachIndexed { index, dest ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = {
                                        selectedTab = index
                                        if (index != 2) selectedLoanId = null
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.tag)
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
                    if (useNavigationRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            PrimaryDestinations.forEachIndexed { index, dest ->
                                NavigationRailItem(
                                    selected = selectedTab == index,
                                    onClick = {
                                        selectedTab = index
                                        if (index != 2) selectedLoanId = null
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                userName = viewModel.currentUserName,
                                profileState = profileState,
                                loansState = loansState,
                                statusLookupResult = statusLookup,
                                busy = busy,
                                onNavigateToCalculator = { selectedTab = 1 },
                                onNavigateToKyc = { selectedTab = 3 },
                                onNavigateToLoans = { selectedTab = 2 },
                                onSelectLoan = { loanId ->
                                    selectedLoanId = loanId
                                    selectedTab = 2
                                },
                                onLookupLoanStatus = viewModel::lookupStatusByLoanId
                            )
                            1 -> BiometricProtectedSection(
                                sectionTitle = "Protected Loan Application",
                                sectionSubtitle = "Authenticate with Fingerprint, Face, or Device Credential to configure terms and submit loan applications.",
                                securityState = biometricSecurity,
                                availability = biometricAvailability,
                                onRequestBiometricUnlock = {
                                    launchBiometricPrompt(
                                        title = context.getString(R.string.biometric_unlock_title),
                                        subtitle = context.getString(R.string.biometric_unlock_calculator_subtitle),
                                        onAuthenticated = { viewModel.onBiometricSessionUnlocked() }
                                    )
                                },
                                onLockNow = { viewModel.lockBiometricSession() },
                                onOpenEnrollmentSettings = {
                                    BiometricAuthManager.openBiometricEnrollmentSettings(context)
                                },
                                onRecheckHardware = {
                                    biometricAvailability = BiometricAuthManager.checkAvailability(context)
                                },
                                onOpenSecuritySettingsTab = { selectedTab = 3 }
                            ) {
                                CalculatorApplyScreen(
                                    calculator = calculatorState,
                                    busy = busy,
                                    onSelectProduct = viewModel::selectProduct,
                                    onSelectCurrency = viewModel::selectCurrency,
                                    onPrincipalChanged = viewModel::updatePrincipalMinor,
                                    onRateBpsChanged = viewModel::updateAnnualRateBps,
                                    onTenureChanged = viewModel::updateTenureMonths,
                                    onSubmitApplication = {
                                        val amountText = FinancialMathEngine.formatMoney(
                                            calculatorState.principalMinor,
                                            calculatorState.currency,
                                            showDecimals = false
                                        )
                                        executeSensitiveFinancialAction(
                                            title = context.getString(R.string.biometric_action_apply_title),
                                            subtitle = "Submit ${calculatorState.product.shortLabel} for $amountText (${calculatorState.tenureMonths}m)"
                                        ) {
                                            viewModel.submitCurrentLoanApplication { createdId ->
                                                selectedLoanId = createdId
                                                selectedTab = 2
                                            }
                                        }
                                    }
                                )
                            }
                            2 -> BiometricProtectedSection(
                                sectionTitle = "Protected Repayments & Ledger",
                                sectionSubtitle = "Authenticate with Fingerprint, Face, or Device Credential to access active loans, disburse funds, pay EMIs, and inspect the ledger.",
                                securityState = biometricSecurity,
                                availability = biometricAvailability,
                                onRequestBiometricUnlock = {
                                    launchBiometricPrompt(
                                        title = context.getString(R.string.biometric_unlock_title),
                                        subtitle = context.getString(R.string.biometric_unlock_loans_subtitle),
                                        onAuthenticated = { viewModel.onBiometricSessionUnlocked() }
                                    )
                                },
                                onLockNow = { viewModel.lockBiometricSession() },
                                onOpenEnrollmentSettings = {
                                    BiometricAuthManager.openBiometricEnrollmentSettings(context)
                                },
                                onRecheckHardware = {
                                    biometricAvailability = BiometricAuthManager.checkAvailability(context)
                                },
                                onOpenSecuritySettingsTab = { selectedTab = 3 }
                            ) {
                                LoansAndLedgerScreen(
                                    loansState = loansState,
                                    ledgerState = ledgerState,
                                    selectedLoanId = selectedLoanId,
                                    busy = busy,
                                    onSelectLoan = { selectedLoanId = it },
                                    onRunUnderwriting = viewModel::runUnderwritingForLoan,
                                    onDisburseLoan = { loan ->
                                        val amt = FinancialMathEngine.formatMoney(
                                            loan.approvedPrincipalMinor,
                                            loan.currencyRegion
                                        )
                                        executeSensitiveFinancialAction(
                                            title = context.getString(R.string.biometric_action_disburse_title),
                                            subtitle = "Disburse $amt for ${loan.id}"
                                        ) {
                                            viewModel.disburseLoan(loan)
                                        }
                                    },
                                    onPayNextEmi = { loan ->
                                        val emi = FinancialMathEngine.formatMoney(
                                            loan.emiMinor,
                                            loan.currencyRegion
                                        )
                                        executeSensitiveFinancialAction(
                                            title = context.getString(R.string.biometric_action_repay_title),
                                            subtitle = "Settle $emi EMI for ${loan.id}"
                                        ) {
                                            viewModel.payNextInstallment(loan)
                                        }
                                    },
                                    onCoolingOffExit = { loan ->
                                        executeSensitiveFinancialAction(
                                            title = context.getString(R.string.biometric_action_cooling_off_title),
                                            subtitle = "Confirm zero-penalty cooling-off exit for ${loan.id}"
                                        ) {
                                            viewModel.exerciseCoolingOff(loan)
                                        }
                                    }
                                )
                            }
                            3 -> ProfileKycOpsScreen(
                                userName = viewModel.currentUserName,
                                userEmail = viewModel.currentUserEmail,
                                isAdmin = viewModel.isAdminUser,
                                profileState = profileState,
                                kycDocumentsState = kycDocumentsState,
                                adminLoansState = adminLoansState,
                                idempotencyState = idempotencyState,
                                selectedTheme = selectedTheme,
                                lastWebhookKey = lastWebhookKey,
                                biometricSecurity = biometricSecurity,
                                biometricAvailability = biometricAvailability,
                                busy = busy,
                                onSaveKyc = viewModel::saveKycOnboarding,
                                onSelectThemePreview = viewModel::selectThemePreset,
                                onToggleBiometricScreenLock = { enabled ->
                                    if (!enabled && biometricAvailability.canPromptNow) {
                                        // Require biometric verification before disabling protection on capable devices.
                                        launchBiometricPrompt(
                                            title = context.getString(R.string.biometric_unlock_title),
                                            subtitle = "Confirm identity to disable biometric screen protection"
                                        ) {
                                            viewModel.setRequireBiometricLock(false)
                                        }
                                    } else {
                                        viewModel.setRequireBiometricLock(enabled)
                                    }
                                },
                                onToggleBiometricTransactionPrompt = viewModel::setRequirePerTransactionPrompt,
                                onLockBiometricSessionNow = { viewModel.lockBiometricSession() },
                                onOpenBiometricEnrollment = {
                                    BiometricAuthManager.openBiometricEnrollmentSettings(context)
                                },
                                onRecheckBiometricHardware = {
                                    biometricAvailability = BiometricAuthManager.checkAvailability(context)
                                },
                                onDisburseLoan = { loan ->
                                    val amt = FinancialMathEngine.formatMoney(
                                        loan.approvedPrincipalMinor,
                                        loan.currencyRegion
                                    )
                                    executeSensitiveFinancialAction(
                                        title = context.getString(R.string.biometric_action_disburse_title),
                                        subtitle = "Disburse $amt for ${loan.id}"
                                    ) {
                                        viewModel.disburseLoan(loan)
                                    }
                                },
                                onTriggerWebhook = viewModel::triggerPaymentWebhook,
                                onRotateWebhookKey = viewModel::generateFreshWebhookKey,
                                onMarkDefaulted = viewModel::markLoanDefaulted,
                                onSignOut = {
                                    viewModel.lockBiometricSession(null)
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
