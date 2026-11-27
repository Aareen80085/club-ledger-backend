-- ============================================================================
-- SUPABASE SQL EDITOR: INITIAL UNIVERSITY DATA & EVENT PROPOSALS SEED
-- Run this in Supabase -> SQL Editor AFTER Flyway creates the tables on startup.
-- All statements are idempotent (safe to re-run).
-- ============================================================================

-- 1. Active Semester Budget Pool (Matches PORTAL_ACTIVE_SEMESTER=2025-SPRING)
INSERT INTO semester_budget_pool (semester, total_budget, committed_budget, disbursed_budget)
VALUES ('2025-SPRING', 1000000.00, 50000.00, 0.00)
ON CONFLICT (semester) DO NOTHING;

-- 2. Staff Accounts (Dean/Admin & Finance Desk)
-- Starter passwords:
--   dean    -> DeanPass@2025
--   finance -> FinancePass@2025
INSERT INTO staff_account (staff_id, password_hash, role, full_name, department)
VALUES
  ('dean', '$2a$10$VoBHC2SgAFLP/im/AA9yhO.bhjFbOyZ/O.GHj74Rd20IOTIQ2RNiC', 'DEAN', 'Dean of Student Affairs', 'Office of Student Affairs & Campus Grants'),
  ('finance', '$2a$10$nESMb5M4kZUkqa0Z.Dpfw.88bKZzLODRdg/WyiES8cvq.2WKSpcpS', 'FINANCE', 'University Bursar Officer', 'University Treasury & Bursar Desk')
ON CONFLICT (staff_id) DO NOTHING;

-- 3. Official Campus Clubs
INSERT INTO club (code, name, category, faculty_mentor_name, faculty_mentor_email)
VALUES
  ('ACM', 'ACM Student Chapter', 'TECHNICAL', 'Faculty Advisor (CS)', 'acm-advisor@university.edu'),
  ('ROBOTICS', 'Robotics & Automation Society', 'TECHNICAL', 'Faculty Advisor (ME/ECE)', 'robotics-advisor@university.edu'),
  ('CULTURAL', 'University Cultural Council', 'CULTURAL', 'Faculty Advisor (Cultural)', 'cultural-advisor@university.edu'),
  ('SPORTS', 'Campus Sports Committee', 'SPORTS', 'Director of Physical Education', 'sports-advisor@university.edu'),
  ('OUTREACH', 'Social Outreach & NSS Cell', 'OUTREACH', 'Faculty Coordinator (NSS)', 'outreach-advisor@university.edu')
ON CONFLICT (code) DO NOTHING;

-- 4. Approved Club Executive Accounts (Password for all: DeanPass@2025)
INSERT INTO student (username, password_hash, roll_number, department, cohort, batch_year, account_status, approved_by_staff_id, approved_by_name, registered_at)
VALUES
  ('aareen', '$2a$10$VoBHC2SgAFLP/im/AA9yhO.bhjFbOyZ/O.GHj74Rd20IOTIQ2RNiC', '2025CSB001', 'Computer Science & Engineering', 'CS 2025-29', '2025-29', 'APPROVED', 'dean', 'Dean of Student Affairs', CURRENT_DATE),
  ('alex', '$2a$10$VoBHC2SgAFLP/im/AA9yhO.bhjFbOyZ/O.GHj74Rd20IOTIQ2RNiC', '2025CSB014', 'Computer Science & Engineering', 'CS 2025-29', '2025-29', 'APPROVED', 'dean', 'Dean of Student Affairs', CURRENT_DATE),
  ('elena', '$2a$10$VoBHC2SgAFLP/im/AA9yhO.bhjFbOyZ/O.GHj74Rd20IOTIQ2RNiC', '2025ECEB008', 'Electronics & Communication Engineering', 'ECE 2025-29', '2025-29', 'APPROVED', 'dean', 'Dean of Student Affairs', CURRENT_DATE),
  ('liam', '$2a$10$VoBHC2SgAFLP/im/AA9yhO.bhjFbOyZ/O.GHj74Rd20IOTIQ2RNiC', '2025MEB005', 'Mechanical Engineering', 'ME 2025-29', '2025-29', 'APPROVED', 'dean', 'Dean of Student Affairs', CURRENT_DATE)
ON CONFLICT (username) DO NOTHING;

