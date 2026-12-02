package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BiometricAvailability
import com.example.data.BiometricSecurityState
import com.example.domain.BorrowerProfile
import com.example.domain.FinancialMathEngine
import com.example.domain.IdempotencyRecord
import com.example.domain.KycDocumentRecord
import com.example.domain.KycOnboardingSubmission
import com.example.domain.LoanApplication
import com.example.domain.LoanStatus
import com.example.domain.ThemePreset
import com.example.ui.UiState
import com.example.ui.components.BiometricSecuritySettingsCard
import com.example.ui.components.KycOnboardingWizard
import com.example.ui.components.LoanStatusBadge

@Composable
fun ProfileKycOpsScreen(
    userName: String,
    userEmail: String,
    isAdmin: Boolean,
    profileState: UiState<BorrowerProfile?>,
    kycDocumentsState: UiState<List<KycDocumentRecord>>,
    adminLoansState: UiState<List<LoanApplication>>,
    idempotencyState: UiState<List<IdempotencyRecord>>,
    selectedTheme: ThemePreset,
    lastWebhookKey: String,
    biometricSecurity: BiometricSecurityState,
    biometricAvailability: BiometricAvailability,
    busy: Boolean,
    onSaveKyc: (KycOnboardingSubmission) -> Unit,
    onSelectThemePreview: (ThemePreset) -> Unit,
    onToggleBiometricScreenLock: (Boolean) -> Unit,
    onToggleBiometricTransactionPrompt: (Boolean) -> Unit,
    onLockBiometricSessionNow: () -> Unit,
    onOpenBiometricEnrollment: () -> Unit,
    onRecheckBiometricHardware: () -> Unit,
    onDisburseLoan: (LoanApplication) -> Unit,
    onTriggerWebhook: (LoanApplication, String) -> Unit,
    onRotateWebhookKey: () -> Unit,
    onMarkDefaulted: (LoanApplication) -> Unit,
    onSignOut: () -> Unit
) {
    var activeSegment by rememberSaveable { mutableIntStateOf(0) } // 0 = KYC & Settings, 1 = Ops & Webhook Lab
    val profile = (profileState as? UiState.Success)?.data
    val kycDocs = (kycDocumentsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeSegment == 0,
                    onClick = { activeSegment = 0 },
                    label = { Text("KYC & Settings") },
                    modifier = Modifier.testTag("segment_kyc_tab")
                )
                FilterChip(
                    selected = activeSegment == 1,
                    onClick = { activeSegment = 1 },
                    label = { Text(if (isAdmin) "Admin & Webhook Ops" else "Webhook & Keys") },
                    modifier = Modifier.testTag("segment_ops_tab")
                )
            }

            if (activeSegment == 0) {
                KycAndSettingsContent(
                    userName = userName,
                    userEmail = userEmail,
                    profile = profile,
                    persistedDocs = kycDocs,
                    selectedTheme = selectedTheme,
                    biometricSecurity = biometricSecurity,
                    biometricAvailability = biometricAvailability,
                    busy = busy,
                    onSaveKyc = onSaveKyc,
                    onSelectThemePreview = onSelectThemePreview,
                    onToggleBiometricScreenLock = onToggleBiometricScreenLock,
                    onToggleBiometricTransactionPrompt = onToggleBiometricTransactionPrompt,
                    onLockBiometricSessionNow = onLockBiometricSessionNow,
                    onOpenBiometricEnrollment = onOpenBiometricEnrollment,
                    onRecheckBiometricHardware = onRecheckBiometricHardware,
                    onSignOut = onSignOut
                )
            } else {
                OpsAndWebhookContent(
                    isAdmin = isAdmin,
                    loans = (adminLoansState as? UiState.Success)?.data.orEmpty(),
                    idempotencyRecords = (idempotencyState as? UiState.Success)?.data.orEmpty(),
                    lastWebhookKey = lastWebhookKey,
                    busy = busy,
                    onDisburseLoan = onDisburseLoan,
                    onTriggerWebhook = onTriggerWebhook,
                    onRotateWebhookKey = onRotateWebhookKey,
                    onMarkDefaulted = onMarkDefaulted
                )
            }
        }
    }
}

