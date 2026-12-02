const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_borrower_1";
const BOB_UID = "bob_borrower_2";
const ADMIN_UID = "admin_operator_1";
const ADMIN_EMAIL = "creatergame31@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    fullName: "Aarav Sharma",
    email: "aarav@example.com",
    emailVerified: true,
    otpVerified: true,
    employmentType: "SALARIED",
    monthlyIncomeMinor: 15000000,
    monthlyObligationsMinor: 2500000,
    kycIdMasked: "ABCDE****F",
    kycStatus: "VERIFIED",
    consentBureauPull: true,
    consentKfsTerms: true,
    consentPrivacyPolicy: true,
    currencyCode: "INR",
    themePreset: "EMERALD_SLATE",
    dateOfBirth: "1994-06-15",
    idDocumentType: "PAN",
    phoneMasked: "+91 ••••••4321",
    addressLine1: "42 MG Road, Indiranagar",
    addressLine2: "Apt 4B",
    city: "Bengaluru",
    stateProvince: "Karnataka",
    postalCode: "560038",
    countryCode: "IN",
    residenceType: "RENTED",
    employerName: "CrestTech Systems Pvt Ltd",
    incomeProofDocuments: [
      {
        docId: "KYC_DOC_001",
        docType: "PAYSLIP",
        fileName: "nov_2026_payslip.pdf",
        mimeType: "application/pdf",
        fileSizeBytes: 245120,
        sha256Digest: "a".repeat(64),
        referenceNumber: "PAY-2026-11",
        verifiedStatus: "ATTACHED",
        uploadedAtEpochMs: Date.now() - 2000,
      },
    ],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLoan(uid, status, ts, idemKey = "idem_loan_0001") {
  return {
    userId: uid,
    productType: "PERSONAL",
    currencyCode: "INR",
    principalMinor: 10000000,
    approvedPrincipalMinor: 0,
    tenureMonths: 12,
    annualRateBps: 1250,
    aprBps: 1410,
    processingFeeMinor: 200000,
    emiMinor: 890829,
    totalInterestMinor: 689948,
    totalPayableMinor: 10889948,
    remainingPrincipalMinor: 10000000,
    paidInstallmentsCount: 0,
    status,
    underwritingScore: 0,
    creditGrade: "PENDING",
    reasonCodes: [],
    statusHistory: [
      {
        fromStatus: "NONE",
        toStatus: status,
        actor: "BORROWER",
        note: "Application initialized",
        timestampEpochMs: Date.now() - 1000,
      },
    ],
    installments: [
      {
        installmentNumber: 1,
        dueDateLabel: "Month 1",
        openingPrincipalMinor: 10000000,
        principalComponentMinor: 786662,
        interestComponentMinor: 104167,
        emiMinor: 890829,
        closingPrincipalMinor: 9213338,
        status: "PENDING",
      },
    ],
    idempotencyKey: idemKey,
    coolingOffHours: 72,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("borrower_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("loan_applications").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("ledger_entries").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("borrower_profiles").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
});

test("Borrower profile: owner create & partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("borrower_profiles").doc(ALICE_UID).set(validProfile(ALICE_UID, ts))
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("borrower_profiles").doc(ALICE_UID).update({
      monthlyIncomeMinor: 18000000,
      themePreset: "MIDNIGHT_TEAL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("borrower_profiles").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("borrower_profiles").doc(ALICE_UID).update({
      fullName: "Tampered Time",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("borrower_profiles").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("borrower_profiles").doc(ALICE_UID).update({
      fullName: "Bob Hijack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Loan application: create, validated state transitions, terminal lock, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  // Cannot create directly in APPROVED or DISBURSED
  await assertFails(
    aliceDb.collection("loan_applications").doc("loan_bad_state").set(validLoan(ALICE_UID, "APPROVED", ts, "idem_bad_0001"))
  );

  // Cannot inject @DocumentId `id` field
  await assertFails(
    aliceDb.collection("loan_applications").doc("loan_extra_id").set({
      id: "loan_extra_id",
      ...validLoan(ALICE_UID, "KYC_PENDING", ts, "idem_extra_0001"),
    })
  );

  // Valid create in KYC_PENDING
  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_1").set(validLoan(ALICE_UID, "KYC_PENDING", ts, "idem_loan_0001"))
  );

  // Valid transition: KYC_PENDING -> UNDERWRITING
  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "UNDERWRITING",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Illegal state shortcut: UNDERWRITING -> DISBURSED fails
  await assertFails(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "DISBURSED",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Valid transition: UNDERWRITING -> APPROVED -> DISBURSED -> ACTIVE -> CLOSED
  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "APPROVED",
      approvedPrincipalMinor: 10000000,
      underwritingScore: 760,
      creditGrade: "A",
      reasonCodes: ["KYC_VERIFIED", "DTI_WITHIN_LIMIT"],
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "DISBURSED",
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "CLOSED",
      remainingPrincipalMinor: 0,
      paidInstallmentsCount: 12,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: CLOSED cannot be reopened by borrower
  await assertFails(
    aliceDb.collection("loan_applications").doc("loan_1").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Scoped query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("loan_applications").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("loan_applications").get());
  await assertFails(bobDb.collection("loan_applications").doc("loan_1").get());
});

test("Ledger entries and idempotency keys are strictly append-only and isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_ledger_1").set(validLoan(ALICE_UID, "DRAFT", ts, "idem_l_0001"))
  );

  // Orphan ledger entry for non-existent loan fails
  await assertFails(
    aliceDb.collection("ledger_entries").doc("led_orphan").set({
      userId: ALICE_UID,
      loanId: "non_existent_loan",
      transactionGroupId: "txn_1",
      idempotencyKey: "idem_disb_0001",
      entryType: "DISBURSEMENT",
      debitAccount: "LOAN_RECEIVABLE",
      creditAccount: "DISBURSEMENT_CLEARING",
      amountMinor: 10000000,
      currencyCode: "INR",
      note: "Orphan disbursement",
      createdAt: ts,
    })
  );

  // Valid ledger entry succeeds
  await assertSucceeds(
    aliceDb.collection("ledger_entries").doc("led_1").set({
      userId: ALICE_UID,
      loanId: "loan_ledger_1",
      transactionGroupId: "txn_1",
      idempotencyKey: "idem_disb_0001",
      entryType: "DISBURSEMENT",
      debitAccount: "LOAN_RECEIVABLE",
      creditAccount: "DISBURSEMENT_CLEARING",
      amountMinor: 10000000,
      currencyCode: "INR",
      note: "Loan disbursement",
      createdAt: ts,
    })
  );

  // Ledger entries cannot be modified or deleted
  await assertFails(aliceDb.collection("ledger_entries").doc("led_1").update({ amountMinor: 1 }));
  await assertFails(aliceDb.collection("ledger_entries").doc("led_1").delete());

  // Idempotency key get before create (allowed for owner prefix) & create
  const keyDocId = `${ALICE_UID}_idem_disb_0001`;
  await assertSucceeds(aliceDb.collection("idempotency_keys").doc(keyDocId).get());
  await assertFails(bobDb.collection("idempotency_keys").doc(keyDocId).get());

  await assertSucceeds(
    aliceDb.collection("idempotency_keys").doc(keyDocId).set({
      userId: ALICE_UID,
      operationType: "DISBURSEMENT",
      idempotencyKey: "idem_disb_0001",
      loanId: "loan_ledger_1",
      amountMinor: 10000000,
      status: "PROCESSED",
      createdAt: ts,
    })
  );

  // Idempotency key cannot be mutated or deleted once written
  await assertFails(
    aliceDb.collection("idempotency_keys").doc(keyDocId).update({ amountMinor: 500 })
  );
  await assertFails(aliceDb.collection("idempotency_keys").doc(keyDocId).delete());
});

test("Admin email spoofing test: unverified admin email is rejected; verified admin succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("loan_admin_test").set(validLoan(ALICE_UID, "KYC_PENDING", ts, "idem_adm_0001"))
  );

  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofedAdminDb.collection("loan_applications").doc("loan_admin_test").get());

  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(verifiedAdminDb.collection("loan_applications").doc("loan_admin_test").get());
  await assertSucceeds(verifiedAdminDb.collection("loan_applications").get());
});

