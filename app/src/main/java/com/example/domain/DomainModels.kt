package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CurrencyRegion(
    val code: String,
    val symbol: String,
    val displayName: String,
    val disclosureTitle: String,
    val coolingOffHours: Int,
    val defaultIncomeMinor: Long,
    val minIncomeFloorMinor: Long
) {
    INR(
        code = "INR",
        symbol = "₹",
        displayName = "India (INR · RBI KFS)",
        disclosureTitle = "RBI Key Fact Statement (KFS)",
        coolingOffHours = 72,
        defaultIncomeMinor = 8500000L, // ₹85,000.00
        minIncomeFloorMinor = 2000000L // ₹20,000.00
    ),
    USD(
        code = "USD",
        symbol = "$",
        displayName = "United States (USD · TILA APR)",
        disclosureTitle = "Truth in Lending (TILA) Disclosure",
        coolingOffHours = 72,
        defaultIncomeMinor = 650000L, // $6,500.00
        minIncomeFloorMinor = 200000L // $2,000.00
    ),
    EUR(
        code = "EUR",
        symbol = "€",
        displayName = "Europe (EUR · CCD APR)",
        disclosureTitle = "SECCI European Credit Disclosure",
        coolingOffHours = 168,
        defaultIncomeMinor = 520000L, // €5,200.00
        minIncomeFloorMinor = 180000L // €1,800.00
    ),
    GBP(
        code = "GBP",
        symbol = "£",
        displayName = "United Kingdom (GBP · FCA APR)",
        disclosureTitle = "FCA Pre-Contract Credit Summary",
        coolingOffHours = 168,
        defaultIncomeMinor = 480000L, // £4,800.00
        minIncomeFloorMinor = 160000L // £1,600.00
    );

    companion object {
        fun fromCode(raw: String?): CurrencyRegion =
            entries.firstOrNull { it.code == raw } ?: INR
    }
}

