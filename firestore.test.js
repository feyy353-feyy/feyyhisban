const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_feyy_01";
const ADMIN_EMAIL = "feyy353@gmail.com";
const BENDAHARA_UID = "bendahara_02";
const ABSENSI_UID = "absensi_03";
const PENDING_UID = "pending_04";
const SPOOF_UID = "spoof_05";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (msAgo = 5000) => new Date(Date.now() - msAgo);
const futureDate = () => new Date(Date.now() + 60000);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofAdminContext() {
  return testEnv.authenticatedContext(SPOOF_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function validMemberPayload(uid, overrides = {}) {
  const ts = pastDate(8000);
  return {
    nis: "HSB-2026-001",
    fullName: "Ahmad Zaki Pratama",
    status: "SANTRI",
    kabupaten: "Banyumas",
    kecamatan: "Purwokerto Utara",
    asrama: "Komplek Induk",
    kamar: "B-12",
    tahunMasuk: 2024,
    phone: "081234567890",
    barcodeCode: "HISBAN-BMS-HSB-2026-001",
    nfcUid: "",
    jabatan: "",
    notes: "Santri aktif Banyumas",
    createdBy: uid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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
  await assertFails(unauthDb.collection("members").get());
  await assertFails(unauthDb.collection("user_accounts").get());
  await assertFails(unauthDb.collection("finance_bills").get());
  await assertFails(
    unauthDb.collection("members").doc("m_unauth").set(validMemberPayload(ADMIN_UID))
  );
});

test("Email spoofing with email_verified=false is strictly rejected", async () => {
  const spoofDb = spoofAdminContext().firestore();
  await assertFails(spoofDb.collection("user_accounts").get());
  await assertFails(
    spoofDb.collection("members").doc("m_spoof").set(validMemberPayload(SPOOF_UID))
  );
});

test("Regular user can self-register ONLY as PENDING with zero privileges; cannot escalate or read others PII", async () => {
  const pendingDb = testEnv.authenticatedContext(PENDING_UID, {
    email: "santri@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(5000);

  // Escalation attempt must fail
  await assertFails(
    pendingDb.collection("user_accounts").doc(PENDING_UID).set({
      uid: PENDING_UID,
      email: "santri@example.com",
      displayName: "Santri Baru",
      role: "ADMIN",
      active: true,
      canManageMembers: true,
      canManageFinance: true,
      canManageLetters: true,
      canManageAttendance: true,
      canManageEvents: true,
      wilayahTugas: "Semua Wilayah",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid PENDING registration succeeds
  await assertSucceeds(
    pendingDb.collection("user_accounts").doc(PENDING_UID).set({
      uid: PENDING_UID,
      email: "santri@example.com",
      displayName: "Santri Baru",
      role: "PENDING",
      active: true,
      canManageMembers: false,
      canManageFinance: false,
      canManageLetters: false,
      canManageAttendance: false,
      canManageEvents: false,
      wilayahTugas: "Semua Wilayah",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Pending user cannot list all user_accounts or organization members
  await assertFails(pendingDb.collection("user_accounts").get());
  await assertFails(pendingDb.collection("members").get());
  await assertFails(pendingDb.collection("user_accounts").doc(ADMIN_UID).get());
});

test("Bootstrapped Admin has full CRUD, user access control, and rejects shadow/tampered payloads", async () => {
  const adminDb = adminContext().firestore();
  const ts = pastDate(10000);

  // Admin self-profile + admin record
  await assertSucceeds(
    adminDb.collection("user_accounts").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Admin HISBAN",
      role: "ADMIN",
      active: true,
      canManageMembers: true,
      canManageFinance: true,
      canManageLetters: true,
      canManageAttendance: true,
      canManageEvents: true,
      wilayahTugas: "Semua Wilayah",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create valid member (no @DocumentId `id` field)
  await assertSucceeds(
    adminDb.collection("members").doc("member_01").set(validMemberPayload(ADMIN_UID))
  );

  // Shadow update / extra `@DocumentId` field `id` must FAIL
  await assertFails(
    adminDb.collection("members").doc("member_bad").set(
      validMemberPayload(ADMIN_UID, { id: "member_bad" })
    )
  );

  // Future timestamp must FAIL
  await assertFails(
    adminDb.collection("members").doc("member_future").set(
      validMemberPayload(ADMIN_UID, { createdAt: futureDate(), updatedAt: futureDate() })
    )
  );

  // Immutable createdAt mutation must FAIL
  await assertFails(
    adminDb.collection("members").doc("member_01").update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    adminDb.collection("members").doc("member_01").update({
      asrama: "Komplek HM",
      updatedAt: pastDate(1000),
    })
  );

  // Mutation log requires existing memberId (Global Consistency Invariant)
  await assertFails(
    adminDb.collection("mutations").doc("mut_orphan").set({
      memberId: "non_existent_member",
      memberName: "Ghost",
      kabupaten: "Cilacap",
      fromStatus: "SANTRI",
      toStatus: "PENASEHAT",
      reason: "Orphan check",
      effectiveDate: "09 Des 2026",
      createdBy: ADMIN_UID,
      createdByName: "Admin HISBAN",
      createdAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    adminDb.collection("mutations").doc("mut_01").set({
      memberId: "member_01",
      memberName: "Ahmad Zaki Pratama",
      kabupaten: "Banyumas",
      fromStatus: "SANTRI",
      toStatus: "PENASEHAT",
      reason: "SK Pengurus HISBAN 2026",
      effectiveDate: "09 Des 2026",
      createdBy: ADMIN_UID,
      createdByName: "Admin HISBAN",
      createdAt: pastDate(1000),
    })
  );
});

test("RBAC Granular Permissions: Bendahara settles offline bill (LUNAS) with terminal lock; Attendance staff binds NFC tag only", async () => {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("user_accounts").doc(BENDAHARA_UID).set({
      uid: BENDAHARA_UID,
      email: "bendahara@hisban.org",
      displayName: "Bendahara HISBAN",
      role: "BENDAHARA",
      active: true,
      canManageMembers: false,
      canManageFinance: true,
      canManageLetters: false,
      canManageAttendance: false,
      canManageEvents: false,
      wilayahTugas: "Banjarnegara",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("user_accounts").doc(ABSENSI_UID).set({
      uid: ABSENSI_UID,
      email: "absensi@hisban.org",
      displayName: "Sie Absensi",
      role: "PENGURUS",
      active: true,
      canManageMembers: false,
      canManageFinance: false,
      canManageLetters: false,
      canManageAttendance: true,
      canManageEvents: false,
      wilayahTugas: "Purbalingga",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("members").doc("m_santri").set(validMemberPayload(ADMIN_UID));
    await db.collection("finance_bills").doc("bill_01").set({
      memberId: "m_santri",
      memberName: "Ahmad Zaki Pratama",
      memberNis: "HSB-2026-001",
      kabupaten: "Banyumas",
      title: "Syahriyah Des 2026",
      category: "SYAHRIYAH",
      amount: 25000,
      dueDate: "31 Des 2026",
      status: "BELUM_LUNAS",
      paidMethod: "",
      receiptNo: "",
      paidByName: "",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bendaharaDb = testEnv.authenticatedContext(BENDAHARA_UID).firestore();
  const absensiDb = testEnv.authenticatedContext(ABSENSI_UID).firestore();

  // Bendahara can list members & bills
  await assertSucceeds(bendaharaDb.collection("members").get());
  await assertSucceeds(bendaharaDb.collection("finance_bills").get());

  // Bendahara CANNOT delete or edit members
  await assertFails(bendaharaDb.collection("members").doc("m_santri").delete());

  // Bendahara settles bill offline -> LUNAS + creates transaction
  await assertSucceeds(
    bendaharaDb.collection("finance_bills").doc("bill_01").update({
      status: "LUNAS",
      paidMethod: "OFFLINE_TUNAI",
      receiptNo: "KW-1234567",
      paidByName: "Bendahara HISBAN",
      paidAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state locking: Bendahara CANNOT mutate already LUNAS bill
  await assertFails(
    bendaharaDb.collection("finance_bills").doc("bill_01").update({
      status: "BELUM_LUNAS",
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    bendaharaDb.collection("finance_transactions").doc("tx_01").set({
      type: "PEMASUKAN",
      title: "Pelunasan Syahriyah",
      category: "Syahriyah HISBAN",
      amount: 25000,
      paymentMethod: "OFFLINE_TUNAI",
      referenceBillId: "bill_01",
      memberName: "Ahmad Zaki Pratama",
      kabupaten: "Banyumas",
      notes: "Kwitansi KW-1234567",
      createdBy: BENDAHARA_UID,
      createdByName: "Bendahara HISBAN",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Attendance staff CAN bind NFC UID on member, CANNOT edit fullName or delete member
  await assertSucceeds(
    absensiDb.collection("members").doc("m_santri").update({
      nfcUid: "04:A1:B2:C3:D4:E5:F6",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    absensiDb.collection("members").doc("m_santri").update({
      fullName: "Tampered Name",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(absensiDb.collection("members").doc("m_santri").delete());
});

test("Letters A/B/C, Templates, Events, Attendance, and Announcements work for authorized staff", async () => {
  const adminDb = adminContext().firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    adminDb.collection("letter_templates").doc("tmpl_01").set({
      name: "Kop Resmi HISBAN",
      orgTitle: "HIMPUNAN SANTRI BANYUMAS",
      orgSubtitle: "PONDOK PESANTREN LIRBOYO",
      orgAddress: "Kediri",
      kopImageBase64: "",
      stempelImageBase64: "",
      defaultSigner1Role: "Ketua Umum",
      defaultSigner1Name: "Ahmad Fauzan",
      defaultSigner2Role: "Sekretaris Umum",
      defaultSigner2Name: "Muhammad Luthfi",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("letters").doc("ltr_01").set({
      letterCode: "A",
      sequenceNumber: 1,
      letterNumber: "001/A/HISBAN-LIRBOYO/XII/2026",
      subject: "Undangan Rapat Wilayah",
      recipient: "Pengurus HISBAN 4 Kabupaten",
      attachment: "-",
      body: "Assalamu'alaikum, mengharap kehadiran pada rapat koordinasi.",
      dateText: "Lirboyo, 09 Desember 2026",
      templateId: "tmpl_01",
      signer1Name: "Ahmad Fauzan",
      signer1Role: "Ketua Umum",
      signer1Signature: "0.1,0.2;0.5,0.6",
      signer2Name: "Muhammad Luthfi",
      signer2Role: "Sekretaris Umum",
      signer2Signature: "0.2,0.3;0.8,0.4",
      useStamp: true,
      status: "TERBIT",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("events").doc("evt_01").set({
      title: "Musyawarah Wilayah HISBAN",
      description: "Koordinasi 4 Kabupaten Karesidenan Banyumas",
      category: "MUSYAWARAH",
      scope: "HISBAN",
      targetCabang: "SEMUA",
      location: "Aula Muktamar Lirboyo",
      dateText: "09 Des 2026",
      timeText: "20:00 WIB",
      status: "BERLANGSUNG",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // HIMASAL Alumni agenda with specific cabang succeeds
  await assertSucceeds(
    adminDb.collection("events").doc("evt_himasal_01").set({
      title: "Halal Bihalal HIMASAL Banyumas",
      description: "Silaturahmi alumni muqim Banyumas",
      category: "PENGAJIAN",
      scope: "HIMASAL",
      targetCabang: "Banyumas",
      location: "Purwokerto",
      dateText: "15 Syawal 1447",
      timeText: "09:00 WIB",
      status: "TERJADWAL",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Updating scope & targetCabang succeeds
  await assertSucceeds(
    adminDb.collection("events").doc("evt_himasal_01").update({
      scope: "HIMASAL",
      targetCabang: "Cilacap",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid scope must FAIL
  await assertFails(
    adminDb.collection("events").doc("evt_bad_scope").set({
      title: "Agenda Scope Tidak Valid",
      description: "Harus ditolak",
      category: "LAINNYA",
      scope: "INVALID_SCOPE",
      targetCabang: "SEMUA",
      location: "Lirboyo",
      dateText: "09 Des 2026",
      timeText: "20:00 WIB",
      status: "TERJADWAL",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("attendance").doc("evt_01_m1").set({
      eventId: "evt_01",
      eventTitle: "Musyawarah Wilayah HISBAN",
      memberId: "m1",
      memberName: "Ahmad Zaki Pratama",
      memberNis: "HSB-2026-001",
      kabupaten: "Banyumas",
      method: "NFC",
      status: "HADIR",
      scannedBy: ADMIN_UID,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_01").set({
      title: "Jadwal Pulang Bersama Banyumas",
      message: "Pendaftaran bus jurusan Banjarnegara, Purbalingga, Banyumas, dan Cilacap dibuka.",
      priority: "PENTING",
      targetKabupaten: "SEMUA",
      createdBy: ADMIN_UID,
      createdByName: "Admin HISBAN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