-- 5. Assign Club Officers
INSERT INTO club_officer (club_id, student_id, role)
SELECT c.id, s.id, 'PRESIDENT' FROM club c, student s WHERE c.code = 'ACM' AND s.username = 'aareen'
ON CONFLICT (club_id, student_id) DO NOTHING;

INSERT INTO club_officer (club_id, student_id, role)
SELECT c.id, s.id, 'TREASURER' FROM club c, student s WHERE c.code = 'ROBOTICS' AND s.username = 'alex'
ON CONFLICT (club_id, student_id) DO NOTHING;

INSERT INTO club_officer (club_id, student_id, role)
SELECT c.id, s.id, 'PRESIDENT' FROM club c, student s WHERE c.code = 'CULTURAL' AND s.username = 'elena'
ON CONFLICT (club_id, student_id) DO NOTHING;

INSERT INTO club_officer (club_id, student_id, role)
SELECT c.id, s.id, 'PRESIDENT' FROM club c, student s WHERE c.code = 'SPORTS' AND s.username = 'liam'
ON CONFLICT (club_id, student_id) DO NOTHING;

-- 6. Seed Sample Event Grant Proposals
-- Proposal 1: Approved Hackathon (Escrow Locked, OTP 719402)
INSERT INTO event_grant_proposal (
  club_id, submitted_by_id, title, decision_requested, approval_deadline, submitted_date,
  purpose, description, target_audience, expected_attendees, success_goals,
  event_format, event_theme, event_date, event_time, venue, high_level_schedule,
  key_deliverables, team_responsibilities, planning_milestones,
  requested_amount, contingency_buffer, expected_sponsorship, approved_amount, disbursed_amount,
  risks_and_mitigation, priority, status, handover_otp,
  faculty_mentor_sign_off, dean_sign_off, approved_by_staff_id, approved_by_name
)
SELECT
  c.id, s.id,
  'National 36-Hour Hackathon 2025',
  'Budget Grant of ₹50,000 & Main Auditorium Authorization',
  CURRENT_DATE + 7,
  CURRENT_DATE - 2,
  'Foster technical innovation across students in AI/ML, Cloud computing, and Open Source software engineering with real industry challenges and mentorship.',
  'Flagship inter-college software hackathon with tracks in AI/ML, Web3, and Open Source systems.',
  'Undergraduate & Graduate Engineering Students',
  350,
  'Build 60+ working open-source prototypes; Host 3 industry sponsor mentors; 85%+ participant satisfaction.',
  'IN_PERSON',
  'Scalable & Resilient Systems for Social Good',
  CURRENT_DATE + 14,
  'Day 1 09:00 AM to Day 2 09:00 PM (36 Hours)',
  'Campus Main Auditorium & Computer Lab Complex',
  'D1 09:00 Opening & Team Registration | D1 11:00 Hacking Commences | D1 20:00 Mentorship Checkpoint | D2 08:00 Mid-Eval | D2 17:00 Final Pitches | D2 20:00 Award Ceremony',
  'Event portal & live leaderboard; Git repo submissions; High-bandwidth campus LAN switches; Catered overnight meals.',
  'Tech Ops: Aareen (Lead); Logistics: ACM Crew; Hospitality: Campus Volunteers.',
  'T-14: Venue & Power backup reserved | T-10: Problem statements finalized | T-5: Participant confirmation | T-1: Lab stress test',
  65000.00, 5000.00, 20000.00, 50000.00, 0.00,
  'Risk: Auditorium power outage -> Mitigation: Standby 40kVA campus generator. Risk: Wi-Fi congestion -> Mitigation: 4 Dedicated wired VLAN switches.',
  'HIGH', 'APPROVED', '719402',
  'Endorsed by Faculty Advisor (CS): High pedagogical value.',
  'Approved by Dean of Student Affairs (dean): ₹50,000 escrow commitment allocated for track prizes and refreshments.',
  'dean', 'Dean of Student Affairs'
FROM club c, student s
WHERE c.code = 'ACM' AND s.username = 'aareen'
ON CONFLICT (venue, event_date) DO NOTHING;

