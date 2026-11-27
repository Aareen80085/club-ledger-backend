# Test Case Specification Document
**Campus Club Grants & Budget Approval Portal (`club-ledger`)**

- **Project:** Campus Club Grants & Budget Approval Portal (`campus:club-ledger`)
- **Version:** 1.0.0
- **Date:** 2026-11-27
- **Status:** Released / Ready for QA Execution & Project Submission
- **Target Stack:** Spring Boot 3.3.5, Spring Security 6, Spring Data JPA, Flyway, H2 (Dev/Test) / Supabase PostgreSQL (Prod), Vanilla Web / Angular 20.3

---

## Table of Contents
1. [Project Overview](#1-project-overview)
2. [Scope and Out-of-Scope Items](#2-scope-and-out-of-scope-items)
3. [Test Assumptions and Prerequisites](#3-test-assumptions-and-prerequisites)
4. [Test Environment Requirements](#4-test-environment-requirements)
5. [User Roles and Permissions Matrix](#5-user-roles-and-permissions-matrix)
6. [Defect Severity and Status Definitions](#6-defect-severity-and-status-definitions)
7. [Comprehensive Functional, Security, Validation & Boundary Test Cases](#7-comprehensive-functional-security-validation--boundary-test-cases)
   - 7.1 Authentication, Registration Approval & RBAC (`AUTH`)
   - 7.2 Admin / Dean User Management (`USER`)
   - 7.3 Club Proposals & Anti-Exploit Locks (`PROP`)
   - 7.4 Dean Adjudication, Escrow & Digital Signatures (`DEAN`)
   - 7.5 Finance Disbursement & Reconciliation (`FIN`)
   - 7.6 System, Health, Flyway & Scheduled Backups (`SYS`)
   - 7.7 Frontend UI, Wizard, Dark Mode & Signature Pad (`UI`)
8. [Dedicated REST API Test Table](#8-dedicated-rest-api-test-table)
9. [End-to-End (E2E) Test Scenarios](#9-end-to-end-e2e-test-scenarios)
10. [Regression Test Checklist](#10-regression-test-checklist)
11. [Requirements Traceability Matrix (RTM)](#11-requirements-traceability-matrix-rtm)
12. [Missing Requirements, Ambiguities & Assumptions](#12-missing-requirements-ambiguities--assumptions)
13. [Suggested Automation Candidates & Execution Strategy](#13-suggested-automation-candidates--execution-strategy)
14. [Test Coverage and Execution Summary](#14-test-coverage-and-execution-summary)

---

## 1. Project Overview
The **Campus Club Grants & Budget Approval Portal (`club-ledger`)** is a multi-role institutional governance web application for managing university student club event funding. It connects three distinct campus stakeholders:
1. **Club Executives (`STUDENT`):** Submit 7-section event grant proposals with itemized budgets via a 6-step wizard, track approval status, view their dynamic 6-digit Handover OTP, and submit post-event reconciliation.
2. **Dean of Student Affairs (`DEAN` / `ADMIN`):** Approves or rejects newly registered student accounts, triages proposals, adjusts approved grant amounts with atomic escrow locks, and attaches a digital approval signature.
3. **University Finance & Bursar Desk (`FINANCE` / `STOREROOM`):** Verifies the student treasurer's roll number and 6-digit Handover OTP before releasing funds.

The backend is built with **Spring Boot 3.3.5**, **Spring Security 6** (session + CSRF + BCrypt), **Spring Data JPA**, and **Flyway** (`V1__init.sql`), supporting **H2** in `dev`/test and **PostgreSQL (Supabase)** in `prod`.

---

## 2. Scope and Out-of-Scope Items

### 2.1 In-Scope
- **Authentication, Registration Approval & RBAC:** Student self-registration (`PENDING` until Admin/Dean approval), Spring Security session login (`/login`, `/api/staff-login`), CSRF protection, rate limiting (`RateLimitFilter`), and role-based endpoint guards.
- **6-Step Event Proposal Wizard & Anti-Exploit Guards:** 50-word minimum narrative validation on key sections, itemized budget line items, club officer verification (`PRESIDENT` / `TREASURER`), single-venue/date collision lock, and 14-day delinquency lock.
- **Dean Governance & Escrow Engine:** Pessimistic locking on `SemesterBudgetPool`, grant amount adjustment with escrow delta calculation, PNG digital signature capture and storage, and proposal rejection with escrow release.
- **Finance Disbursement & Reconciliation:** Dual-factor counter handover (Treasurer Roll Number + 6-digit OTP) and post-event reconciliation (`DISBURSED` -> `RECONCILED`).
- **Frontend Experience & Accessibility:** Public landing page, dedicated login page, Light & Dark mode (`[data-theme="dark"]`) with `localStorage` persistence, 7-section printable Official Dossier modal, and responsive layouts.
- **Operations & Monitoring:** `/actuator/health`, Flyway schema migrations, and scheduled H2 online backup (`DatabaseBackupScheduler`).

### 2.2 Out-of-Scope
- Direct online bank transfers, UPI, or third-party payment gateway integration.
- Real-time WebSocket or email/SMS push notifications for OTP delivery.
- External university SSO / SAML / OAuth2 directory sync.
- Multi-campus or multi-tenant isolation.

---

## 3. Test Assumptions and Prerequisites
1. **Monetary Precision:** All currency values are stored as `BigDecimal` (`NUMERIC(19, 2)`) in INR (`₹`).
2. **Active Semester Configuration:** `portal.active-semester` defaults to `2025-SPRING` unless overridden by `PORTAL_ACTIVE_SEMESTER`.
3. **CSRF Protection:** All mutating HTTP requests (`POST`, `PUT`, `DELETE`) require a valid `X-CSRF-TOKEN` header obtained from `GET /api/session` (except `/h2-console/**` in `dev`).
4. **Database Profiles:** Automated tests run in `dev` profile against in-memory H2 (`jdbc:h2:mem:portal`); production tests run in `prod` profile against PostgreSQL with `ddl-auto=validate` and Flyway enabled.
5. **Seed Accounts:**
   - **Dev (`dev`):** `dean` / `admin123`, `finance` / `store123`, `aareen` / `password123` (`2025CSB001`).
   - **Prod (`docs/supabase_seed.sql`):** `dean` / `DeanPass@2025`, `finance` / `FinancePass@2025`, `aareen` / `DeanPass@2025` (`2025CSB001`).

---

## 4. Test Environment Requirements

| Layer | Component | Specification |
| :--- | :--- | :--- |
| **Client** | Browsers | Google Chrome 120+, Mozilla Firefox 120+, Apple Safari 17+, Microsoft Edge |
| **Frontend** | Web / SPA | Vanilla HTML5/CSS3/ES6 (`static/`) and Angular 20.3.36 (`frontend/`), Node.js 22 LTS |
| **Backend** | Runtime & API | Java 17/21 LTS, Spring Boot 3.3.5, Spring Security 6.x |
| **Database** | Persistence | H2 2.2 (Dev/Test) & PostgreSQL 15+ / Supabase Session Pooler (Prod) with Flyway |
| **Build & Test** | Tooling | Maven 3.9+, JUnit 5, Spring MockMvc |

---

## 5. User Roles and Permissions Matrix

| Endpoint / Action | Guest (Anonymous) | Student (`ROLE_STUDENT`) | Dean / Admin (`ROLE_DEAN`) | Finance (`ROLE_FINANCE`) |
| :--- | :--- | :--- | :--- | :--- |
| `GET /api/session`, `GET /api/clubs` | Allowed | Allowed | Allowed | Allowed |
| `GET /api/proposals` | Allowed (OTP hidden) | Allowed (OTP only for own) | Allowed | Allowed |
| `POST /api/register` | Allowed (`PENDING`) | Allowed | Allowed | Allowed |
| `POST /login`, `POST /api/staff-login` | Allowed | Allowed | Allowed | Allowed |
| `POST /api/proposals` | Denied (`401`) | Allowed (Club Officer only; `403` otherwise) | Denied (`403`) | Denied (`403`) |
| `POST /api/proposals/{id}/reconcile` | Denied (`401`) | Allowed (Submitter only; `403` otherwise) | Denied (`403`) | Denied (`403`) |
| `GET /api/dean/metrics`, `/api/dean/proposals` | Denied (`401`) | Denied (`403`) | Allowed | Denied (`403`) |
| `POST /api/dean/proposals/{id}/approve` | Denied (`401`) | Denied (`403`) | Allowed | Denied (`403`) |
| `POST /api/dean/proposals/{id}/reject` | Denied (`401`) | Denied (`403`) | Allowed | Denied (`403`) |
| `GET /api/dean/users`, `/users/{id}/approve\|reject` | Denied (`401`) | Denied (`403`) | Allowed | Denied (`403`) |
| `GET /api/finance/disbursements` | Denied (`401`) | Denied (`403`) | Denied (`403`) | Allowed |
| `POST /api/finance/disbursements/{id}/release` | Denied (`401`) | Denied (`403`) | Denied (`403`) | Allowed |

---

## 6. Defect Severity and Status Definitions

### 6.1 Severity Levels
- **Critical (P1):** Application crash, treasury overdraw / escrow corruption, double-booked venue, unauthorized fund disbursement without valid OTP, or authentication/RBAC bypass.
- **High (P2):** Core workflow failure without workaround (login failure for approved user, proposal submission failing for valid officer, Flyway migration error, broken modal action).
- **Medium (P3):** Validation glitch or UI defect with workaround (missing word count refresh, dark-mode contrast mismatch on a secondary badge).
- **Low (P4):** Cosmetic alignment, minor text typo, non-blocking tooltip glitch.

### 6.2 Defect Lifecycle
`NEW -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> VERIFIED -> CLOSED` (or `REOPENED` / `REJECTED`).

---

## 7. Comprehensive Functional, Security, Validation & Boundary Test Cases

### 7.1 Authentication, Registration Approval & RBAC (`AUTH`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **AUTH-001** | Student Registration (`PENDING` state) | `username: "new_stu"`, `password: "Pass12345"`, `rollNumber: "2025CSB099"` | 1. Send `POST /api/register` with valid JSON + CSRF. 2. Inspect DB record. | HTTP `201 Created`. Student saved with `accountStatus="PENDING"` and BCrypt-hashed password. | Critical | Positive | Guest |
| **AUTH-002** | Block Login Before Admin Approval | Newly registered `"new_stu"` (`accountStatus="PENDING"`) | 1. Send `POST /login` with valid username and password. | HTTP `401 Unauthorized` with message `"Account is pending Admin/Dean approval..."`. | Critical | Security | Guest |
| **AUTH-003** | Duplicate Username or Roll Rejection | Existing `"aareen"` / `"2025CSB001"` | 1. Send `POST /api/register` with duplicate username or roll number. | HTTP `409 Conflict`. DB remains unchanged. | High | Negative | Guest |
| **AUTH-004** | Roll Number Regex Validation | `rollNumber: "INVALID_ROLL"` | 1. Send `POST /api/register` with malformed roll number. | HTTP `400 Bad Request`. Registration rejected. | Medium | Validation | Guest |
| **AUTH-005** | Password Boundary (< 8 chars & > 72 bytes) | `password: "short12"` (7 chars) | 1. Send `POST /api/register` with 7-char password. | HTTP `400 Bad Request`. | High | Boundary | Guest |
| **AUTH-006** | Approved Student Login | `"aareen"` (`accountStatus="APPROVED"`) | 1. Send `POST /login` with valid credentials + CSRF. 2. Call `GET /api/session`. | HTTP `204 No Content` on login; `GET /api/session` returns `role="STUDENT"` and club offices. | Critical | Positive | Student |
| **AUTH-007** | Staff Login (Dean & Finance) | `staffId: "dean"`, `passcode: "admin123"`, `role: "DEAN"` | 1. Send `POST /api/staff-login` with valid staff payload. | HTTP `200 OK` returning `role="DEAN"` and `fullName`. Session established. | Critical | Positive | Dean / Finance |
| **AUTH-008** | Staff Role Mismatch Blocked | `staffId: "dean"`, `passcode: "admin123"`, `role: "FINANCE"` | 1. Attempt Dean login while requesting `role="FINANCE"`. | HTTP `403 Forbidden` (`"Staff account role mismatch"`). | High | Security | Guest |
| **AUTH-009** | CSRF Token Enforcement | Missing `X-CSRF-TOKEN` header | 1. Send `POST /api/proposals` without CSRF header. | HTTP `403 Forbidden`. Request rejected. | Critical | Security | Student |
| **AUTH-010** | Rate Limiter Enforcement | 11 consecutive `POST /login` requests within 60s | 1. Send 11 `POST /login` requests from same IP. | Requests 1-10 processed; request 11 returns HTTP `429 Too Many Requests` with `Retry-After`. | High | Security | Guest |
| **AUTH-011** | RBAC Endpoint Protection | Student session calling `/api/dean/metrics` or `/api/finance/disbursements` | 1. Send `GET /api/dean/metrics` as Student. 2. Send `GET /api/finance/disbursements` as Dean. | HTTP `403 Forbidden` on both cross-role requests. | Critical | Security | Student / Dean |

### 7.2 Admin / Dean User Management (`USER`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **USER-001** | List Registered Users | Dean authenticated; pending & approved students exist | 1. Send `GET /api/dean/users`. | HTTP `200 OK` returning all student accounts ordered by `id DESC`. | High | Positive | Dean |
| **USER-002** | Approve Pending User | Pending user ID `X`; Dean `"dean"` logged in | 1. Send `POST /api/dean/users/{X}/approve`. 2. Attempt `POST /login` as user `X`. | HTTP `200 OK`; `accountStatus="APPROVED"`, `approvedByStaffId="dean"`. User `X` can now log in (`204`). | Critical | Positive | Dean |
| **USER-003** | Reject Pending User | Pending user ID `Y`; Dean logged in | 1. Send `POST /api/dean/users/{Y}/reject`. 2. Attempt `POST /login` as user `Y`. | HTTP `200 OK`; `accountStatus="REJECTED"`. User `Y` remains blocked (`401`). | High | Positive | Dean |
| **USER-004** | Non-Existent User Approval | `id: 99999` | 1. Send `POST /api/dean/users/99999/approve`. | HTTP `404 Not Found`. | Medium | Negative | Dean |

### 7.3 Club Proposals & Anti-Exploit Locks (`PROP`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **PROP-001** | Submit Valid Proposal | `"aareen"` (ACM President), unique venue/date, 2 valid line items | 1. Send `POST /api/proposals` with valid payload. | HTTP `201 Created`. `requestedAmount` equals sum of line items; `status="SUBMITTED"`. | Critical | Positive | Student |
| **PROP-002** | Non-Officer Submission Blocked | Student without `PRESIDENT`/`TREASURER` office for target club | 1. Non-officer sends `POST /api/proposals` for ACM. | HTTP `403 Forbidden`. Proposal rejected. | Critical | Security | Student |
| **PROP-003** | Venue & Date Collision Lock | Existing proposal at `"Auditorium Hall B"` on `D+25` | 1. Submit second proposal for `"Auditorium Hall B"` on `D+25`. | HTTP `409 Conflict` (`Venue collision`). | Critical | Boundary | Student |
| **PROP-004** | 14-Day Delinquency Lock | Club has a `DISBURSED` proposal with `disbursedAt` > 14 days ago | 1. Officer of delinquent club submits a new proposal. | HTTP `409 Conflict` (Delinquency lock). | High | Security | Student |
| **PROP-005** | Empty / Invalid Budget Items | `items: []` or `amount <= 0` | 1. Send `POST /api/proposals` with empty items or zero amount. | HTTP `400 Bad Request`. | High | Validation | Student |
| **PROP-006** | Handover OTP Privacy Masking | Approved proposal with `handoverOtp: "719402"` | 1. Call `GET /api/proposals` as anonymous guest or another student. | HTTP `200 OK`; `handoverOtp` is `null` for non-submitters and guests. | Critical | Security | Guest / Student |

### 7.4 Dean Adjudication, Escrow & Digital Signatures (`DEAN`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **DEAN-001** | Approve Grant & Lock Escrow | Submitted proposal (`₹22,000`), available pool `₹9,50,000` | 1. Dean sends `POST /api/dean/proposals/{id}/approve` with `approvedAmount: 20000`, `priority: "HIGH"`. | HTTP `200 OK`. `status="APPROVED"`, 6-digit `handoverOtp` generated, `committedBudget` increases by `20000`, `approvedByStaffId="dean"`. | Critical | Positive | Dean |
| **DEAN-002** | Re-Adjust Approved Grant (Delta) | Already `APPROVED` proposal (`₹20,000`) | 1. Dean re-approves with `approvedAmount: 15000`. | HTTP `200 OK`. `committedBudget` decreases by `5000` (no double-counting). | Critical | Boundary | Dean |
| **DEAN-003** | Treasury Cap Overdraw Guard | `approvedAmount` exceeds `availableBudget` | 1. Dean sends approval for `₹20,00,000`. | HTTP `409 Conflict` (`Treasury Cap Exceeded`). | Critical | Boundary | Dean |
| **DEAN-004** | Attach Valid PNG Signature | `signature: "data:image/png;base64,..."` (< 100KB) | 1. Dean approves proposal with canvas PNG Data URL. 2. Fetch proposal. | `deanSignature` persisted and returned in `ProposalView`. | High | Positive | Dean |
| **DEAN-005** | Reject Invalid / Oversized Signature | `signature: "data:image/svg+xml..."` or > 100,000 chars | 1. Send approval with non-PNG or >100KB signature string. | HTTP `400 Bad Request` (`Signature must be a valid PNG image under 100KB`). | High | Security | Dean |
| **DEAN-006** | Reject Approved Proposal Releases Escrow | Proposal `APPROVED` with `₹50,000` committed | 1. Dean sends `POST /api/dean/proposals/{id}/reject` with reason. | HTTP `200 OK`. `status="REJECTED"`, `handoverOtp=null`, `committedBudget` reduced by `50,000`. | High | Positive | Dean |

### 7.5 Finance Disbursement & Reconciliation (`FIN`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **FIN-001** | Disburse Funds with Valid OTP & Roll | `APPROVED` proposal, `handoverOtp: "719402"`, `verifiedRoll: "2025CSB001"` | 1. Finance sends `POST /api/finance/disbursements/{id}/release`. | HTTP `200 OK`. `status="DISBURSED"`, `committedBudget` moves to `disbursedBudget`, `disbursedAt` set. | Critical | Positive | Finance |
| **FIN-002** | Reject Disbursement on Wrong OTP | `handoverOtp: "000000"` | 1. Finance sends release request with wrong OTP. | HTTP `401 Unauthorized` (or `400`/`409`). Funds remain in escrow. | Critical | Security | Finance |
| **FIN-003** | Reject Disbursement on Roll Mismatch | `verifiedRoll: "2025CSB999"` | 1. Finance sends release with non-matching treasurer roll. | Request rejected; `status` remains `APPROVED`. | High | Security | Finance |
| **FIN-004** | Post-Event Reconciliation | `DISBURSED` proposal submitted by `"aareen"` | 1. `"aareen"` sends `POST /api/proposals/{id}/reconcile` with `actualAttendees` and `invoiceSummary`. | HTTP `200 OK`. `status="RECONCILED"`. | High | Positive | Student |

### 7.6 System, Health, Flyway & Scheduled Backups (`SYS`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **SYS-001** | Actuator Health Probe | Application running | 1. Send unauthenticated `GET /actuator/health`. | HTTP `200 OK` with `{"status":"UP"}`. | High | API | Guest |
| **SYS-002** | Flyway Schema Migration (`V1__init.sql`) | Empty DB on startup | 1. Boot Spring Boot against clean DB. | Flyway applies `V1__init.sql` (`version v1`), creating all 7 tables without errors. | Critical | Integration | System |
| **SYS-003** | Profile Isolation (`prod` vs `dev`) | `--spring.profiles.active=prod` | 1. Start app in `prod` profile. | `seedDemoData` (`@Profile("dev")`) does not execute; H2 console disabled. | High | Security | DevOps |
| **SYS-004** | H2 Online Backup & Pruning | `jdbc:h2:file:` datasource | 1. Trigger `DatabaseBackupScheduler.runScheduledBackup()`. | Zip backup created in `./backups/` and old backups beyond `retainCount` pruned. | Medium | System | System |

### 7.7 Frontend UI, Wizard, Dark Mode & Signature Pad (`UI`)

| ID | Feature / Scenario | Test Data & Preconditions | Test Steps | Expected Result | Priority | Type | Role |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **UI-001** | Landing Page & Role Deep-Linking | Unauthenticated user on `/` | 1. Click **Dean of Student Affairs** CTA on Landing Page. | Navigates to `/login.html?role=dean` (or `/login?role=dean`) with Dean tab active. | High | UI | Guest |
| **UI-002** | Registration Pending Banner | On `login.html` | 1. Fill valid username, roll, password and click **Register**. | Green confirmation banner appears; form resets; user not redirected. | High | UI | Guest |
| **UI-003** | 50-Word Wizard Validation | On Step 2 (`purpose` with 12 words) | 1. Click **Continue to Next Step**. | Navigation blocked; red word badge shows `12 / 50 words` and error message shown. | High | Validation | Student |
| **UI-004** | Quick-Fill Preset Template | On Grant Wizard | 1. Click **36h Hackathon** preset chip. | All 6 steps populate with >=50-word narratives, dates, and 3 budget items; badges turn green. | Medium | UI | Student |
| **UI-005** | Dark Mode Toggle & Persistence | Any page | 1. Click `#themeToggleBtn` (Dark). 2. Reload page (`F5`). | `data-theme="dark"` persists via `localStorage`; high contrast across cards and Dossier modal. | High | UI | All |
| **UI-006** | Dean Signature Pad & Dossier Render | In `#grantAdjudicationModal` | 1. Click **Auto-Sign Name** (or draw on `<canvas>`). 2. Approve. 3. Open **View Dossier**. | PNG signature captured, saved, and rendered in Section 7 of Dossier modal. | High | UI | Dean |
| **UI-007** | Responsive & Reduced Motion | Viewport `375x667` / `prefers-reduced-motion: reduce` | 1. Resize to mobile width. | Dashboard stacks to 1 column cleanly; no horizontal overflow; animations disabled when reduced motion set. | Medium | UI | All |

---

## 8. Dedicated REST API Test Table

| API Test ID | Verb | Endpoint | Purpose | Request Body / Params | Expected Status | Validation Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **API-AUTH-01** | `POST` | `/api/register` | Register pending student | `{username, password, rollNumber}` | `201` | Student saved with `accountStatus="PENDING"` |
| **API-AUTH-02** | `POST` | `/login` | Student form login | Form: `username`, `password` | `204` | Session cookie set (`401` if `PENDING` or wrong pass) |
| **API-AUTH-03** | `POST` | `/api/staff-login` | Dean/Finance login | `{staffId, passcode, role}` | `200` | Role & fullName returned (`403` on role mismatch) |
| **API-AUTH-04** | `GET` | `/api/session` | Fetch session + CSRF | Cookie | `200` | Returns `csrf`, `username`, `role`, `offices` |
| **API-USER-01** | `GET` | `/api/dean/users` | List student accounts | Dean session | `200` | JSON array of `StudentAccountView` |
| **API-USER-02** | `POST` | `/api/dean/users/{id}/approve` | Approve student | Dean session + CSRF | `200` | `accountStatus="APPROVED"`, `approvedByStaffId` set |
| **API-PROP-01** | `GET` | `/api/proposals` | List proposals | Optional `?q=` | `200` | Array of `ProposalView`; OTP masked if unauthorized |
| **API-PROP-02** | `POST` | `/api/proposals` | Submit grant proposal | `ProposalSubmission` JSON | `201` | `status="SUBMITTED"`; `409` on venue/delinquency lock |
| **API-DEAN-01** | `GET` | `/api/dean/metrics` | Treasury pool metrics | Dean session | `200` | `totalBudget`, `committedBudget`, `disbursedBudget`, `availableBudget` |
| **API-DEAN-02** | `POST` | `/api/dean/proposals/{id}/approve` | Approve/adjust + sign | `{approvedAmount, priority, note, signature}` | `200` | Escrow updated; `handoverOtp` + `deanSignature` saved |
| **API-DEAN-03** | `POST` | `/api/dean/proposals/{id}/reject` | Reject proposal | `{reason}` | `200` | `status="REJECTED"`; prior escrow released |
| **API-FIN-01** | `GET` | `/api/finance/disbursements` | View approved queue | Finance session | `200` | List of approved/disbursed proposals |
| **API-FIN-02** | `POST` | `/api/finance/disbursements/{id}/release` | Release funds via OTP | `{handoverOtp, verifiedRoll}` | `200` | `status="DISBURSED"`; `disbursedBudget` incremented |
| **API-PROP-03** | `POST` | `/api/proposals/{id}/reconcile` | Reconcile event bills | `{actualAttendees, invoiceSummary}` | `200` | `status="RECONCILED"` |
| **API-SYS-01** | `GET` | `/actuator/health` | Health probe | None | `200` | `{"status":"UP"}` |

---

## 9. End-to-End (E2E) Test Scenarios

### E2E Scenario 1: New Student Onboarding -> Admin Approval -> Grant Submission
- **Goal:** Verify end-to-end registration gating, Admin approval, and proposal creation.
- **Steps:**
  1. Guest opens `/login.html`, enters `new_lead` / `2025CSB088` / `StrongPass12`, clicks **Register**.
  2. Confirmation banner shows `PENDING` status; attempting **Sign In** returns `401`.
  3. Dean signs in (`dean`), approves `new_lead` in **New User Registration Approvals**.
  4. `new_lead` signs in successfully (once assigned a club office, submits a 6-step proposal using a preset).

### E2E Scenario 2: Full Grant Lifecycle (Submit -> Adjust & Sign -> OTP Disburse -> Reconcile)
- **Goal:** Verify atomic treasury accounting across all 3 roles.
- **Steps:**
  1. `aareen` (`ACM` President) submits a `₹30,000` proposal; status is `SUBMITTED`.
  2. `dean` opens **Approve & Adjust**, sets allocation to `₹25,000` (`85%`), clicks **Auto-Sign Name**, and clicks **Approve & Lock Escrow**.
  3. Verify `committedBudget` increases by `₹25,000`, `approvedByName` is recorded, and 6-digit OTP appears for `aareen`.
  4. `finance` enters `2025CSB001` and the 6-digit OTP, clicks **Disburse**.
  5. Verify `committedBudget` decreases by `₹25,000` and `disbursedBudget` increases by `₹25,000`.
  6. `aareen` submits post-event reconciliation; status becomes `RECONCILED`.

### E2E Scenario 3: Anti-Exploit Guards (Venue Collision & Treasury Cap)
- **Goal:** Verify concurrent venue double-booking and budget overdraw are blocked.
- **Steps:**
  1. `aareen` submits proposal for `Main Auditorium` on `D+30`.
  2. `alex` (`ROBOTICS`) attempts to submit for `Main Auditorium` on `D+30` -> blocked with `409 Conflict`.
  3. `dean` attempts to approve a grant exceeding `availableBudget` -> blocked with `409 Conflict`.

---

## 10. Regression Test Checklist
- [ ] **Automated Backend Suite:** Run `mvn test` (all 8 tests in `PortalTest` pass).
- [ ] **JavaScript Syntax Check:** Run `node --check src/main/resources/static/portal.js` (zero syntax errors).
- [ ] **Production Packaging:** Run `mvn package -DskipTests` and verify `target/club-ledger-1.0.0.jar` builds cleanly.
- [ ] **Flyway & Supabase Check:** Boot with `--spring.profiles.active=prod` against PostgreSQL and verify `GET /actuator/health` returns `{"status":"UP"}`.
- [ ] **Dark Mode & Dossier Print Check:** Toggle Dark Mode, open Official Dossier Modal, verify contrast and signature rendering.
- [ ] **Security Baseline:** Confirm unauthenticated `GET /api/dean/proposals` and `GET /api/finance/disbursements` return `401`, and Student calls return `403`.

---

## 11. Requirements Traceability Matrix (RTM)

| Requirement ID | Requirement Description | Test Case IDs | Verification Method |
| :--- | :--- | :--- | :--- |
| **FR-1** | Student Registration & Admin Approval Gating | `AUTH-001`, `AUTH-002`, `USER-001`, `USER-002`, `USER-003`, `UI-002` | Automated Integration (`PortalTest`) + UI |
| **FR-2** | Multi-Role Authentication, CSRF & Rate Limiting | `AUTH-006`, `AUTH-007`, `AUTH-008`, `AUTH-009`, `AUTH-010`, `AUTH-011` | Automated Integration + Security |
| **FR-3** | 6-Step Proposal Wizard & 50-Word Validation | `PROP-001`, `PROP-005`, `UI-003`, `UI-004` | Automated Integration + Manual UI |
| **FR-4** | Anti-Exploit Locks (Officer, Venue, Delinquency) | `PROP-002`, `PROP-003`, `PROP-004` | Automated Integration (`PortalTest`) |
| **FR-5** | Dean Grant Adjustment & Atomic Escrow Lock | `DEAN-001`, `DEAN-002`, `DEAN-003`, `DEAN-006` | Automated Integration + Manual UI |
| **FR-6** | Dean Approver Attribution & PNG Signature | `DEAN-004`, `DEAN-005`, `UI-006` | Integration + UI |
| **FR-7** | Finance OTP Disbursement & Reconciliation | `FIN-001`, `FIN-002`, `FIN-003`, `FIN-004`, `PROP-006` | Automated Integration (`PortalTest`) |
| **FR-8** | Dark Mode, Dossier Modal & Responsiveness | `UI-001`, `UI-005`, `UI-007` | Manual UI / Accessibility |
| **FR-9** | PostgreSQL/Flyway & Actuator Health | `SYS-001`, `SYS-002`, `SYS-003`, `SYS-004` | Automated Integration + Smoke Test |

---

## 12. Missing Requirements, Ambiguities & Assumptions
1. **Self-Registered Student Club Assignment (To Confirm):** Newly approved students have no `ClubOfficer` assignment by default; an Admin/DB assignment is currently required before a new student can submit a grant proposal for a club.
2. **Venue Normalization (Assumption):** Venue collision checks `(venue, eventDate)` via exact string match; minor spelling variations (e.g., `"Main Hall"` vs `"main hall"`) are treated as distinct unless normalized server-side.
3. **Password Reset Flow (Missing Requirement):** No self-service "Forgot Password" reset flow is implemented in the current MVP; password resets require administrative DB update.
4. **Angular Migration Cutover (In Progress):** `frontend/` contains the Angular 20 migration awaiting `npm install && npm run build` in an online environment to replace the current Vanilla files in `src/main/resources/static/`.

---

## 13. Suggested Automation Candidates & Execution Strategy
1. **Tier 1 (Backend Integration & Security):** Expand [PortalTest.java](file:///Users/aareen_dakway/Desktop/Programming%20shit/SEPM/campus-lost-and-found/src/test/java/campus/PortalTest.java) (`MockMvc`) to cover `DEAN-002` (escrow delta), `DEAN-005` (PNG signature validation), and `AUTH-010` (rate limit `429`).
2. **Tier 2 (Angular Unit Specs):** Run `ng test --watch=false` in `frontend/` covering `AuthService`, `ThemeService`, `GrantWizardComponent` 50-word validator, and `csrfInterceptor`.
3. **Tier 3 (E2E Browser Suite):** Use Playwright (`npx playwright test`) for E2E Scenarios 1-3 across Chrome and mobile (`375x667`) viewports in Light and Dark modes.
4. **Execution Order:** `mvn test` -> `node --check` / `npm test` -> `mvn package -DskipTests` -> E2E smoke test against `prod` profile.

---

## 14. Test Coverage and Execution Summary

| Domain Module | Total Test Cases | Positive | Negative / Boundary | Security | API / UI | Status |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| **Authentication & RBAC (`AUTH`)** | 11 | 3 | 3 | 5 | 0 | Documented (8 covered in `PortalTest`) |
| **User Management (`USER`)** | 4 | 3 | 1 | 0 | 0 | Documented |
| **Proposals & Locks (`PROP`)** | 6 | 1 | 2 | 3 | 0 | Documented |
| **Dean Escrow & Signatures (`DEAN`)** | 6 | 3 | 2 | 1 | 0 | Documented |
| **Finance & Reconciliation (`FIN`)** | 4 | 2 | 0 | 2 | 0 | Documented |
| **System, Flyway & Backups (`SYS`)** | 4 | 2 | 0 | 1 | 1 | Documented |
| **Frontend UI & Experience (`UI`)** | 7 | 0 | 1 | 0 | 6 | Documented |
| **REST API Direct Checks (`API`)** | 15 | 14 | 1 | 0 | 0 | Documented |
| **TOTAL** | **57** | **28** | **10** | **12** | **7** | **100% Mapped to Codebase** |
