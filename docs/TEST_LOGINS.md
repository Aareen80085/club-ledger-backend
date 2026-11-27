# Test Login Credentials

Use the credentials below depending on whether you are running in **Supabase / Production (`prod`)** mode or **Local H2 (`dev`)** mode.

---

## 1. Supabase / Production Mode (`--spring.profiles.active=prod`)
*(Seeded via `docs/supabase_seed.sql`)*

### Staff & Admin Accounts
| Role | Staff ID | Password | Portal Tab |
| :--- | :--- | :--- | :--- |
| **Dean / Admin** | `dean` | `DeanPass@2025` | Dean (Student Affairs) |
| **Finance & Bursar** | `finance` | `FinancePass@2025` | Finance Desk |

### Club Executive (Student) Accounts
| Username | Roll Number | Club & Office | Password |
| :--- | :--- | :--- | :--- |
| `aareen` | `2025CSB001` | ACM Student Chapter (`PRESIDENT`) | `DeanPass@2025` |
| `alex` | `2025CSB014` | Robotics & Automation Society (`TREASURER`) | `DeanPass@2025` |
| `elena` | `2025ECEB008` | University Cultural Council (`PRESIDENT`) | `DeanPass@2025` |
| `liam` | `2025MEB005` | Campus Sports Committee (`PRESIDENT`) | `DeanPass@2025` |

> **Finance Handover OTP Test:** Proposal #1 (*National 36-Hour Hackathon 2025*) is pre-approved for `₹50,000` with Treasurer Roll `2025CSB001` and Handover OTP `719402`.

---

## 2. Local Dev Mode (`dev` profile, H2 database)
*(Auto-seeded by `Portal.java`)*

### Staff & Admin Accounts
| Role | Staff ID | Password | Portal Tab |
| :--- | :--- | :--- | :--- |
| **Dean / Admin** | `dean` (or `admin`) | `admin123` | Dean (Student Affairs) |
| **Finance & Bursar** | `finance` (or `storeroom`) | `store123` | Finance Desk |

### Club Executive (Student) Accounts
| Username | Roll Number | Club & Office | Password |
| :--- | :--- | :--- | :--- |
| `aareen` | `2025CSB001` | ACM Student Chapter (`PRESIDENT`) | `password123` |
| `alex_bezos` | `2025CSB014` | Robotics & Automation Society (`TREASURER`) | `password123` |
| `elena_ece` | `2025ECEB008` | University Cultural Council (`PRESIDENT`) | `password123` |
| `liam_me` | `2025MEB005` | Campus Sports Committee (`PRESIDENT`) | `password123` |

---

## 3. Newly Registered Students
Any account created via the **Register** button on `/login.html` starts with `account_status = 'PENDING'`.
1. Register a new student on `/login.html`.
2. Sign in as `dean`.
3. Click **Approve** next to the new user in **New User Registration Approvals**.
4. The student can now sign in with their registered username and password.