enum class LoanProductType(
    val code: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val defaultRateBps: Int,
    val minRateBps: Int,
    val maxRateBps: Int,
    val processingFeeBps: Int,
    val minTenureMonths: Int,
    val maxTenureMonths: Int,
    val defaultTenureMonths: Int,
    val maxDtiBps: Int
) {
    PERSONAL(
        code = "PERSONAL",
        label = "Personal Loan",
        shortLabel = "Personal",
        description = "Unsecured fixed-EMI personal financing for salaried & self-employed borrowers.",
        defaultRateBps = 1250,
        minRateBps = 850,
        maxRateBps = 2800,
        processingFeeBps = 200,
        minTenureMonths = 6,
        maxTenureMonths = 60,
        defaultTenureMonths = 24,
        maxDtiBps = 5000
    ),
    MICRO_CREDIT(
        code = "MICRO_CREDIT",
        label = "Instant Micro-Credit",
        shortLabel = "Micro-Credit",
        description = "Short-tenure instant credit line with rapid digital verification.",
        defaultRateBps = 1800,
        minRateBps = 1200,
        maxRateBps = 3600,
        processingFeeBps = 150,
        minTenureMonths = 3,
        maxTenureMonths = 12,
        defaultTenureMonths = 6,
        maxDtiBps = 4500
    ),
    AUTO(
        code = "AUTO",
        label = "Auto Loan",
        shortLabel = "Auto",
        description = "Vehicle financing with lower APR tiers and extended repayment tenures.",
        defaultRateBps = 925,
        minRateBps = 650,
        maxRateBps = 1800,
        processingFeeBps = 100,
        minTenureMonths = 12,
        maxTenureMonths = 84,
        defaultTenureMonths = 48,
        maxDtiBps = 5500
    ),
    BUSINESS(
        code = "BUSINESS",
        label = "Business Loan",
        shortLabel = "Business",
        description = "Working capital and SME expansion credit backed by cashflow underwriting.",
        defaultRateBps = 1450,
        minRateBps = 1000,
        maxRateBps = 3000,
        processingFeeBps = 250,
        minTenureMonths = 6,
        maxTenureMonths = 48,
        defaultTenureMonths = 24,
        maxDtiBps = 5200
    );

    fun minPrincipalMinor(currency: CurrencyRegion): Long = when (currency) {
        CurrencyRegion.INR -> when (this) {
            PERSONAL -> 2500000L // ₹25,000
            MICRO_CREDIT -> 500000L // ₹5,000
            AUTO -> 10000000L // ₹1,00,000
            BUSINESS -> 10000000L // ₹1,00,000
        }
        else -> when (this) {
            PERSONAL -> 100000L // $1,000
            MICRO_CREDIT -> 25000L // $250
            AUTO -> 500000L // $5,000
            BUSINESS -> 500000L // $5,000
        }
    }

    fun maxPrincipalMinor(currency: CurrencyRegion): Long = when (currency) {
        CurrencyRegion.INR -> when (this) {
            PERSONAL -> 150000000L // ₹15,00,000
            MICRO_CREDIT -> 15000000L // ₹1,50,000
            AUTO -> 300000000L // ₹30,00,000
            BUSINESS -> 500000000L // ₹50,00,000
        }
        else -> when (this) {
            PERSONAL -> 5000000L // $50,000
            MICRO_CREDIT -> 500000L // $5,000
            AUTO -> 10000000L // $100,000
            BUSINESS -> 25000000L // $250,000
        }
    }

    fun defaultPrincipalMinor(currency: CurrencyRegion): Long = when (currency) {
        CurrencyRegion.INR -> when (this) {
            PERSONAL -> 25000000L // ₹2,50,000
            MICRO_CREDIT -> 2500000L // ₹25,000
            AUTO -> 60000000L // ₹6,00,000
            BUSINESS -> 50000000L // ₹5,00,000
        }
        else -> when (this) {
            PERSONAL -> 1000000L // $10,000
            MICRO_CREDIT -> 100000L // $1,000
            AUTO -> 2500000L // $25,000
            BUSINESS -> 3500000L // $35,000
        }
    }

    fun principalStepMinor(currency: CurrencyRegion): Long = when (currency) {
        CurrencyRegion.INR -> when (this) {
            MICRO_CREDIT -> 500000L // ₹5,000
            else -> 2500000L // ₹25,000
        }
        else -> when (this) {
            MICRO_CREDIT -> 25000L // $250
            else -> 100000L // $1,000
        }
    }

    companion object {
        fun fromCode(raw: String?): LoanProductType =
            entries.firstOrNull { it.code == raw } ?: PERSONAL
    }
}

enum class LoanStatus(val code: String, val label: String, val stepIndex: Int) {
    DRAFT("DRAFT", "Draft", 0),
    KYC_PENDING("KYC_PENDING", "KYC Pending", 1),
    UNDERWRITING("UNDERWRITING", "Underwriting", 2),
    APPROVED("APPROVED", "Approved", 3),
    DISBURSED("DISBURSED", "Disbursed", 4),
    ACTIVE("ACTIVE", "Active", 5),
    CLOSED("CLOSED", "Closed", 6),
    DEFAULTED("DEFAULTED", "Defaulted", 6);

    companion object {
        fun fromCode(raw: String?): LoanStatus =
            entries.firstOrNull { it.code == raw } ?: DRAFT
    }
}

enum class EmploymentType(val code: String, val label: String) {
    SALARIED("SALARIED", "Salaried"),
    SELF_EMPLOYED("SELF_EMPLOYED", "Self-Employed"),
    BUSINESS_OWNER("BUSINESS_OWNER", "Business Owner");

    companion object {
        fun fromCode(raw: String?): EmploymentType =
            entries.firstOrNull { it.code == raw } ?: SALARIED
    }
}

enum class KycStatus(val code: String, val label: String) {
    NOT_STARTED("NOT_STARTED", "Not Started"),
    SUBMITTED("SUBMITTED", "Submitted"),
    VERIFIED("VERIFIED", "Verified");

    companion object {
        fun fromCode(raw: String?): KycStatus =
            entries.firstOrNull { it.code == raw } ?: NOT_STARTED
    }
}

