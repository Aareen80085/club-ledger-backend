# Club-Ledger: Final Project Report
## Campus Club Grant & Budget Transparency System

---

### Executive Summary

**Club-Ledger** is an enterprise-grade university club grant allocation, financial tracking, and transparent fund disbursement platform. Designed for higher education institutions, it replaces opaque email chains, paper receipts, and uncoordinated spreadsheets with an end-to-end governed financial pipeline.

The platform provides a single transparent source of truth where:
1. **Student Club Executives** draft, itemize, and submit event grant proposals.
2. **The Dean of Student Affairs** reviews, approves, or rejects proposals while tracking the active semester budget pool against financial ceilings.
3. **The University Finance Desk (Bursar)** validates invoices, enters physical disbursement handover OTPs, and verifies student identification before funds are disbursed.
4. **General Students & University Community** monitor public transparency dashboards to track allocated student activity fee expenditures.

The system was engineered following rigorous Software Engineering and Project Management (SEPM) methodologies, spanning IEEE-830 SRS specifications, 37 working days WBS scheduling, PERT critical path analysis, COCOMO II effort estimation, Earned Value Analysis (EVA), and automated end-to-end testing with a 100% test pass rate.

---

### 1. Project Background & Problem Statement

#### 1.1 Existing Challenges in Campus Activity Fund Management
- **Budget Overtasking & Race Conditions:** Clubs frequently submit overlapping funding requests without visibility into remaining semester pool allocations, leading to mid-semester budget deficits.
- **Lack of Verification at Cash Handover:** Traditional physical cash or check disbursements lack cryptographic authentication, creating discrepancies between approved grants and actual fund collection.
- **Audit & Compliance Deficits:** Institutional accrediting bodies require itemized receipts, audit trails, and student body verification for all mandatory student activity fees.
- **Fragmented User Experiences:** Administrative staff face high turnaround times reviewing unstandardized PDF proposals across disparate channels.

#### 1.2 Project Objectives
- Automate the end-to-end grant lifecycle from proposal creation to fund disbursement.
- Ensure strict financial consistency with zero budget overdraws through database-level transactional locks.
- Implement dual-factor physical handover security via rolling 6-digit OTP verification.
- Provide real-time role-based access control (RBAC) across Students, Club Executives, Deans, and Finance Officers.
- Deliver an interactive, WCAG AA compliant user experience deployed across modern cloud architectures (Render, Vercel, Supabase).

---

### 2. Software Architecture & Technology Stack

#### 2.1 Architectural Pattern
Club-Ledger employs a decoupled **Client-Server Architecture** communicating over a RESTful JSON API:
- **Presentation Layer (Frontend):** Modern, responsive Single Page Application (SPA) built with responsive CSS/JS and Angular, featuring role-driven reactive state management, dark/light theme persistence, and WCAG AA accessibility.
- **Application Layer (Backend):** Enterprise Spring Boot 3.3.5 microservice architecture implementing Spring Security, Spring Data JPA, and Flyway database migrations.
- **Persistence Layer (Database):** Cloud Supabase PostgreSQL database enforcing foreign key integrity, atomic check constraints, and indexed relational queries.

#### 2.2 Technology Stack Matrix
| Component | Technology | Version | Purpose |
| :--- | :--- | :--- | :--- |
| **Backend Framework** | Spring Boot | 3.3.5 | Core API framework, DI container, REST controllers |
| **Programming Language** | Java (JDK) | 21 LTS | Type-safe, concurrent backend runtime |
| **Security & Auth** | Spring Security / BCrypt | 6.x | Session-based authentication, RBAC, password hashing |
| **Database Migration** | Flyway | 10.x | Version-controlled, reproducible SQL database migrations |
| **Database Engine** | PostgreSQL (Supabase) | 15.x | Relational ACID database with high-availability clustering |
| **Frontend Framework** | Angular / Vanilla JS | 20.x / ES6+ | Dual deployment: standalone web portal and modular SPA |
| **Styling & Design** | Obsidian & Emerald CSS | CSS3 Variables | Custom design system with 4.5:1+ contrast compliance |
| **Backend Hosting** | Render | Docker/JVM | Cloud web service container deployment |
| **Frontend Hosting** | Vercel | Global Edge CDN | Zero-configuration edge frontend hosting with proxy rewrites |

---

### 3. Requirements & System Modeling

#### 3.1 Functional Requirements Summary (R1 - R17)
- **R1 - R3 (Authentication & Onboarding):** Multi-role authentication (Dean, Finance, Student), student registration workflow with Dean approval gating, and BCrypt encrypted credential persistence.
- **R4 - R7 (Club Management & Proposals):** Official club registry, executive officer role assignments, itemized budget proposal creation, and multi-line item cost calculation.
- **R8 - R10 (Dean Governance & Pool Allocations):** Active semester budget pool tracking (`₹10,00,000` baseline), proposal approval/rejection with feedback notes, and atomic commitment locking.
- **R11 - R14 (Disbursement & OTP Handover):** Finance desk proposal queue, 6-digit rolling handover OTP verification, physical cash/transfer confirmation, and timestamped audit logs.
- **R15 - R17 (Transparency & Export):** Public grant ledger, student activity transparency dashboard, and audit report generation.