test("KYC income proof documents: owner create/list/delete succeed; update, bad hash, and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  const validDoc = {
    userId: ALICE_UID,
    docType: "PAYSLIP",
    fileName: "nov_2026_payslip.pdf",
    mimeType: "application/pdf",
    fileSizeBytes: 245120,
    sha256Digest: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    referenceNumber: "PAY-2026-11",
    verifiedStatus: "ATTACHED",
    createdAt: ts,
  };

  // Valid create and scoped list succeed
  await assertSucceeds(aliceDb.collection("kyc_documents").doc("KYC_DOC_1").set(validDoc));
  await assertSucceeds(aliceDb.collection("kyc_documents").where("userId", "==", ALICE_UID).get());

  // Unfiltered list fails for non-admin
  await assertFails(aliceDb.collection("kyc_documents").get());

  // Invalid SHA-256 hash rejected
  await assertFails(
    aliceDb.collection("kyc_documents").doc("KYC_DOC_BAD").set({
      ...validDoc,
      sha256Digest: "not_a_valid_sha256",
    })
  );

  // Oversized file (>10 MB) rejected
  await assertFails(
    aliceDb.collection("kyc_documents").doc("KYC_DOC_BIG").set({
      ...validDoc,
      fileSizeBytes: 15 * 1024 * 1024,
    })
  );

  // Immutable once written (update fails)
  await assertFails(
    aliceDb.collection("kyc_documents").doc("KYC_DOC_1").update({ verifiedStatus: "VERIFIED" })
  );

  // Cross-user read & delete rejected
  await assertFails(bobDb.collection("kyc_documents").doc("KYC_DOC_1").get());
  await assertFails(bobDb.collection("kyc_documents").doc("KYC_DOC_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("kyc_documents").doc("KYC_DOC_1").delete());
});
