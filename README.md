# QuickBite — Campus Canteen Ordering App

QuickBite is a Kotlin + Jetpack Compose Android app for ordering food from campus canteens, pre-ordering for a class break, and managing pickup from a canteen-side account.

## Implemented features

### Student app
- Register and sign in with a student account.
- Select Main Canteen, North Café, or Student Food Court.
- Browse the selected canteen's menu with category filters and search.
- View prices, preparation estimates, and current item availability.
- Add items to a cart, change quantities, and see a bill summary.
- Place an immediate order or pre-order against a pickup time slot.
- Choose pay-at-pickup or launch an installed UPI app through a UPI payment intent.
- Receive a QuickBite order ID, pickup code, and QR pickup ticket.
- Track Pending, Accepted, Preparing, Ready, and Completed states.
- View order history and an itemised receipt; cancel an order while it is Pending.

### Canteen manager app
- Register/sign in using the **Canteen manager** account type.
- View incoming orders, order lines, pickup codes, payment state, and completed-order count.
- Accept orders, start preparation, and mark orders Ready.
- Scan a student's QR pickup ticket with the device camera to verify the order and complete pickup. A 4-digit pickup-code fallback is included for a one-phone classroom presentation.
- Open/close the canteen for new orders.
- Add menu items, update item prices, and toggle availability per canteen.
- Save the canteen's UPI ID/VPA for UPI Intent checkout.

### AI feature
- QuickBite AI runs an on-device decision-tree classifier from `app/src/main/res/raw/food_recommender_model.json`.
- Inputs include budget, available break time, hunger level, and vegetarian preference.
- The model predicts a food category, then the app suggests an available item from the selected canteen's menu.
- The academic training dataset is synthetic sample data; it is not trained on real campus transactions. Training script: `model/train_model.py`.

## Important integration boundaries

This is a functional **single-device academic app**. Student and canteen-manager accounts can be used on the same phone, and order/menu/account data is stored locally with SharedPreferences. The canteen dashboard updates immediately when a student order is placed on that same device.

- **Authentication:** local registration/sign-in for this project build. It is not a production identity service and does not provide cross-device accounts or server-side password management.
- **Order sync:** no hosted backend is connected. Two different phones will not share orders or menu changes until a backend/API is added.
- **UPI:** checkout launches the installed UPI app with the canteen's configured VPA, order amount, and order reference. It reads the app-return response for the local order display. This is a UPI Intent handoff, **not** a payment gateway integration with server-side verification, webhooks, refunds, or settlement reconciliation. Use the canteen's own valid UPI ID; do not use a placeholder VPA.
- **QR pickup:** the QR contains the QuickBite order ID and pickup code. The local app validates both and only completes an order after it has reached Ready. Production pickup verification must be done server-side to prevent tampering/replay.
- **Menu/slots:** sample canteen data and pickup slots are supplied for the academic demonstration. They are not connected to a real canteen POS or inventory system.
- **Notifications:** no push/SMS provider is connected; status updates are visible in the app.

## Tech stack

- Kotlin, AndroidX, Jetpack Compose, Material 3
- MVVM-style state using `AndroidViewModel` and `StateFlow`
- SharedPreferences + `org.json` local persistence
- ZXing Android Embedded for QR generation/scanning
- UPI deep-link / Intent handoff for payment app selection
- On-device decision-tree food recommender

## Open in Android Studio

1. Extract `QuickBite_Android_Project.zip`.
2. Open the extracted `QuickBite` folder in Android Studio.
3. Use JDK 17 and install Android SDK Platform 36 from SDK Manager.
4. Allow Gradle sync. The project uses Android Gradle Plugin `8.13.2`, Kotlin `2.0.21`, Java `17`, and `compileSdk 36`.
5. Connect an Android phone (recommended for the QR scanner and UPI handoff) or start an emulator, then run the `app` configuration.
6. When asked, grant camera permission for QR scanning.

Dependencies are resolved from Google Maven and Maven Central. ZXing Android Embedded `4.3.0` provides the `ScanContract` flow used by the QR scanner. See the [ZXing Android Embedded README](https://github.com/journeyapps/zxing-android-embedded#readme).

## Recommended class presentation walkthrough

1. Register a new account as **Student**.
2. Select **North Café**, search for a sandwich, add it and add a drink.
3. Open the cart, increase/decrease quantities, choose **Pre-order**, and select a pickup slot.
4. Select **Pay at pickup** for a deterministic classroom run, or configure the canteen VPA first to demonstrate UPI app handoff.
5. Place the order and open **My orders**. Show its order ID, pickup code, status timeline, QR ticket, and receipt.
6. Sign out. Register/sign in as **Canteen manager** on the same device.
7. Open **Orders**, select the same canteen, accept the order, start preparation, and mark it Ready.
8. Return to the student account and display the updated order. With a second device, scan the student QR in the manager account. For a one-phone presentation, use **Enter pickup code** with the code shown in the student order.
9. Open **Menu** in the manager account, toggle item availability, edit a price, add a new item, and configure the canteen UPI ID.
10. Sign in as Student again to show that unavailable items are marked and cannot be ordered.

## Before presenting

- Use a real, valid canteen UPI ID only if you intend to send an actual payment. For a safe presentation, use **Pay at pickup** unless the canteen has authorised UPI testing.
- Test camera permission and QR scanning on the actual phone in advance.
- For a clean start, Android Settings → Apps → QuickBite → Storage → Clear storage, or uninstall/reinstall the app. This clears local accounts, menu changes, payment settings, cart, and order history.
