package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.BorrowerProfile
import com.example.domain.CreditGrade
import com.example.domain.CurrencyRegion
import com.example.domain.DoubleEntryLedgerEngine
import com.example.domain.EmploymentType
import com.example.domain.FinancialMathEngine
import com.example.domain.IdempotencyOperationType
import com.example.domain.IdempotencyRecord
import com.example.domain.KycDocumentRecord
import com.example.domain.KycOnboardingSubmission
import com.example.domain.KycStatus
import com.example.domain.KycValidationEngine
import com.example.domain.LedgerEntry
import com.example.domain.LoanApplication
import com.example.domain.LoanProductType
import com.example.domain.LoanStateMachine
import com.example.domain.LoanStatus
import com.example.domain.LoanStatusTrackingService
import com.example.domain.LoanStatusTrackingSnapshot
import com.example.domain.ThemePreset
import com.example.domain.UnderwritingDecision
import com.example.domain.UnderwritingEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface IdempotentOutcome<out T> {
    data class Processed<T>(val data: T, val idempotencyKey: String) : IdempotentOutcome<T>
    data class DuplicateReplay(val idempotencyKey: String, val existingLoanId: String, val message: String) :
        IdempotentOutcome<Nothing>
}

class FirestoreLoanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    private fun sanitizeKey(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val padded = if (cleaned.length < 8) "${cleaned}_${UUID.randomUUID().toString().take(8)}" else cleaned
        return padded.take(96)
    }

    // --- REALTIME OBSERVATION STREAMS ---

    fun observeBorrowerProfile(userId: String): Flow<BorrowerProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "$COL_PROFILES/$userId"
        emitAll(
            db.collection(COL_PROFILES).document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(BorrowerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeUserLoans(userId: String): Flow<List<LoanApplication>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection(COL_LOANS)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LoanApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COL_LOANS, userId)
                    throw error
                }
        )
    }

    fun observeAllLoansForAdmin(userId: String): Flow<List<LoanApplication>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection(COL_LOANS)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LoanApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COL_LOANS, userId)
                    throw error
                }
        )
    }

    fun observeUserLedger(userId: String): Flow<List<LedgerEntry>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection(COL_LEDGER)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COL_LEDGER, userId)
                    throw error
                }
        )
    }

    fun observeIdempotencyRecords(userId: String): Flow<List<IdempotencyRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection(COL_IDEMPOTENCY)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IdempotencyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COL_IDEMPOTENCY, userId)
                    throw error
                }
        )
    }

    fun observeUserKycDocuments(userId: String): Flow<List<KycDocumentRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        emitAll(
            db.collection(COL_KYC_DOCUMENTS)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(KycDocumentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COL_KYC_DOCUMENTS, userId)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- BORROWER ONBOARDING & KYC ---

    suspend fun saveBorrowerProfile(
        existingProfile: BorrowerProfile?,
        submission: KycOnboardingSubmission,
        email: String,
        emailVerified: Boolean,
        kycStatus: KycStatus
    ): Result<Unit> {
        var docPath = COL_PROFILES
        return try {
            val uid = requireUserId()
            val cleanName = submission.fullName.trim().take(100)
            val cleanEmail = email.trim().take(120).ifBlank { "borrower@crestlend.app" }
            val cleanKycId = KycValidationEngine.maskIdentityNumber(submission.kycIdMasked)
            val cleanPhone = KycValidationEngine.maskPhoneNumber(submission.phoneMasked)
            val cleanDob = submission.dateOfBirth.trim()
            val cleanAddress1 = submission.addressLine1.trim().take(120)
            val cleanAddress2 = submission.addressLine2.trim().take(120)
            val cleanCity = submission.city.trim().take(60)
            val cleanState = submission.stateProvince.trim().take(60)
            val cleanPostal = submission.postalCode.trim().uppercase().take(16)
            val cleanEmployer = submission.employerName.trim().take(80)
            val cleanDocs = submission.incomeProofDocuments
                .filter { KycValidationEngine.isValidDocumentMetadata(it) }
                .take(KycValidationEngine.MAX_DOCUMENTS_COUNT)

            require(cleanName.length >= 2) { "Full name must be at least 2 characters." }
            require(submission.monthlyIncomeMinor in 0L..100_000_000_000L) { "Monthly income out of valid bounds." }
            require(submission.monthlyObligationsMinor in 0L..100_000_000_000L) { "Monthly obligations out of valid bounds." }

            val profileRef = db.collection(COL_PROFILES).document(uid)
            docPath = profileRef.path

            val sharedFields = mapOf(
                "fullName" to cleanName,
                "email" to cleanEmail,
                "emailVerified" to emailVerified,
                "otpVerified" to submission.otpVerified,
                "employmentType" to submission.employmentType.code,
                "monthlyIncomeMinor" to submission.monthlyIncomeMinor,
                "monthlyObligationsMinor" to submission.monthlyObligationsMinor,
                "kycIdMasked" to cleanKycId,
                "kycStatus" to kycStatus.code,
                "consentBureauPull" to submission.consentBureauPull,
                "consentKfsTerms" to submission.consentKfsTerms,
                "consentPrivacyPolicy" to submission.consentPrivacyPolicy,
                "currencyCode" to submission.currencyRegion.code,
                "themePreset" to submission.themePreset.code,
                "dateOfBirth" to cleanDob,
                "idDocumentType" to submission.idDocumentType.code,
                "phoneMasked" to cleanPhone,
                "addressLine1" to cleanAddress1,
                "addressLine2" to cleanAddress2,
                "city" to cleanCity,
                "stateProvince" to cleanState,
                "postalCode" to cleanPostal,
                "countryCode" to submission.country.code,
                "residenceType" to submission.residenceType.code,
                "employerName" to cleanEmployer,
                "incomeProofDocuments" to cleanDocs.map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            if (existingProfile == null) {
                batch.set(
                    profileRef,
                    sharedFields + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(profileRef, sharedFields)
            }

            // Persist new income proof documents atomically into /kyc_documents/{docId}
            val existingDocIds = existingProfile?.incomeProofDocuments?.map { it.docId }?.toSet().orEmpty()
            val incomingDocIds = cleanDocs.map { it.docId }.toSet()

            cleanDocs.forEach { doc ->
                if (doc.docId !in existingDocIds) {
                    val safeDocId = sanitizeKey(doc.docId)
                    val kycDocRef = db.collection(COL_KYC_DOCUMENTS).document(safeDocId)
                    docPath = kycDocRef.path
                    batch.set(
                        kycDocRef,
                        mapOf(
                            "userId" to uid,
                            "docType" to doc.docTypeEnum.code,
                            "fileName" to doc.fileName.trim().take(140),
                            "mimeType" to doc.mimeType.trim().take(80),
                            "fileSizeBytes" to doc.fileSizeBytes.coerceIn(0L, KycValidationEngine.MAX_DOCUMENT_BYTES),
                            "sha256Digest" to doc.sha256Digest.lowercase(),
                            "referenceNumber" to doc.referenceNumber.trim().take(64),
                            "verifiedStatus" to if (doc.verifiedStatus == "VERIFIED") "VERIFIED" else "ATTACHED",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Delete any previously stored documents that the borrower removed in the wizard
            (existingDocIds - incomingDocIds).forEach { removedId ->
                if (removedId.isNotBlank()) {
                    batch.delete(db.collection(COL_KYC_DOCUMENTS).document(sanitizeKey(removedId)))
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- LOAN APPLICATION SUBMISSION (IDEMPOTENT) ---

    suspend fun submitLoanApplication(
        profile: BorrowerProfile?,
        product: LoanProductType,
        currency: CurrencyRegion,
        principalMinor: Long,
        tenureMonths: Int,
        annualRateBps: Int,
        rawIdempotencyKey: String
    ): Result<IdempotentOutcome<String>> {
        var docPath = COL_LOANS
        return try {
            val uid = requireUserId()
            val idemKey = sanitizeKey(rawIdempotencyKey)
            val idemDocId = "${uid}_${idemKey}"
            val idemRef = db.collection(COL_IDEMPOTENCY).document(idemDocId)
            docPath = idemRef.path

            val existingIdem = idemRef.get().await()
            if (existingIdem.exists()) {
                val existingLoanId = existingIdem.getString("loanId").orEmpty()
                return Result.success(
                    IdempotentOutcome.DuplicateReplay(
                        idempotencyKey = idemKey,
                        existingLoanId = existingLoanId,
                        message = "Idempotency key $idemKey already processed for loan $existingLoanId."
                    )
                )
            }

            val clampedPrincipal = principalMinor.coerceIn(
                product.minPrincipalMinor(currency),
                product.maxPrincipalMinor(currency)
            )
            val clampedRate = annualRateBps.coerceIn(product.minRateBps, product.maxRateBps)
            val clampedTenure = tenureMonths.coerceIn(product.minTenureMonths, product.maxTenureMonths)

            val quote = FinancialMathEngine.calculateLoanQuote(
                principalMinor = clampedPrincipal,
                tenureMonths = clampedTenure,
                annualRateBps = clampedRate,
                processingFeeBps = product.processingFeeBps
            )

            val initialStatus = if (profile?.kycStatusEnum == KycStatus.VERIFIED && profile.allConsentsGranted) {
                LoanStatus.KYC_PENDING
            } else {
                LoanStatus.DRAFT
            }

            val loanId = "LN_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val loanRef = db.collection(COL_LOANS).document(loanId)
            docPath = loanRef.path

            val history = listOf(
                LoanStateMachine.createTransitionLog(
                    from = null,
                    to = initialStatus,
                    actor = "BORROWER",
                    note = "Application submitted (${product.label}) with Idempotency-Key $idemKey"
                ).toMap()
            )

            val loanPayload = mapOf(
                "userId" to uid,
                "productType" to product.code,
                "currencyCode" to currency.code,
                "principalMinor" to quote.principalMinor,
                "approvedPrincipalMinor" to 0L,
                "tenureMonths" to quote.tenureMonths,
                "annualRateBps" to quote.annualRateBps,
                "aprBps" to quote.effectiveAprBps,
                "processingFeeMinor" to quote.processingFeeMinor,
                "emiMinor" to quote.emiMinor,
                "totalInterestMinor" to quote.totalInterestMinor,
                "totalPayableMinor" to quote.totalPayableIncludingFeesMinor,
                "remainingPrincipalMinor" to quote.principalMinor,
                "paidInstallmentsCount" to 0,
                "status" to initialStatus.code,
                "underwritingScore" to 0,
                "creditGrade" to CreditGrade.PENDING.code,
                "reasonCodes" to emptyList<String>(),
                "statusHistory" to history,
                "installments" to quote.schedule.map { it.toMap() },
                "idempotencyKey" to idemKey,
                "coolingOffHours" to currency.coolingOffHours,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val idemPayload = mapOf(
                "userId" to uid,
                "operationType" to IdempotencyOperationType.APPLICATION.code,
                "idempotencyKey" to idemKey,
                "loanId" to loanId,
                "amountMinor" to quote.principalMinor,
                "status" to "PROCESSED",
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(loanRef, loanPayload)
            batch.set(idemRef, idemPayload)
            batch.commit().await()

            Result.success(IdempotentOutcome.Processed(loanId, idemKey))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- UNDERWRITING & DECISIONING ---

    suspend fun runUnderwriting(
        loan: LoanApplication,
        profile: BorrowerProfile,
        actor: String = "UNDERWRITING_ENGINE"
    ): Result<UnderwritingDecision> {
        val docPath = "$COL_LOANS/${loan.id}"
        return try {
            requireUserId()
            require(loan.id.isNotBlank()) { "Loan ID cannot be blank" }
            val current = loan.statusEnum

            // Validate step 1: DRAFT/KYC_PENDING -> UNDERWRITING
            if (current != LoanStatus.UNDERWRITING) {
                LoanStateMachine.validateTransition(current, LoanStatus.UNDERWRITING).getOrThrow()
            }

            val decision = UnderwritingEngine.evaluate(
                profile = profile,
                product = loan.productEnum,
                currency = loan.currencyRegion,
                requestedPrincipalMinor = loan.principalMinor,
                tenureMonths = loan.tenureMonths,
                requestedRateBps = loan.annualRateBps
            )

            val history = loan.statusHistory.toMutableList()
            if (current != LoanStatus.UNDERWRITING) {
                history.add(
                    LoanStateMachine.createTransitionLog(
                        from = current,
                        to = LoanStatus.UNDERWRITING,
                        actor = actor,
                        note = "Entered deterministic underwriting evaluation"
                    )
                )
            }

            val targetStatus = if (decision.approved) LoanStatus.APPROVED else LoanStatus.KYC_PENDING
            LoanStateMachine.validateTransition(LoanStatus.UNDERWRITING, targetStatus).getOrThrow()

            val effectivePrincipal = if (decision.approved) decision.approvedPrincipalMinor else loan.principalMinor
            val updatedQuote = FinancialMathEngine.calculateLoanQuote(
                principalMinor = effectivePrincipal,
                tenureMonths = loan.tenureMonths,
                annualRateBps = decision.offeredRateBps,
                processingFeeBps = loan.productEnum.processingFeeBps
            )

            history.add(
                LoanStateMachine.createTransitionLog(
                    from = LoanStatus.UNDERWRITING,
                    to = targetStatus,
                    actor = actor,
                    note = if (decision.approved) {
                        "Approved Grade ${decision.creditGrade.code} (Score ${decision.score}, DTI ${FinancialMathEngine.formatBps(decision.dtiBps)})"
                    } else {
                        "Returned to KYC/Review: ${decision.reasonCodes.joinToString(", ")}"
                    }
                )
            )

            // Firestore rules evaluate single-step transition from existing -> incoming
            val docRef = db.collection(COL_LOANS).document(loan.id)
            if (current != LoanStatus.UNDERWRITING) {
                docRef.update(
                    mapOf(
                        "status" to LoanStatus.UNDERWRITING.code,
                        "statusHistory" to history.dropLast(1).map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            docRef.update(
                mapOf(
                    "status" to targetStatus.code,
                    "approvedPrincipalMinor" to decision.approvedPrincipalMinor,
                    "annualRateBps" to updatedQuote.annualRateBps,
                    "aprBps" to updatedQuote.effectiveAprBps,
                    "processingFeeMinor" to updatedQuote.processingFeeMinor,
                    "emiMinor" to updatedQuote.emiMinor,
                    "totalInterestMinor" to updatedQuote.totalInterestMinor,
                    "totalPayableMinor" to updatedQuote.totalPayableIncludingFeesMinor,
                    "remainingPrincipalMinor" to updatedQuote.principalMinor,
                    "underwritingScore" to decision.score,
                    "creditGrade" to decision.creditGrade.code,
                    "reasonCodes" to decision.reasonCodes.take(15),
                    "statusHistory" to history.takeLast(30).map { it.toMap() },
                    "installments" to updatedQuote.schedule.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(decision)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- DISBURSEMENT & DOUBLE-ENTRY LEDGER (IDEMPOTENT) ---

    suspend fun disburseLoan(
        loan: LoanApplication,
        rawIdempotencyKey: String,
        actor: String = "OPS_TREASURY"
    ): Result<IdempotentOutcome<Unit>> {
        var docPath = "$COL_LOANS/${loan.id}"
        return try {
            requireUserId()
            val ownerUid = loan.userId
            val idemKey = sanitizeKey(rawIdempotencyKey)
            val idemDocId = "${ownerUid}_${idemKey}"
            val idemRef = db.collection(COL_IDEMPOTENCY).document(idemDocId)
            docPath = idemRef.path

            val existingIdem = idemRef.get().await()
            if (existingIdem.exists()) {
                return Result.success(
                    IdempotentOutcome.DuplicateReplay(
                        idempotencyKey = idemKey,
                        existingLoanId = loan.id,
                        message = "Disbursement key $idemKey already executed; duplicate disbursement blocked."
                    )
                )
            }

            val current = loan.statusEnum
            LoanStateMachine.validateTransition(current, LoanStatus.DISBURSED).getOrThrow()
            LoanStateMachine.validateTransition(LoanStatus.DISBURSED, LoanStatus.ACTIVE).getOrThrow()

            val principalToDisburse = if (loan.approvedPrincipalMinor > 0L) {
                loan.approvedPrincipalMinor
            } else {
                loan.principalMinor
            }

            val docRef = db.collection(COL_LOANS).document(loan.id)
            docPath = docRef.path

            val disbursedHistory = (loan.statusHistory + LoanStateMachine.createTransitionLog(
                from = current,
                to = LoanStatus.DISBURSED,
                actor = actor,
                note = "Direct lender disbursement posted (Idempotency-Key $idemKey)"
            )).takeLast(30)

            val txnGroupId = "TXN_DISB_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val postings = DoubleEntryLedgerEngine.buildDisbursementPostings(
                principalMinor = principalToDisburse,
                processingFeeMinor = loan.processingFeeMinor,
                loanId = loan.id
            )

            // Step 1: Atomic batch APPROVED -> DISBURSED + balanced ledger postings + idempotency key
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "status" to LoanStatus.DISBURSED.code,
                    "statusHistory" to disbursedHistory.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            postings.forEachIndexed { idx, spec ->
                val entryId = "LED_${txnGroupId}_${idx + 1}"
                val entryRef = db.collection(COL_LEDGER).document(entryId)
                batch.set(
                    entryRef,
                    mapOf(
                        "userId" to ownerUid,
                        "loanId" to loan.id,
                        "transactionGroupId" to txnGroupId,
                        "idempotencyKey" to idemKey,
                        "entryType" to spec.entryType.code,
                        "debitAccount" to spec.debitAccount,
                        "creditAccount" to spec.creditAccount,
                        "amountMinor" to spec.amountMinor,
                        "currencyCode" to loan.currencyCode,
                        "note" to spec.note.take(240),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                idemRef,
                mapOf(
                    "userId" to ownerUid,
                    "operationType" to IdempotencyOperationType.DISBURSEMENT.code,
                    "idempotencyKey" to idemKey,
                    "loanId" to loan.id,
                    "amountMinor" to principalToDisburse,
                    "status" to "PROCESSED",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Step 2: Transition DISBURSED -> ACTIVE repayment schedule
            val activeHistory = (disbursedHistory + LoanStateMachine.createTransitionLog(
                from = LoanStatus.DISBURSED,
                to = LoanStatus.ACTIVE,
                actor = "SCHEDULER",
                note = "EMI repayment schedule activated (${loan.tenureMonths} installments)"
            )).takeLast(30)

            docRef.update(
                mapOf(
                    "status" to LoanStatus.ACTIVE.code,
                    "statusHistory" to activeHistory.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(IdempotentOutcome.Processed(Unit, idemKey))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- EMI REPAYMENT & PAYMENT WEBHOOK (STRICT IDEMPOTENCY) ---

    suspend fun recordRepayment(
        loan: LoanApplication,
        rawIdempotencyKey: String,
        operationType: IdempotencyOperationType = IdempotencyOperationType.REPAYMENT,
        sourceLabel: String = "UPI_AUTOPAY"
    ): Result<IdempotentOutcome<LoanStatus>> {
        var docPath = "$COL_LOANS/${loan.id}"
        return try {
            requireUserId()
            val ownerUid = loan.userId
            val idemKey = sanitizeKey(rawIdempotencyKey)
            val idemDocId = "${ownerUid}_${idemKey}"
            val idemRef = db.collection(COL_IDEMPOTENCY).document(idemDocId)
            docPath = idemRef.path

            val existingIdem = idemRef.get().await()
            if (existingIdem.exists()) {
                return Result.success(
                    IdempotentOutcome.DuplicateReplay(
                        idempotencyKey = idemKey,
                        existingLoanId = loan.id,
                        message = "Duplicate ${operationType.code} with key $idemKey ignored safely — ledger not double-credited."
                    )
                )
            }

            require(loan.statusEnum == LoanStatus.ACTIVE) {
                "Repayments are only permitted on ACTIVE loans (current: ${loan.status})."
            }

            val nextIndex = loan.installments.indexOfFirst { it.status != "PAID" }
            require(nextIndex >= 0) { "All installments are already paid." }

            val targetInstallment = loan.installments[nextIndex]
            val updatedInstallments = loan.installments.toMutableList()
            updatedInstallments[nextIndex] = targetInstallment.copy(status = "PAID")

            val newRemaining = (loan.remainingPrincipalMinor - targetInstallment.principalComponentMinor)
                .coerceAtLeast(0L)
            val newPaidCount = loan.paidInstallmentsCount + 1
            val allPaid = updatedInstallments.all { it.status == "PAID" } || newRemaining == 0L
            val nextStatus = if (allPaid) LoanStatus.CLOSED else LoanStatus.ACTIVE

            LoanStateMachine.validateTransition(loan.statusEnum, nextStatus).getOrThrow()

            val updatedHistory = (loan.statusHistory + LoanStateMachine.createTransitionLog(
                from = loan.statusEnum,
                to = nextStatus,
                actor = sourceLabel,
                note = if (allPaid) {
                    "Final EMI #${targetInstallment.installmentNumber} settled ($idemKey) — Loan CLOSED"
                } else {
                    "EMI #${targetInstallment.installmentNumber} settled via $sourceLabel ($idemKey)"
                }
            )).takeLast(30)

            val txnGroupId = "TXN_REP_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val postings = DoubleEntryLedgerEngine.buildRepaymentPostings(
                installment = targetInstallment,
                loanId = loan.id,
                sourceLabel = sourceLabel
            )

            val loanRef = db.collection(COL_LOANS).document(loan.id)
            docPath = loanRef.path

            val batch = db.batch()
            batch.update(
                loanRef,
                mapOf(
                    "status" to nextStatus.code,
                    "remainingPrincipalMinor" to if (allPaid) 0L else newRemaining,
                    "paidInstallmentsCount" to newPaidCount,
                    "statusHistory" to updatedHistory.map { it.toMap() },
                    "installments" to updatedInstallments.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            postings.forEachIndexed { idx, spec ->
                val entryId = "LED_${txnGroupId}_${idx + 1}"
                val entryRef = db.collection(COL_LEDGER).document(entryId)
                batch.set(
                    entryRef,
                    mapOf(
                        "userId" to ownerUid,
                        "loanId" to loan.id,
                        "transactionGroupId" to txnGroupId,
                        "idempotencyKey" to idemKey,
                        "entryType" to spec.entryType.code,
                        "debitAccount" to spec.debitAccount,
                        "creditAccount" to spec.creditAccount,
                        "amountMinor" to spec.amountMinor,
                        "currencyCode" to loan.currencyCode,
                        "note" to spec.note.take(240),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                idemRef,
                mapOf(
                    "userId" to ownerUid,
                    "operationType" to operationType.code,
                    "idempotencyKey" to idemKey,
                    "loanId" to loan.id,
                    "amountMinor" to targetInstallment.emiMinor,
                    "status" to "PROCESSED",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(IdempotentOutcome.Processed(nextStatus, idemKey))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- COOLING-OFF EXIT & DEFAULT TRANSITION ---

    suspend fun exerciseCoolingOffExit(
        loan: LoanApplication,
        rawIdempotencyKey: String
    ): Result<IdempotentOutcome<Unit>> {
        var docPath = "$COL_LOANS/${loan.id}"
        return try {
            requireUserId()
            val ownerUid = loan.userId
            val idemKey = sanitizeKey(rawIdempotencyKey)
            val idemDocId = "${ownerUid}_${idemKey}"
            val idemRef = db.collection(COL_IDEMPOTENCY).document(idemDocId)
            docPath = idemRef.path

            if (idemRef.get().await().exists()) {
                return Result.success(
                    IdempotentOutcome.DuplicateReplay(
                        idempotencyKey = idemKey,
                        existingLoanId = loan.id,
                        message = "Cooling-off exit key $idemKey already processed."
                    )
                )
            }

            LoanStateMachine.validateTransition(loan.statusEnum, LoanStatus.CLOSED).getOrThrow()

            val updatedInstallments = loan.installments.map { it.copy(status = "WAIVED_COOLING_OFF") }
            val updatedHistory = (loan.statusHistory + LoanStateMachine.createTransitionLog(
                from = loan.statusEnum,
                to = LoanStatus.CLOSED,
                actor = "BORROWER",
                note = "Exercised ${loan.coolingOffHours}h regulatory cooling-off exit (zero penalty)"
            )).takeLast(30)

            val txnGroupId = "TXN_COOL_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val postings = DoubleEntryLedgerEngine.buildCoolingOffReversalPostings(
                remainingPrincipalMinor = loan.remainingPrincipalMinor,
                loanId = loan.id
            )

            val loanRef = db.collection(COL_LOANS).document(loan.id)
            docPath = loanRef.path

            val batch = db.batch()
            batch.update(
                loanRef,
                mapOf(
                    "status" to LoanStatus.CLOSED.code,
                    "remainingPrincipalMinor" to 0L,
                    "statusHistory" to updatedHistory.map { it.toMap() },
                    "installments" to updatedInstallments.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            postings.forEachIndexed { idx, spec ->
                val entryRef = db.collection(COL_LEDGER).document("LED_${txnGroupId}_${idx + 1}")
                batch.set(
                    entryRef,
                    mapOf(
                        "userId" to ownerUid,
                        "loanId" to loan.id,
                        "transactionGroupId" to txnGroupId,
                        "idempotencyKey" to idemKey,
                        "entryType" to spec.entryType.code,
                        "debitAccount" to spec.debitAccount,
                        "creditAccount" to spec.creditAccount,
                        "amountMinor" to spec.amountMinor,
                        "currencyCode" to loan.currencyCode,
                        "note" to spec.note.take(240),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                idemRef,
                mapOf(
                    "userId" to ownerUid,
                    "operationType" to IdempotencyOperationType.COOLING_OFF.code,
                    "idempotencyKey" to idemKey,
                    "loanId" to loan.id,
                    "amountMinor" to loan.remainingPrincipalMinor,
                    "status" to "PROCESSED",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(IdempotentOutcome.Processed(Unit, idemKey))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markLoanDefaulted(loan: LoanApplication, actor: String = "OPS_RISK"): Result<Unit> {
        val docPath = "$COL_LOANS/${loan.id}"
        return try {
            requireUserId()
            LoanStateMachine.validateTransition(loan.statusEnum, LoanStatus.DEFAULTED).getOrThrow()
            val updatedHistory = (loan.statusHistory + LoanStateMachine.createTransitionLog(
                from = loan.statusEnum,
                to = LoanStatus.DEFAULTED,
                actor = actor,
                note = "Classified as DEFAULTED (NPA) after missed payment threshold"
            )).takeLast(30)

            db.collection(COL_LOANS).document(loan.id).update(
                mapOf(
                    "status" to LoanStatus.DEFAULTED.code,
                    "statusHistory" to updatedHistory.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Direct status lookup endpoint returning a live validated LoanStatusTrackingSnapshot by Loan ID.
     */
    suspend fun fetchLoanStatusById(loanId: String): Result<LoanStatusTrackingSnapshot> {
        val cleanId = loanId.trim()
        val docPath = "$COL_LOANS/$cleanId"
        return try {
            requireUserId()
            require(cleanId.isNotBlank()) { "Enter a valid Loan ID (e.g. LN_...)" }
            val snap = db.collection(COL_LOANS).document(cleanId).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Loan $cleanId not found."))
            }
            val loan = snap.toObject(LoanApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to decode loan $cleanId"))
            Result.success(LoanStatusTrackingService.getApplicationStatus(loan))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_PROFILES = "borrower_profiles"
        const val COL_KYC_DOCUMENTS = "kyc_documents"
        const val COL_LOANS = "loan_applications"
        const val COL_LEDGER = "ledger_entries"
        const val COL_IDEMPOTENCY = "idempotency_keys"
    }
}
