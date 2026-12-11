# HISAB — Delivery Earnings & Household Money Management

## Overview
HISAB is an offline-first Android application built with Kotlin, Jetpack Compose, Room SQLite, DataStore, and optional Firebase Firestore cloud backup & Google Sign-In.

## Privacy & NotificationListenerService Architecture
- `HisabNotificationListenerService` inspects `StatusBarNotification.packageName` **before** reading notification extras.
- Only user-enabled delivery platform packages (defaulting to **Pidge**) are processed locally on-device.
- OTPs, SMS, banking alerts, and private messages are never read or logged.
- Configurable regex patterns & keywords allow adapting to changing Pidge or multi-platform notification formats.
- COD / order-value notifications lacking explicit rider payouts are marked `DELIVERED_UNVERIFIED` without inventing earnings.

## Financial Accuracy Separation
1. **Confirmed Payouts** (`confirmed_payouts`, unique `orderId`) — never double-counted.
2. **Cancelled Orders** (`CANCELLED`) — excluded from pending & confirmed earnings.
3. **Virtual Budget Allocations** (`budget_allocations`) — virtual reservations only, never subtracted from Available Balance.
4. **Actual Outflows** (`expenses`, `bill_payments`, `debt_repayments`) — subtracted from Available Balance.
5. **Correction Logs** (`correction_logs`) — records manual order/expense edits with before/after values.

## Building APK & Google Play AAB
1. **Debug APK**:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`
2. **Release APK**:
   ```bash
   ./gradlew :app:assembleRelease
   ```
3. **Google Play App Bundle (AAB)**:
   ```bash
   ./gradlew :app:bundleRelease
   ```
   Output: `app/build/outputs/bundle/release/app-release.aab`

## Running Tests
- **Firestore Security Rules Tests** (port `8085`):
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android JVM & Robolectric Tests**:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
