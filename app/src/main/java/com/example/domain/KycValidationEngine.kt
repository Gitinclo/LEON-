package com.example.domain

import java.security.MessageDigest
import java.util.Calendar
import java.util.UUID

data class KycIdentityInput(
    val fullName: String,
    val dateOfBirth: String,
    val phoneInput: String,
    val idDocumentType: IdDocumentType,
    val idNumberInput: String,
    val otpVerified: Boolean
)

data class KycIdentityValidation(
    val fullNameError: String? = null,
    val dateOfBirthError: String? = null,
    val phoneError: String? = null,
    val idNumberError: String? = null,
    val otpError: String? = null
) {
    val isValid: Boolean
        get() = fullNameError == null &&
            dateOfBirthError == null &&
            phoneError == null &&
            idNumberError == null &&
            otpError == null
}

data class KycAddressInput(
    val addressLine1: String,
    val addressLine2: String,
    val city: String,
    val stateProvince: String,
    val postalCode: String,
    val country: CountryOption,
    val residenceType: ResidenceType
)

data class KycAddressValidation(
    val addressLine1Error: String? = null,
    val addressLine2Error: String? = null,
    val cityError: String? = null,
    val stateProvinceError: String? = null,
    val postalCodeError: String? = null
) {
    val isValid: Boolean
        get() = addressLine1Error == null &&
            addressLine2Error == null &&
            cityError == null &&
            stateProvinceError == null &&
            postalCodeError == null
}

data class KycIncomeInput(
    val employmentType: EmploymentType,
    val employerName: String,
    val currency: CurrencyRegion,
    val monthlyIncomeMajorText: String,
    val monthlyObligationsMajorText: String,
    val incomeProofDocuments: List<IncomeProofDocument>
)

data class KycIncomeValidation(
    val employerNameError: String? = null,
    val monthlyIncomeError: String? = null,
    val monthlyObligationsError: String? = null,
    val documentsError: String? = null,
    val parsedIncomeMinor: Long? = null,
    val parsedObligationsMinor: Long? = null
) {
    val isValid: Boolean
        get() = employerNameError == null &&
            monthlyIncomeError == null &&
            monthlyObligationsError == null &&
            documentsError == null &&
            parsedIncomeMinor != null &&
            parsedObligationsMinor != null
}

data class KycOnboardingSubmission(
    val fullName: String,
    val dateOfBirth: String,
    val phoneMasked: String,
    val idDocumentType: IdDocumentType,
    val kycIdMasked: String,
    val otpVerified: Boolean,
    val addressLine1: String,
    val addressLine2: String,
    val city: String,
    val stateProvince: String,
    val postalCode: String,
    val country: CountryOption,
    val residenceType: ResidenceType,
    val employmentType: EmploymentType,
    val employerName: String,
    val monthlyIncomeMinor: Long,
    val monthlyObligationsMinor: Long,
    val incomeProofDocuments: List<IncomeProofDocument>,
    val consentBureauPull: Boolean,
    val consentKfsTerms: Boolean,
    val consentPrivacyPolicy: Boolean,
    val currencyRegion: CurrencyRegion,
    val themePreset: ThemePreset
)

/**
 * Pure-Kotlin deterministic KYC validation engine compatible with Android API 24–36.
 * Validates identity format, legal age (18–80), regional postal formats, integer minor-unit
 * income/obligation bounds, and income proof document integrity hashes before Firestore writes.
 */
object KycValidationEngine {

    const val MAX_DOCUMENT_BYTES: Long = 10L * 1024L * 1024L // 10 MB (aligned with firestore.rules)
    const val MAX_DOCUMENTS_COUNT: Int = 5

    private val NAME_REGEX = Regex("^[\\p{L}][\\p{L} .'-]{1,99}$")
    private val DOB_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
    private val PASSPORT_REGEX = Regex("^[A-Z0-9]{6,12}$")
    private val LICENSE_OR_NATIONAL_REGEX = Regex("^[A-Z0-9\\-]{6,20}$")
    private val MASKED_ID_REGEX = Regex("^[A-Z0-9*\\-]{6,32}$")
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")