@Composable
private fun KycAndSettingsContent(
    userName: String,
    userEmail: String,
    profile: BorrowerProfile?,
    persistedDocs: List<KycDocumentRecord>,
    selectedTheme: ThemePreset,
    biometricSecurity: BiometricSecurityState,
    biometricAvailability: BiometricAvailability,
    busy: Boolean,
    onSaveKyc: (KycOnboardingSubmission) -> Unit,
    onSelectThemePreview: (ThemePreset) -> Unit,
    onToggleBiometricScreenLock: (Boolean) -> Unit,
    onToggleBiometricTransactionPrompt: (Boolean) -> Unit,
    onLockBiometricSessionNow: () -> Unit,
    onOpenBiometricEnrollment: () -> Unit,
    onRecheckBiometricHardware: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Multi-Step KYC Onboarding Wizard
        item {
            KycOnboardingWizard(
                userName = userName,
                userEmail = userEmail,
                profile = profile,
                persistedDocs = persistedDocs,
                selectedTheme = selectedTheme,
                busy = busy,
                onSubmitOnboarding = onSaveKyc
            )
        }

        // Biometric & Device Security Settings
        item {
            BiometricSecuritySettingsCard(
                securityState = biometricSecurity,
                availability = biometricAvailability,
                onToggleScreenLock = onToggleBiometricScreenLock,
                onToggleTransactionPrompt = onToggleBiometricTransactionPrompt,
                onLockSessionNow = onLockBiometricSessionNow,
                onOpenEnrollmentSettings = onOpenBiometricEnrollment,
                onRecheckHardware = onRecheckBiometricHardware
            )
        }

        // Visual Theme Preset Switcher
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("App Visual Style", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = preset == selectedTheme,
                                onClick = { onSelectThemePreview(preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("theme_chip_${preset.code.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun OpsAndWebhookContent(
    isAdmin: Boolean,
    loans: List<LoanApplication>,
    idempotencyRecords: List<IdempotencyRecord>,
    lastWebhookKey: String,
    busy: Boolean,
    onDisburseLoan: (LoanApplication) -> Unit,
    onTriggerWebhook: (LoanApplication, String) -> Unit,
    onRotateWebhookKey: () -> Unit,
    onMarkDefaulted: (LoanApplication) -> Unit
) {
    val activeLoan = loans.firstOrNull { it.statusEnum == LoanStatus.ACTIVE }
    val approvedLoan = loans.firstOrNull { it.statusEnum == LoanStatus.APPROVED }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Payment Mandate / Webhook Idempotency Tester
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (isAdmin) "Admin Operations & Webhook Replay Lab" else "Payment Webhook Idempotency Lab",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Simulate payment gateway / UPI AutoPay webhooks. Send once to settle an EMI and credit the double-entry ledger, then tap again with the exact same Idempotency-Key to prove duplicate webhook delivery is safely rejected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Active Idempotency-Key: $lastWebhookKey",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("webhook_idempotency_key_label")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { activeLoan?.let { onTriggerWebhook(it, lastWebhookKey) } },
                            enabled = !busy && activeLoan != null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("send_webhook_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Deliver / Replay Webhook")
                        }
                        OutlinedButton(
                            onClick = onRotateWebhookKey,
                            enabled = !busy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("rotate_webhook_key_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "New webhook key", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (activeLoan == null) {
                        Text(
                            text = "Disburse an APPROVED loan to enable live repayment webhook testing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Target Active Loan: ${activeLoan.id} (${activeLoan.paidInstallmentsCount}/${activeLoan.tenureMonths} EMIs paid)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Treasury Disbursement & Risk Controls
        if (approvedLoan != null || activeLoan != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Treasury & Risk Queue", style = MaterialTheme.typography.titleMedium)
                        if (approvedLoan != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${approvedLoan.id} · ${approvedLoan.productEnum.shortLabel}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        FinancialMathEngine.formatMoney(approvedLoan.approvedPrincipalMinor, approvedLoan.currencyRegion),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Button(
                                    onClick = { onDisburseLoan(approvedLoan) },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("ops_disburse_button")
                                ) {
                                    Text("Disburse")
                                }
                            }
                        }
                        if (activeLoan != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${activeLoan.id} · Risk Override", style = MaterialTheme.typography.titleSmall)
                                    Text("Transition ACTIVE → DEFAULTED (NPA)", style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(
                                    onClick = { onMarkDefaulted(activeLoan) },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("ops_mark_default_button")
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Default")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Processed Idempotency Key Registry
        item {
            Text(
                text = "Idempotency Key Audit Registry (${idempotencyRecords.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (idempotencyRecords.isEmpty()) {
            item {
                Text(
                    text = "Processed idempotency keys for loan applications, disbursements, repayments, and webhooks appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(idempotencyRecords.take(15), key = { it.id }) { rec ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column {
                                Text(rec.idempotencyKey, style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${rec.operationType} · ${rec.loanId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        LoanStatusBadge(status = LoanStatus.APPROVED)
                    }
                }
            }
        }
    }
}
