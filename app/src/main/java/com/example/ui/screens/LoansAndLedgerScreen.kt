package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.domain.CurrencyRegion
import com.example.domain.DoubleEntryLedgerEngine
import com.example.domain.FinancialMathEngine
import com.example.domain.LedgerEntry
import com.example.domain.LoanApplication
import com.example.domain.LoanStatus
import com.example.domain.LoanStatusTrackingService
import com.example.ui.UiState
import com.example.ui.components.AmortizationRowItem
import com.example.ui.components.LoanLifecycleStepper
import com.example.ui.components.LoanStatusBadge
import com.example.ui.components.MetricCell
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall

@Composable
fun LoansAndLedgerScreen(
    loansState: UiState<List<LoanApplication>>,
    ledgerState: UiState<List<LedgerEntry>>,
    selectedLoanId: String?,
    busy: Boolean,
    onSelectLoan: (String?) -> Unit,
    onRunUnderwriting: (LoanApplication) -> Unit,
    onDisburseLoan: (LoanApplication) -> Unit,
    onPayNextEmi: (LoanApplication) -> Unit,
    onCoolingOffExit: (LoanApplication) -> Unit
) {
    var activeSegment by rememberSaveable { mutableIntStateOf(0) } // 0 = Loans, 1 = Ledger
    val loans = (loansState as? UiState.Success)?.data.orEmpty()
    val selectedLoan = selectedLoanId?.let { id -> loans.firstOrNull { it.id == id } }

    if (selectedLoan != null) {
        BackHandler { onSelectLoan(null) }
        LoanDetailView(
            loan = selectedLoan,
            busy = busy,
            onBack = { onSelectLoan(null) },
            onRunUnderwriting = { onRunUnderwriting(selectedLoan) },
            onDisburseLoan = { onDisburseLoan(selectedLoan) },
            onPayNextEmi = { onPayNextEmi(selectedLoan) },
            onCoolingOffExit = { onCoolingOffExit(selectedLoan) }
        )
        return
    }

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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = activeSegment == 0,
                    onClick = { activeSegment = 0 },
                    label = { Text("Loans (${loans.size})") },
                    modifier = Modifier.testTag("segment_loans_tab")
                )
                val ledgerCount = (ledgerState as? UiState.Success)?.data?.size ?: 0
                FilterChip(
                    selected = activeSegment == 1,
                    onClick = { activeSegment = 1 },
                    label = { Text("Double-Entry Ledger ($ledgerCount)") },
                    modifier = Modifier.testTag("segment_ledger_tab")
                )
            }

            if (activeSegment == 0) {
                LoansListContent(
                    loansState = loansState,
                    onSelectLoan = { onSelectLoan(it) }
                )
            } else {
                LedgerListContent(ledgerState = ledgerState)
            }
        }
    }
}

