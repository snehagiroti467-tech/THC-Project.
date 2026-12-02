# System Design and Analysis Models — Tele Health Connect (J23)

> **Reference**: IEEE Std 830-1998 SRS Section 6.0  
> **Project**: Tele Health Connect (J23) | **Academic Year**: 2026–2027

---

## 1. Use Case Diagram & Specifications

### 1.1 UML Use Case Overview

```mermaid
flowchart LR
    Patient([Patient])
    Doctor([Doctor / Healthcare Provider])
    Admin([System Administrator])

    subgraph THC["Tele Health Connect (J23) Platform"]
        UC1["UC-01: Register & JWT Authenticate"]
        UC2["UC-02: Manage Patient Health Profile"]
        UC3["UC-03: Manage Doctor Profile & Time Slots"]
        UC4["UC-04: Verify Doctors & Configure Fee Policies"]
        UC5["UC-05: Browse Doctors & Book Virtual Appointment"]
        UC6["UC-06: Pay Consultation Invoice (Card / UPI)"]
        UC7["UC-07: Conduct WebRTC Video Consultation"]
        UC8["UC-08: Issue & Export Digital Prescription (PDF)"]
        UC9["UC-09: Secure Threaded Messaging & Attachments"]
        UC10["UC-10: Monitor Billing Ledger & Export Audit Reports"]
    end

    Patient --> UC1
    Patient --> UC2
    Patient --> UC5
    Patient --> UC6
    Patient --> UC7
    Patient --> UC8
    Patient --> UC9

    Doctor --> UC1
    Doctor --> UC3
    Doctor --> UC7
    Doctor --> UC8
    Doctor --> UC9

    Admin --> UC1
    Admin --> UC4
    Admin --> UC10
```

### 1.2 Use Case Specification Tables

| Use Case ID | Name | Primary Actor(s) | Preconditions | Main Flow Summary | Postconditions |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **UC-01** | Register & JWT Authenticate | Patient, Doctor, Admin | Valid email & password policy met | User registers with role selection; password Bcrypt-hashed; login returns signed JWT + role context. | Stateless session authorized via RBAC. |
| **UC-02** | Manage Patient Health Profile | Patient | Authenticated as `PATIENT` | Patient updates DOB, gender, blood group, allergies, medical history, and emergency contact. | Patient record persisted in `patients` table. |
| **UC-03** | Manage Doctor Profile & Slots | Doctor | Authenticated as `DOCTOR` | Doctor configures specialization, medical license ID, fee > 0, bio, and future availability slots. | Slots published for appointment booking. |
| **UC-04** | Verify Doctors & Fee Policies | Admin | Authenticated as `ADMIN` | Admin reviews pending doctor licenses, sets verification status (`VERIFIED`/`SUSPENDED`), and updates tax/service fee policies. | Verified doctors eligible; audit log recorded. |
| **UC-05** | Browse & Book Appointment | Patient | Authenticated as `PATIENT`; active slot exists | Patient filters verified doctors, selects future slot, enters visit reason. Server validates zero double-booking inside ACID transaction. | Appointment created (`PENDING_PAYMENT`) + Invoice generated (`PENDING`). |
| **UC-06** | Pay Consultation Invoice | Patient | `PENDING` invoice exists | Patient submits Card or UPI payment in sandbox gateway. Gateway generates transaction ref (`TXN-...`), marks payment `PAID`, confirms appointment, creates consultation with unique `roomToken`. | Video room unlocked; receipt downloadable. |
| **UC-07** | Video Consultation Lifecycle | Doctor, Patient | Appointment `CONFIRMED`; Consultation `SCHEDULED` | Both participants join WebRTC room using `roomToken` over WSS STOMP signaling; toggle audio/video/screen-share; transition `SCHEDULED -> IN_PROGRESS -> COMPLETED`. | Start/end timestamps and duration logged in `consultations`. |
| **UC-08** | Digital Prescription & PDF Export | Doctor, Patient | Consultation `IN_PROGRESS` or `COMPLETED` | Doctor enters diagnosis, advice, and structured medication rows; patient views read-only prescription and downloads generated PDF. | Prescription & child medications saved in 3NF tables. |
| **UC-09** | Threaded Messaging & Attachments | Doctor, Patient | Confirmed consultation participant | Sender posts message and optional file attachment; receiver gets real-time STOMP push and marks messages read with timestamp. | Message thread & read receipts persisted. |
| **UC-10** | Billing Ledger & Audit Reports | Admin | Authenticated as `ADMIN` | Admin inspects payment ledger (`PENDING`/`PAID`/`REFUNDED`/`FAILED`), triggers refunds if needed, and exports CSV audit logs. | Financial and compliance oversight completed. |

---

## 2. Data Flow Diagrams (DFD)

### 2.1 Level 0 — Context Diagram

