# Club-Ledger: Risk Information Sheet (RIS)

This Risk Information Sheet identifies, analyzes, and outlines mitigation and contingency strategies for technical, architectural, operational, and project management risks in the **Club-Ledger** (Campus Club Grant & Budget Transparency System) project.

---

## 1. Risk Evaluation Criteria & Matrix

### Probability Levels
- **High (H):** > 60% likelihood of occurrence during implementation or deployment.
- **Medium (M):** 25% - 60% likelihood of occurrence.
- **Low (L):** < 25% likelihood of occurrence.

### Impact Levels
- **Critical (C):** Total system downtime, fund balance discrepancy, unhandled financial race condition, or security breach.
- **Major (Ma):** Degraded core functionality, deployment blockage, delayed deliverables, or data synchronization failure.
- **Minor (Mi):** Non-blocking cosmetic defects, minor latency increase, or non-critical administrative inconvenience.

### Risk Exposure Score ($E = P \times I$)
- **High Exposure (Scores 6 - 9):** Requires immediate active mitigation and formal monitoring.
- **Moderate Exposure (Scores 3 - 5):** Requires defined mitigation and weekly checkpoint review.
- **Low Exposure (Scores 1 - 2):** Acceptable risk with standard operational handling.

---

## 2. Risk Information Register

### Risk 1: Financial Overdraw / Race Condition on Semester Budget Pool
- **Risk ID:** RSK-01
- **Category:** Technical / Financial Integrity
- **Probability:** Medium (2)
- **Impact:** Critical (3)
- **Exposure:** **High (6)**
- **Description:** Two or more student organizations could concurrently submit budget requests exceeding remaining unallocated funds, or two dean approvals could trigger simultaneously, causing total disbursements to exceed the `₹10,00,000` semester budget pool.
- **Trigger Indicator:** Concurrent HTTP requests to `/api/dean/proposals/{id}/decision` or rapid status changes in `/api/finance/disburse/{id}`.
- **Mitigation Strategy:**
  1. Enforce strict database-level constraints with an atomic check constraint: `CHECK (committed_budget + disbursed_budget <= total_budget)`.
  2. Implement Spring Data JPA pessimistic write locks (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) or atomic database transactions (`@Transactional(isolation = Isolation.SERIALIZABLE)`) when mutating semester budget balances.
  3. Validate uncommitted pool headroom prior to committing any proposal allocation.
- **Contingency Plan:** Roll back the second transaction with an explicit HTTP 409 Conflict error (`"Budget pool exhausted for active semester"`). Alert Dean via audit log.
- **Owner:** Backend Lead

---

### Risk 2: Supabase / PostgreSQL Free-Tier Connection Pool Exhaustion
- **Risk ID:** RSK-02
- **Category:** Infrastructure / Operational
- **Probability:** High (3)
- **Impact:** Major (2)
- **Exposure:** **High (6)**
- **Description:** Supabase free-tier limits direct concurrent connections to 60. Spring Boot HikariCP connection pool configurations or unclosed connections during high concurrency can exhaust available slots, causing HTTP 500 errors and server hangs.
- **Trigger Indicator:** `org.postgresql.util.PSQLException: FATAL: remaining connection slots are reserved for non-replication superuser connections`.
- **Mitigation Strategy:**
  1. Use Supabase Session Pooler / Transaction Pooler (port 6543 / 5432) via PgBouncer.
  2. Configure `spring.datasource.hikari.maximum-pool-size=5` and `minimum-idle=2` in `application-prod.properties`.
  3. Set aggressive connection timeouts (`connection-timeout=20000`, `max-lifetime=600000`, `idle-timeout=300000`).
- **Contingency Plan:** Automatically fall back to connection recycling; restart Render backend container or trigger connection purge via Supabase Dashboard.
- **Owner:** DevOps / Backend Lead

---

### Risk 3: Cross-Origin Resource Sharing (CORS) & SameSite Cookie Session Loss
- **Risk ID:** RSK-03
- **Category:** Architecture / Authentication
- **Probability:** High (3)
- **Impact:** Major (2)
- **Exposure:** **High (6)**
- **Description:** When deploying the frontend on Vercel (`*.vercel.app`) and backend on Render (`*.onrender.com`), third-party cookie restrictions (Chrome Partitioned Cookies / Safari ITP) block `JSESSIONID` cookies from persisting across origins.
- **Trigger Indicator:** Login succeeds with HTTP 200, but immediately subsequent `/api/proposals` or `/api/auth/me` calls fail with HTTP 401 Unauthorized.
- **Mitigation Strategy:**
  1. Implement Vercel API rewrites in `vercel.json` (`/api/(.*) -> https://club-ledger-backend.onrender.com/api/$1`) so the browser treats frontend and backend as same-origin requests.
  2. Configure Spring Security cookie properties: `SameSite=None; Secure` in production.
  3. Ensure `Access-Control-Allow-Credentials: true` and explicit origin reflection.
