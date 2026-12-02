# Tele Health Connect (Project J23)

> **IEEE Std 830-1998 SRS Implementation** — Full-Stack Virtual Healthcare Platform  
> **Submitted By:** Sneha Giroti (`2500320140147`, MCA — ABES Engineering College, Ghaziabad)  
> **Under the Guidance of:** Prof. / Ms. Charshini Bandreddi

---

## 1. Platform Overview & Delivered Epics

Tele Health Connect (J23) delivers an end-to-end telemedicine platform with role-based access control (**Patient**, **Doctor**, **Admin**):

| Epic | Scope Implemented |
| :--- | :--- |
| **J23-E01** | Git workflow (`main`, `develop`, `feature/*`), PR template, CI pipeline, 3NF SQL reference (`database/schema.sql`), Spring Boot + React/Tailwind skeletons |
| **J23-E02** | Bcrypt salted password hashing, stateless JWT authentication, strict RBAC, Doctor profile/slot setup & Admin verification, Patient health profile management |
| **J23-E03** | Double-booking-safe appointment booking (atomic slot reservation + overlap guards), unique `roomToken` generation, WSS STOMP WebRTC signaling, consultation lifecycle (`SCHEDULED → IN_PROGRESS → COMPLETED / CANCELLED`) with duration logging |
| **J23-E04** | Digital prescription builder & read-only viewer with OpenPDF export, threaded consultation chat with WebSocket push, read receipts, and MongoDB-backed attachments |
| **J23-E05** | Automated invoice generation using Admin fee policies (tax % + flat service charge), Card/UPI sandbox payment checkout, simulated decline handling, refunds, downloadable PDF receipts, and CSV audit exports |
| **J23-E06** | JUnit 5 + MockMvc + in-memory MongoDB integration suite, Vitest + React Testing Library UI suite, JaCoCo coverage, Swagger/OpenAPI docs, UML/DFD/ERD models, and tagged `v1.0.0` release |

---

## 2. Tech Stack

- **Backend:** Java 27 (`jdk-27.0.1.0.3`, compiled with `--release 21`), Maven 3.10+, Spring Boot 3.5.6 (`Web`, `Security`, `Validation`, `WebSocket/STOMP`, `Data MongoDB`, `Actuator`), JJWT `0.12.6`, OpenPDF `2.0.3`, SpringDoc OpenAPI `2.8.5`
- **Database:** **MongoDB Atlas** (`mongodb+srv://...`, Spring Data MongoDB with auto-created unique/compound indexes and atomic `findAndModify` slot locking). *(Normalized 3NF MySQL 8.0 DDL is preserved in `database/schema.sql` as SRS architecture artifact.)*
- **Frontend:** React 18, Vite 6, Tailwind CSS v3, Axios, `@stomp/stompjs`, Lucide Icons, native browser `RTCPeerConnection` WebRTC APIs
- **Testing:** JUnit 5, Spring MockMvc, `mongo-java-server` (ephemeral in-memory MongoDB wire server), JaCoCo `0.8.14`, Vitest + React Testing Library

---

## 3. Prerequisites & MongoDB Atlas Setup

1. **Java 27** (`C:\Program Files\Java\jdk-27.0.1.0.3`) & **Maven** (`C:\Program Files\maven\maven\bin\mvn.cmd`)
2. **Node.js 22+** & `npm`
3. **MongoDB Atlas Cluster:**
   - Copy `.env.example` to `.env` in the repository root and set `MONGODB_URI`.
   - **Important:** In MongoDB Atlas → **Security → Network Access**, add your current public IP address (or `0.0.0.0/0` for development) so TLS connections to the cluster succeed.

---

## 4. Running the Application (PowerShell)

### Start Backend (`http://localhost:8080`)
```powershell
cd C:\Users\DELL\Downloads\THC-Project
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27.0.1.0.3"
& "C:\Program Files\maven\maven\bin\mvn.cmd" -f backend/pom.xml spring-boot:run
```

- **Swagger / OpenAPI Docs:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI Spec JSON:** `http://localhost:8080/v3/api-docs`
- **Health Endpoint:** `http://localhost:8080/actuator/health`

### Start Frontend (`http://localhost:5173`)
```powershell
cd C:\Users\DELL\Downloads\THC-Project
npm --prefix frontend install
npm --prefix frontend run dev
```

---

## 5. Seeded Demo Credentials

When starting against an empty MongoDB database (`app.seed.enabled=true`), `DataInitializer` seeds:

| Role | Email | Password |
| :--- | :--- | :--- |
| **Admin** | `admin@telehealth.in` | `ThcDemo@2026` |
| **Patient** | `patient@telehealth.in` | `ThcDemo@2026` |
| **Doctor (Cardiology)** | `cardio@telehealth.in` | `ThcDemo@2026` |
| **Doctor (Dermatology)** | `derma@telehealth.in` | `ThcDemo@2026` |
| **Doctor (General Medicine)** | `general@telehealth.in` | `ThcDemo@2026` |
| **Doctor (Pediatrics)** | `pedia@telehealth.in` | `ThcDemo@2026` |

---

## 6. Running Automated Tests

### Backend Tests + JaCoCo Report
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27.0.1.0.3"
& "C:\Program Files\maven\maven\bin\mvn.cmd" -f backend/pom.xml clean test
```
JaCoCo HTML report is generated at `backend/target/site/jacoco/index.html`.

### Frontend Tests & Production Build
```powershell
npm --prefix frontend test
npm --prefix frontend run test:coverage
npm --prefix frontend run build
```

---

## 7. Key REST & WebSocket Endpoints

| Module | Endpoints |
| :--- | :--- |
| **Auth** | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me` |
| **Doctors** | `GET /api/doctors`, `GET /api/doctors/{id}/slots`, `GET/PUT /api/doctors/me`, `POST/DELETE /api/doctors/me/slots` |
| **Patients** | `GET/PUT /api/patients/me`, `GET /api/patients/{patientId}` |
| **Appointments** | `POST /api/appointments`, `GET /api/appointments`, `POST /api/appointments/{id}/cancel` |
| **Consultations** | `GET /api/consultations/room/{roomToken}`, `POST /api/consultations/{id}/start`, `POST /api/consultations/{id}/complete` |
| **Prescriptions** | `POST /api/prescriptions`, `GET /api/prescriptions`, `GET /api/prescriptions/{id}/pdf` |
| **Messaging** | `GET/POST /api/messages/consultation/{id}`, `POST .../attachment`, `POST .../read`, `GET /api/messages/{id}/attachment` |
| **Billing** | `GET /api/billing/policy`, `GET /api/billing/payments`, `POST .../checkout`, `POST .../refund`, `GET .../receipt` |
| **Admin** | `GET /api/admin/overview`, `PATCH /api/admin/doctors/{id}/verification`, `PUT /api/admin/fee-policy`, `GET /api/admin/audit-logs/export` |
| **WebSocket STOMP** | Endpoint `/ws` — Signaling `/app/signal/{roomToken}` → `/topic/room/{roomToken}`; Chat `/topic/chat/{consultationId}` |

---

## 8. Documentation Index

- [System Design & Analysis Models (UML, DFD, ERD, Sequence)](docs/SYSTEM_DESIGN_MODELS.md)
- [Formal Test Report](docs/TEST_REPORT.md)
- [Git Workflow & PR Guidelines](CONTRIBUTING.md)
