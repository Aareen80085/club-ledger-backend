# Club-Ledger Backend: Campus Club Grant & Budget Transparency System

[![Java](https://img.shields.io/badge/Java-21_LTS-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Supabase-336791?logo=postgresql&logoColor=white)](https://supabase.com/)
[![Flyway](https://img.shields.io/badge/Flyway-Migrations-CC0200?logo=flyway&logoColor=white)](https://flywaydb.org/)
[![Tests](https://img.shields.io/badge/Tests-8%2F8_Passing-success)](#5-verification--automated-tests)
[![Deployment](https://img.shields.io/badge/Render-Docker_Web_Service-46E3B7?logo=render&logoColor=white)](#7-cloud-deployment-on-render)

This repository contains the **production Spring Boot 3 backend API** and all software engineering, architecture, and project management (SEPM) documentation for **Club-Ledger**.

- **Backend Repository:** [https://github.com/Aareen80085/club-ledger-backend](https://github.com/Aareen80085/club-ledger-backend)
- **Frontend Repository:** [https://github.com/Aareen80085/club-ledger-frontend](https://github.com/Aareen80085/club-ledger-frontend)

---

## 1. System Capabilities & Architecture

Club-Ledger delivers an automated, audit-ready financial governance pipeline for university student organizations:

- **Strict Budget Integrity:** Prevents semester budget overdraws on the ₹10,00,000 active pool through transactional commitment locks and database constraints.
- **Dual-Factor Physical Handover Verification:** Rolling 6-digit OTP verification ensures that approved cash and grant handovers occur only when the registered student treasurer presents the authentic code to the University Bursar.
- **Role-Based Access Control (RBAC):** Gated access across Dean (Approver), Finance Desk (Disburser), Club Executives (Proposers), and General Students (Auditors).
- **Public Financial Transparency:** Real-time dashboard providing university students with clear visibility into how student activity fees are allocated.
- **Automated Schema Migrations:** Flyway-managed reproducible schema creation (`V1__init.sql`) compatible with both Supabase PostgreSQL and H2.

```mermaid
flowchart LR
    A["Frontend Client (Angular / Vanilla JS)<br/>Vercel Edge Network"] -->|HTTPS / REST API| B["Spring Boot 3.3.5 Backend<br/>Render Web Service"]
    B -->|Flyway Migrations & JPA / SSL| C["Supabase PostgreSQL<br/>Cloud Database Cluster"]
    B -->|Spring Security| D["RBAC & BCrypt Auth<br/>Stateful Session Engine"]
```

---

## 2. Technology Stack

| Layer | Component | Version | Description |
| :--- | :--- | :--- | :--- |
| **Runtime** | OpenJDK | 21 LTS | High-performance Java runtime with virtual threads support |
| **Framework** | Spring Boot | 3.3.5 | Core web framework, REST controllers, dependency injection |
| **Security** | Spring Security | 6.x | Session-based authentication, RBAC, BCrypt password encryption, CORS |
| **Persistence** | Spring Data JPA / Hibernate | 6.5.x | ORM mapping, pessimistic write locks, transactional integrity |
| **Database Migration** | Flyway | 10.x | Version-controlled, reproducible SQL database migrations |
| **Database** | PostgreSQL (Supabase) | 15.x | Cloud relational database with connection pooling |
| **Testing** | JUnit 5 + MockMvc | 5.x | Automated integration tests for authentication and grant lifecycles |
| **Containerization** | Docker | Multi-stage | Optimized Alpine build and JRE runtime image for cloud hosting |

---

## 3. Environment Variables & `.env` Configuration

The backend supports automatic `.env` loading on startup via a built-in environment loader in `Portal.java`.

### Setting Up Local Environment
Copy the example template to create your `.env` file:

```bash
cp .env.example .env
```

### Environment Variables Matrix

| Variable | Required | Default | Description |
| :--- | :---: | :--- | :--- |
| `DB_URL` | Yes (in prod) | `jdbc:h2:file:./data/portal` | PostgreSQL JDBC connection URL |
| `DB_USERNAME` | Yes (in prod) | `SA` | PostgreSQL username |
| `DB_PASSWORD` | Yes (in prod) | (empty) | PostgreSQL password |
| `PORTAL_ACTIVE_SEMESTER` | No | `2025-SPRING` | Active academic semester code |
| `PORT` | No | `8080` | HTTP port (dynamically set by Render) |
| `COOKIE_SECURE` | No | `true` | Enforces Secure cookie flag behind HTTPS |

> **Security Note:** `.env` and `*.env` are strictly excluded in `.gitignore` to prevent secret leakage to GitHub.

---

## 4. Quickstart: Running Locally

### Prerequisites
- JDK 17 or JDK 21 LTS
- Apache Maven 3.8+

### Mode A: Local Dev Mode (In-Memory H2, Auto-Seeded)
Zero external dependencies required. Automatically seeds sample clubs, staff, and student accounts:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

- **Application Portal:** [http://localhost:8080](http://localhost:8080)
- **H2 Database Console:** [http://localhost:8080/h2-console](http://localhost:8080/h2-console) (JDBC URL: `jdbc:h2:mem:portal`, User: `sa`, Password: empty)

### Mode B: Production Mode (Supabase PostgreSQL)
Connects to the cloud Supabase PostgreSQL database using your `.env` configuration:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

---

## 5. Verification & Automated Tests

Run the complete integration test suite:

```bash
mvn test
```

### Automated Test Coverage (8/8 Passing)
- `campus.PortalTest`:
  - `unauthenticatedRedirectToLogin`: Validates that unauthorized requests are redirected to `/login.html`.
  - `studentRegistrationWorkflow`: Tests student onboarding and prevents duplicate usernames.
  - `deanStudentApprovalGating`: Verifies that pending students cannot log in until approved by Dean.
  - `roleBasedAccessControl`: Confirms 403/401 enforcement across `/api/dean/**` and `/api/finance/**`.
  - `proposalCreationAndItemization`: Validates proposal drafts and line-item cost computations.
  - `deanApprovalCommitmentLock`: Verifies atomic fund commitment from the semester pool.
  - `otpGenerationAndHandover`: Tests 6-digit rolling OTP generation for club treasurers.
  - `financeDisbursementAudit`: Validates final fund disbursement and audit logging.

---

## 6. REST API Reference

### Authentication & Session Endpoints
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/session` | Public | Returns current authenticated user, role, and CSRF token |
| `POST` | `/login` | Public | Standard form login (username + password) |
| `POST` | `/logout` | Authenticated | Terminates user session |
| `POST` | `/api/register` | Public | Submits student account registration (pending approval) |
| `POST` | `/api/staff-login` | Public | Administrative sign-in for Dean and Finance accounts |

### Public & Student Endpoints
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/clubs` | Public | Lists registered campus clubs and mentor details |
| `GET` | `/api/proposals` | Public | Lists all event grant proposals (transparency ledger) |
| `POST` | `/api/proposals` | `STUDENT` | Creates a new proposal with itemized budget line-items |
| `GET` | `/api/classification` | Public | Returns category classifications and pool limits |

### Dean (Student Affairs) Endpoints
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/dean/proposals` | `DEAN`, `ADMIN` | Fetches pending proposals requiring approval |
| `POST` | `/api/dean/proposals/{id}/decision` | `DEAN`, `ADMIN` | Approves (with amount adjustment) or rejects proposal |
| `GET` | `/api/dean/users/pending` | `DEAN`, `ADMIN` | Lists student registrations awaiting verification |
| `POST` | `/api/dean/users/{id}/approve` | `DEAN`, `ADMIN` | Approves student account for portal sign-in |

### Finance & Bursar Endpoints
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/finance/proposals` | `FINANCE`, `STOREROOM` | Fetches approved proposals queued for disbursement |
| `POST` | `/api/finance/disburse/{id}` | `FINANCE`, `STOREROOM` | Verifies handover OTP and records cash disbursement |
| `GET` | `/api/finance/budget-pool` | `FINANCE`, `DEAN` | Returns real-time pool balance (total, committed, disbursed) |

---

## 7. Cloud Deployment on Render

### Deployment Configuration
1. Create a new **Web Service** on [render.com](https://render.com).
2. Connect repository: `https://github.com/Aareen80085/club-ledger-backend`.
3. Configure the service:
   - **Runtime:** `Docker` *(detects the included multi-stage `Dockerfile`)*
   - **Branch:** `main`
   - **Instance Type:** `Free`
4. Configure Environment Variables:
   - `DB_URL`: `jdbc:postgresql://<supabase-host>:5432/postgres?sslmode=require`
   - `DB_USERNAME`: `postgres` (or pooler username `postgres.<ref>`)
   - `DB_PASSWORD`: `<your-supabase-db-password>`
   - `PORTAL_ACTIVE_SEMESTER`: `2025-SPRING`
   - `COOKIE_SECURE`: `true`

> **Supabase Connection Note for Render:** Render free-tier outbound connections use IPv4. If using direct connection `db.<ref>.supabase.co:5432` results in connection timeouts, use Supabase's Session Pooler on port `6543` (`aws-0-<region>.pooler.supabase.com:6543`) with username `postgres.<ref>`.

---

## 8. Test Login Credentials

### Supabase / Production Accounts (`prod`)
*(Pre-seeded via `docs/supabase_seed.sql`)*

| Role | Username / ID | Password | Access Area |
| :--- | :--- | :--- | :--- |
| **Dean of Student Affairs** | `dean` | `DeanPass@2025` | Dean (Student Affairs) |
| **Finance Desk (Bursar)** | `finance` | `FinancePass@2025` | Finance Desk |
| **ACM President** | `aareen` (Roll: `2025CSB001`) | `DeanPass@2025` | Club Executive Portal |
| **Robotics Treasurer** | `alex` (Roll: `2025CSB014`) | `DeanPass@2025` | Club Executive Portal |
| **Cultural President** | `elena` (Roll: `2025ECEB008`) | `DeanPass@2025` | Club Executive Portal |
| **Sports President** | `liam` (Roll: `2025MEB005`) | `DeanPass@2025` | Club Executive Portal |

> **Sample OTP Test:** Proposal #1 (*National 36-Hour Hackathon 2025*) is allocated `₹50,000` with Handover OTP `719402`.

*(Detailed credential descriptions available in [docs/TEST_LOGINS.md](docs/TEST_LOGINS.md)).*

---

## 9. Documentation Index

Complete SEPM specifications and estimation models located in [`docs/`](docs/):

| Document | Format | Description |
| :--- | :---: | :--- |
| **[PROJECT_REPORT.md](docs/PROJECT_REPORT.md)** | Markdown | Comprehensive final technical and management report |
| **[SRS document.docx](docs/SRS%20document.docx)** | Word (.docx) | IEEE-830 Software Requirements Specification (R1-R17) |
| **[RISK_INFORMATION_SHEET.md](docs/RISK_INFORMATION_SHEET.md)** | Markdown / [.docx](docs/CLUB_LEDGER_RISK_INFORMATION_SHEET_SYSTEM_DESIGN.docx) | Risk Register, exposure analysis, and mitigation plans |
| **[EARNED_VALUE_ANALYSIS.md](docs/EARNED_VALUE_ANALYSIS.md)** | Markdown / [.docx](docs/CLUB_LEDGER_EARNED_VALUE_ANALYSIS_SYSTEM_DESIGN.docx) | 10-Week EVM calculations (PV, EV, AC, CV, SV, CPI, SPI, EAC) |
| **[TEST_CASE_SPECIFICATION.md](docs/TEST_CASE_SPECIFICATION.md)** | Markdown / [.pdf](docs/TEST_CASE_SPECIFICATION.pdf) | 57-case test suite and Requirements Traceability Matrix |
| **[view_graphs.html](docs/view_graphs.html)** | Interactive HTML | Browser viewer for all UML and planning diagrams |
| **[ClubLedger_ER_Diagram_Chen.drawio](docs/sources/ClubLedger_ER_Diagram_Chen.drawio)** | Draw.io XML | Chen notation ER diagram (7 entities, cardinalities) |
| **[ClubLedger_Sequence_Diagram.drawio](docs/sources/ClubLedger_Sequence_Diagram.drawio)** | Draw.io XML | Sequence diagram of complete grant lifecycle |
| **[ClubLedger_WBS.drawio](docs/sources/ClubLedger_WBS.drawio)** | Draw.io XML | Work Breakdown Structure (6 packages, 37 working days) |
| **[ClubLedger_Gantt_Chart.drawio](docs/sources/ClubLedger_Gantt_Chart.drawio)** | Draw.io XML | 10-Week execution schedule |
| **[ClubLedger_PERT_Network.drawio](docs/sources/ClubLedger_PERT_Network.drawio)** | Draw.io XML | Critical path PERT network (Te = 10.0 weeks) |
| **[ClubLedger_COCOMO_Basic.drawio](docs/sources/ClubLedger_COCOMO_Basic.drawio)** | Draw.io XML | Intermediate COCOMO model (4.2 KLOC, 19.17 Person-Months) |
| **[ClubLedger_COCOMO_Object_Points.drawio](docs/sources/ClubLedger_COCOMO_Object_Points.drawio)** | Draw.io XML | COCOMO II Object Points model (169 OP, 11.05 Person-Months) |
| **[supabase_seed.sql](docs/supabase_seed.sql)** | SQL | Idempotent database seed script for Supabase SQL Editor |