- **Contingency Plan:** Switch to custom domain CNAME records or utilize Bearer Token / JWT header authentication if third-party cookies remain blocked.
- **Owner:** Frontend & Security Lead

---

### Risk 4: Cold-Start Latency on Render Free Tier
- **Risk ID:** RSK-04
- **Category:** Infrastructure / User Experience
- **Probability:** High (3)
- **Impact:** Minor (1)
- **Exposure:** **Moderate (3)**
- **Description:** Render free web services spin down after 15 minutes of inactivity. The initial Java JVM boot and Flyway migration check can take 45 - 90 seconds, leading to perceived system failure or timeout by graders.
- **Trigger Indicator:** HTTP 504 Gateway Timeout or initial spin-up latency on `/api/public/health`.
- **Mitigation Strategy:**
  1. Implement a lightweight health-check endpoint (`/api/public/health`) returning instant JSON.
  2. Set up an external UptimeRobot or Cron-job ping every 10 minutes during presentation and grading windows.
  3. Display a user-friendly "Waking up server..." loading spinner on the frontend with a 60-second retry handler.
- **Contingency Plan:** Keep local demo backup running via tunneling (ngrok / local preview) in case of cloud cold start during live presentation.
- **Owner:** DevOps Lead

---

### Risk 5: Unauthorized Grant Disapproval or Privilege Escalation
- **Risk ID:** RSK-05
- **Category:** Security / Authorization
- **Probability:** Low (1)
- **Impact:** Critical (3)
- **Exposure:** **Moderate (3)**
- **Description:** A student officer attempts to approve their own proposal or access other clubs' expenditure and OTP handover codes via direct REST endpoint invocation.
- **Trigger Indicator:** Tampered HTTP PUT/POST calls with mismatched student roll numbers or altered request payloads.
- **Mitigation Strategy:**
  1. Implement method-level Spring Security annotations: `@PreAuthorize("hasRole('DEAN')")` on approval endpoints and `@PreAuthorize("hasRole('FINANCE')")` on disbursement endpoints.
  2. Perform server-side validation verifying that the authenticated session student is an authorized executive of the targeted club.
  3. Mask OTP codes so they are only visible to the registered club treasurer and the finance bursar.
- **Contingency Plan:** Immediate 403 Forbidden response; security log generated with client IP and session user ID.
- **Owner:** Security Lead

---

### Risk 6: Flyway Schema Migration Inconsistency Across Environments
- **Risk ID:** RSK-06
- **Category:** Database / Data Integrity
- **Probability:** Low (1)
- **Impact:** Major (2)
- **Exposure:** **Low (2)**
- **Description:** Differences between local H2 SQL syntax and Supabase PostgreSQL dialect (e.g., auto-increment vs `BIGSERIAL`, boolean literals, enum types) cause Flyway migrations to fail on deployment.
- **Trigger Indicator:** Application startup failure with `FlywayException: Migration V1__init.sql failed`.
- **Mitigation Strategy:**
  1. Standardize Flyway migration scripts on ANSI SQL compatible with both PostgreSQL and H2 in PostgreSQL compatibility mode (`MODE=PostgreSQL`).
  2. Utilize idempotent seed scripts (`ON CONFLICT DO NOTHING`) for sample datasets.
  3. Validate all migrations on Supabase before pushing backend code to GitHub.
- **Contingency Plan:** Clean and repair the migration schema table using `flyway.repair()` or manual SQL fix in Supabase SQL Editor.
- **Owner:** Database Administrator

---

## 3. Summary Risk Matrix

| Risk ID | Risk Description | Category | Prob | Impact | Exposure | Status |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| **RSK-01** | Financial Overdraw on Budget Pool | Technical | M (2) | C (3) | **6 (High)** | Mitigated via Atomic DB Lock |
| **RSK-02** | Supabase Connection Exhaustion | Infra | H (3) | Ma (2) | **6 (High)** | Mitigated via Hikari Limits |
| **RSK-03** | Cross-Origin Cookie Session Loss | Architecture | H (3) | Ma (2) | **6 (High)** | Mitigated via Vercel Proxy Rewrite |
| **RSK-04** | Render Free Tier Cold-Start | Infra | H (3) | Mi (1) | **3 (Mod)** | Mitigated via Keep-Alive & Pre-loader |
| **RSK-05** | Unauthorized Privilege Escalation | Security | L (1) | C (3) | **3 (Mod)** | Mitigated via RBAC & PreAuthorize |
| **RSK-06** | Flyway Schema Dialect Inconsistency | Database | L (1) | Ma (2) | **2 (Low)** | Mitigated via ANSI SQL & Testing |

---

## 4. Risk Monitoring & Audit Protocol
- Weekly review of application logs in Render Dashboard.
- Automated health monitoring on `/api/public/health`.
- Dual-role validation checkpoints for all fund allocations.