```mermaid
flowchart LR
    P["Patient Entity"]
    D["Doctor Entity"]
    A["Admin Entity"]
    PG["Sandbox Payment Gateway"]
    RTC["WebRTC / STOMP Signaling"]

    SYS(("0.0<br/>Tele Health Connect<br/>(J23) System"))

    P -- "Registration, Profile, Booking Request, Payment Details, Chat/Video" --> SYS
    SYS -- "JWT Token, Doctor List, Invoice/Receipt, Video Stream, PDF Rx" --> P

    D -- "Profile, Time Slots, Consultation State, Rx Data, Chat/Video" --> SYS
    SYS -- "JWT Token, Patient Medical History, Schedule, Video Stream" --> D

    A -- "Doctor Verification, Fee Policy Updates, Audit Queries" --> SYS
    SYS -- "Platform Metrics, Billing Ledger, CSV Audit Reports" --> A

    SYS -- "Charge / Refund Request" --> PG
    PG -- "Transaction Ref & Status" --> SYS

    SYS <-- "SDP Offer/Answer & ICE Candidates" --> RTC
```

### 2.2 Level 1 — Epic Functional Decomposition (J23-E02 to J23-E05)

```mermaid
flowchart TD
    EXT_U["User / Patient / Doctor / Admin"]
    EXT_PG["Payment Gateway Simulator"]

    P1(("1.0<br/>Auth, RBAC &<br/>Profile Mgmt<br/>[J23-E02]"))
    P2(("2.0<br/>Appointment &<br/>WebRTC Video<br/>[J23-E03]"))
    P3(("3.0<br/>Prescriptions &<br/>Secure Chat<br/>[J23-E04]"))
    P4(("4.0<br/>Invoicing &<br/>Payment Ledger<br/>[J23-E05]"))

    DS1[("D1: users / doctors / patients / slots")]
    DS2[("D2: appointments / consultations")]
    DS3[("D3: prescriptions / medications / messages")]
    DS4[("D4: payments / fee_policies / audit_logs")]

    EXT_U -- "Credentials & Profile Form" --> P1
    P1 -- "JWT + User Profile" --> EXT_U
    P1 <--> DS1

    EXT_U -- "Slot Selection / WebRTC Signal" --> P2
    P2 -- "Confirmed Booking / Room Token" --> EXT_U
    DS1 -- "Verified Doctor & Slot Availability" --> P2
    P2 <--> DS2

    P2 -- "Appointment + Fee Policy Request" --> P4
    DS4 -- "Tax & Service Charge Rules" --> P4
    P4 <--> EXT_PG
    P4 -- "Payment Status -> Confirm Appointment" --> P2
    P4 <--> DS4

    EXT_U -- "Diagnosis, Rx Items, Chat & Attachment" --> P3
    P3 -- "PDF Prescription & Read Receipts" --> EXT_U
    DS2 -- "Consultation Context" --> P3
    P3 <--> DS3
```

---

## 3. Entity-Relationship Diagram (ERD — Crow's Foot / 3NF)

```mermaid
erDiagram
    USERS ||--o| DOCTORS : "has doctor profile"
    USERS ||--o| PATIENTS : "has patient profile"
    USERS ||--o{ AUDIT_LOGS : "performs"
    USERS ||--o{ MESSAGES : "sends / receives"
    DOCTORS ||--o{ DOCTOR_AVAILABILITY_SLOTS : "publishes"
    PATIENTS ||--o{ APPOINTMENTS : "books"
    DOCTORS ||--o{ APPOINTMENTS : "assigned to"
    DOCTOR_AVAILABILITY_SLOTS ||--o{ APPOINTMENTS : "reserves"
    APPOINTMENTS ||--o| CONSULTATIONS : "realizes"
    APPOINTMENTS ||--|| PAYMENTS : "generates invoice"
    PATIENTS ||--o{ PAYMENTS : "pays"
    CONSULTATIONS ||--o{ PRESCRIPTIONS : "produces"
    PRESCRIPTIONS ||--|{ PRESCRIPTION_MEDICATIONS : "contains"
    CONSULTATIONS ||--o{ MESSAGES : "threads"

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar phone
        varchar role
        boolean is_active
    }
    DOCTORS {
        bigint id PK
        bigint user_id FK
        varchar specialization
        varchar medical_license_id UK
        decimal consultation_fee
        varchar verification_status
    }
    DOCTOR_AVAILABILITY_SLOTS {
        bigint id PK
        bigint doctor_id FK
        date slot_date
        time start_time
        time end_time
        boolean is_available
    }
    PATIENTS {
        bigint id PK
        bigint user_id FK
        date date_of_birth
        varchar blood_group
        text allergies
        text medical_history
    }
    APPOINTMENTS {
        bigint id PK
        varchar appointment_code UK
        bigint patient_id FK
        bigint doctor_id FK
        bigint slot_id FK
        datetime scheduled_start
        datetime scheduled_end
        varchar status
    }
    CONSULTATIONS {
        bigint id PK
        bigint appointment_id FK
        varchar room_token UK
        varchar status
        timestamp started_at
        timestamp ended_at
        bigint duration_seconds
    }
    PRESCRIPTIONS {
        bigint id PK
        varchar prescription_number UK
        bigint consultation_id FK
        bigint appointment_id FK
        bigint doctor_id FK
        bigint patient_id FK
        text diagnosis_notes
    }
    PRESCRIPTION_MEDICATIONS {
        bigint id PK
        bigint prescription_id FK
        varchar drug_name
        varchar dosage
        varchar frequency
        varchar duration
    }
    MESSAGES {
        bigint id PK
        bigint consultation_id FK
        bigint sender_user_id FK
        bigint receiver_user_id FK
        text body
        varchar attachment_name
        boolean is_read
        timestamp read_at
    }
    PAYMENTS {
        bigint id PK
        bigint appointment_id FK
        bigint patient_id FK
        varchar invoice_number UK
        decimal base_fee
        decimal tax_amount
        decimal service_charge
        decimal total_amount
        varchar transaction_ref_id UK
        varchar status
    }
    FEE_POLICIES {
        bigint id PK
        varchar policy_name UK
        decimal tax_rate_percent
        decimal service_charge_flat
        boolean is_active
    }
    AUDIT_LOGS {
        bigint id PK
        bigint actor_user_id FK
        varchar action
        varchar entity_type
        varchar entity_id
    }
```