-- Proposal 2: Submitted Robotics Workshop (Pending Dean Approval & Signature)
INSERT INTO event_grant_proposal (
  club_id, submitted_by_id, title, decision_requested, approval_deadline, submitted_date,
  purpose, description, target_audience, expected_attendees, success_goals,
  event_format, event_theme, event_date, event_time, venue, high_level_schedule,
  key_deliverables, team_responsibilities, planning_milestones,
  requested_amount, contingency_buffer, expected_sponsorship, approved_amount, disbursed_amount,
  risks_and_mitigation, priority, status,
  faculty_mentor_sign_off
)
SELECT
  c.id, s.id,
  'Autonomous Rover & ROS2 Sensor Fusion Workshop',
  'Hardware Component Subsidy & Robotics Bay Access',
  CURRENT_DATE + 10,
  CURRENT_DATE - 1,
  'Bridge theoretical kinematics and hands-on autonomous robot assembly using Robot Operating System (ROS2) and LIDAR obstacle navigation.',
  'Hands-on robotics hardware session assembling wheeled rovers with LIDAR sensors.',
  'Robotics & Mechatronics Enthusiasts (All Branches)',
  120,
  'Assemble and test 25 autonomous obstacle-avoiding rovers; 100% student code deployment on ROS2 nodes.',
  'IN_PERSON',
  'Autonomous Navigation & Embedded SLAM',
  CURRENT_DATE + 21,
  'Saturday 09:30 AM - 05:30 PM',
  'Mechanical Seminar Hall & Robotics Bay',
  '09:30 ROS2 Architecture Keynote | 11:00 Chassis & Motor Driver Wiring | 13:00 Lunch | 14:00 LIDAR SLAM Lab | 16:30 Obstacle Course Demo Race',
  '25 Rover hardware kits; Pre-configured Ubuntu ROS2 USB images; Test obstacle arena.',
  'Hardware Lead: Alex; Software & ROS: Robotics Crew; Inventory: Club Volunteers.',
  'T-15: Sensor procurement orders placed | T-7: Kit pre-assembly and testing | T-2: Seminar hall AV & power drop check',
  22000.00, 2000.00, 5000.00, NULL, 0.00,
  'Risk: Sensor kit delivery delays -> Mitigation: Backordered from 2 local suppliers. Risk: Short circuit damage -> Mitigation: Fuse-protected buck converters.',
  'MEDIUM', 'SUBMITTED',
  'Endorsed by Faculty Advisor (ME/ECE): Recommended for mechanical department enrichment.'
FROM club c, student s
WHERE c.code = 'ROBOTICS' AND s.username = 'alex'
ON CONFLICT (venue, event_date) DO NOTHING;

-- 7. Seed Budget Line Items for Proposal 1 & Proposal 2 (Idempotent)
INSERT INTO budget_item (proposal_id, category, description, amount)
SELECT p.id, v.category, v.description, v.amount
FROM event_grant_proposal p
JOIN (VALUES
  ('AWARDS_PRIZES', '1st & 2nd Place Track Prize Pool', 25000.00),
  ('REFRESHMENTS', 'Midnight Pizza, Coffee & Snacks for Participants', 20000.00),
  ('MARKETING', 'Badges, Vinyl Banners & Participant Kits', 5000.00),
  ('VENUE_LOGISTICS', 'High-Bandwidth VLAN Switches & Power Backup Rental', 15000.00)
) AS v(category, description, amount) ON TRUE
WHERE p.title = 'National 36-Hour Hackathon 2025'
  AND NOT EXISTS (SELECT 1 FROM budget_item bi WHERE bi.proposal_id = p.id);

INSERT INTO budget_item (proposal_id, category, description, amount)
SELECT p.id, v.category, v.description, v.amount
FROM event_grant_proposal p
JOIN (VALUES
  ('SPEAKER_HONORARIUM', 'Visiting Industry Robotics Lead Honorarium', 10000.00),
  ('VENUE_LOGISTICS', 'Component Breadboards, Jumpers & Test Tracks', 12000.00)
) AS v(category, description, amount) ON TRUE
WHERE p.title = 'Autonomous Rover & ROS2 Sensor Fusion Workshop'
  AND NOT EXISTS (SELECT 1 FROM budget_item bi WHERE bi.proposal_id = p.id);

-- Ensure committed_budget reflects Proposal 1 if pool already existed with 0.00
UPDATE semester_budget_pool
SET committed_budget = 50000.00
WHERE semester = '2025-SPRING'
  AND committed_budget = 0.00
  AND EXISTS (SELECT 1 FROM event_grant_proposal WHERE title = 'National 36-Hour Hackathon 2025' AND status = 'APPROVED');
