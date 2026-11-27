# Club-Ledger: Project Diagrams and Documentation Index

This document provides a comprehensive inventory of all architectural diagrams, software requirements, project management models, test specifications, and delivery documentation included in the `docs/` directory.

---

## 1. Specification & Delivery Documentation

| Document | Format | Location | Description |
| :--- | :---: | :--- | :--- |
| **[IMPLEMENTATION_PLAN.md](./IMPLEMENTATION_PLAN.md)** | Markdown | `docs/` | Technical implementation plan detailing system architecture, data contracts, anti-exploit idempotency rules, and the 6-phase delivery roadmap. |
| **[HANDOVER.md](./HANDOVER.md)** | Markdown | `docs/` | Project handover file outlining Overview, Responsibilities, Timeline, Dependencies, Risks, and Next Steps. |
| **[SRS_ClubLedger.md](./SRS_ClubLedger.md)** | Markdown | `docs/` | Baseline Software Requirements Specification (IEEE 830) defining functional requirements R1 through R17 and NFR1 through NFR4. |
| **[TEST_CASE_SPECIFICATION.md](./TEST_CASE_SPECIFICATION.md)** | Markdown | `docs/` | Complete 57-case QA specification covering Auth, RBAC, Anti-Exploit Locks, Dean Signatures, Finance OTP, REST APIs, E2E flows, and RTM. |
| **[TEST_LOGINS.md](./TEST_LOGINS.md)** | Markdown | `docs/` | Test login credentials for both Supabase (`prod`) and H2 (`dev`) environments. |
| **[supabase_seed.sql](./supabase_seed.sql)** | SQL | `docs/` | Idempotent PostgreSQL seed script for Supabase SQL Editor (semester pool, staff, clubs, officers, proposals, budget items). |

---

## 2. Interactive Diagram Viewer

| File | Format | Location | Description |
| :--- | :---: | :--- | :--- |
| **[view_graphs.html](./view_graphs.html)** | Interactive HTML | `docs/` | Browser-based interactive viewer rendering all architecture and SEPM planning diagrams without requiring external tools. |

---

## 3. Software Architecture & Design Diagrams

These diagrams define the data structures and runtime workflows of Club-Ledger.

| Diagram | Format | Location | Description |
| :--- | :---: | :--- | :--- |
| **[ClubLedger_ER_Diagram_Chen.drawio](./sources/ClubLedger_ER_Diagram_Chen.drawio)** | Draw.io XML | `docs/sources/` | **Entity-Relationship Model (Chen Notation):** Models the 7 core business entities (`Student`, `Club`, `ClubOfficer`, `SemesterBudgetPool`, `EventGrantProposal`, `BudgetItem`, `StaffAccount`) and their cardinalities. |
| **[ClubLedger_Sequence_Diagram.drawio](./sources/ClubLedger_Sequence_Diagram.drawio)** | Draw.io XML | `docs/sources/` | **Sequence Diagram:** Traces the full grant lifecycle: Student registration -> Admin approval -> 6-step proposal -> Dean adjustment & signature -> Escrow lock -> Finance OTP release -> 14-day reconciliation. |

---

## 4. Project Management & Estimation Models

These models define the project schedule, work packages, and software estimation calculations.

| Model / Diagram | Format | Location | Description |
| :--- | :---: | :--- | :--- |
| **[ClubLedger_Planning_Diagrams_Master.drawio](./sources/ClubLedger_Planning_Diagrams_Master.drawio)** | Draw.io XML | `docs/sources/` | **Master Planning File:** Multi-page compilation containing the complete WBS, PERT network, Gantt chart, Object List, and COCOMO models in a single file. |
| **[ClubLedger_WBS.drawio](./sources/ClubLedger_WBS.drawio)** | Draw.io XML | `docs/sources/` | **Work Breakdown Structure (WBS):** 6 primary work packages spanning 37 working days from initial planning to cloud deployment. |
| **[ClubLedger_Gantt_Chart.drawio](./sources/ClubLedger_Gantt_Chart.drawio)** | Draw.io XML | `docs/sources/` | **10-Week Gantt Chart:** Timeline illustrating concurrent activity execution windows and task ownership. |
| **[ClubLedger_PERT_Network.drawio](./sources/ClubLedger_PERT_Network.drawio)** | Draw.io XML | `docs/sources/` | **PERT Network:** Activity network diagram identifying the 10.0-week critical path (`A -> B -> C -> E -> F -> H -> I -> K`) with a standard deviation of 0.9 weeks. |
| **[ClubLedger_COCOMO_Basic.drawio](./sources/ClubLedger_COCOMO_Basic.drawio)** | Draw.io XML | `docs/sources/` | **Basic & Intermediate COCOMO:** Effort estimation for a semi-detached project (`4.2 KLOC`, `a=3.0`, `b=1.12`, `EAF=1.28`) resulting in `19.17 Person-Months` of effort and `7.03 months` duration. |
| **[ClubLedger_COCOMO_Object_Points.drawio](./sources/ClubLedger_COCOMO_Object_Points.drawio)** | Draw.io XML | `docs/sources/` | **COCOMO II Object Points:** Application Composition estimation model calculating effort based on complexity weights and productivity rate `PROD=13` (`11.05 Person-Months`). |
| **[ClubLedger_Object_List.drawio](./sources/ClubLedger_Object_List.drawio)** | Draw.io XML | `docs/sources/` | **Object Point Inventory:** Detailed breakdown of all 23 functional objects yielding 169 total Object Points (6 screens, 3 reports, 14 3GL components). |
