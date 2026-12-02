package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.BorrowerProfile
import com.example.domain.CurrencyRegion
import com.example.domain.FinancialMathEngine
import com.example.domain.KycStatus
import com.example.domain.LoanApplication
import com.example.domain.LoanStatus
import com.example.domain.LoanStatusTrackingSnapshot
import com.example.ui.UiState
import com.example.ui.components.KycStatusPill
import com.example.ui.components.LoanLifecycleStepper
import com.example.ui.components.LoanStatusBadge
import com.example.ui.components.MetricCell
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium

@Composable
fun DashboardScreen(
    userName: String,
    profileState: UiState<BorrowerProfile?>,
    loansState: UiState<List<LoanApplication>>,
    statusLookupResult: LoanStatusTrackingSnapshot?,
    busy: Boolean,
    onNavigateToCalculator: () -> Unit,
    onNavigateToKyc: () -> Unit,
    onNavigateToLoans: () -> Unit,
    onSelectLoan: (String) -> Unit,
    onLookupLoanStatus: (String) -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val loans = (loansState as? UiState.Success)?.data.orEmpty()
    val preferredCurrency = profile?.currencyRegion ?: CurrencyRegion.INR
    val activeLoans = loans.filter { it.statusEnum == LoanStatus.ACTIVE || it.statusEnum == LoanStatus.DISBURSED }
    val totalOutstandingMinor = activeLoans
        .filter { it.currencyRegion == preferredCurrency }
        .sumOf { it.remainingPrincipalMinor }
    val nextEmiMinor = activeLoans
        .filter { it.currencyRegion == preferredCurrency }
        .sumOf { it.emiMinor }

    var lookupQuery by rememberSaveable { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Welcome back,",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = profile?.fullName?.ifBlank { userName } ?: userName.ifBlank { "CrestLend Borrower" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    KycStatusPill(status = profile?.kycStatusEnum ?: KycStatus.NOT_STARTED)
                }
            }

            // Executive Portfolio Hero Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ACTIVE PRINCIPAL (${preferredCurrency.code})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${activeLoans.size} Active · ${loans.size} Total",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = FinancialMathEngine.formatMoney(totalOutstandingMinor, preferredCurrency),
                            style = MonoAmountLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("dashboard_outstanding_balance")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Monthly EMI Commitment",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = FinancialMathEngine.formatMoney(nextEmiMinor, preferredCurrency),
                                    style = MonoAmountMedium,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Verified Income",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = FinancialMathEngine.formatMoney(
                                        profile?.monthlyIncomeMinor ?: 0L,
                                        preferredCurrency,
                                        showDecimals = false
                                    ),
                                    style = MonoAmountMedium,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Quick Action Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNavigateToCalculator,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_apply_cta"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Loan Calculator")
                    }
                    FilledTonalButton(
                        onClick = onNavigateToKyc,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_kyc_cta"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (profile?.kycStatusEnum == KycStatus.VERIFIED) "KYC Profile" else "Complete KYC")
                    }
                }
            }

            // Status Tracking Service Lookup Endpoint Card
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
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ManageSearch,
                                contentDescription = "Status tracker",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Application Status Tracker",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Query live loan lifecycle state (DRAFT → KYC_PENDING → UNDERWRITING → APPROVED → ACTIVE → CLOSED) by Application ID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = lookupQuery,
                                onValueChange = { lookupQuery = it },
                                label = { Text("Loan ID (e.g. LN_...)") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("status_lookup_input")
                            )
                            Button(
                                onClick = {
                                    val target = lookupQuery.ifBlank { loans.firstOrNull()?.id.orEmpty() }
                                    if (target.isNotBlank()) {
                                        lookupQuery = target
                                        onLookupLoanStatus(target)
                                    }
                                },
                                enabled = !busy && (lookupQuery.isNotBlank() || loans.isNotEmpty()),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("status_lookup_button")
                            ) {
                                Text("Check")
                            }
                        }

                        if (statusLookupResult != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = statusLookupResult.loanId,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        LoanStatusBadge(status = statusLookupResult.currentStatus)
                                    }
                                    LoanLifecycleStepper(currentStatus = statusLookupResult.currentStatus)
                                    Text(
                                        text = statusLookupResult.nextActionSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Applications Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Loan Applications",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (loans.isNotEmpty()) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigateToLoans() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            when (loansState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Text(
                                text = loansState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (loans.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = "No loan applications",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = "No loan applications yet",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Simulate your exact EMI, APR, and amortization schedule in the Loan Calculator to submit your first application.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = onNavigateToCalculator,
                                        modifier = Modifier.testTag("empty_start_calculator_button")
                                    ) {
                                        Text("Open Loan Calculator")
                                    }
                                }
                            }
                        }
                    } else {
                        items(loans.take(5), key = { it.id }) { loan ->
                            DashboardLoanCard(
                                loan = loan,
                                onClick = { onSelectLoan(loan.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardLoanCard(
    loan: LoanApplication,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("loan_card_${loan.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = loan.productEnum.label,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${loan.id} · ${loan.tenureMonths} mos · APR ${FinancialMathEngine.formatBps(loan.aprBps)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LoanStatusBadge(status = loan.statusEnum)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricCell(
                    label = "Principal",
                    value = FinancialMathEngine.formatMoney(loan.principalMinor, loan.currencyRegion, showDecimals = false)
                )
                MetricCell(
                    label = "Monthly EMI",
                    value = FinancialMathEngine.formatMoney(loan.emiMinor, loan.currencyRegion)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Inspect loan ${loan.id}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
