package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyRegion
import com.example.domain.FinancialMathEngine
import com.example.domain.KycStatus
import com.example.domain.LoanInstallment
import com.example.domain.LoanQuote
import com.example.domain.LoanStateMachine
import com.example.domain.LoanStatus
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall

@Composable
fun LoanStatusBadge(status: LoanStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        LoanStatus.APPROVED, LoanStatus.ACTIVE, LoanStatus.DISBURSED ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        LoanStatus.CLOSED ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        LoanStatus.DEFAULTED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        LoanStatus.UNDERWRITING, LoanStatus.KYC_PENDING, LoanStatus.DRAFT ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = status.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun KycStatusPill(status: KycStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        KycStatus.VERIFIED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Filled.Verified
        )
        KycStatus.SUBMITTED -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Filled.Info
        )
        KycStatus.NOT_STARTED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.ErrorOutline
        )
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "KYC status ${status.label}",
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "KYC: ${status.label}",
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanLifecycleStepper(
    currentStatus: LoanStatus,
    modifier: Modifier = Modifier
) {
    val steps = LoanStateMachine.orderedLifecycleSteps
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        steps.forEach { step ->
            val reached = currentStatus != LoanStatus.DEFAULTED && currentStatus.stepIndex >= step.stepIndex
            val isCurrent = currentStatus == step
            val bg = when {
                isCurrent -> MaterialTheme.colorScheme.primary
                reached -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val fg = when {
                isCurrent -> MaterialTheme.colorScheme.onPrimary
                reached -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (reached && !isCurrent) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = step.code,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg
                    )
                }
            }
        }
        if (currentStatus == LoanStatus.DEFAULTED) {
            Surface(
                color = MaterialTheme.colorScheme.error,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = LoanStatus.DEFAULTED.code,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoAmountMedium,
            color = accentColor
        )
    }
}

@Composable
fun KeyFactStatementCard(
    quote: LoanQuote,
    currency: CurrencyRegion,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GppGood,
                    contentDescription = "Regulatory disclosure",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = currency.disclosureTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Direct lender disbursement · ${currency.coolingOffHours}h zero-penalty cooling-off window",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            DisclosureRow("Sanctioned Principal", FinancialMathEngine.formatMoney(quote.principalMinor, currency))
            DisclosureRow("Upfront Processing Fee (${FinancialMathEngine.formatBps(quote.processingFeeBps)})", FinancialMathEngine.formatMoney(quote.processingFeeMinor, currency))
            DisclosureRow("Net Disbursed Amount", FinancialMathEngine.formatMoney(quote.netDisbursedMinor, currency))
            DisclosureRow("Nominal Interest Rate", "${FinancialMathEngine.formatBps(quote.annualRateBps)} p.a.")
            DisclosureRow("Effective All-In APR", "${FinancialMathEngine.formatBps(quote.effectiveAprBps)} p.a.", highlight = true)
            DisclosureRow("Total Interest Charge", FinancialMathEngine.formatMoney(quote.totalInterestMinor, currency))
            DisclosureRow("Total Amount Payable", FinancialMathEngine.formatMoney(quote.totalPayableIncludingFeesMinor, currency), highlight = true)
        }
    }
}

@Composable
private fun DisclosureRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal
        )
        Text(
            text = value,
            style = MonoAmountSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun AmortizationRowItem(
    installment: LoanInstallment,
    currency: CurrencyRegion,
    modifier: Modifier = Modifier
) {
    val isPaid = installment.status == "PAID"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isPaid) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (isPaid) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${installment.installmentNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPaid) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
            Column {
                Text(
                    text = "${installment.dueDateLabel} · ${installment.status}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Prin ${FinancialMathEngine.formatMoney(installment.principalComponentMinor, currency)} · Int ${FinancialMathEngine.formatMoney(installment.interestComponentMinor, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = FinancialMathEngine.formatMoney(installment.emiMinor, currency),
                style = MonoAmountSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Bal ${FinancialMathEngine.formatMoney(installment.closingPrincipalMinor, currency, showDecimals = false)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
