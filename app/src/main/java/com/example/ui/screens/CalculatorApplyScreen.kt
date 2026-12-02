package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyRegion
import com.example.domain.FinancialMathEngine
import com.example.domain.LoanProductType
import com.example.ui.CalculatorState
import com.example.ui.components.AmortizationRowItem
import com.example.ui.components.KeyFactStatementCard
import com.example.ui.components.MetricCell
import com.example.ui.theme.MonoAmountLarge

@Composable
fun CalculatorApplyScreen(
    calculator: CalculatorState,
    busy: Boolean,
    onSelectProduct: (LoanProductType) -> Unit,
    onSelectCurrency: (CurrencyRegion) -> Unit,
    onPrincipalChanged: (Long) -> Unit,
    onRateBpsChanged: (Int) -> Unit,
    onTenureChanged: (Int) -> Unit,
    onSubmitApplication: () -> Unit
) {
    val currency = calculator.currency
    val product = calculator.product
    val quote = calculator.quote

    val minPrincipal = product.minPrincipalMinor(currency)
    val maxPrincipal = product.maxPrincipalMinor(currency)

    var principalText by rememberSaveable(product.code, currency.code) {
        mutableStateOf((calculator.principalMinor / 100L).toString())
    }
    var rateText by rememberSaveable(product.code) {
        mutableStateOf("%.2f".format(calculator.annualRateBps / 100.0))
    }
    var tenureText by rememberSaveable(product.code) {
        mutableStateOf(calculator.tenureMonths.toString())
    }
    var showSchedule by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(calculator.principalMinor) {
        val majorStr = (calculator.principalMinor / 100L).toString()
        if (FinancialMathEngine.parseMajorInputToMinor(principalText) != calculator.principalMinor) {
            principalText = majorStr
        }
    }
    LaunchedEffect(calculator.annualRateBps) {
        if (FinancialMathEngine.parsePercentInputToBps(rateText) != calculator.annualRateBps) {
            rateText = "%.2f".format(calculator.annualRateBps / 100.0)
        }
    }
    LaunchedEffect(calculator.tenureMonths) {
        if (tenureText.toIntOrNull() != calculator.tenureMonths) {
            tenureText = calculator.tenureMonths.toString()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Real-Time Loan Calculator",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Exact integer minor-unit EMI, effective APR, regulatory KFS disclosure, and full amortization schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Currency & Regulatory Framework Switcher
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Currency & Disclosure Regime", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyRegion.entries.forEach { reg ->
                            FilterChip(
                                selected = reg == currency,
                                onClick = { onSelectCurrency(reg) },
                                label = { Text("${reg.symbol} ${reg.code}") },
                                modifier = Modifier.testTag("currency_chip_${reg.code.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Loan Product Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Loan Product", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LoanProductType.entries.forEach { prod ->
                            FilterChip(
                                selected = prod == product,
                                onClick = { onSelectProduct(prod) },
                                label = { Text(prod.shortLabel) },
                                modifier = Modifier.testTag("product_chip_${prod.code.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = product.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live EMI & Total Repayment Summary Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "ESTIMATED MONTHLY EMI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = FinancialMathEngine.formatMoney(quote.emiMinor, currency),
                                    style = MonoAmountLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("calculator_emi_output")
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "EFFECTIVE APR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = FinancialMathEngine.formatBps(quote.effectiveAprBps),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("calculator_apr_output")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricCell(
                                label = "Total Interest",
                                value = FinancialMathEngine.formatMoney(quote.totalInterestMinor, currency),
                                accentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            MetricCell(
                                label = "Total Repayment",
                                value = FinancialMathEngine.formatMoney(quote.totalRepaymentMinor, currency),
                                accentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("calculator_total_repayment_output")
                            )
                        }
                    }
                }
            }

            // Interactive Principal, Interest Rate & Tenure Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Principal
                        OutlinedTextField(
                            value = principalText,
                            onValueChange = { raw ->
                                principalText = raw
                                FinancialMathEngine.parseMajorInputToMinor(raw)?.let { parsed ->
                                    if (parsed >= minPrincipal) onPrincipalChanged(parsed)
                                }
                            },
                            label = { Text("Loan Principal (${currency.symbol} ${currency.code})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calculator_principal_input")
                        )
                        Slider(
                            value = calculator.principalMinor.toFloat(),
                            onValueChange = { value ->
                                val step = product.principalStepMinor(currency).coerceAtLeast(100L)
                                val snapped = ((value.toLong() + step / 2) / step) * step
                                onPrincipalChanged(snapped)
                            },
                            valueRange = minPrincipal.toFloat()..maxPrincipal.toFloat(),
                            modifier = Modifier.testTag("calculator_principal_slider")
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                FinancialMathEngine.formatMoney(minPrincipal, currency, showDecimals = false),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                FinancialMathEngine.formatMoney(maxPrincipal, currency, showDecimals = false),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Interest Rate & Tenure side by side
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = rateText,
                                onValueChange = { raw ->
                                    rateText = raw
                                    FinancialMathEngine.parsePercentInputToBps(raw)?.let { bps ->
                                        if (bps in product.minRateBps..product.maxRateBps) {
                                            onRateBpsChanged(bps)
                                        }
                                    }
                                },
                                label = { Text("Rate (% p.a.)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calculator_rate_input")
                            )
                            OutlinedTextField(
                                value = tenureText,
                                onValueChange = { raw ->
                                    tenureText = raw
                                    raw.toIntOrNull()?.let { mos ->
                                        if (mos in product.minTenureMonths..product.maxTenureMonths) {
                                            onTenureChanged(mos)
                                        }
                                    }
                                },
                                label = { Text("Tenure (Months)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calculator_tenure_input")
                            )
                        }

                        // Interest Rate Slider
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Nominal Interest Rate", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    FinancialMathEngine.formatBps(calculator.annualRateBps),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = calculator.annualRateBps.toFloat(),
                                onValueChange = { raw ->
                                    val snapped = ((raw.toInt() + 12) / 25) * 25
                                    onRateBpsChanged(snapped)
                                },
                                valueRange = product.minRateBps.toFloat()..product.maxRateBps.toFloat(),
                                modifier = Modifier.testTag("calculator_rate_slider")
                            )
                        }

                        // Tenure Slider
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Repayment Tenure", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${calculator.tenureMonths} months",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = calculator.tenureMonths.toFloat(),
                                onValueChange = { raw -> onTenureChanged(raw.toInt()) },
                                valueRange = product.minTenureMonths.toFloat()..product.maxTenureMonths.toFloat(),
                                modifier = Modifier.testTag("calculator_tenure_slider")
                            )
                        }
                    }
                }
            }

            // Key Fact Statement / Regulatory Disclosure
            item {
                KeyFactStatementCard(quote = quote, currency = currency)
            }

            // Submit Application CTA
            item {
                Button(
                    onClick = onSubmitApplication,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_loan_application_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Submit Idempotent Loan Application")
                    }
                }
            }

            // Amortization Schedule Toggle Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { showSchedule = !showSchedule }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Amortization Schedule (${quote.schedule.size} EMIs)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Reconciled to exact ${currency.code} minor units (0 rounding drift)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (showSchedule) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle amortization schedule"
                    )
                }
            }

            if (showSchedule) {
                items(quote.schedule, key = { it.installmentNumber }) { inst ->
                    AnimatedVisibility(visible = true) {
                        AmortizationRowItem(installment = inst, currency = currency)
                    }
                }
            }
        }
    }
}