enum class IdDocumentType(
    val code: String,
    val label: String,
    val formatHint: String,
    val example: String
) {
    PAN("PAN", "PAN Card", "10 chars (e.g., ABCDE1234F)", "ABCDE1234F"),
    PASSPORT("PASSPORT", "Passport", "6–12 alphanumeric chars", "Z1234567"),
    DRIVERS_LICENSE("DRIVERS_LICENSE", "Driver's License", "6–20 letters, digits, or hyphens", "DL-0420210012345"),
    NATIONAL_ID("NATIONAL_ID", "National / Tax ID", "6–20 letters, digits, or hyphens", "NID-8841209");

    companion object {
        fun fromCode(raw: String?): IdDocumentType =
            entries.firstOrNull { it.code == raw } ?: PAN
    }
}

enum class ResidenceType(val code: String, val label: String) {
    OWNED("OWNED", "Owned"),
    RENTED("RENTED", "Rented"),
    FAMILY_OWNED("FAMILY_OWNED", "Family"),
    COMPANY_PROVIDED("COMPANY_PROVIDED", "Company");

    companion object {
        fun fromCode(raw: String?): ResidenceType =
            entries.firstOrNull { it.code == raw } ?: RENTED
    }
}

enum class CountryOption(val code: String, val label: String, val postalLabel: String) {
    IN("IN", "India", "PIN Code (6 digits)"),
    US("US", "United States", "ZIP Code (5 digits)"),
    GB("GB", "United Kingdom", "Postcode"),
    DE("DE", "Germany", "PLZ Postal Code"),
    SG("SG", "Singapore", "Postal Code (6 digits)"),
    OTHER("OTHER", "Other", "Postal Code");

    companion object {
        fun fromCode(raw: String?): CountryOption =
            entries.firstOrNull { it.code == raw } ?: IN
    }
}

enum class IncomeProofDocType(val code: String, val label: String) {
    PAYSLIP("PAYSLIP", "Salary Payslip"),
    BANK_STATEMENT("BANK_STATEMENT", "Bank Statement"),
    TAX_RETURN("TAX_RETURN", "Tax Return / ITR"),
    EMPLOYMENT_LETTER("EMPLOYMENT_LETTER", "Employment Letter");

    companion object {
        fun fromCode(raw: String?): IncomeProofDocType =
            entries.firstOrNull { it.code == raw } ?: PAYSLIP
    }
}

enum class CreditGrade(val code: String, val label: String) {
    PENDING("PENDING", "Pending"),
    A("A", "Grade A · Prime"),
    B("B", "Grade B · Near-Prime"),
    C("C", "Grade C · Standard"),
    D("D", "Grade D · Sub-Prime"),
    DECLINED("DECLINED", "Declined");

    companion object {
        fun fromCode(raw: String?): CreditGrade =
            entries.firstOrNull { it.code == raw } ?: PENDING
    }
}

enum class ThemePreset(val code: String, val label: String, val subtitle: String) {
    EMERALD_SLATE("EMERALD_SLATE", "Executive Emerald", "Forest emerald & warm slate"),
    MIDNIGHT_TEAL("MIDNIGHT_TEAL", "Midnight Neo-Bank", "Deep navy & electric teal"),
    ROYAL_COBALT("ROYAL_COBALT", "Minimalist Cobalt", "Crisp white & royal cobalt");

    companion object {
        fun fromCode(raw: String?): ThemePreset =
            entries.firstOrNull { it.code == raw } ?: EMERALD_SLATE
    }
}

enum class LedgerEntryType(val code: String, val label: String) {
    DISBURSEMENT("DISBURSEMENT", "Disbursement"),
    PROCESSING_FEE("PROCESSING_FEE", "Processing Fee"),
    REPAYMENT_PRINCIPAL("REPAYMENT_PRINCIPAL", "EMI Principal"),
    REPAYMENT_INTEREST("REPAYMENT_INTEREST", "EMI Interest"),
    COOLING_OFF_REVERSAL("COOLING_OFF_REVERSAL", "Cooling-Off Exit"),
    PENALTY("PENALTY", "Late Fee");

