# Club-Ledger: Earned Value Analysis (EVA)

This document presents the comprehensive Earned Value Analysis (EVA) and Earned Value Management (EVM) model for the **Club-Ledger** (Campus Club Grant & Budget Transparency System) project, aligned with the 10-week project schedule, Work Breakdown Structure (WBS), and COCOMO II effort estimation.

---

## 1. Project Baseline Metrics

- **Project Duration:** 10 Weeks (37 Working Days, 5 Work Packages + Handover)
- **Planned Team Size:** 3 Software Engineers / Developers
- **Hourly Cost Baseline:** ₹600 / hour per engineer
- **Standard Working Week:** 40 hours / week per engineer (Total: 120 team hours / week)
- **Budget at Completion (BAC):**
  $$\text{BAC} = 10 \text{ weeks} \times 120 \text{ hours/week} \times ₹600/\text{hour} = ₹7,20,000$$

---

## 2. Earned Value Analysis Formulas

| Metric | Name | Formula | Interpretation |
| :--- | :--- | :--- | :--- |
| **BAC** | Budget at Completion | Total planned baseline budget | Total baseline project cost ($₹7,20,000$) |
| **PV** | Planned Value | $\text{BAC} \times \text{Planned \% Complete}$ | Value of work scheduled to be completed |
| **EV** | Earned Value | $\text{BAC} \times \text{Actual \% Complete}$ | Value of work actually performed |
| **AC** | Actual Cost | Total cost incurred | Real expenditure incurred to date |
| **CV** | Cost Variance | $\text{EV} - \text{AC}$ | $> 0$: Under budget; $< 0$: Over budget |
| **SV** | Schedule Variance | $\text{EV} - \text{PV}$ | $> 0$: Ahead of schedule; $< 0$: Behind schedule |
| **CPI** | Cost Performance Index | $\text{EV} / \text{AC}$ | $> 1.0$: Cost efficient; $< 1.0$: Cost inefficient |
| **SPI** | Schedule Performance Index | $\text{EV} / \text{PV}$ | $> 1.0$: Fast progress; $< 1.0$: Schedule delay |
| **EAC** | Estimate at Completion | $\text{BAC} / \text{CPI}$ | Projected total cost based on current performance |
| **ETC** | Estimate to Complete | $(\text{BAC} - \text{EV}) / \text{CPI}$ | Estimated cost required to finish remaining work |
| **VAC** | Variance at Completion | $\text{BAC} - \text{EAC}$ | $> 0$: Projected cost savings; $< 0$: Cost overrun |
| **TCPI** | To-Complete Performance Index | $(\text{BAC} - \text{EV}) / (\text{BAC} - \text{AC})$ | Cost performance required to finish within BAC |

---

## 3. Weekly Tracking & Milestone Status (10-Week Schedule)

| Week | Work Package / Deliverable | Planned % | PV (₹) | Actual % | EV (₹) | AC (₹) | CV (₹) | SV (₹) | CPI | SPI |
| :---: | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **W1** | WP1: Requirements Analysis & SRS | 10% | 72,000 | 10% | 72,000 | 68,000 | +4,000 | 0 | 1.06 | 1.00 |
| **W2** | WP1: Architecture & Data Modeling (ER/Chen) | 20% | 1,44,000 | 22% | 1,58,400 | 1,48,000 | +10,400 | +14,400 | 1.07 | 1.10 |
| **W3** | WP2: Database & Flyway Schema Implementation | 32% | 2,30,400 | 35% | 2,52,000 | 2,35,000 | +17,000 | +21,600 | 1.07 | 1.09 |
| **W4** | WP2: Spring Security & RBAC Auth Services | 45% | 3,24,000 | 48% | 3,45,600 | 3,20,000 | +25,600 | +21,600 | 1.08 | 1.07 |
| **W5** | WP3: Core Grant Lifecycle & Budget Engine | 58% | 4,17,600 | 60% | 4,32,000 | 4,05,000 | +27,000 | +14,400 | 1.07 | 1.03 |
| **W6** | WP3: Finance Disbursement & OTP Handover | 70% | 5,04,000 | 72% | 5,18,400 | 4,85,000 | +33,400 | +14,400 | 1.07 | 1.03 |
| **W7** | WP4: Frontend Portal & UI/UX State Machine | 82% | 5,90,400 | 85% | 6,12,000 | 5,70,000 | +42,000 | +21,600 | 1.07 | 1.04 |
| **W8** | WP5: End-to-End Testing & Security Audits | 92% | 6,62,400 | 94% | 6,76,800 | 6,35,000 | +41,800 | +14,400 | 1.07 | 1.02 |
| **W9** | WP6: Supabase, Render & Vercel Deployment | 98% | 7,05,600 | 99% | 7,12,800 | 6,65,000 | +47,800 | +7,200 | 1.07 | 1.01 |
| **W10** | WP6: Documentation, Handover & Submission | 100% | 7,20,000 | 100% | 7,20,000 | 6,75,000 | +45,000 | 0 | 1.07 | 1.00 |

---

## 4. Current Status Analysis (Evaluation at Project Completion / Week 10)

### Key Metrics Summary
- **Budget at Completion (BAC):** ₹7,20,000
- **Planned Value (PV):** ₹7,20,000
- **Earned Value (EV):** ₹7,20,000
- **Actual Cost (AC):** ₹6,75,000
- **Cost Variance (CV):** $+₹45,000$ (Favorable / Under Budget)
- **Schedule Variance (SV):** $₹0$ (On Time / 100% Completed)
- **Cost Performance Index (CPI):** $1.07$ (Every ₹1.00 spent generated ₹1.07 in project value)
- **Schedule Performance Index (SPI):** $1.00$ (Project delivered strictly on planned schedule)
- **Estimate at Completion (EAC):**
  $$\text{EAC} = \frac{\text{BAC}}{\text{CPI}} = \frac{7,20,000}{1.0667} \approx ₹6,75,000$$
- **Variance at Completion (VAC):**
  $$\text{VAC} = \text{BAC} - \text{EAC} = 7,20,000 - 6,75,000 = +₹45,000$$
- **To-Complete Performance Index (TCPI):**
  $$\text{TCPI} = \frac{\text{BAC} - \text{EV}}{\text{BAC} - \text{AC}} = \frac{0}{45,000} = 0.00$$

---

## 5. Performance Trend & Interpretation

1. **Cost Efficiency:**
   The Cost Performance Index (CPI) consistently maintained an average of **1.07** across all 10 weeks. This was achieved through the reuse of Spring Boot 3 autoconfigurations, clean Flyway migrations, and rapid component development using responsive Vanilla JS and Angular architectures without expensive third-party external dependencies.

2. **Schedule Adherence:**
   The Schedule Performance Index (SPI) stayed between **1.00 and 1.10**, indicating that development milestones were met ahead of or strictly on schedule. The critical path ($A \rightarrow B \rightarrow C \rightarrow E \rightarrow F \rightarrow H \rightarrow I \rightarrow K$) was completed within the planned 10.0-week window.

3. **Financial Summary:**
   The project successfully completed with a total expenditure of **₹6,75,000**, delivering a **₹45,000 (6.25%) cost savings** under the baseline ceiling while delivering all 17 functional requirements (R1 through R17) and 57 verified test cases.
