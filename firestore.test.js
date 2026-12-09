const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_001";
const EMP_UID = "emp_002";
const SUP_UID = "sup_003";
const OUTSIDER_UID = "outsider_999";
const SUPER_ADMIN_EMAIL = "divakaraggala@gmail.com";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedCompanyFixture() {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("companies").doc("cmp_1").set({
      companyName: "Acme Fabrication",
      businessType: "Manufacturing",
      ownerUid: OWNER_UID,
      ownerName: "Owner One",
      employeeCountCap: 250,
      payrollDivisor: 26,
      overtimeMultiplier: 1.5,
      lateGraceMinutes: 15,
      subscriptionPlan: "STARTER_250",
      subscriptionStatus: "ACTIVE",
      inviteCode: "DRW-1234",
      managerUids: [OWNER_UID],
      memberUids: [OWNER_UID, EMP_UID],
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("companies").doc("cmp_1").collection("branches").doc("br_1").set({
      companyId: "cmp_1",
      name: "Head Plant",
      latitude: 12.9716,
      longitude: 77.5946,
      geofenceRadiusMeters: 100,
      requireLiveSelfie: true,
      strictGeofence: true,
      managerUids: [OWNER_UID],
      memberUids: [OWNER_UID, EMP_UID],
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("companies").doc("cmp_1").collection("employees").doc(EMP_UID).set({
      companyId: "cmp_1",
      employeeUid: EMP_UID,
      employeeCode: "EMP-102",
      fullName: "Emp Two",
      email: "emp@acme.com",
      role: "EMPLOYEE",
      branchId: "br_1",
      branchName: "Head Plant",
      monthlySalary: 32000,
      employmentStatus: "ACTIVE",
      managerUids: [OWNER_UID],
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("companies").doc("cmp_1").collection("payslips").doc("slip_1").set({
      companyId: "cmp_1",
      employeeUid: EMP_UID,
      employeeCode: "EMP-102",
      employeeName: "Emp Two",
      monthKey: "2026-12",
      monthLabel: "December 2026",
      grossSalary: 32000,
      netSalary: 29800,
      payrollStatus: "LOCKED_AUTHORIZED",
      managerUids: [OWNER_UID],
      createdAt: past,
      updatedAt: past,
    });
  });
}

test("Unauthenticated users cannot read or write any DreWork collection", async () => {
  await seedCompanyFixture();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("companies").get());
  await assertFails(unauthDb.collection("companies").doc("cmp_1").get());
  await assertFails(unauthDb.collection("user_accounts").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("employee_invites").doc("INV-111111").get());
  await assertFails(unauthDb.collection("telemetry_events").get());
});

test("User accounts prevent role self-escalation and reject ghost fields", async () => {
  const empDb = testEnv.authenticatedContext(EMP_UID, { email: "emp@acme.com", email_verified: true }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(
    empDb.collection("user_accounts").doc(EMP_UID).set({
      userId: EMP_UID,
      displayName: "Emp Two",
      email: "emp@acme.com",
      role: "OWNER",
      companyId: "cmp_1",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    empDb.collection("user_accounts").doc(EMP_UID).set({
      userId: EMP_UID,
      displayName: "Emp Two",
      email: "emp@acme.com",
      role: "UNASSIGNED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    empDb.collection("user_accounts").doc(EMP_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Strict GPS & Selfie Attendance: valid check-in & single check-out succeed; mock GPS & duplicate check-out fail", async () => {
  await seedCompanyFixture();
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(
    empDb.collection("companies").doc("cmp_1").collection("attendance").doc(`${EMP_UID}_2026-12-08`).set({
      companyId: "cmp_1",
      employeeUid: EMP_UID,
      employeeName: "Emp Two",
      branchId: "br_1",
      dateIso: "2026-12-08",
      status: "PRESENT",
      checkInIso: "09:00:00",
      checkInDistanceMeters: 12.0,
      checkInMockDetected: true,
      checkInSelfieThumb: "base64selfiedata",
      managerUids: [OWNER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    empDb.collection("companies").doc("cmp_1").collection("attendance").doc(`${EMP_UID}_2026-12-08`).set({
      companyId: "cmp_1",
      employeeUid: EMP_UID,
      employeeCode: "EMP-102",
      employeeName: "Emp Two",
      branchId: "br_1",
      branchName: "Head Plant",
      shiftName: "General Shift",
      dateIso: "2026-12-08",
      status: "PRESENT",
      checkInIso: "09:00:00",
      checkInLat: 12.9716,
      checkInLng: 77.5946,
      checkInDistanceMeters: 14.2,
      checkInAccuracyMeters: 8.0,
      checkInMockDetected: false,
      checkInSelfieThumb: "valid_base64_thumbnail",
      workedMinutes: 0,
      overtimeMinutes: 0,
      auditTrail: "GPS Verified",
      verifiedBySupervisor: false,
      managerUids: [OWNER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    empDb.collection("companies").doc("cmp_1").collection("attendance").doc(`${EMP_UID}_2026-12-08`).update({
      checkOutIso: "18:05:00",
      checkOutLat: 12.9716,
      checkOutLng: 77.5946,
      checkOutDistanceMeters: 10.0,
      checkOutSelfieThumb: "checkout_thumb_b64",
      workedMinutes: 545,
      overtimeMinutes: 35,
      status: "OVERTIME",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    empDb.collection("companies").doc("cmp_1").collection("attendance").doc(`${EMP_UID}_2026-12-08`).update({
      checkOutIso: "20:00:00",
      workedMinutes: 660,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(
    outsiderDb.collection("companies").doc("cmp_1").collection("attendance").doc(`${EMP_UID}_2026-12-08`).get()
  );
});

test("Client query alignment & Super Admin salary isolation", async () => {
  await seedCompanyFixture();
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("sa_fake", { email: SUPER_ADMIN_EMAIL, email_verified: false }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext("sa_real", { email: SUPER_ADMIN_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(empDb.collection("companies").doc("cmp_1").collection("payslips").where("employeeUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("companies").doc("cmp_1").collection("payslips").get());

  await assertSucceeds(ownerDb.collection("companies").doc("cmp_1").collection("payslips").where("managerUids", "array-contains", OWNER_UID).get());

  await assertFails(unverifiedAdminDb.collection("companies").get());

  await assertSucceeds(verifiedAdminDb.collection("companies").get());
  await assertFails(verifiedAdminDb.collection("companies").doc("cmp_1").collection("payslips").doc("slip_1").get());
  await assertFails(verifiedAdminDb.collection("companies").doc("cmp_1").collection("employees").doc(EMP_UID).get());
});

test("Personal employee invitations: HR issues invite, invited supervisor claims it safely, outsider blocked", async () => {
  await seedCompanyFixture();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "owner@acme.com", email_verified: true }).firestore();
  const supDb = testEnv.authenticatedContext(SUP_UID, { email: "sup@acme.com", email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: "evil@other.com", email_verified: true }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    ownerDb.collection("companies").doc("cmp_1").collection("employees").doc("emp_sup").set({
      companyId: "cmp_1",
      employeeUid: "pending_1234",
      employeeCode: "EMP-301",
      fullName: "Supervisor Lead",
      email: "sup@acme.com",
      role: "SUPERVISOR",
      branchId: "br_1",
      branchName: "Head Plant",
      inviteToken: "INV-SUP301",
      monthlySalary: 45000,
      employmentStatus: "ACTIVE",
      managerUids: [OWNER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("employee_invites").doc("INV-SUP301").set({
      inviteToken: "INV-SUP301",
      companyId: "cmp_1",
      companyName: "Acme Fabrication",
      employeeDocId: "emp_sup",
      invitedEmail: "sup@acme.com",
      fullName: "Supervisor Lead",
      role: "SUPERVISOR",
      branchId: "br_1",
      branchName: "Head Plant",
      status: "PENDING",
      invitedByUid: OWNER_UID,
      managerUids: [OWNER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create initial UNASSIGNED user account for Supervisor
  await assertSucceeds(
    supDb.collection("user_accounts").doc(SUP_UID).set({
      userId: SUP_UID,
      displayName: "Supervisor Lead",
      email: "sup@acme.com",
      role: "UNASSIGNED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invited user discovers their own email invite cleanly
  await assertSucceeds(supDb.collection("employee_invites").where("invitedEmail", "==", "sup@acme.com").get());
  // Outsider cannot list invitations for sup@acme.com
  await assertFails(outsiderDb.collection("employee_invites").where("invitedEmail", "==", "sup@acme.com").get());

  // Join company memberUids + claim pending employee record
  await assertSucceeds(
    supDb.collection("companies").doc("cmp_1").update({
      memberUids: [OWNER_UID, EMP_UID, SUP_UID],
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    supDb.collection("companies").doc("cmp_1").collection("employees").doc("emp_sup").update({
      employeeUid: SUP_UID,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertSucceeds(
    supDb.collection("employee_invites").doc("INV-SUP301").update({
      status: "ACCEPTED",
      acceptedByUid: SUP_UID,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // User account updates to matching SUPERVISOR role (not OWNER!)
  await assertSucceeds(
    supDb.collection("user_accounts").doc(SUP_UID).update({
      companyId: "cmp_1",
      employeeDocId: "emp_sup",
      branchId: "br_1",
      role: "SUPERVISOR",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Self-escalation to OWNER is blocked
  await assertFails(
    supDb.collection("user_accounts").doc(SUP_UID).update({
      role: "OWNER",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("SaaS billing ledger, NEFT payment verification, and telemetry monitoring security", async () => {
  await seedCompanyFixture();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "owner@acme.com", email_verified: true }).firestore();
  const empDb = testEnv.authenticatedContext(EMP_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext("sa_real", { email: SUPER_ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = new Date(Date.now() - 2000);

  // Owner cannot modify SaaS plan catalog; Super Admin can
  await assertFails(
    ownerDb.collection("saas_plans").doc("GROWTH_2500").set({
      planName: "Hacked Plan",
      maxEmployees: 50000,
      monthlyPriceInr: 1,
      featuresSummary: "Free",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("saas_plans").doc("GROWTH_2500").set({
      planName: "Growth 2,500",
      maxEmployees: 2500,
      monthlyPriceInr: 14999,
      featuresSummary: "Up to 2,500 staff",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner creates NEFT pending verification ledger invoice
  await assertSucceeds(
    ownerDb.collection("platform_ledger").doc("inv_001").set({
      companyId: "cmp_1",
      companyName: "Acme Fabrication",
      ownerUid: OWNER_UID,
      planName: "Growth 2,500",
      subtotalInr: 14999,
      gstAmountInr: 2700,
      amountInr: 17699,
      invoiceNumber: "DRW-INV-88112",
      billingCycle: "MONTHLY",
      paymentMethod: "NEFT_PO",
      transactionRef: "UTR998877",
      paymentStatus: "PENDING_VERIFICATION",
      billingMonth: "December 2026",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner CANNOT self-approve NEFT paymentStatus -> PAID
  await assertFails(
    ownerDb.collection("platform_ledger").doc("inv_001").update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Super Admin CAN verify NEFT payment -> PAID
  await assertSucceeds(
    verifiedAdminDb.collection("platform_ledger").doc("inv_001").update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Telemetry: employee can log event for self, cannot spoof actorUid or tamper afterwards
  await assertSucceeds(
    empDb.collection("telemetry_events").doc("tel_001").set({
      companyId: "cmp_1",
      actorUid: EMP_UID,
      eventType: "GEOFENCE_BLOCK",
      severity: "WARN",
      message: "Blocked check-in outside geofence",
      latencyMs: 0,
      appVersion: "1.0",
      osApi: 36,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    empDb.collection("telemetry_events").doc("tel_002").set({
      companyId: "cmp_1",
      actorUid: OWNER_UID,
      eventType: "MOCK_GPS_DETECTED",
      severity: "CRITICAL",
      message: "Spoofed uid",
      latencyMs: 0,
      appVersion: "1.0",
      osApi: 36,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    empDb.collection("telemetry_events").doc("tel_001").update({ severity: "INFO" })
  );
  await assertSucceeds(verifiedAdminDb.collection("telemetry_events").get());
});
