const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const OWNER_UID = "owner_kundan_1";
const STAFF_UID = "staff_member_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerCtx() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: "appcreter6@gmail.com",
    email_verified: true,
  });
}

function unverifiedOwnerCtx() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: "appcreter6@gmail.com",
    email_verified: false,
  });
}

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("products").get());
  await assertFails(db.collection("categories").get());
  await assertFails(db.collection("orders").get());
  await assertFails(db.collection("settings").doc("store").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile isolation and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phone: "+91 9876543210",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hack" }));

  // Shadow field & future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "OWNER",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Admin role verification blocks email spoof and customer catalog writes", async () => {
  const spoofDb = unverifiedOwnerCtx().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerDb = ownerCtx().firestore();
  const now = pastDate(5000);

  const catPayload = {
    name: "Cakes",
    iconKey: "cakes",
    sortOrder: 0,
    active: true,
    createdAt: now,
    updatedAt: now,
  };

  // Unverified email spoof & normal customer cannot write categories
  await assertFails(spoofDb.collection("categories").doc("cat_cakes").set(catPayload));
  await assertFails(aliceDb.collection("categories").doc("cat_cakes").set(catPayload));

  // Bootstrapped verified owner CAN write categories & products
  await assertSucceeds(ownerDb.collection("categories").doc("cat_cakes").set(catPayload));
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_1").set({
      name: "Chocolate Truffle",
      description: "Rich ganache cake",
      categoryId: "cat_cakes",
      price: 549,
      mrp: 649,
      unitLabel: "500 g",
      veg: true,
      available: true,
      stockCount: 10,
      featured: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Second bootstrapped verified owner (ks1204489@gmail.com) CAN manage products; unverified is denied
  const owner2Db = testEnv
    .authenticatedContext("owner_kundan_2", { email: "ks1204489@gmail.com", email_verified: true })
    .firestore();
  const spoofOwner2Db = testEnv
    .authenticatedContext("spoof_owner_2", { email: "ks1204489@gmail.com", email_verified: false })
    .firestore();
  await assertSucceeds(
    owner2Db.collection("products").doc("prod_1").update({
      stockCount: 20,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    spoofOwner2Db.collection("products").doc("prod_1").update({
      stockCount: 0,
      updatedAt: pastDate(400),
    })
  );

  // Customers CAN read catalog
  await assertSucceeds(aliceDb.collection("categories").get());
  await assertSucceeds(aliceDb.collection("products").get());

  // Customers CANNOT alter product price or delete products
  await assertFails(aliceDb.collection("products").doc("prod_1").update({ price: 1, updatedAt: pastDate() }));
  await assertFails(aliceDb.collection("products").doc("prod_1").delete());

  // Owner adds STAFF account; staff can update products but NOT add admins
  await assertSucceeds(
    ownerDb.collection("admins").doc(STAFF_UID).set({
      userId: STAFF_UID,
      email: "staff@kundan.com",
      displayName: "Bakery Staff",
      role: "STAFF",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  await assertSucceeds(
    staffDb.collection("products").doc("prod_1").update({
      stockCount: 15,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    staffDb.collection("admins").doc("new_admin").set({
      userId: "new_admin",
      email: "x@y.com",
      displayName: "Sneaky",
      role: "OWNER",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Addresses are strictly scoped to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("addresses").doc("addr_1").set({
      userId: ALICE_UID,
      label: "Home",
      recipientName: "Alice",
      phone: "9876543210",
      street: "12 Rose Lane",
      city: "Jaipur",
      pincode: "302001",
      defaultAddress: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("addresses").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("addresses").get());
  await assertFails(bobDb.collection("addresses").doc("addr_1").get());
  await assertFails(bobDb.collection("addresses").doc("addr_1").delete());
});

test("Order + Payment atomic batch, total validation, cancel rule, and admin fulfillment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerDb = ownerCtx().firestore();
  const now = pastDate(5000);

  const validOrder = {
    userId: ALICE_UID,
    customerName: "Alice",
    items: [{ productId: "prod_1", name: "Truffle Cake", unitLabel: "500 g", price: 549, qty: 1 }],
    subtotal: 549,
    deliveryFee: 30,
    total: 579,
    orderType: "Delivery",
    paymentMethod: "UPI",
    paymentStatus: "Pending",
    status: "Pending",
    addressSummary: "Home: 12 Rose Lane",
    createdAt: now,
    updatedAt: now,
  };

  // Atomic batch: order + payment together
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("orders").doc("ord_1"), validOrder);
  batch.set(aliceDb.collection("payments").doc("pay_1"), {
    orderId: "ord_1",
    userId: ALICE_UID,
    amount: 579,
    method: "UPI",
    status: "Pending",
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Reject mismatched total & customer setting status=Accepted or paymentStatus=Paid
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_total").set({
      ...validOrder,
      total: 100,
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_bad_pay").set({
      ...validOrder,
      paymentStatus: "Paid",
    })
  );

  // Scoped customer query works; unfiltered customer query rejected
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("ord_1").get());

  // Customer cannot mark order Paid or Accepted
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      paymentStatus: "Paid",
      updatedAt: pastDate(500),
    })
  );

  // Admin CAN list all orders, accept, and mark paid
  await assertSucceeds(ownerDb.collection("orders").orderBy("createdAt", "desc").get());
  await assertSucceeds(
    ownerDb.collection("orders").doc("ord_1").update({
      status: "Accepted",
      paymentStatus: "Paid",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    ownerDb.collection("payments").doc("pay_1").update({
      status: "Paid",
      updatedAt: pastDate(400),
    })
  );

  // Customer CANNOT cancel once Accepted
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "Cancelled",
      updatedAt: pastDate(200),
    })
  );

  // Customer CAN cancel their own Pending order
  await assertSucceeds(aliceDb.collection("orders").doc("ord_2").set(validOrder));
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_2").update({
      status: "Cancelled",
      updatedAt: pastDate(100),
    })
  );
});

test("Settings readable by signed-in users, writable only by admins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerDb = ownerCtx().firestore();
  const payload = {
    businessName: "Kundan Cafe & Bakery",
    openTime: "9 AM",
    closeTime: "10 PM",
    storeOpen: true,
    deliveryFee: 30,
    freeDeliveryAbove: 399,
    upiId: "kundanbakers@upi",
    phone: "+91 93368 98423",
    address: "Lok Nagar, near by crossing, Unnao",
    instagram: "kundan_bakers_and_cafe",
    announcement: "Fresh Bakery Delivered To Your Door!",
    updatedAt: pastDate(1000),
  };

  await assertFails(aliceDb.collection("settings").doc("store").set(payload));
  await assertSucceeds(ownerDb.collection("settings").doc("store").set(payload));
  await assertSucceeds(
    ownerDb.collection("settings").doc("store").set({
      ...payload,
      appDownloadUrl: "https://play.google.com/store/apps/details?id=com.aistudio.kundanbakers.kbxqf",
    })
  );
  await assertSucceeds(aliceDb.collection("settings").doc("store").get());
});