### 3.1 3NF Normalization & MongoDB Atlas Mapping Notes
- **3NF Relational Reference (`database/schema.sql`)**:
  - **1NF (Atomic Values & No Repeating Groups)**: Doctor availability slots are decomposed into `doctor_availability_slots`, and prescription medications are decomposed into `prescription_medications`.
  - **2NF (No Partial Dependencies)**: Every table uses a single-column surrogate primary key (`id`), with `UNIQUE` business identifiers (`email`, `medical_license_id`, `invoice_number`, `room_token`, `prescription_number`).
  - **3NF (No Transitive Dependencies)**: User identity fields live in `users`; clinical fields live in `patients` / `doctors`; invoice amounts (`base_fee`, `tax_amount`, `service_charge`, `total_amount`) preserve point-in-time historical snapshots.
- **MongoDB Atlas Document Collections (Active Runtime Persistence)**:
  - The Spring Data MongoDB runtime maps these entities into collections (`users`, `doctors`, `doctor_availability_slots`, `patients`, `fee_policies`, `appointments`, `consultations`, `prescriptions`, `messages`, `message_attachments`, `payments`, `audit_logs`) with auto-created unique/compound indexes and atomic `findAndModify` slot locking.

---

## 4. Sequence Diagram — End-to-End Consultation Workflow

```mermaid
sequenceDiagram
    autonumber
    actor P as Patient (React UI)
    participant API as Spring Boot REST & WS
    participant DB as MySQL 8.0 (InnoDB)
    participant PG as Sandbox Payment Gateway
    actor D as Doctor (React UI)

    P->>API: POST /api/appointments (doctorId, slotId, reason)
    API->>DB: Lock slot & check overlap (ACID Tx)
    alt Slot already booked / invalid
        DB-->>API: Conflict detected
        API-->>P: 409 Conflict ("Slot unavailable")
    else Slot available
        DB-->>API: Save Appointment (PENDING_PAYMENT) + Payment Invoice (PENDING)
        API-->>P: 201 Created (appointment + invoiceNumber + totalAmount)
    end

    P->>API: POST /api/payments/{invoiceId}/checkout (CARD/UPI, simulateFailure)
    API->>PG: Process sandbox charge
    alt Payment declined
        PG-->>API: Declined
        API->>DB: Update Payment status = FAILED
        API-->>P: 402 Payment Required / Error alert (Appointment stays PENDING_PAYMENT)
    else Payment approved
        PG-->>API: Approved (TXN-...)
        API->>DB: Payment=PAID, Appointment=CONFIRMED, Consultation=SCHEDULED + roomToken
        API-->>P: 200 OK (Receipt + Confirmed Consultation)
    end

    alt Patient cancels before consultation
        P->>API: POST /api/appointments/{id}/cancel
        API->>DB: Appointment=CANCELLED, Consultation=CANCELLED, Slot=Available, Payment=REFUNDED
        API-->>P: 200 OK (Refund receipt issued)
    else Happy Path Video Consultation
        D->>API: POST /api/consultations/{id}/start
        API->>DB: Consultation status = IN_PROGRESS, startedAt = now()
        P<-->API: WSS /ws STOMP WebRTC SDP/ICE Signaling (roomToken)
        D<-->API: WSS /ws STOMP WebRTC SDP/ICE Signaling (roomToken)
        P<-->D: Peer-to-Peer Encrypted Audio/Video/Screen Share
        D->>API: POST /api/prescriptions (consultationId, diagnosis, medications[])
        API->>DB: Save Prescription + PrescriptionMedications
        D->>API: POST /api/consultations/{id}/complete
        API->>DB: Status=COMPLETED, Appointment=COMPLETED, durationSeconds logged
        P->>API: GET /api/prescriptions/{id}/pdf
        API-->>P: application/pdf Prescription Summary
    end
```
