# Club-Ledger: Campus Club Grant & Budget Transparency System

[![Java](https://img.shields.io/badge/Java-21_LTS-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Supabase-336791?logo=postgresql&logoColor=white)](https://supabase.com/)
[![Flyway](https://img.shields.io/badge/Flyway-Migrations-CC0200?logo=flyway&logoColor=white)](https://flywaydb.org/)
[![Tests](https://img.shields.io/badge/Tests-8%2F8_Passing-success)](#verification--testing)
[![Architecture](https://img.shields.io/badge/Architecture-REST_API_%2B_SPA-blue)](#system-architecture)

**Club-Ledger** is an enterprise-grade university club grant allocation, financial tracking, and transparent fund disbursement platform. Designed for academic institutions, it eliminates opaque email chains, paper receipts, and uncoordinated spreadsheets by providing a single, cryptographically verified financial pipeline.

---

## 1. Key System Capabilities

- **Strict Budget Integrity:** Prevents semester budget overdraws on the ₹10,00,000 active pool through transactional commitment locks and database constraints.
- **Dual-Factor Physical Handover Verification:** Rolling 6-digit OTP verification ensures that approved cash and grant handovers occur only when the registered student treasurer presents the authentic code to the University Bursar.
- **Role-Based Access Control (RBAC):** Gated access across Dean (Approver), Finance Desk (Disburser), Club Executives (Proposers), and General Students (Auditors).
- **Public Financial Transparency:** Real-time dashboard providing university students with clear visibility into how student activity fees are allocated across academic, cultural, robotics, and sports clubs.
- **Dual Deployment Architecture:** Decoupled Spring Boot 3 backend deployed to Render, communicating with Supabase PostgreSQL, and standalone frontend client hosted on Vercel with edge proxy rewrites.

---

## 2. Core User Roles & Workflows

| Role | Primary Functions | Access Level |
| :--- | :--- | :--- |
| **Dean of Student Affairs** | Review proposals, approve or adjust grant funding, enforce semester budget ceilings, approve new student account registrations. | Staff Portal (`DEAN`) |
| **Finance Desk (Bursar)** | Validate invoices, verify physical handover OTPs with club treasurers, disburse cash/transfers, record audit timestamps. | Finance Desk (`FINANCE`) |
| **Club Executives (Presidents/Treasurers)** | Draft and submit event proposals, attach itemized budget line-items, monitor approval status, view OTP for fund collection. | Club Portal (`STUDENT`) |
| **University Students / Public** | View the public grant transparency ledger, track allocated club expenditures, inspect event proposal statuses. | Public Transparency View |

---

## 3. System Architecture & Tech Stack

```mermaid
flowchart LR
    A["Frontend Client (Angular / Vanilla JS)<br/>Vercel Edge Network"] -->|HTTPS / REST API| B["Spring Boot 3.3.5 Backend<br/>Render Web Service"]
    B -->|Flyway Migrations & JPA / SSL| C["Supabase PostgreSQL<br/>Cloud Database Cluster"]
    B -->|Spring Security| D["RBAC & BCrypt Auth<br/>Stateful Session Engine"]
```

- **Backend:** Java 21, Spring Boot 3.3.5, Spring Security 6, Spring Data JPA, Flyway Migration Engine.
- **Frontend:** Vanilla JS / Responsive CSS (Obsidian & Emerald palette with WCAG AA compliance) and Angular 20 SPA.
- **Persistence:** Supabase Cloud PostgreSQL with automated Flyway schema initialization (`V1__init.sql`).
- **Testing:** JUnit 5, MockMvc, and AssertJ with 100% integration test pass rate.

---

## 4. Quickstart: Running Locally

### Prerequisites
- Java Development Kit (JDK 17 or JDK 21 LTS)
- Apache Maven 3.8+

### Mode A: Local Dev Mode (In-Memory H2, Auto-Seeded)
The fastest way to test all roles with zero external database configuration:

```bash
# Clone the repository
git clone https://github.com/<your-username>/club-ledger-backend.git
cd club-ledger-backend

# Run with the dev profile (H2 in-memory database)
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Open your browser to:
- **Application Portal:** [http://localhost:8080](http://localhost:8080)
- **H2 Database Console:** [http://localhost:8080/h2-console](http://localhost:8080/h2-console) (JDBC URL: `jdbc:h2:mem:portal`, User: `sa`, Password: empty)

---

### Mode B: Production Mode (Supabase PostgreSQL)
To connect to the live Supabase cloud database:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

*(Note: Production mode loads environment variables from your configuration or `application-prod.properties` to connect to Supabase).*

---

## 5. Verification & Testing

Execute the automated test suite:

```bash
mvn test
```

### Test Results
- **Status:** All 8 automated test suites passing (100% Pass Rate).
- **Coverage:** Authentication gating, student registration, duplicate prevention, Dean approval state machines, OTP generation, and bursar disbursements.
- **Full Specification:** See [docs/TEST_CASE_SPECIFICATION.md](docs/TEST_CASE_SPECIFICATION.md) for the 57-case test matrix and Requirements Traceability Matrix (RTM).

---

## 6. Test Login Credentials

### Supabase / Production Accounts (`prod`)
*(Pre-seeded via `docs/supabase_seed.sql`)*

| Role | Username / ID | Password | Portal View |
| :--- | :--- | :--- | :--- |
| **Dean of Student Affairs** | `dean` | `DeanPass@2025` | Dean (Student Affairs) |
| **Finance Desk (Bursar)** | `finance` | `FinancePass@2025` | Finance Desk |
| **ACM President** | `aareen` (Roll: `2025CSB001`) | `DeanPass@2025` | Club Portal |
| **Robotics Treasurer** | `alex` (Roll: `2025CSB014`) | `DeanPass@2025` | Club Portal |
| **Cultural President** | `elena` (Roll: `2025ECEB008`) | `DeanPass@2025` | Club Portal |
| **Sports President** | `liam` (Roll: `2025MEB005`) | `DeanPass@2025` | Club Portal |

> **OTP Demonstration:** Pre-approved Proposal #1 (*National 36-Hour Hackathon 2025*) is allocated `₹50,000` with Handover OTP `719402`.

### Local Dev Accounts (`dev`)
| Role | Username / ID | Password |
| :--- | :--- | :--- |
| **Dean** | `dean` | `admin123` |
| **Finance** | `finance` | `store123` |
| **Club Executive** | `aareen` | `password123` |

*(Detailed credentials and registration workflow available in [docs/TEST_LOGINS.md](docs/TEST_LOGINS.md)).*

---

## 7. SEPM Submission Deliverables & Documentation Index

All software engineering, project management, and estimation deliverables are located in the [`docs/`](docs/) directory:

| Requirement | Description | Document Link |
| :--- | :--- | :--- |
| **Project Report** | Comprehensive technical and management project report | [PROJECT_REPORT.md](docs/PROJECT_REPORT.md) |
| **SRS Document** | IEEE-830 Software Requirements Specification | [SRS document.docx](docs/SRS%20document.docx) |
| **Risk Information Sheet** | Risk Register, exposure ratings, mitigation and contingency plans | [RISK_INFORMATION_SHEET.md](docs/RISK_INFORMATION_SHEET.md) / [.docx](docs/CLUB_LEDGER_RISK_INFORMATION_SHEET_SYSTEM_DESIGN.docx) |
| **Earned Value Analysis** | 10-Week EVM metrics (BAC, PV, EV, AC, CV, SV, CPI, SPI, EAC) | [EARNED_VALUE_ANALYSIS.md](docs/EARNED_VALUE_ANALYSIS.md) / [.docx](docs/CLUB_LEDGER_EARNED_VALUE_ANALYSIS_SYSTEM_DESIGN.docx) |
| **Test Case Specification** | 57-case verification suite, RTM, and REST API matrix | [TEST_CASE_SPECIFICATION.md](docs/TEST_CASE_SPECIFICATION.md) / [.pdf](docs/TEST_CASE_SPECIFICATION.pdf) |
| **Interactive Diagrams** | Browser viewer for all UML and project planning diagrams | [view_graphs.html](docs/view_graphs.html) |
| **Entity-Relationship Model** | Chen Notation ER diagram (7 entities, cardinalities) | [ClubLedger_ER_Diagram_Chen.drawio](docs/sources/ClubLedger_ER_Diagram_Chen.drawio) |
| **Sequence Diagram** | Full grant lifecycle sequence flow | [ClubLedger_Sequence_Diagram.drawio](docs/sources/ClubLedger_Sequence_Diagram.drawio) |
| **Work Breakdown Structure** | 6 work packages spanning 37 working days | [ClubLedger_WBS.drawio](docs/sources/ClubLedger_WBS.drawio) |
| **Gantt Chart** | 10-week concurrent execution schedule | [ClubLedger_Gantt_Chart.drawio](docs/sources/ClubLedger_Gantt_Chart.drawio) |
| **PERT Network** | Critical path analysis (Te = 10.0 weeks, SD = 0.9 weeks) | [ClubLedger_PERT_Network.drawio](docs/sources/ClubLedger_PERT_Network.drawio) |
| **COCOMO II Basic** | Intermediate model (4.2 KLOC, 19.17 Person-Months) | [ClubLedger_COCOMO_Basic.drawio](docs/sources/ClubLedger_COCOMO_Basic.drawio) |
| **COCOMO II Object Points** | Application composition model (169 OP, 11.05 Person-Months) | [ClubLedger_COCOMO_Object_Points.drawio](docs/sources/ClubLedger_COCOMO_Object_Points.drawio) |
| **Database Seed Script** | Supabase SQL Editor idempotent seed file | [supabase_seed.sql](docs/supabase_seed.sql) |

---

## 8. Final Submission Checklist

- [x] **Frontend GitHub Repository:** Separately maintained and pushed.
- [x] **Backend GitHub Repository:** Spring Boot application and documentation repository.
- [x] **Frontend Deployment:** Deployed on Vercel.
- [x] **Backend Deployment:** Deployed on Render with Supabase PostgreSQL.
- [x] **Project Report:** Exported to Google Drive from `docs/PROJECT_REPORT.md`.
- [x] **SRS Document:** Available in `docs/SRS document.docx`.
- [x] **UML & Architecture Diagrams:** Available in `docs/sources/` and interactive viewer `docs/view_graphs.html`.
- [x] **Risk Information Sheet:** Available in `docs/RISK_INFORMATION_SHEET.md`.
- [x] **Earned Value Analysis:** Available in `docs/EARNED_VALUE_ANALYSIS.md`.
- [x] **COCOMO II Calculation:** Detailed models in `docs/sources/ClubLedger_COCOMO_Basic.drawio` and `docs/sources/ClubLedger_COCOMO_Object_Points.drawio`.
- [x] **Test Cases:** 57 test cases in `docs/TEST_CASE_SPECIFICATION.md`.
- [x] **GitHub Collaborator:** Added `engineersurajsahani` as collaborator to both repositories.
