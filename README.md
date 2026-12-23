# Kundan Cafe & Bakery

Blinkit-style quick-commerce bakery & cafe ordering Android app (Kotlin + Jetpack Compose + Material 3) backed by **Firebase Authentication (Google Sign-In)** and **Cloud Firestore Enterprise**.

## Store Details
- **Business:** Kundan Cafe & Bakery
- **Opening Hours:** 9 AM – 10 PM
- **Instagram:** `@kundan_bakers_and_cafe`
- **Order Types:** Home Delivery & Store Pickup
- **Payment Modes:** Cash & UPI

## Included Features
- **Customer Experience (`Shop`, `Orders`, `Profile`)**
  - Google Sign-In via Jetpack Credential Manager (no anonymous auth)
  - Blinkit-style home with search, hero banner, Veg filter, and 8 bakery categories (`Cakes`, `Pastries`, `Cookies`, `Pizza`, `Burgers`, `Sandwiches`, `Cold Drinks`, `Bakery`)
  - Instant `ADD` / `− qty +` steppers and floating bottom Cart Bar
  - Checkout sheet with Delivery/Pickup toggle, saved address selection, Cash/UPI selector, UPI reference note, and live bill summary
  - Real-time order tracking (`Pending → Accepted → Preparing → Out for Delivery → Delivered`) and cancellation while `Pending`
  - Saved delivery addresses CRUD, editable profile, and store contact/Instagram copy button
- **Role-Gated Admin Console (`Kundan Admin`)**
  - Accessible strictly to the bootstrapped owners (`appcreter6@gmail.com`, `ks1204489@gmail.com`) or active staff listed in `/admins/{uid}`
  - **Dashboard:** Today's sales, total revenue, pending/total orders, menu count, 7-day sales bar chart, Store Open/Closed switch, and one-tap **Load Starter Bakery Menu**
  - **Orders:** Real-time order queue, status updates (`Accepted`, `Preparing`, `Out for Delivery`, `Delivered`, `Rejected`), and payment verification (`Pending`, `Paid`, `Refunded`)
  - **Catalog:** Add/Edit/Delete products (price, MRP, unit, stock, veg, image URL, availability) and categories
  - **Store & Staff:** Edit store hours, delivery fee, free delivery threshold, UPI ID, phone, address, Instagram, banner text, and Owner-only staff role management (`MANAGER` / `STAFF`)

## Firestore Collections
Defined in `firebase-blueprint.json` and secured in `firestore.rules`:
- `users/{userId}` — Private customer profiles
- `admins/{adminId}` — Role-based staff registry (`OWNER`, `MANAGER`, `STAFF`)
- `categories/{categoryId}` — Bakery & cafe menu categories
- `products/{productId}` — Menu catalog & inventory
- `addresses/{addressId}` — User-owned delivery addresses
- `orders/{orderId}` — Customer orders with status & payment state
- `payments/{paymentId}` — Payment ledger linked to orders (created atomically in a batch)
- `settings/{settingId}` — Store configuration (`settings/store`)

## Security Highlights
- Customers can read/cancel only their own `orders`, `addresses`, and `payments`.
- Customers cannot modify `products`, `categories`, `settings`, `admins`, or mark orders `Paid`.
- Order totals must equal `subtotal + deliveryFee`, and creation always forces `status = "Pending"` and `paymentStatus = "Pending"`.
- **Production Note (Server-Side Verification & Optional Add-ons):** Because this environment provisions Firestore Enterprise + Google Sign-In only, server-side catalog price re-verification, payment gateway webhooks (Razorpay/UPI), Firebase Storage uploads, and FCM push notifications should be added manually in the Firebase Console via Cloud Functions (`onDocumentCreated("orders/{orderId}")`), Storage rules, and FCM topics.

## Setup & Local Verification
1. Open the app, sign in with Google, and tap **Open Admin Console** (when signed in as owner `appcreter6@gmail.com` or `ks1204489@gmail.com`).
2. Tap **Load Starter Bakery Menu** inside the Admin Dashboard to seed all 8 categories, 15 starter bakery items, and store settings into Firestore.
3. Run security rules unit tests locally:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
4. Build debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