#### 3.2 Entity-Relationship Model (Chen Notation)
The relational schema models 7 primary business entities:
1. `SEMESTER_BUDGET_POOL`: Tracks active semester budget ceilings, committed grants, and disbursed amounts.
2. `STAFF_ACCOUNT`: Stores authenticated administrative personnel (`DEAN`, `FINANCE`).
3. `STUDENT`: Stores registered university students with verification status (`PENDING`, `APPROVED`, `REJECTED`).
4. `CLUB`: Official registered university organizations.
5. `CLUB_OFFICER`: Associative entity linking students to club leadership roles (`PRESIDENT`, `TREASURER`, `SECRETARY`).
6. `EVENT_GRANT_PROPOSAL`: Central transactional entity tracking grant requests and lifecycle states (`DRAFT`, `SUBMITTED`, `APPROVED`, `DISBURSED`, `REJECTED`).
7. `BUDGET_ITEM`: Itemized line-items for each event proposal detailing cost category, unit cost, and quantity.

---

### 4. Project Management & Software Estimation

#### 4.1 Work Breakdown Structure (WBS)
The project schedule was organized into 6 major work packages spanning 37 working days:
- **WP 1: Planning & Specification** (Days 1 - 7): SRS authoring, architectural modeling, and ER diagrams.
- **WP 2: Architecture & Foundation** (Days 8 - 14): Flyway migrations, PostgreSQL schema, and Spring Security RBAC.
- **WP 3: Core Backend Development** (Days 15 - 24): Grant proposals, budget calculations, and OTP disbursement engine.
- **WP 4: Frontend Development** (Days 25 - 31): Modern responsive UI, role-based dashboards, and state machines.
- **WP 5: Quality Assurance & Security** (Days 32 - 35): Unit testing, integration testing, and accessibility audits.
- **WP 6: Deployment & Handover** (Days 36 - 37): Render, Supabase, and Vercel cloud provisioning and documentation.

#### 4.2 PERT Critical Path Analysis
- **Critical Path:** $A \rightarrow B \rightarrow C \rightarrow E \rightarrow F \rightarrow H \rightarrow I \rightarrow K$
- **Expected Project Duration ($T_e$):** 10.0 Weeks
- **Standard Deviation ($\sigma$):** 0.9 Weeks
- **95% Confidence Completion Window:** 8.5 to 11.5 Weeks

#### 4.3 COCOMO II Estimation
- **Basic & Intermediate COCOMO:**
  - Code Size: $4.2\text{ KLOC}$ Java + Frontend
  - Project Mode: Semi-detached ($a = 3.0, b = 1.12, c = 2.5, d = 0.35$)
  - Effort Adjustment Factor ($EAF$): $1.28$
  - Estimated Effort: $19.17\text{ Person-Months}$
  - Estimated Schedule: $7.03\text{ Months}$
- **COCOMO II Object Points:**
  - Total Object Points: 169 (23 API endpoints, 4 reports, 8 3GL components)
  - Developer Experience / Environment Productivity: Low-Nominal ($PROD = 13$)
  - Estimated Effort: $11.05\text{ Person-Months}$

#### 4.4 Earned Value Analysis (EVA)
- **Budget at Completion (BAC):** ₹7,20,000
- **Earned Value (EV):** ₹7,20,000 (100% completed)
- **Actual Cost (AC):** ₹6,75,000
- **Cost Variance (CV):** $+₹45,000$ (Favorable cost efficiency)
- **Cost Performance Index (CPI):** $1.07$
- **Schedule Performance Index (SPI):** $1.00$

---

### 5. Verification, Testing & Quality Assurance

The verification suite covers both automated JUnit/MockMvc integration tests and manual acceptance test specifications:
- **Automated Test Suite:** 8 integration test scenarios in `PortalTest.java` validating:
  - Unauthorized access redirection to `/login.html`.
  - Student registration and duplicate username rejection.
  - Dean review and approval of student accounts.
  - Role-based authorization gating on administrative endpoints.
  - Proposal creation, itemization, and Dean approval lifecycle.
  - OTP generation and Finance Bursar cash disbursement.
- **Automated Pass Rate:** **8/8 Passing (100% Pass Rate, 0 Failures, 0 Errors)**.
- **Test Case Specification:** 57 comprehensive manual test cases spanning authentication, authorization, budget pool constraints, OTP verification, UI themes, and security injection defenses.

---

### 6. Cloud Deployment Architecture

1. **Database:** Supabase PostgreSQL cluster deployed in Singapore (`ap-southeast-1`), pre-populated via `V1__init.sql` Flyway migration and idempotent `docs/supabase_seed.sql`.
2. **Backend API:** Spring Boot 3 web service deployed on Render (`club-ledger-backend.onrender.com`), communicating with Supabase over encrypted SSL/TLS JDBC.
3. **Frontend Client:** Angular/Static Web Application deployed on Vercel Edge Network (`club-ledger-frontend.vercel.app`), configured with edge rewrites in `vercel.json` to proxy `/api/*` calls, eliminating cross-origin cookie drop issues.

---

### 7. Conclusion & Acknowledgments

Club-Ledger successfully achieves all institutional goals defined in the project charter. By combining strict transactional controls with an accessible, transparent UI, the system guarantees budget compliance and enhances financial integrity for campus student organizations.
