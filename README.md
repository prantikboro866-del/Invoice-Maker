# Invoice Maker — Android Invoice Generator

Native Android rewrite of the Invoicr web app built with Kotlin, Jetpack Compose, Material 3, Firebase Auth (Google Sign-In via Jetpack Credential Manager), and Cloud Firestore.

## Features

- **Google Sign-In**: Secure authentication gated with Credential Manager (`GetSignInWithGoogleOption` and silent `GetGoogleIdOption`).
- **Business Details & Metadata**: Company logo picker (zero-permission Android Photo Picker, compressed JPEG Base64), company contact details, invoice number, currency selector (`$`, `€`, `£`, `₹`, `¥`, `A$`, `C$`), and Material 3 date pickers for issue/due dates.
- **Client Details**: Billing company name, primary contact, email, phone, and address.
- **Line Items & Adjustments**: Add/remove line items with quantity, unit price, and per-item tax percentage; clear all items; fixed discount, shipping/handling, and payment terms/notes.
- **Real-Time A4 Preview**: Live formatted invoice paper view mirroring the original deep navy and royal blue theme, with pulsing live indicator.
- **PDF Export, Share & Print**: Native vector A4 PDF generation using `PdfDocument`, save via Storage Access Framework, share via `FileProvider`, and print via Android `PrintManager`.
- **Cloud Sync (Saved Invoices)**: Real-time Firestore listener scoped per user (`users/{uid}/invoices`), tap to reload into the editor, and delete with confirmation.
- **Adaptive Layouts**: Bottom navigation + tabbed editor on phones, and side-by-side editor + live preview workspace on expanded screens/tablets.
- **Demo Data & Reset**: Load the sample Stellaris Digital Agency invoice or reset the draft form at any time.

## Differences from Web Version

- **Authentication**: Uses Google Sign-In via Jetpack Credential Manager instead of Email/Password and manual Firebase config settings.
- **Storage**: Cloud Firestore is the primary durable store (browser `localStorage` fallback and migration banner were omitted).
- **PDF & Printing**: Replaced `html2pdf.js` and `window.print()` with native Android `PdfDocument`, Storage Access Framework, `FileProvider`, and `PrintManager`.

## Security Rules & Testing

Firestore rules are defined in `firestore.rules` (enforcing owner isolation, strict keysets, field bounds, immutable `userId`/`createdAt`, and server timestamps). Run the local test suite against the Firestore emulator on port `8085`:

```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
