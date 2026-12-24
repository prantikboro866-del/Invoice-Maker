const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validInvoicePayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    logo: "",
    bizName: "Stellaris Digital Agency",
    bizEmail: "accounts@stellaris.design",
    bizPhone: "+1 (800) 555-0199",
    bizAddress: "450 Blue Ocean Boulevard, San Francisco, CA",
    invNumber: "INV-2026-8941",
    invCurrency: "$",
    invDate: "2026-06-07",
    invDue: "2026-06-22",
    clientCompany: "Apex Software Labs",
    clientName: "Sarah Jenkins",
    clientEmail: "billing@apexlabs.io",
    clientPhone: "+1 (415) 888-0245",
    clientAddress: "100 Silicon Highway, San Jose, CA",
    items: [
      {
        id: "demo-1",
        description: "UI/UX Interactive Dashboard Design",
        quantity: 42,
        price: 150.0,
        tax: 8,
      },
    ],
    discount: 500.0,
    shipping: 50.0,
    notes: "Payment is due within 15 days.",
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

test("Unauthenticated user cannot read or write profiles or invoices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("INV-2026-8941")
      .set(validInvoicePayload(ALICE_UID))
  );
});

test("Owner can create and update user profile; cross-user and role injection denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      bizName: "Stellaris Digital",
      email: "alice@stellaris.design",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bizName: "Stellaris Studio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      bizName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field injection denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Collection list denied
  await assertFails(aliceDb.collection("users").get());
});

test("Owner can create, list (empty & populated), update, and delete invoices", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const invRef = aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("INV-2026-8941");

  // Empty list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").orderBy("updatedAt", "desc").get()
  );

  // Valid create
  await assertSucceeds(invRef.set(validInvoicePayload(ALICE_UID)));

  // Populated list query matching Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").orderBy("updatedAt", "desc").get()
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    invRef.update({
      bizName: "Stellaris Digital LLC",
      discount: 250.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete
  await assertSucceeds(invRef.delete());
});

test("Cross-user invoice access and invalid payloads are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceInvRef = aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("INV-100");
  await assertSucceeds(aliceInvRef.set(validInvoicePayload(ALICE_UID, { invNumber: "INV-100" })));

  // Cross-user read/list/update/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("INV-100").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("INV-100").update({
      bizName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("invoices").doc("INV-100").delete());

  // Extra @DocumentId "id" key rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("INV-101")
      .set(validInvoicePayload(ALICE_UID, { id: "INV-101", invNumber: "INV-101" }))
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("INV-102")
      .set(
        validInvoicePayload(ALICE_UID, {
          invNumber: "INV-102",
          createdAt: new Date(Date.now() + 60000),
          updatedAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceInvRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid currency rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .doc("INV-103")
      .set(validInvoicePayload(ALICE_UID, { invNumber: "INV-103", invCurrency: "BTC" }))
  );
});