    companion object {
        fun fromCode(raw: String?): LedgerEntryType =
            entries.firstOrNull { it.code == raw } ?: DISBURSEMENT
    }
}

enum class IdempotencyOperationType(val code: String) {
    APPLICATION("APPLICATION"),
    DISBURSEMENT("DISBURSEMENT"),
    REPAYMENT("REPAYMENT"),
    WEBHOOK("WEBHOOK"),
    COOLING_OFF("COOLING_OFF");

    companion object {
        fun fromCode(raw: String?): IdempotencyOperationType =
            entries.firstOrNull { it.code == raw } ?: APPLICATION
    }
}

@Keep
@IgnoreExtraProperties
data class IncomeProofDocument(
    val docId: String = "",
    val docType: String = IncomeProofDocType.PAYSLIP.code,
    val fileName: String = "",
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Long = 0L,
    val sha256Digest: String = "",
    val referenceNumber: String = "",
    val verifiedStatus: String = "ATTACHED",
    val uploadedAtEpochMs: Long = 0L
) {
    val docTypeEnum: IncomeProofDocType get() = IncomeProofDocType.fromCode(docType)

    fun toMap(): Map<String, Any> = mapOf(
        "docId" to docId,
        "docType" to docType,
        "fileName" to fileName,
        "mimeType" to mimeType,
        "fileSizeBytes" to fileSizeBytes,
        "sha256Digest" to sha256Digest,
        "referenceNumber" to referenceNumber,
        "verifiedStatus" to verifiedStatus,
        "uploadedAtEpochMs" to uploadedAtEpochMs
    )
}

@Keep
@IgnoreExtraProperties
data class KycDocumentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val docType: String = IncomeProofDocType.PAYSLIP.code,
    val fileName: String = "",
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Long = 0L,
    val sha256Digest: String = "",
    val referenceNumber: String = "",
    val verifiedStatus: String = "ATTACHED",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val docTypeEnum: IncomeProofDocType get() = IncomeProofDocType.fromCode(docType)
}

@Keep
@IgnoreExtraProperties
data class BorrowerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val emailVerified: Boolean = false,
    val otpVerified: Boolean = false,
    val employmentType: String = EmploymentType.SALARIED.code,
    val monthlyIncomeMinor: Long = 0L,
    val monthlyObligationsMinor: Long = 0L,
    val kycIdMasked: String = "",
    val kycStatus: String = KycStatus.NOT_STARTED.code,
    val consentBureauPull: Boolean = false,
    val consentKfsTerms: Boolean = false,
    val consentPrivacyPolicy: Boolean = false,
    val currencyCode: String = CurrencyRegion.INR.code,
    val themePreset: String = ThemePreset.EMERALD_SLATE.code,
    val dateOfBirth: String = "",
    val idDocumentType: String = IdDocumentType.PAN.code,
    val phoneMasked: String = "",
    val addressLine1: String = "",
    val addressLine2: String = "",
    val city: String = "",
    val stateProvince: String = "",
    val postalCode: String = "",
    val countryCode: String = CountryOption.IN.code,
    val residenceType: String = ResidenceType.RENTED.code,
    val employerName: String = "",
    val incomeProofDocuments: List<IncomeProofDocument> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val currencyRegion: CurrencyRegion get() = CurrencyRegion.fromCode(currencyCode)
    val employmentEnum: EmploymentType get() = EmploymentType.fromCode(employmentType)
    val kycStatusEnum: KycStatus get() = KycStatus.fromCode(kycStatus)
    val themePresetEnum: ThemePreset get() = ThemePreset.fromCode(themePreset)
    val idDocumentTypeEnum: IdDocumentType get() = IdDocumentType.fromCode(idDocumentType)
    val countryOptionEnum: CountryOption get() = CountryOption.fromCode(countryCode)
    val residenceTypeEnum: ResidenceType get() = ResidenceType.fromCode(residenceType)
    val allConsentsGranted: Boolean get() = consentBureauPull && consentKfsTerms && consentPrivacyPolicy
    val isAddressComplete: Boolean
        get() = addressLine1.isNotBlank() && city.isNotBlank() && stateProvince.isNotBlank() && postalCode.isNotBlank()
    val hasIncomeProof: Boolean get() = incomeProofDocuments.isNotEmpty()
}

