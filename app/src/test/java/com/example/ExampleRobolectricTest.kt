package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.BiometricAvailability
import com.example.data.BiometricSecurityState
import com.example.data.BiometricSessionGuard
import com.example.domain.CurrencyRegion
import com.example.domain.FinancialMathEngine
import com.example.domain.KycOnboardingSubmission
import com.example.domain.ThemePreset
import com.example.ui.CalculatorState
import com.example.ui.components.BiometricProtectedSection
import com.example.ui.components.KycOnboardingWizard
import com.example.ui.screens.CalculatorApplyScreen
import com.example.ui.theme.CrestLendTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name resource matches CrestLend`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CrestLend", context.getString(R.string.app_name))
    }

    @Test
    fun `real-time loan calculator updates EMI and currency immediately`() {
        composeTestRule.setContent {
            CrestLendTheme {
                var state by remember { mutableStateOf(CalculatorState()) }
                CalculatorApplyScreen(
                    calculator = state,
                    busy = false,
                    onSelectProduct = { prod ->
                        val p = prod.defaultPrincipalMinor(state.currency)
                        state = state.copy(
                            product = prod,
                            principalMinor = p,
                            annualRateBps = prod.defaultRateBps,
                            tenureMonths = prod.defaultTenureMonths,
                            quote = FinancialMathEngine.calculateLoanQuote(
                                p, prod.defaultTenureMonths, prod.defaultRateBps, prod.processingFeeBps
                            )
                        )
                    },
                    onSelectCurrency = { reg ->
                        val p = state.product.defaultPrincipalMinor(reg)
                        state = state.copy(
                            currency = reg,
                            principalMinor = p,
                            quote = FinancialMathEngine.calculateLoanQuote(
                                p, state.tenureMonths, state.annualRateBps, state.product.processingFeeBps
                            )
                        )
                    },
                    onPrincipalChanged = { p ->
                        state = state.copy(
                            principalMinor = p,
                            quote = FinancialMathEngine.calculateLoanQuote(
                                p, state.tenureMonths, state.annualRateBps, state.product.processingFeeBps
                            )
                        )
                    },
                    onRateBpsChanged = { r ->
                        state = state.copy(
                            annualRateBps = r,
                            quote = FinancialMathEngine.calculateLoanQuote(
                                state.principalMinor, state.tenureMonths, r, state.product.processingFeeBps
                            )
                        )
                    },
                    onTenureChanged = { t ->
                        state = state.copy(
                            tenureMonths = t,
                            quote = FinancialMathEngine.calculateLoanQuote(
                                state.principalMinor, t, state.annualRateBps, state.product.processingFeeBps
                            )
                        )
                    },
                    onSubmitApplication = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("calculator_emi_output").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("calculator_emi_output").assertTextContains("₹", substring = true)

        // Switch to USD currency and verify instant recalculation
        composeTestRule.onNodeWithTag("currency_chip_usd").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("calculator_emi_output").performScrollTo().assertTextContains("$", substring = true)
    }

    @Test
    fun `biometric gate shields sensitive repayment screen until verified and relocks on tap`() {
        composeTestRule.setContent {
            CrestLendTheme {
                var securityState by remember { mutableStateOf(BiometricSecurityState()) }
                BiometricProtectedSection(
                    sectionTitle = "Protected Repayments & Ledger",
                    sectionSubtitle = "Verify identity to view repayments.",
                    securityState = securityState,
                    availability = BiometricAvailability.AVAILABLE,
                    onRequestBiometricUnlock = {
                        securityState = BiometricSessionGuard.markUnlocked(securityState)
                    },
                    onLockNow = {
                        securityState = BiometricSessionGuard.lock(securityState, "Locked")
                    },
                    onOpenEnrollmentSettings = {},
                    onRecheckHardware = {},
                    onOpenSecuritySettingsTab = {}
                ) {
                    Text(
                        text = "Sensitive Repayment Schedule",
                        modifier = Modifier.testTag("protected_repayment_content")
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biometric_gate_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed().performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("protected_repayment_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_quick_lock_button").assertIsDisplayed().performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biometric_gate_card").assertIsDisplayed()
    }

    @Test
    fun `multi-step KYC onboarding wizard validates each step and emits complete submission`() {
        var submitted: KycOnboardingSubmission? = null

        composeTestRule.setContent {
            CrestLendTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    KycOnboardingWizard(
                        userName = "Priya Nair",
                        userEmail = "priya@example.com",
                        profile = null,
                        persistedDocs = emptyList(),
                        selectedTheme = ThemePreset.EMERALD_SLATE,
                        busy = false,
                        onSubmitOnboarding = { submitted = it }
                    )
                }
            }
        }

        // Step 1: Attempting Next without OTP blocks progression and shows OTP error
        composeTestRule.onNodeWithTag("kyc_next_step_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kyc_otp_error").performScrollTo().assertIsDisplayed()

        // Complete OTP verification and advance to Step 2 (Address)
        composeTestRule.onNodeWithTag("kyc_verify_otp_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("kyc_next_step_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Step 2: Fill residential address and advance to Step 3 (Income & Proofs)
        composeTestRule.onNodeWithTag("kyc_address_line1_input").performScrollTo().performTextReplacement("42 MG Road, Indiranagar")
        composeTestRule.onNodeWithTag("kyc_city_input").performScrollTo().performTextReplacement("Bengaluru")
        composeTestRule.onNodeWithTag("kyc_state_input").performScrollTo().performTextReplacement("Karnataka")
        composeTestRule.onNodeWithTag("kyc_postal_input").performScrollTo().performTextReplacement("560038")
        composeTestRule.onNodeWithTag("kyc_next_step_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Step 3: Fill employer, attach income proof document, and advance to Step 4 (Review)
        composeTestRule.onNodeWithTag("kyc_employer_input").performScrollTo().performTextReplacement("CrestTech Systems")
        composeTestRule.onNodeWithTag("kyc_attach_ref_doc_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kyc_next_step_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Step 4: Review summary & persist to Firestore
        composeTestRule.onNodeWithTag("kyc_review_summary_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_kyc_profile_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNotNull(submitted)
        assertEquals("Priya Nair", submitted?.fullName)
        assertEquals("AB*****34F", submitted?.kycIdMasked)
        assertEquals("560038", submitted?.postalCode)
        assertEquals(1, submitted?.incomeProofDocuments?.size)
    }
}
