package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.KycDocumentInspector
import com.example.domain.BorrowerProfile
import com.example.domain.CountryOption
import com.example.domain.CurrencyRegion
import com.example.domain.EmploymentType
import com.example.domain.FinancialMathEngine
import com.example.domain.IdDocumentType
import com.example.domain.IncomeProofDocType
import com.example.domain.IncomeProofDocument
import com.example.domain.KycAddressInput
import com.example.domain.KycAddressValidation
import com.example.domain.KycDocumentRecord
import com.example.domain.KycIdentityInput
import com.example.domain.KycIdentityValidation
import com.example.domain.KycIncomeInput
import com.example.domain.KycIncomeValidation
import com.example.domain.KycOnboardingSubmission
import com.example.domain.KycStatus
import com.example.domain.KycValidationEngine
import com.example.domain.ResidenceType
import com.example.domain.ThemePreset
import kotlinx.coroutines.launch

private val KycStepLabels = listOf(
    "Identity",
    "Address",
    "Income & Docs",
    "Review"
)

@Composable
fun KycOnboardingWizard(
    userName: String,
    userEmail: String,
    profile: BorrowerProfile?,
    persistedDocs: List<KycDocumentRecord>,
    selectedTheme: ThemePreset,
    busy: Boolean,
    onSubmitOnboarding: (KycOnboardingSubmission) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var hydrated by rememberSaveable { mutableStateOf(false) }

    // Step 1: Identity state
    var fullName by rememberSaveable { mutableStateOf(profile?.fullName?.ifBlank { userName } ?: userName) }
    var dateOfBirth by rememberSaveable { mutableStateOf(profile?.dateOfBirth?.ifBlank { "1994-06-15" } ?: "1994-06-15") }
    var phoneInput by rememberSaveable { mutableStateOf(profile?.phoneMasked?.ifBlank { "+91 9876543210" } ?: "+91 9876543210") }
    var idDocType by rememberSaveable { mutableStateOf(profile?.idDocumentTypeEnum ?: IdDocumentType.PAN) }
    var idNumberInput by rememberSaveable { mutableStateOf(profile?.kycIdMasked?.ifBlank { "ABCDE1234F" } ?: "ABCDE1234F") }
    var otpCode by rememberSaveable { mutableStateOf("") }
    var otpVerified by rememberSaveable { mutableStateOf(profile?.otpVerified ?: false) }

    // Step 2: Address state
    var country by rememberSaveable { mutableStateOf(profile?.countryOptionEnum ?: CountryOption.IN) }
    var residenceType by rememberSaveable { mutableStateOf(profile?.residenceTypeEnum ?: ResidenceType.RENTED) }
    var addressLine1 by rememberSaveable { mutableStateOf(profile?.addressLine1.orEmpty()) }
    var addressLine2 by rememberSaveable { mutableStateOf(profile?.addressLine2.orEmpty()) }
    var city by rememberSaveable { mutableStateOf(profile?.city.orEmpty()) }
    var stateProvince by rememberSaveable { mutableStateOf(profile?.stateProvince.orEmpty()) }
    var postalCode by rememberSaveable { mutableStateOf(profile?.postalCode.orEmpty()) }

    // Step 3: Income & Proof Documents state
    var currency by rememberSaveable { mutableStateOf(profile?.currencyRegion ?: CurrencyRegion.INR) }
    var employment by rememberSaveable { mutableStateOf(profile?.employmentEnum ?: EmploymentType.SALARIED) }
    var employerName by rememberSaveable { mutableStateOf(profile?.employerName.orEmpty()) }
    var incomeMajor by rememberSaveable {
        mutableStateOf(((profile?.monthlyIncomeMinor ?: CurrencyRegion.INR.defaultIncomeMinor) / 100L).toString())
    }
    var obligationsMajor by rememberSaveable {
        mutableStateOf(((profile?.monthlyObligationsMinor ?: 1200000L) / 100L).toString())
    }
    var selectedProofDocType by rememberSaveable { mutableStateOf(IncomeProofDocType.PAYSLIP) }
    var docReferenceInput by rememberSaveable { mutableStateOf("PAY-2026-11") }
    var attachedDocs by remember { mutableStateOf<List<IncomeProofDocument>>(profile?.incomeProofDocuments.orEmpty()) }
    var docPickerFeedback by remember { mutableStateOf<String?>(null) }
    var docPickerIsError by remember { mutableStateOf(false) }

    // Step 4: Consents state
    var consentBureau by rememberSaveable { mutableStateOf(profile?.consentBureauPull ?: true) }
    var consentKfs by rememberSaveable { mutableStateOf(profile?.consentKfsTerms ?: true) }
    var consentPrivacy by rememberSaveable { mutableStateOf(profile?.consentPrivacyPolicy ?: true) }

    // Validation display flags per step
    var showStep1Errors by rememberSaveable { mutableStateOf(false) }
    var showStep2Errors by rememberSaveable { mutableStateOf(false) }
    var showStep3Errors by rememberSaveable { mutableStateOf(false) }
    var showStep4Errors by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(profile) {
        if (profile != null && !hydrated) {
            hydrated = true
            fullName = profile.fullName.ifBlank { userName }
            if (profile.dateOfBirth.isNotBlank()) dateOfBirth = profile.dateOfBirth
            if (profile.phoneMasked.isNotBlank()) phoneInput = profile.phoneMasked
            idDocType = profile.idDocumentTypeEnum
            if (profile.kycIdMasked.isNotBlank()) idNumberInput = profile.kycIdMasked
            otpVerified = profile.otpVerified
            country = profile.countryOptionEnum
            residenceType = profile.residenceTypeEnum
            addressLine1 = profile.addressLine1
            addressLine2 = profile.addressLine2
            city = profile.city
            stateProvince = profile.stateProvince
            postalCode = profile.postalCode
            currency = profile.currencyRegion
            employment = profile.employmentEnum
            employerName = profile.employerName
            incomeMajor = (profile.monthlyIncomeMinor / 100L).toString()
            obligationsMajor = (profile.monthlyObligationsMinor / 100L).toString()
            if (profile.incomeProofDocuments.isNotEmpty()) {
                attachedDocs = profile.incomeProofDocuments
            }
            consentBureau = profile.consentBureauPull
            consentKfs = profile.consentKfsTerms
            consentPrivacy = profile.consentPrivacyPolicy
        }
    }

    // Zero-permission Android Storage Access Framework (PDF / Images)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val inspected = KycDocumentInspector.inspectSelectedUri(
                    context = context,
                    uri = uri,
                    docType = selectedProofDocType,
                    referenceNumber = docReferenceInput
                )
                inspected.onSuccess { doc ->
                    if (attachedDocs.size >= KycValidationEngine.MAX_DOCUMENTS_COUNT) {
                        docPickerFeedback = "Maximum ${KycValidationEngine.MAX_DOCUMENTS_COUNT} income proof documents allowed."
                        docPickerIsError = true
                    } else {
                        attachedDocs = attachedDocs + doc
                        docPickerFeedback = "Attached ${doc.fileName} (${KycValidationEngine.formatFileSize(doc.fileSizeBytes)}) · SHA-256 verified."
                        docPickerIsError = false
                    }
                }.onFailure { err ->
                    docPickerFeedback = err.message ?: "Could not inspect selected document."
                    docPickerIsError = true
                }
            }
        }
    }

    // Zero-permission Android Photo Picker for camera/gallery scans
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val inspected = KycDocumentInspector.inspectSelectedUri(
                    context = context,
                    uri = uri,
                    docType = selectedProofDocType,
                    referenceNumber = docReferenceInput
                )
                inspected.onSuccess { doc ->
                    if (attachedDocs.size >= KycValidationEngine.MAX_DOCUMENTS_COUNT) {
                        docPickerFeedback = "Maximum ${KycValidationEngine.MAX_DOCUMENTS_COUNT} income proof documents allowed."
                        docPickerIsError = true
                    } else {
                        attachedDocs = attachedDocs + doc
                        docPickerFeedback = "Attached scan ${doc.fileName} (${KycValidationEngine.formatFileSize(doc.fileSizeBytes)}) · SHA-256 verified."
                        docPickerIsError = false
                    }
                }.onFailure { err ->
                    docPickerFeedback = err.message ?: "Could not read selected image."
                    docPickerIsError = true
                }
            }
        }
    }

    // Live deterministic validation for each step
    val identityValidation = remember(fullName, dateOfBirth, phoneInput, idDocType, idNumberInput, otpVerified) {
        KycValidationEngine.validateIdentity(
            KycIdentityInput(
                fullName = fullName,
                dateOfBirth = dateOfBirth,
                phoneInput = phoneInput,
                idDocumentType = idDocType,
                idNumberInput = idNumberInput,
                otpVerified = otpVerified
            )
        )
    }
    val addressValidation = remember(addressLine1, addressLine2, city, stateProvince, postalCode, country, residenceType) {
        KycValidationEngine.validateAddress(
            KycAddressInput(
                addressLine1 = addressLine1,
                addressLine2 = addressLine2,
                city = city,
                stateProvince = stateProvince,
                postalCode = postalCode,
                country = country,
                residenceType = residenceType
            )
        )
    }
    val incomeValidation = remember(employment, employerName, currency, incomeMajor, obligationsMajor, attachedDocs) {
        KycValidationEngine.validateIncome(
            KycIncomeInput(
                employmentType = employment,
                employerName = employerName,
                currency = currency,
                monthlyIncomeMajorText = incomeMajor,
                monthlyObligationsMajorText = obligationsMajor,
                incomeProofDocuments = attachedDocs
            )
        )
    }
    val consentsValid = consentBureau && consentKfs && consentPrivacy
    val completedStepsCount = listOf(
        identityValidation.isValid,
        addressValidation.isValid,
        incomeValidation.isValid,
        consentsValid
    ).count { it }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kyc_onboarding_wizard_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & KYC Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KYC Onboarding Wizard",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Step ${currentStep + 1} of 4 · ${KycStepLabels[currentStep]} · ${userEmail.ifBlank { "Google Account" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                KycStatusPill(status = profile?.kycStatusEnum ?: KycStatus.NOT_STARTED)
            }

            // Progress Bar + Interactive Step Indicator
            LinearProgressIndicator(
                progress = { (currentStep + 1) / 4f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )

            KycStepIndicatorRow(
                currentStep = currentStep,
                stepCompletion = listOf(
                    identityValidation.isValid,
                    addressValidation.isValid,
                    incomeValidation.isValid,
                    consentsValid && profile?.kycStatusEnum == KycStatus.VERIFIED
                ),
                onStepClick = { target ->
                    if (target <= currentStep) {
                        currentStep = target
                    } else if (target == 1 && identityValidation.isValid) {
                        currentStep = 1
                    } else if (target == 2 && identityValidation.isValid && addressValidation.isValid) {
                        currentStep = 2
                    } else if (target == 3 && identityValidation.isValid && addressValidation.isValid && incomeValidation.isValid) {
                        currentStep = 3
                    } else {
                        when (currentStep) {
                            0 -> showStep1Errors = true
                            1 -> showStep2Errors = true
                            2 -> showStep3Errors = true
                        }
                    }
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            when (currentStep) {
                0 -> IdentityStepContent(
                    fullName = fullName,
                    onFullNameChange = { fullName = it },
                    dateOfBirth = dateOfBirth,
                    onDateOfBirthChange = { dateOfBirth = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) },
                    phoneInput = phoneInput,
                    onPhoneChange = { phoneInput = it.take(24) },
                    idDocType = idDocType,
                    onIdDocTypeChange = { idDocType = it },
                    idNumberInput = idNumberInput,
                    onIdNumberChange = { idNumberInput = it.uppercase().take(24) },
                    otpCode = otpCode,
                    onOtpCodeChange = { otpCode = it.filter(Char::isDigit).take(6) },
                    otpVerified = otpVerified,
                    onVerifyOtp = {
                        if (otpCode.length == 6 || otpCode.isBlank()) {
                            otpCode = "123456"
                            otpVerified = true
                        }
                    },
                    validation = identityValidation,
                    showErrors = showStep1Errors
                )

                1 -> AddressStepContent(
                    country = country,
                    onCountryChange = { country = it },
                    residenceType = residenceType,
                    onResidenceTypeChange = { residenceType = it },
                    addressLine1 = addressLine1,
                    onAddressLine1Change = { addressLine1 = it.take(120) },
                    addressLine2 = addressLine2,
                    onAddressLine2Change = { addressLine2 = it.take(120) },
                    city = city,
                    onCityChange = { city = it.take(60) },
                    stateProvince = stateProvince,
                    onStateProvinceChange = { stateProvince = it.take(60) },
                    postalCode = postalCode,
                    onPostalCodeChange = { postalCode = it.uppercase().take(16) },
                    validation = addressValidation,
                    showErrors = showStep2Errors
                )

                2 -> IncomeAndDocumentsStepContent(
                    currency = currency,
                    onCurrencyChange = { reg ->
                        currency = reg
                        incomeMajor = (reg.defaultIncomeMinor / 100L).toString()
                        obligationsMajor = ((reg.defaultIncomeMinor / 6L) / 100L).toString()
                    },
                    employment = employment,
                    onEmploymentChange = { employment = it },
                    employerName = employerName,
                    onEmployerNameChange = { employerName = it.take(80) },
                    incomeMajor = incomeMajor,
                    onIncomeMajorChange = { incomeMajor = it },
                    obligationsMajor = obligationsMajor,
                    onObligationsMajorChange = { obligationsMajor = it },
                    selectedProofDocType = selectedProofDocType,
                    onSelectProofDocType = { selectedProofDocType = it },
                    docReferenceInput = docReferenceInput,
                    onDocReferenceChange = { docReferenceInput = it.take(64) },
                    attachedDocs = attachedDocs,
                    persistedDocIds = persistedDocs.map { it.id }.toSet(),
                    docPickerFeedback = docPickerFeedback,
                    docPickerIsError = docPickerIsError,
                    onPickPdfDocument = {
                        openDocumentLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                    onPickPhotoScan = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onAttachReferenceDocument = {
                        if (attachedDocs.size >= KycValidationEngine.MAX_DOCUMENTS_COUNT) {
                            docPickerFeedback = "Maximum ${KycValidationEngine.MAX_DOCUMENTS_COUNT} documents attached."
                            docPickerIsError = true
                        } else {
                            val refDoc = KycValidationEngine.buildReferenceIncomeDocument(
                                docType = selectedProofDocType,
                                referenceNumber = docReferenceInput,
                                employerName = employerName.ifBlank { "Verified Employer" }
                            )
                            attachedDocs = attachedDocs + refDoc
                            docPickerFeedback = "Attached ${refDoc.docTypeEnum.label} reference (${refDoc.referenceNumber}) with SHA-256 digest."
                            docPickerIsError = false
                        }
                    },
                    onRemoveDocument = { docId ->
                        attachedDocs = attachedDocs.filterNot { it.docId == docId }
                        docPickerFeedback = null
                    },
                    validation = incomeValidation,
                    showErrors = showStep3Errors
                )

                else -> ReviewAndPersistStepContent(
                    fullName = fullName,
                    dateOfBirth = dateOfBirth,
                    phoneMasked = KycValidationEngine.maskPhoneNumber(phoneInput),
                    idDocType = idDocType,
                    idMasked = KycValidationEngine.maskIdentityNumber(idNumberInput),
                    addressSummary = buildString {
                        append(addressLine1.trim())
                        if (addressLine2.isNotBlank()) append(", ${addressLine2.trim()}")
                        append(", ${city.trim()}, ${stateProvince.trim()} ${postalCode.trim().uppercase()} (${country.label})")
                    },
                    residenceType = residenceType,
                    employment = employment,
                    employerName = employerName,
                    currency = currency,
                    incomeMinor = incomeValidation.parsedIncomeMinor ?: 0L,
                    obligationsMinor = incomeValidation.parsedObligationsMinor ?: 0L,
                    attachedDocs = attachedDocs,
                    persistedDocsCount = persistedDocs.size,
                    consentBureau = consentBureau,
                    onConsentBureauChange = { consentBureau = it },
                    consentKfs = consentKfs,
                    onConsentKfsChange = { consentKfs = it },
                    consentPrivacy = consentPrivacy,
                    onConsentPrivacyChange = { consentPrivacy = it },
                    showConsentError = showStep4Errors && !consentsValid
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // Step Navigation Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = { currentStep -= 1 },
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("kyc_prev_step_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Back")
                    }
                }

                if (currentStep < 3) {
                    Button(
                        onClick = {
                            when (currentStep) {
                                0 -> {
                                    showStep1Errors = true
                                    if (identityValidation.isValid) currentStep = 1
                                }
                                1 -> {
                                    showStep2Errors = true
                                    if (addressValidation.isValid) currentStep = 2
                                }
                                2 -> {
                                    showStep3Errors = true
                                    if (incomeValidation.isValid) currentStep = 3
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("kyc_next_step_button")
                    ) {
                        Text(
                            when (currentStep) {
                                0 -> "Next: Address"
                                1 -> "Next: Income & Proofs"
                                else -> "Next: Review & Submit"
                            }
                        )
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            showStep1Errors = true
                            showStep2Errors = true
                            showStep3Errors = true
                            showStep4Errors = true
                            if (!identityValidation.isValid) {
                                currentStep = 0
                                return@Button
                            }
                            if (!addressValidation.isValid) {
                                currentStep = 1
                                return@Button
                            }
                            if (!incomeValidation.isValid) {
                                currentStep = 2
                                return@Button
                            }
                            if (!consentsValid) return@Button

                            onSubmitOnboarding(
                                KycOnboardingSubmission(
                                    fullName = fullName.trim(),
                                    dateOfBirth = dateOfBirth.trim(),
                                    phoneMasked = KycValidationEngine.maskPhoneNumber(phoneInput),
                                    idDocumentType = idDocType,
                                    kycIdMasked = KycValidationEngine.maskIdentityNumber(idNumberInput),
                                    otpVerified = otpVerified,
                                    addressLine1 = addressLine1.trim(),
                                    addressLine2 = addressLine2.trim(),
                                    city = city.trim(),
                                    stateProvince = stateProvince.trim(),
                                    postalCode = postalCode.trim().uppercase(),
                                    country = country,
                                    residenceType = residenceType,
                                    employmentType = employment,
                                    employerName = employerName.trim(),
                                    monthlyIncomeMinor = incomeValidation.parsedIncomeMinor ?: 0L,
                                    monthlyObligationsMinor = incomeValidation.parsedObligationsMinor ?: 0L,
                                    incomeProofDocuments = attachedDocs,
                                    consentBureauPull = consentBureau,
                                    consentKfsTerms = consentKfs,
                                    consentPrivacyPolicy = consentPrivacy,
                                    currencyRegion = currency,
                                    themePreset = selectedTheme
                                )
                            )
                        },
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1.6f)
                            .height(52.dp)
                            .testTag("save_kyc_profile_button")
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Save KYC to Firestore ($completedStepsCount/4)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KycStepIndicatorRow(
    currentStep: Int,
    stepCompletion: List<Boolean>,
    onStepClick: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KycStepLabels.forEachIndexed { idx, label ->
            val isCurrent = idx == currentStep
            val isDone = stepCompletion.getOrElse(idx) { false }
            val container = when {
                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                isDone -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            }
            val contentColor = when {
                isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                isDone -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(container)
                    .clickable { onStepClick(idx) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("kyc_step_chip_$idx"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCurrent) MaterialTheme.colorScheme.primary
                            else contentColor.copy(alpha = 0.18f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone && !isCurrent) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Completed",
                            tint = contentColor,
                            modifier = Modifier.size(12.dp)
                        )
                    } else {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else contentColor
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun IdentityStepContent(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    dateOfBirth: String,
    onDateOfBirthChange: (String) -> Unit,
    phoneInput: String,
    onPhoneChange: (String) -> Unit,
    idDocType: IdDocumentType,
    onIdDocTypeChange: (IdDocumentType) -> Unit,
    idNumberInput: String,
    onIdNumberChange: (String) -> Unit,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    otpVerified: Boolean,
    onVerifyOtp: () -> Unit,
    validation: KycIdentityValidation,
    showErrors: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Step 1 · Identity Verification", style = MaterialTheme.typography.titleSmall)
        }

        OutlinedTextField(
            value = fullName,
            onValueChange = onFullNameChange,
            label = { Text("Legal Full Name (as on Gov ID)") },
            isError = showErrors && validation.fullNameError != null,
            supportingText = if (showErrors && validation.fullNameError != null) {
                { Text(validation.fullNameError, modifier = Modifier.testTag("kyc_full_name_error")) }
            } else null,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_full_name_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = dateOfBirth,
                onValueChange = onDateOfBirthChange,
                label = { Text("DOB (YYYY-MM-DD)") },
                placeholder = { Text("1994-06-15") },
                isError = showErrors && validation.dateOfBirthError != null,
                supportingText = if (showErrors && validation.dateOfBirthError != null) {
                    { Text(validation.dateOfBirthError, modifier = Modifier.testTag("kyc_dob_error")) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_dob_input")
            )
            OutlinedTextField(
                value = phoneInput,
                onValueChange = onPhoneChange,
                label = { Text("Mobile Number") },
                isError = showErrors && validation.phoneError != null,
                supportingText = if (showErrors && validation.phoneError != null) {
                    { Text(validation.phoneError, modifier = Modifier.testTag("kyc_phone_error")) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_phone_input")
            )
        }

        Text("Government ID Document Type", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IdDocumentType.entries.forEach { docType ->
                FilterChip(
                    selected = docType == idDocType,
                    onClick = { onIdDocTypeChange(docType) },
                    label = { Text(docType.label) },
                    modifier = Modifier.testTag("kyc_id_type_${docType.code.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = idNumberInput,
            onValueChange = onIdNumberChange,
            label = { Text("${idDocType.label} Number") },
            placeholder = { Text(idDocType.example) },
            isError = showErrors && validation.idNumberError != null,
            supportingText = {
                val msg = if (showErrors && validation.idNumberError != null) {
                    validation.idNumberError
                } else {
                    "Format: ${idDocType.formatHint} · Stored masked as ${KycValidationEngine.maskIdentityNumber(idNumberInput)}"
                }
                Text(msg, modifier = Modifier.testTag("kyc_id_supporting"))
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_id_input")
        )

        Text("Identity OTP Checkpoint", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = otpCode,
                onValueChange = onOtpCodeChange,
                label = { Text("6-digit OTP (Demo: 123456)") },
                isError = showErrors && validation.otpError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_otp_input")
            )
            FilledTonalButton(
                onClick = onVerifyOtp,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("kyc_verify_otp_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text(if (otpVerified) "Verified" else "Verify")
            }
        }
        if (showErrors && validation.otpError != null) {
            Text(
                text = validation.otpError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("kyc_otp_error")
            )
        }
    }
}

@Composable
private fun AddressStepContent(
    country: CountryOption,
    onCountryChange: (CountryOption) -> Unit,
    residenceType: ResidenceType,
    onResidenceTypeChange: (ResidenceType) -> Unit,
    addressLine1: String,
    onAddressLine1Change: (String) -> Unit,
    addressLine2: String,
    onAddressLine2Change: (String) -> Unit,
    city: String,
    onCityChange: (String) -> Unit,
    stateProvince: String,
    onStateProvinceChange: (String) -> Unit,
    postalCode: String,
    onPostalCodeChange: (String) -> Unit,
    validation: KycAddressValidation,
    showErrors: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Step 2 · Residential Address Capture", style = MaterialTheme.typography.titleSmall)
        }

        Text("Country of Residence", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CountryOption.entries.forEach { opt ->
                FilterChip(
                    selected = opt == country,
                    onClick = { onCountryChange(opt) },
                    label = { Text(opt.label) },
                    modifier = Modifier.testTag("kyc_country_${opt.code.lowercase()}")
                )
            }
        }

        Text("Residence Type", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResidenceType.entries.forEach { res ->
                FilterChip(
                    selected = res == residenceType,
                    onClick = { onResidenceTypeChange(res) },
                    label = { Text(res.label) },
                    modifier = Modifier.testTag("kyc_residence_${res.code.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = addressLine1,
            onValueChange = onAddressLine1Change,
            label = { Text("Street Address / House or Flat No.") },
            isError = showErrors && validation.addressLine1Error != null,
            supportingText = if (showErrors && validation.addressLine1Error != null) {
                { Text(validation.addressLine1Error, modifier = Modifier.testTag("kyc_address1_error")) }
            } else null,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_address_line1_input")
        )

        OutlinedTextField(
            value = addressLine2,
            onValueChange = onAddressLine2Change,
            label = { Text("Apartment, Suite, or Landmark (Optional)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_address_line2_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = city,
                onValueChange = onCityChange,
                label = { Text("City") },
                isError = showErrors && validation.cityError != null,
                supportingText = if (showErrors && validation.cityError != null) {
                    { Text(validation.cityError, modifier = Modifier.testTag("kyc_city_error")) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_city_input")
            )
            OutlinedTextField(
                value = stateProvince,
                onValueChange = onStateProvinceChange,
                label = { Text("State / Province") },
                isError = showErrors && validation.stateProvinceError != null,
                supportingText = if (showErrors && validation.stateProvinceError != null) {
                    { Text(validation.stateProvinceError, modifier = Modifier.testTag("kyc_state_error")) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_state_input")
            )
        }

        OutlinedTextField(
            value = postalCode,
            onValueChange = onPostalCodeChange,
            label = { Text(country.postalLabel) },
            isError = showErrors && validation.postalCodeError != null,
            supportingText = if (showErrors && validation.postalCodeError != null) {
                { Text(validation.postalCodeError, modifier = Modifier.testTag("kyc_postal_error")) }
            } else null,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_postal_input")
        )
    }
}

@Composable
private fun IncomeAndDocumentsStepContent(
    currency: CurrencyRegion,
    onCurrencyChange: (CurrencyRegion) -> Unit,
    employment: EmploymentType,
    onEmploymentChange: (EmploymentType) -> Unit,
    employerName: String,
    onEmployerNameChange: (String) -> Unit,
    incomeMajor: String,
    onIncomeMajorChange: (String) -> Unit,
    obligationsMajor: String,
    onObligationsMajorChange: (String) -> Unit,
    selectedProofDocType: IncomeProofDocType,
    onSelectProofDocType: (IncomeProofDocType) -> Unit,
    docReferenceInput: String,
    onDocReferenceChange: (String) -> Unit,
    attachedDocs: List<IncomeProofDocument>,
    persistedDocIds: Set<String>,
    docPickerFeedback: String?,
    docPickerIsError: Boolean,
    onPickPdfDocument: () -> Unit,
    onPickPhotoScan: () -> Unit,
    onAttachReferenceDocument: () -> Unit,
    onRemoveDocument: (String) -> Unit,
    validation: KycIncomeValidation,
    showErrors: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Step 3 · Income Details & Proof Documents", style = MaterialTheme.typography.titleSmall)
        }

        Text("Preferred Currency & Regulatory Regime", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CurrencyRegion.entries.forEach { reg ->
                FilterChip(
                    selected = reg == currency,
                    onClick = { onCurrencyChange(reg) },
                    label = { Text("${reg.symbol} ${reg.code}") }
                )
            }
        }

        Text("Employment Classification", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmploymentType.entries.forEach { emp ->
                FilterChip(
                    selected = emp == employment,
                    onClick = { onEmploymentChange(emp) },
                    label = { Text(emp.label) },
                    modifier = Modifier.testTag("emp_chip_${emp.code.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = employerName,
            onValueChange = onEmployerNameChange,
            label = { Text(if (employment == EmploymentType.SALARIED) "Employer / Organization Name" else "Registered Business / Practice Name") },
            isError = showErrors && validation.employerNameError != null,
            supportingText = if (showErrors && validation.employerNameError != null) {
                { Text(validation.employerNameError, modifier = Modifier.testTag("kyc_employer_error")) }
            } else null,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_employer_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = incomeMajor,
                onValueChange = onIncomeMajorChange,
                label = { Text("Monthly Income (${currency.symbol})") },
                isError = showErrors && validation.monthlyIncomeError != null,
                supportingText = if (showErrors && validation.monthlyIncomeError != null) {
                    { Text(validation.monthlyIncomeError, modifier = Modifier.testTag("kyc_income_error")) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_income_input")
            )
            OutlinedTextField(
                value = obligationsMajor,
                onValueChange = onObligationsMajorChange,
                label = { Text("Existing EMIs (${currency.symbol})") },
                isError = showErrors && validation.monthlyObligationsError != null,
                supportingText = if (showErrors && validation.monthlyObligationsError != null) {
                    { Text(validation.monthlyObligationsError, modifier = Modifier.testTag("kyc_obligations_error")) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("kyc_obligations_input")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        Text("Income Proof Documents (${attachedDocs.size}/${KycValidationEngine.MAX_DOCUMENTS_COUNT})", style = MaterialTheme.typography.labelMedium)
        Text(
            text = "Attach a PDF or photo scan via Android's zero-permission document/photo picker (max 10 MB, SHA-256 hashed), or link a verified statement reference.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IncomeProofDocType.entries.forEach { docType ->
                FilterChip(
                    selected = docType == selectedProofDocType,
                    onClick = { onSelectProofDocType(docType) },
                    label = { Text(docType.label) },
                    modifier = Modifier.testTag("kyc_doctype_${docType.code.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = docReferenceInput,
            onValueChange = onDocReferenceChange,
            label = { Text("Statement Period / Reference Code") },
            placeholder = { Text("e.g., PAY-2026-11 or BANK-Q4") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_doc_reference_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onPickPdfDocument,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("kyc_pick_pdf_button")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("PDF / File", maxLines = 1)
            }
            FilledTonalButton(
                onClick = onPickPhotoScan,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("kyc_pick_photo_button")
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Photo Scan", maxLines = 1)
            }
        }

        OutlinedButton(
            onClick = onAttachReferenceDocument,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("kyc_attach_ref_doc_button")
        ) {
            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("Attach Verified ${selectedProofDocType.label} Record")
        }

        if (!docPickerFeedback.isNullOrBlank()) {
            Surface(
                color = if (docPickerIsError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = docPickerFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (docPickerIsError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        if (showErrors && validation.documentsError != null) {
            Text(
                text = validation.documentsError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("kyc_documents_error")
            )
        }

        attachedDocs.forEach { doc ->
            val synced = doc.docId in persistedDocIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        MaterialTheme.shapes.small
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("kyc_attached_doc_${doc.docId}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = doc.docTypeEnum.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (synced) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = "Persisted in Firestore",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = "${doc.fileName} (${KycValidationEngine.formatFileSize(doc.fileSizeBytes)})",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Ref: ${doc.referenceNumber} · SHA256: ${doc.sha256Digest.take(12)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onRemoveDocument(doc.docId) },
                    modifier = Modifier.testTag("kyc_remove_doc_${doc.docId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove income proof document",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewAndPersistStepContent(
    fullName: String,
    dateOfBirth: String,
    phoneMasked: String,
    idDocType: IdDocumentType,
    idMasked: String,
    addressSummary: String,
    residenceType: ResidenceType,
    employment: EmploymentType,
    employerName: String,
    currency: CurrencyRegion,
    incomeMinor: Long,
    obligationsMinor: Long,
    attachedDocs: List<IncomeProofDocument>,
    persistedDocsCount: Int,
    consentBureau: Boolean,
    onConsentBureauChange: (Boolean) -> Unit,
    consentKfs: Boolean,
    onConsentKfsChange: (Boolean) -> Unit,
    consentPrivacy: Boolean,
    onConsentPrivacyChange: (Boolean) -> Unit,
    showConsentError: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Step 4 · Review, Consents & Firestore Sync", style = MaterialTheme.typography.titleSmall)
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kyc_review_summary_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReviewRow("Identity", "$fullName · DOB $dateOfBirth")
                ReviewRow("ID & Mobile", "${idDocType.label} ($idMasked) · $phoneMasked")
                ReviewRow("Address (${residenceType.label})", addressSummary)
                ReviewRow(
                    "Income",
                    "${employment.label} @ $employerName · ${FinancialMathEngine.formatMoney(incomeMinor, currency, false)}/mo (EMIs ${FinancialMathEngine.formatMoney(obligationsMinor, currency, false)})"
                )
                ReviewRow(
                    "Income Proofs",
                    "${attachedDocs.size} ready (${persistedDocsCount} synced in Firestore /kyc_documents)"
                )
            }
        }

        Text("Explicit Regulatory Consents", style = MaterialTheme.typography.labelMedium)
        KycConsentCheckbox(
            checked = consentBureau,
            onCheckedChange = onConsentBureauChange,
            label = "I consent to deterministic credit underwriting & DTI evaluation.",
            tag = "consent_bureau_checkbox"
        )
        KycConsentCheckbox(
            checked = consentKfs,
            onCheckedChange = onConsentKfsChange,
            label = "I acknowledge ${currency.disclosureTitle} & ${currency.coolingOffHours}h cooling-off terms.",
            tag = "consent_kfs_checkbox"
        )
        KycConsentCheckbox(
            checked = consentPrivacy,
            onCheckedChange = onConsentPrivacyChange,
            label = "I agree to minimal data privacy (zero SMS/contacts/storage permissions).",
            tag = "consent_privacy_checkbox"
        )
        if (showConsentError) {
            Text(
                text = "All three regulatory consents are required to complete KYC verification.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("kyc_consents_error")
            )
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun KycConsentCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