@Composable
private fun LoansListContent(
    loansState: UiState<List<LoanApplication>>,
    onSelectLoan: (String) -> Unit
) {
    when (loansState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.padding(20.dp)) {
            Text(loansState.message, color = MaterialTheme.colorScheme.error)
        }
        is UiState.Success -> {
            if (loansState.data.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No loan applications found. Submit a loan from the Calculator tab to inspect underwriting, disbursement, and EMI repayments.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(loansState.data, key = { it.id }) { loan ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectLoan(loan.id) }
                                .testTag("loans_list_item_${loan.id}"),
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
                                        Text(loan.productEnum.label, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${loan.id} · Grade ${loan.creditGradeEnum.code} · Score ${loan.underwritingScore}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LoanStatusBadge(status = loan.statusEnum)
                                }
                                LoanLifecycleStepper(currentStatus = loan.statusEnum)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MetricCell(
                                        label = "Remaining Principal",
                                        value = FinancialMathEngine.formatMoney(
                                            loan.remainingPrincipalMinor,
                                            loan.currencyRegion
                                        )
                                    )
                                    MetricCell(
                                        label = "EMIs Paid",
                                        value = "${loan.paidInstallmentsCount}/${loan.tenureMonths}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoanDetailView(
    loan: LoanApplication,
    busy: Boolean,
    onBack: () -> Unit,
    onRunUnderwriting: () -> Unit,
    onDisburseLoan: () -> Unit,
    onPayNextEmi: () -> Unit,
    onCoolingOffExit: () -> Unit
) {
    val tracking = LoanStatusTrackingService.getApplicationStatus(loan)
    val currency = loan.currencyRegion
    val status = loan.statusEnum

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("loan_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to loans")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(loan.productEnum.label, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${loan.id} · Key: ${loan.idempotencyKey}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LoanStatusBadge(status = status)
                }
            }

            // Lifecycle & Status Tracking Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("8-State Lifecycle Tracker", style = MaterialTheme.typography.titleMedium)
                        LoanLifecycleStepper(currentStatus = status)
                        Text(
                            text = tracking.nextActionSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Context-Aware Validated Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (status == LoanStatus.DRAFT || status == LoanStatus.KYC_PENDING) {
                                Button(
                                    onClick = onRunUnderwriting,
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("run_underwriting_button")
                                ) {
                                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Run Underwriting")
                                }
                            }
                            if (status == LoanStatus.APPROVED) {
                                Button(
                                    onClick = onDisburseLoan,
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("disburse_loan_button")
                                ) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Disburse Funds")
                                }
                            }
                            if (status == LoanStatus.ACTIVE) {
                                Button(
                                    onClick = onPayNextEmi,
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("pay_next_emi_button")
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Pay Next EMI")
                                }
                            }
                        }

                        if (status == LoanStatus.ACTIVE && loan.paidInstallmentsCount == 0) {
                            OutlinedButton(
                                onClick = onCoolingOffExit,
                                enabled = !busy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cooling_off_exit_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Exercise ${loan.coolingOffHours}h Cooling-Off Exit (Zero Penalty)")
                            }
                        }
                    }
                }
            }

            // Underwriting Scorecard & Financials
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Underwriting & Loan Terms", style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricCell(
                                label = "Principal",
                                value = FinancialMathEngine.formatMoney(loan.principalMinor, currency, false)
                            )
                            MetricCell(
                                label = "Monthly EMI",
                                value = FinancialMathEngine.formatMoney(loan.emiMinor, currency)
                            )
                            MetricCell(
                                label = "Effective APR",
                                value = FinancialMathEngine.formatBps(loan.aprBps)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricCell(
                                label = "Remaining Balance",
                                value = FinancialMathEngine.formatMoney(loan.remainingPrincipalMinor, currency)
                            )
                            MetricCell(
                                label = "Credit Score",
                                value = "${loan.underwritingScore} (${loan.creditGradeEnum.code})"
                            )
                        }
                        if (loan.reasonCodes.isNotEmpty()) {
                            Text("Reason Codes", style = MaterialTheme.typography.labelMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                loan.reasonCodes.forEach { code ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = code,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Audit Status Transition History
            if (loan.statusHistory.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("State Transition Audit Log", style = MaterialTheme.typography.titleMedium)
                            loan.statusHistory.reversed().forEach { log ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${log.fromStatus} → ${log.toStatus} (${log.actor})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = log.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            }
                        }
                    }
                }
            }

            // Installments Schedule
            item {
                Text(
                    text = "Repayment Schedule (${loan.paidInstallmentsCount}/${loan.installments.size} Paid)",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(loan.installments, key = { it.installmentNumber }) { inst ->
                AmortizationRowItem(installment = inst, currency = currency)
            }
        }
    }
}

@Composable
private fun LedgerListContent(
    ledgerState: UiState<List<LedgerEntry>>
) {
    when (ledgerState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.padding(20.dp)) {
            Text(ledgerState.message, color = MaterialTheme.colorScheme.error)
        }
        is UiState.Success -> {
            val entries = ledgerState.data
            val audit = DoubleEntryLedgerEngine.auditBalance(entries)
            val displayCurrency = entries.firstOrNull()?.currencyRegion ?: CurrencyRegion.INR

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Balance,
                                    contentDescription = "Ledger balance status",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Column {
                                    Text(
                                        text = if (audit.isBalanced) "DOUBLE-ENTRY BALANCED" else "IMBALANCE DETECTED",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${audit.totalEntries} immutable journal entries",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Dr = Cr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = FinancialMathEngine.formatMoney(audit.totalDebitsMinor, displayCurrency),
                                    style = MonoAmountMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                if (entries.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Text(
                                text = "No ledger postings yet. Disburse an approved loan or settle an EMI to record balanced double-entry postings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    MaterialTheme.shapes.medium
                                ),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.entryTypeEnum.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = FinancialMathEngine.formatMoney(entry.amountMinor, entry.currencyRegion),
                                        style = MonoAmountSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "DR  ${entry.debitAccount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "CR  ${entry.creditAccount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${entry.note} · Key: ${entry.idempotencyKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