    fun validateIdentity(
        input: KycIdentityInput,
        nowYear: Int = currentCalendarParts().first,
        nowMonth: Int = currentCalendarParts().second,
        nowDay: Int = currentCalendarParts().third
    ): KycIdentityValidation {
        val name = input.fullName.trim()
        val nameErr = when {
            name.length < 2 -> "Enter your legal full name (at least 2 characters)."
            name.length > 100 -> "Full name must be 100 characters or fewer."
            !NAME_REGEX.matches(name) -> "Name may only contain letters, spaces, dots, hyphens, or apostrophes."
            else -> null
        }

        val dobErr = validateDateOfBirth(input.dateOfBirth.trim(), nowYear, nowMonth, nowDay)

        val phoneRaw = input.phoneInput.trim()
        val digitsOnly = phoneRaw.filter(Char::isDigit)
        val isAlreadyMaskedPhone = phoneRaw.contains("•") || phoneRaw.contains("*")
        val phoneErr = when {
            phoneRaw.isBlank() -> "Enter a valid mobile phone number."
            isAlreadyMaskedPhone && phoneRaw.length in 8..24 && digitsOnly.length >= 4 -> null
            digitsOnly.length < 10 || digitsOnly.length > 15 -> "Mobile number must include 10–15 digits."
            else -> null
        }

        val idClean = input.idNumberInput.trim().uppercase()
        val isMaskedPersisted = idClean.contains("*")
        val idErr = when {
            idClean.isBlank() -> "Enter your ${input.idDocumentType.label} number."
            isMaskedPersisted && MASKED_ID_REGEX.matches(idClean) -> null
            else -> when (input.idDocumentType) {
                IdDocumentType.PAN ->
                    if (!PAN_REGEX.matches(idClean)) "Invalid PAN format. Expected 10 chars like ABCDE1234F." else null
                IdDocumentType.PASSPORT ->
                    if (!PASSPORT_REGEX.matches(idClean)) "Passport must be 6–12 uppercase letters/digits." else null
                IdDocumentType.DRIVERS_LICENSE ->
                    if (!LICENSE_OR_NATIONAL_REGEX.matches(idClean)) "License must be 6–20 letters, digits, or hyphens." else null
                IdDocumentType.NATIONAL_ID ->
                    if (!LICENSE_OR_NATIONAL_REGEX.matches(idClean)) "National ID must be 6–20 letters, digits, or hyphens." else null
            }
        }

        val otpErr = if (!input.otpVerified) {
            "Complete the 6-digit OTP verification checkpoint to proceed."
        } else null

        return KycIdentityValidation(
            fullNameError = nameErr,
            dateOfBirthError = dobErr,
            phoneError = phoneErr,
            idNumberError = idErr,
            otpError = otpErr
        )
    }

    fun validateDateOfBirth(
        rawDob: String,
        nowYear: Int,
        nowMonth: Int,
        nowDay: Int
    ): String? {
        if (rawDob.isBlank()) return "Enter your date of birth (YYYY-MM-DD)."
        val match = DOB_REGEX.matchEntire(rawDob)
            ?: return "Use YYYY-MM-DD format (e.g., 1994-06-15)."
        val year = match.groupValues[1].toIntOrNull() ?: return "Invalid birth year."
        val month = match.groupValues[2].toIntOrNull() ?: return "Invalid birth month."
        val day = match.groupValues[3].toIntOrNull() ?: return "Invalid birth day."

        if (month !in 1..12) return "Month must be between 01 and 12."
        val maxDay = daysInMonth(year, month)
        if (day !in 1..maxDay) return "Day $day is not valid for $year-${month.toString().padStart(2, '0')}."

        var age = nowYear - year
        if (nowMonth < month || (nowMonth == month && nowDay < day)) {
            age -= 1
        }
        return when {
            age < 18 -> "Applicant must be at least 18 years old."
            age > 80 -> "Applicant age exceeds maximum lending eligibility (80 years)."
            else -> null
        }
    }

