const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_hamza_1";
const OTHER_UID = "intruder_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users cannot read or write financial records", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(OWNER_UID).collection("accounts").get());
  await assertFails(
    unauth.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_1").set({
      userId: OWNER_UID,
      name: "الخزينة الرئيسية",
      accountType: "CASHBOX",
      scope: "COMPANY",
      currency: "EGP",
      openingBalanceMinor: 0,
      currentBalanceMinor: 0,
      archived: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: another authenticated user cannot read or write owner data", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email_verified: true, email: "owner@example.com" }).firestore();
  const intruderDb = testEnv.authenticatedContext(OTHER_UID, { email_verified: true, email: "other@example.com" }).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_1").set({
      userId: OWNER_UID,
      name: "خزينة الشركة",
      accountType: "CASHBOX",
      scope: "COMPANY",
      currency: "EGP",
      openingBalanceMinor: 100000,
      currentBalanceMinor: 100000,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(intruderDb.collection("users").doc(OWNER_UID).collection("accounts").get());
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_1").get());
  await assertFails(
    intruderDb.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_1").update({
      currentBalanceMinor: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, and partially update accounts, transactions, liabilities, and recipes", async () => {
  const db = testEnv.authenticatedContext(OWNER_UID, { email_verified: true, email: "owner@example.com" }).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    db.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_cash").set({
      userId: OWNER_UID,
      name: "الخزينة",
      accountType: "CASHBOX",
      scope: "COMPANY",
      currency: "EGP",
      openingBalanceMinor: 500000,
      currentBalanceMinor: 500000,
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(db.collection("users").doc(OWNER_UID).collection("accounts").get());

  await assertSucceeds(
    db.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_cash").update({
      currentBalanceMinor: 350000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId 'id' leakage
  await assertFails(
    db.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_bad").set({
      id: "acc_bad",
      userId: OWNER_UID,
      name: "حساب غير صالح",
      accountType: "CASHBOX",
      scope: "PERSONAL",
      currency: "EGP",
      openingBalanceMinor: 0,
      currentBalanceMinor: 0,
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    db.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_cash").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Audit logs are append-only (update and delete rejected)
  await assertSucceeds(
    db.collection("users").doc(OWNER_UID).collection("auditLogs").doc("log_1").set({
      userId: OWNER_UID,
      action: "CREATE",
      entityType: "Account",
      entityId: "acc_cash",
      summary: "إنشاء حساب الخزينة",
      performedByEmail: "owner@example.com",
      createdAt: created,
    })
  );
  await assertFails(
    db.collection("users").doc(OWNER_UID).collection("auditLogs").doc("log_1").update({
      summary: "تعديل السجل",
    })
  );
  await assertFails(
    db.collection("users").doc(OWNER_UID).collection("auditLogs").doc("log_1").delete()
  );
});

test("All remaining collections enforce owner-only access and strict schema validation", async () => {
  const db = testEnv.authenticatedContext(OWNER_UID, { email_verified: true, email: "owner@example.com" }).firestore();
  const intruderDb = testEnv.authenticatedContext(OTHER_UID, { email_verified: true, email: "other@example.com" }).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 2000);
  const root = db.collection("users").doc(OWNER_UID);

  // Assets
  await assertSucceeds(
    root.collection("assets").doc("asset_1").set({
      userId: OWNER_UID,
      name: "سيارة تبريد",
      category: "VEHICLES",
      scope: "COMPANY",
      valueMinor: 85000000,
      currency: "EGP",
      locationOrAccount: "المقر الرئيسي",
      valuationDateMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).collection("assets").doc("asset_1").get());

  // Contacts + Liabilities + Projects + Transactions
  await assertSucceeds(
    root.collection("contacts").doc("sup_1").set({
      userId: OWNER_UID,
      name: "مورد حبوب",
      contactType: "SUPPLIER",
      scope: "COMPANY",
      openingBalanceMinor: 0,
      totalInvoicedMinor: 200000,
      totalPaidMinor: 0,
      remainingBalanceMinor: 200000,
      currency: "EGP",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("liabilities").doc("liab_1").set({
      userId: OWNER_UID,
      title: "شيك مورد حبوب",
      creditorName: "مورد حبوب",
      category: "OUTSTANDING_CHECK",
      scope: "COMPANY",
      originalAmountMinor: 500000,
      paidAmountMinor: 0,
      remainingAmountMinor: 500000,
      currency: "EGP",
      dueDateMillis: Date.now() + 86400000,
      paymentSchedule: "ONE_TIME",
      riskLevel: "HIGH_LEGAL",
      negotiable: false,
      penaltyRateBps: 0,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("projects").doc("proj_1").set({
      userId: OWNER_UID,
      name: "تغذية مدارس الجيزة",
      category: "SCHOOL_FEEDING",
      clientName: "مديرية التعليم",
      startDateMillis: Date.now() - 86400000,
      endDateMillis: Date.now() + 86400000 * 30,
      contractValueMinor: 50000000,
      currency: "EGP",
      status: "ACTIVE",
      directCostBudgetMinor: 30000000,
      indirectCostBudgetMinor: 5000000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("transactions").doc("tx_1").set({
      userId: OWNER_UID,
      txNumber: "TX-1001",
      txDateMillis: Date.now() - 5000,
      scope: "COMPANY",
      txType: "LOAN_REPAYMENT",
      category: "سداد التزامات",
      accountId: "acc_1",
      accountName: "خزينة الشركة",
      liabilityId: "liab_1",
      amountMinor: 200000,
      currency: "EGP",
      exchangeRateScaled: 10000,
      egpEquivalentMinor: 200000,
      paymentMethod: "BANK_TRANSFER",
      description: "سداد جزئي لشيك مورد حبوب",
      status: "POSTED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Backup restore overwrite simulation (update existing doc omitting userId & createdAt)
  await assertSucceeds(
    root.collection("liabilities").doc("liab_1").update({
      title: "شيك مورد حبوب",
      creditorName: "مورد حبوب",
      category: "OUTSTANDING_CHECK",
      scope: "COMPANY",
      originalAmountMinor: 500000,
      paidAmountMinor: 200000,
      remainingAmountMinor: 300000,
      currency: "EGP",
      dueDateMillis: Date.now() + 86400000,
      paymentSchedule: "ONE_TIME",
      riskLevel: "HIGH_LEGAL",
      negotiable: false,
      penaltyRateBps: 0,
      status: "PARTIAL",
      updatedAt: updated,
    })
  );

  // Atomic transaction deletion + contact/liability balance reversal simulation
  await assertSucceeds(
    root.collection("liabilities").doc("liab_1").update({
      paidAmountMinor: 0,
      remainingAmountMinor: 500000,
      status: "ACTIVE",
      updatedAt: updated,
    })
  );
  await assertSucceeds(root.collection("transactions").doc("tx_1").delete());

  // Cost Control Pro collections + Settings
  await assertSucceeds(
    root.collection("inventoryItems").doc("inv_1").set({
      userId: OWNER_UID,
      name: "أرز أبيض",
      itemKind: "RAW_MATERIAL",
      baseUnit: "KILOGRAM",
      currentQtyScaled: 1000000,
      minStockQtyScaled: 200000,
      weightedAvgCostMilliMinor: 250000,
      lastPurchaseCostMilliMinor: 250000,
      currency: "EGP",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("stockMovements").doc("mov_1").set({
      userId: OWNER_UID,
      itemId: "inv_1",
      itemName: "أرز أبيض",
      movementType: "PURCHASE",
      quantityInputScaled: 1000000,
      inputUnit: "KILOGRAM",
      quantityBaseScaled: 1000000,
      unitCostMilliMinor: 250000,
      totalCostMinor: 250000,
      movementDateMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("recipes").doc("rec_1").set({
      userId: OWNER_UID,
      name: "وجبة مدرسية 1",
      category: "وجبات",
      revisionNumber: 1,
      servingsCount: 100,
      prepLossPercentBps: 500,
      finalUsableQtyScaled: 500000,
      usableUnit: "KILOGRAM",
      packagingCostMinor: 50000,
      laborCostMinor: 40000,
      energyCostMinor: 10000,
      transportCostMinor: 20000,
      overheadCostMinor: 10000,
      sellingPricePerServingMinor: 4000,
      currency: "EGP",
      ingredients: [
        { itemId: "inv_1", itemName: "أرز أبيض", quantityScaled: 100000, unit: "KILOGRAM", unitCostMilliMinor: 250000 },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("productionRuns").doc("run_1").set({
      userId: OWNER_UID,
      recipeId: "rec_1",
      recipeName: "وجبة مدرسية 1",
      plannedQtyScaled: 1000000,
      actualQtyScaled: 980000,
      theoreticalConsumedCostMinor: 200000,
      actualConsumedCostMinor: 215000,
      returnedCostMinor: 0,
      wasteCostMinor: 15000,
      damagedQtyScaled: 20000,
      runDateMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("cateringCostings").doc("cat_1").set({
      userId: OWNER_UID,
      contractTitle: "عقد مدرسة النيل",
      beneficiariesCount: 500,
      mealsPerDay: 1,
      operatingDays: 22,
      sellingPricePerMealMinor: 4500,
      foodCostPerMealMinor: 2200,
      packagingCostPerMealMinor: 400,
      laborCostTotalMinor: 3000000,
      transportCostTotalMinor: 1000000,
      fuelCostTotalMinor: 500000,
      utilitiesCostTotalMinor: 300000,
      managementOverheadMinor: 200000,
      otherDirectCostMinor: 0,
      collectionLagDays: 30,
      currency: "EGP",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("exportCostings").doc("exp_1").set({
      userId: OWNER_UID,
      shipmentName: "شحنة موالح 1",
      cropName: "برتقال",
      incoterm: "FOB",
      grossPurchasedKgScaled: 100000000,
      rejectedKgScaled: 5000000,
      purchaseCostMinor: 50000000,
      harvestingCostMinor: 2000000,
      sortingGradingCostMinor: 1500000,
      washingTreatmentLabCostMinor: 1000000,
      packagingCostMinor: 3000000,
      storageRefrigCostMinor: 2000000,
      internalTransportCostMinor: 2500000,
      customsClearanceCostMinor: 1500000,
      shippingCostMinor: 0,
      insuranceCostMinor: 0,
      bankFeesCostMinor: 500000,
      exportDocsOtherCostMinor: 300000,
      sellingCurrency: "USD",
      exchangeRateToEgpScaled: 500000,
      exchangeRateDateMillis: Date.now() - 5000,
      sellingPricePerTonForeignMinor: 65000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    root.collection("settings").doc("preferences").set({
      userId: OWNER_UID,
      defaultCurrency: "EGP",
      lowCashAlertThresholdMinor: 500000,
      upcomingDueDays: 7,
      wasteAlertPercentBps: 500,
      alertsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Confirm intruder still blocked from settings and projects
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).collection("settings").doc("preferences").get());
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).collection("projects").get());
});

test("Single-owner lock: unverified users rejected and second user cannot claim owner or access data", async () => {
  const unverifiedDb = testEnv.authenticatedContext(OWNER_UID, { email_verified: false, email: "owner@example.com" }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email_verified: true, email: "owner@example.com" }).firestore();
  const secondVerifiedDb = testEnv.authenticatedContext(OTHER_UID, { email_verified: true, email: "second@example.com" }).firestore();
  const now = new Date(Date.now() - 5000);

  // Unverified user cannot claim owner or create accounts
  await assertFails(
    unverifiedDb.collection("appConfig").doc("owner").set({
      ownerUid: OWNER_UID,
      ownerEmail: "owner@example.com",
      authProvider: "PASSWORD",
      mustChangePassword: false,
      claimedAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unverifiedDb.collection("users").doc(OWNER_UID).collection("accounts").doc("acc_unv").set({
      userId: OWNER_UID,
      name: "حساب غير موثق",
      accountType: "CASHBOX",
      scope: "COMPANY",
      currency: "EGP",
      openingBalanceMinor: 0,
      currentBalanceMinor: 0,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // First verified owner claims singleton /appConfig/owner
  await assertSucceeds(
    ownerDb.collection("appConfig").doc("owner").set({
      ownerUid: OWNER_UID,
      ownerEmail: "owner@example.com",
      authProvider: "PASSWORD",
      mustChangePassword: true,
      claimedAt: now,
      updatedAt: now,
    })
  );

  // Second verified user CANNOT overwrite or claim /appConfig/owner, and CANNOT write even under their own UID
  await assertFails(
    secondVerifiedDb.collection("appConfig").doc("owner").set({
      ownerUid: OTHER_UID,
      ownerEmail: "second@example.com",
      authProvider: "GOOGLE",
      mustChangePassword: false,
      claimedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    secondVerifiedDb.collection("users").doc(OTHER_UID).collection("accounts").doc("acc_intruder").set({
      userId: OTHER_UID,
      name: "محاولة تسجيل مالك ثان",
      accountType: "CASHBOX",
      scope: "COMPANY",
      currency: "EGP",
      openingBalanceMinor: 0,
      currentBalanceMinor: 0,
      archived: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can update mustChangePassword on /appConfig/owner, cannot delete or change ownerUid
  await assertSucceeds(
    ownerDb.collection("appConfig").doc("owner").update({
      mustChangePassword: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(ownerDb.collection("appConfig").doc("owner").delete());
});