@Keep
@IgnoreExtraProperties
data class LoanInstallment(
    val installmentNumber: Int = 1,
    val dueDateLabel: String = "",
    val openingPrincipalMinor: Long = 0L,
    val principalComponentMinor: Long = 0L,
    val interestComponentMinor: Long = 0L,
    val emiMinor: Long = 0L,
    val closingPrincipalMinor: Long = 0L,
    val status: String = "PENDING"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "installmentNumber" to installmentNumber,
        "dueDateLabel" to dueDateLabel,
        "openingPrincipalMinor" to openingPrincipalMinor,
        "principalComponentMinor" to principalComponentMinor,
        "interestComponentMinor" to interestComponentMinor,
        "emiMinor" to emiMinor,
        "closingPrincipalMinor" to closingPrincipalMinor,
        "status" to status
    )
}

@Keep
@IgnoreExtraProperties
data class StatusTransitionLog(
    val fromStatus: String = "NONE",
    val toStatus: String = LoanStatus.DRAFT.code,
    val actor: String = "BORROWER",
    val note: String = "",
    val timestampEpochMs: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "fromStatus" to fromStatus,
        "toStatus" to toStatus,
        "actor" to actor,
        "note" to note,
        "timestampEpochMs" to timestampEpochMs
    )
}

@Keep
@IgnoreExtraProperties
data class LoanApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productType: String = LoanProductType.PERSONAL.code,
    val currencyCode: String = CurrencyRegion.INR.code,
    val principalMinor: Long = 0L,
    val approvedPrincipalMinor: Long = 0L,
    val tenureMonths: Int = 12,
    val annualRateBps: Int = 1250,
    val aprBps: Int = 1250,
    val processingFeeMinor: Long = 0L,
    val emiMinor: Long = 0L,
    val totalInterestMinor: Long = 0L,
    val totalPayableMinor: Long = 0L,
    val remainingPrincipalMinor: Long = 0L,
    val paidInstallmentsCount: Int = 0,
    val status: String = LoanStatus.DRAFT.code,
    val underwritingScore: Int = 0,
    val creditGrade: String = CreditGrade.PENDING.code,
    val reasonCodes: List<String> = emptyList(),
    val statusHistory: List<StatusTransitionLog> = emptyList(),
    val installments: List<LoanInstallment> = emptyList(),
    val idempotencyKey: String = "",
    val coolingOffHours: Int = 72,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val productEnum: LoanProductType get() = LoanProductType.fromCode(productType)
    val currencyRegion: CurrencyRegion get() = CurrencyRegion.fromCode(currencyCode)
    val statusEnum: LoanStatus get() = LoanStatus.fromCode(status)
    val creditGradeEnum: CreditGrade get() = CreditGrade.fromCode(creditGrade)
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val loanId: String = "",
    val transactionGroupId: String = "",
    val idempotencyKey: String = "",
    val entryType: String = LedgerEntryType.DISBURSEMENT.code,
    val debitAccount: String = "",
    val creditAccount: String = "",
    val amountMinor: Long = 0L,
    val currencyCode: String = CurrencyRegion.INR.code,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val entryTypeEnum: LedgerEntryType get() = LedgerEntryType.fromCode(entryType)
    val currencyRegion: CurrencyRegion get() = CurrencyRegion.fromCode(currencyCode)
}

@Keep
@IgnoreExtraProperties
data class IdempotencyRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val operationType: String = IdempotencyOperationType.APPLICATION.code,
    val idempotencyKey: String = "",
    val loanId: String = "",
    val amountMinor: Long = 0L,
    val status: String = "PROCESSED",
    @ServerTimestamp val createdAt: Timestamp? = null
)