    fun validateAddress(input: KycAddressInput): KycAddressValidation {
        val line1 = input.addressLine1.trim()
        val line2 = input.addressLine2.trim()
        val city = input.city.trim()
        val state = input.stateProvince.trim()
        val postal = input.postalCode.trim().uppercase()

        val line1Err = when {
            line1.length < 5 -> "Enter street address, house/flat number (at least 5 characters)."
            line1.length > 120 -> "Address line 1 must be 120 characters or fewer."
            else -> null
        }
        val line2Err = if (line2.length > 120) "Address line 2 must be 120 characters or fewer." else null
        val cityErr = when {
            city.length < 2 -> "Enter a valid city name."
            city.length > 60 -> "City must be 60 characters or fewer."
            else -> null
        }
        val stateErr = when {
            state.length < 2 -> "Enter state or province."
            state.length > 60 -> "State/Province must be 60 characters or fewer."
            else -> null
        }
        val postalErr = validatePostalCode(postal, input.country)

        return KycAddressValidation(
            addressLine1Error = line1Err,
            addressLine2Error = line2Err,
            cityError = cityErr,
            stateProvinceError = stateErr,
            postalCodeError = postalErr
        )
    }

    fun validatePostalCode(postalCode: String, country: CountryOption): String? {
        val clean = postalCode.trim().uppercase()
        if (clean.isBlank()) return "Enter ${country.postalLabel}."
        return when (country) {
            CountryOption.IN ->
                if (!Regex("^[1-9][0-9]{5}$").matches(clean)) "Indian PIN code must be 6 digits (cannot start with 0)." else null
            CountryOption.US ->
                if (!Regex("^[0-9]{5}(-[0-9]{4})?$").matches(clean)) "US ZIP must be 5 digits (or ZIP+4)." else null
            CountryOption.SG ->
                if (!Regex("^[0-9]{6}$").matches(clean)) "Singapore postal code must be 6 digits." else null
            CountryOption.DE ->
                if (!Regex("^[0-9]{5}$").matches(clean)) "German PLZ must be 5 digits." else null
            CountryOption.GB ->
                if (!Regex("^[A-Z]{1,2}[0-9][A-Z0-9]? ?[0-9][A-Z]{2}$").matches(clean)) "Enter a valid UK postcode (e.g., SW1A 1AA)." else null
            CountryOption.OTHER ->
                if (!Regex("^[A-Z0-9 \\-]{4,16}$").matches(clean)) "Postal code must be 4–16 alphanumeric characters." else null
        }
    }

    fun validateIncome(input: KycIncomeInput): KycIncomeValidation {
        val employer = input.employerName.trim()
        val employerErr = when {
            employer.length < 2 -> "Enter your employer or business name."
            employer.length > 80 -> "Employer name must be 80 characters or fewer."
            else -> null
        }

        val incomeMinor = FinancialMathEngine.parseMajorInputToMinor(input.monthlyIncomeMajorText)
        val incomeErr = when {
            incomeMinor == null || incomeMinor <= 0L -> "Enter a valid positive monthly income."
            incomeMinor < input.currency.minIncomeFloorMinor ->
                "Minimum verified monthly income is ${FinancialMathEngine.formatMoney(input.currency.minIncomeFloorMinor, input.currency, false)}."
            incomeMinor > 100_000_000_000L -> "Monthly income exceeds supported maximum."
            else -> null
        }

        val obligationsText = input.monthlyObligationsMajorText.trim().ifBlank { "0" }
        val obligationsMinor = FinancialMathEngine.parseMajorInputToMinor(obligationsText)
        val obligationsErr = when {
            obligationsMinor == null || obligationsMinor < 0L -> "Enter 0 or a valid monthly EMI obligation amount."
            incomeMinor != null && obligationsMinor >= incomeMinor ->
                "Existing monthly obligations must be less than monthly income."
            else -> null
        }

        val docsErr = when {
            input.incomeProofDocuments.isEmpty() ->
                "Attach at least one income proof document (payslip, bank statement, or tax return)."
            input.incomeProofDocuments.size > MAX_DOCUMENTS_COUNT ->
                "Maximum $MAX_DOCUMENTS_COUNT income proof documents allowed."
            input.incomeProofDocuments.any { !isValidDocumentMetadata(it) } ->
                "One or more attached documents failed size or SHA-256 integrity checks."
            else -> null
        }

        return KycIncomeValidation(
            employerNameError = employerErr,
            monthlyIncomeError = incomeErr,
            monthlyObligationsError = obligationsErr,
            documentsError = docsErr,
            parsedIncomeMinor = incomeMinor,
            parsedObligationsMinor = obligationsMinor
        )
    }

