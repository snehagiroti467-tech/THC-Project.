# Formal Test Report — Tele Health Connect (Project J23)

> **Release Target:** `v1.0.0` | **SRS Compliance:** FR-6.1, FR-6.2, NFR-5.2, NFR-5.3, NFR-5.4  
> **Execution Date:** 02/12/2026 | **Runtime Verified:** Java `27.0.1.0.3` (`--release 21`), Maven `3.10.1`, Node `v24.14.0`

---

## 1. Executive Summary

Both backend (Spring Boot + MongoDB) and frontend (React 18 + Vite + Tailwind CSS) automated test suites executed after the final code changes with **zero failures and zero skipped assertions**.

| Layer | Runner | Suites / Files | Passed | Failed / Skipped | Coverage |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Backend (Java / Spring Boot)** | JUnit 5 + MockMvc + `mongo-java-server` | 6 test classes | 6 / 6 | 0 | **89.33% lines** (`1951/2184`), **86.00% instructions** (`8298/9649`), **85.41% methods** (`562/658`) via JaCoCo `0.8.14` |
| **Frontend (React / Tailwind)** | Vitest `2.1.9` + React Testing Library | 7 test files (10 tests) | 10 / 10 | 0 | `65.45%` statement/line coverage (`85.32%` across `src/components`, `87.5%` on `App.jsx`) |
| **Production Build** | Vite `6.4.6` + Spring Boot Repackage | Frontend + Backend | Pass | 0 | Clean `dist/` bundle (`359.08 kB` JS, `26.23 kB` CSS) & executable JAR |

---

## 2. Backend Test Suite Inventory

| Test Class | Scope & Verified Requirements | Result |
| :--- | :--- | :--- |
| `ThcApplicationTest` | Full Spring Boot context wiring, 12 MongoDB repositories, Security filter chain, STOMP WebSocket broker, and SpringDoc OpenAPI startup | **PASS** |
| `EndToEndTelehealthIntegrationTest` | Complete FR-2.1 through FR-5.3 integration across Patient, Doctor, and Admin roles: Bcrypt registration/login, duplicate email `409`, weak password `400`, strict RBAC `403` isolation, Admin doctor verification, overlapping slot `409`, atomic slot booking & double-booking `409`, simulated payment decline `402`, UPI/Card checkout & PDF receipts (`%PDF-`), duplicate payment `409`, consultation lifecycle (`SCHEDULED -> IN_PROGRESS -> COMPLETED`) with duration logging, digital prescription + PDF export, threaded chat + attachment upload/download + read receipts, cancellation + slot release + refund, fee policy update, and audit CSV export | **PASS** |
| `DataInitializerAndGovernanceTest` | Idempotent seed verification (`4` doctors, `1` patient, `1` admin, fee policy), public doctor search filters, slot creation/deletion, Admin user activation/deactivation, and audit/payment listing | **PASS** |
| `JwtServiceTest` | HS256 JWT token signing, subject/claim extraction, and disabled-user rejection | **PASS** |
| `AttachmentStorageServiceTest` | File extension whitelist enforcement (`.exe` rejected), sanitized MongoDB binary storage, and missing attachment `404` handling | **PASS** |
| `SignalingControllerTest` | WebRTC STOMP signal relay authorization (`OFFER`) and unauthorized room rejection (`ForbiddenException`) | **PASS** |

---

## 3. Frontend Test Suite Inventory

| Test File | Scope & Verified UI Behavior | Result |
| :--- | :--- | :--- |
| `AuthPage.test.jsx` | Login/Register tab toggle, role selection (`PATIENT`, `DOCTOR`, `ADMIN`), Doctor onboarding fields, and login submission | **PASS** |
| `CheckoutModal.test.jsx` | Itemized fee breakdown (`Base + Tax + Service Charge`), Card/UPI toggle, simulated payment decline alert, and retry success | **PASS** |
| `PrescriptionModal.test.jsx` | Doctor prescription creation with structured medication rows and patient read-only viewer + PDF download trigger | **PASS** |
| `PatientPortal.test.jsx` | Verified doctor directory loading, interactive slot selection, and appointment booking submission | **PASS** |
| `AdminAndDoctor.test.jsx` | Admin doctor verification action, CSV audit export trigger, and Doctor Workspace tab navigation + verification banner | **PASS** |
| `AppNavigationAndChat.test.jsx` | Public LandingPage doctor cards, Navbar rendering, and ChatDrawer message loading, read-receipt invocation & reply | **PASS** |
| `VideoRoomAndApp.test.jsx` | Protected route redirection in `App.jsx` and `VideoRoomPage` session lifecycle (`Start` -> `Complete` with clinical notes) | **PASS** |

---

## 4. Environment & MongoDB Notes

- Automated backend integration tests run against an isolated in-memory MongoDB wire-protocol server (`de.bwaldvogel:mongo-java-server:1.45.0`) so test runs never mutate production cloud data and work deterministically in CI.
- Live MongoDB Atlas (`cluster0.p920x9k.mongodb.net`) TLS handshake requires the active client IP (or `0.0.0.0/0` for dev) to be permitted in **MongoDB Atlas → Network Access**; during verification from this environment, Atlas returned a TLS `internal_error` alert indicating IP allowlist or cluster access configuration is required from the Atlas dashboard.