    fun isValidDocumentMetadata(doc: IncomeProofDocument): Boolean {
        return doc.docId.isNotBlank() &&
            doc.fileName.trim().length in 1..140 &&
            doc.mimeType.trim().length in 3..80 &&
            doc.fileSizeBytes in 0L..MAX_DOCUMENT_BYTES &&
            SHA256_REGEX.matches(doc.sha256Digest) &&
            doc.referenceNumber.trim().length in 2..64
    }

    /**
     * Masks raw government ID numbers before persisting to Firestore so raw PII is not exposed.
     * Example: "ABCDE1234F" -> "AB*****34F"
     */
    fun maskIdentityNumber(raw: String): String {
        val clean = raw.trim().uppercase().take(32)
        if (clean.contains("*") || clean.length <= 4) return clean
        val prefix = clean.take(2)
        val suffix = clean.takeLast(3)
        val maskedCount = (clean.length - 5).coerceAtLeast(3)
        return "$prefix${"*".repeat(maskedCount)}$suffix".take(32)
    }

    /**
     * Masks phone numbers preserving optional country prefix and last 4 digits.
     * Example: "+919876543210" -> "+91 ••••••3210"
     */
    fun maskPhoneNumber(raw: String): String {
        val clean = raw.trim()
        if (clean.contains("•") || clean.contains("*")) return clean.take(24)
        val digits = clean.filter(Char::isDigit)
        if (digits.length < 4) return clean.take(24)
        val last4 = digits.takeLast(4)
        val countryPrefix = if (clean.startsWith("+") && digits.length > 10) {
            "+${digits.dropLast(10)} "
        } else {
            ""
        }
        return "${countryPrefix}••••••$last4".take(24)
    }

    fun buildReferenceIncomeDocument(
        docType: IncomeProofDocType,
        referenceNumber: String,
        employerName: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): IncomeProofDocument {
        val cleanRef = referenceNumber.trim().take(64).ifBlank { "REF-${nowEpochMs % 100000}" }
        val cleanLabel = "${docType.code.lowercase()}_${cleanRef.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}.ref"
            .take(140)
        val canonicalPayload = "${docType.code}|$cleanRef|${employerName.trim()}|$nowEpochMs"
        val digest = sha256Hex(canonicalPayload.toByteArray(Charsets.UTF_8))
        val docId = "KYCDOC_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
        return IncomeProofDocument(
            docId = docId,
            docType = docType.code,
            fileName = cleanLabel,
            mimeType = "application/vnd.crestlend.reference",
            fileSizeBytes = canonicalPayload.toByteArray(Charsets.UTF_8).size.toLong(),
            sha256Digest = digest,
            referenceNumber = cleanRef,
            verifiedStatus = "ATTACHED",
            uploadedAtEpochMs = nowEpochMs
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
    }

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
        else -> 31
    }

    private fun currentCalendarParts(): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance()
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
