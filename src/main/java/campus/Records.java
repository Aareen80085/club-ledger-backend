package campus;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

@Entity
class Student {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable=false, unique=true) String username;
    @Column(nullable=false) String passwordHash;
    @Column(nullable=false, unique=true) String rollNumber;
    String department;
    String cohort;
    String batchYear;
    String accountStatus = "APPROVED"; // "PENDING", "APPROVED", "REJECTED"
    String approvedByStaffId;
    String approvedByName;
    LocalDate registeredAt = LocalDate.now();

    public Long getId() { return id; }
}

@Entity
class Club {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable=false, unique=true) String code; // e.g. "ACM", "ROBOTICS", "CULTURAL", "SPORTS"
    @Column(nullable=false) String name;
    @Column(nullable=false) String category; // "TECHNICAL", "CULTURAL", "SPORTS", "OUTREACH"
    String facultyMentorName;
    String facultyMentorEmail;

    public Long getId() { return id; }
}

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"club_id", "student_id"}))
class ClubOfficer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(optional=false) Club club;
    @ManyToOne(optional=false) Student student;
    @Column(nullable=false) String role; // "PRESIDENT" or "TREASURER"

    public Long getId() { return id; }
}

@Entity
class SemesterBudgetPool {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable=false, unique=true) String semester; // e.g. "2025-SPRING"
    @Column(nullable=false) BigDecimal totalBudget;
    @Column(nullable=false) BigDecimal committedBudget; // Escrow commitments
    @Column(nullable=false) BigDecimal disbursedBudget;

    public Long getId() { return id; }

    public BigDecimal getAvailableForApproval() {
        return totalBudget.subtract(committedBudget).subtract(disbursedBudget);
    }
}

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"venue", "eventDate"}))
class EventGrantProposal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(optional=false) Club club;
    @ManyToOne(optional=false) Student submittedBy;

    // 1. Header & Approval Ask
    @Column(nullable=false) String title;
    String decisionRequested = "Budget Grant & Venue Authorization";
    LocalDate approvalDeadline;
    LocalDate submittedDate = LocalDate.now();

    // 2. Purpose & Objectives
    @Column(length=1200) String purpose; // Why the event exists
    @Column(length=1000) String description; // High-level executive summary
    String targetAudience;
    int expectedAttendees = 50;
    @Column(length=1000) String successGoals; // Measurable goals / KPIs

    // 3. Concept, Date & Venue
    String eventFormat = "IN_PERSON"; // "IN_PERSON", "HYBRID", "VIRTUAL"
    String eventTheme;
    @Column(nullable=false) LocalDate eventDate;
    String eventTime = "09:00 AM - 05:00 PM";
    @Column(nullable=false) String venue;
    @Column(length=1200) String highLevelSchedule; // Agenda outline

    // 4. Scope, Owners & Timeline
    @Column(length=1200) String keyDeliverables;
    @Column(length=1200) String teamResponsibilities;
    @Column(length=1200) String planningMilestones;

    // 5. Budget & Funding
    @Column(nullable=false) BigDecimal requestedAmount;
    BigDecimal contingencyBuffer = BigDecimal.ZERO;
    BigDecimal expectedSponsorship = BigDecimal.ZERO;
    BigDecimal approvedAmount;
    BigDecimal disbursedAmount = BigDecimal.ZERO;

    // 6. Risks & Mitigation
    @Column(length=1200) String risksAndMitigation;

    // 7. Sign-Off & Approval Log
    @Column(nullable=false) String priority = "MEDIUM"; // "HIGH", "MEDIUM", "LOW"
    @Column(nullable=false) String status = "SUBMITTED"; // "SUBMITTED", "APPROVED", "REJECTED", "DISBURSED", "RECONCILED"
    String handoverOtp; // 6-digit dynamic OTP generated upon Dean approval

    @Column(length=600) String facultyMentorSignOff; // Mentor endorsement remarks
    @Column(length=600) String deanSignOff;          // Dean approval / rejection remarks
    @Column(length=600) String financeSignOff;       // Finance disbursement receipt remarks
    String approvedByStaffId;                        // Staff ID of approving Dean/Admin
    String approvedByName;                           // Full name of approving Dean/Admin
    @Column(length=100000) String deanSignature;     // Data URL of Dean/Admin approval signature
    String rejectionReason;
    LocalDate disbursedAt;

    public Long getId() { return id; }
}

@Entity
class BudgetItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(optional=false) EventGrantProposal proposal;
    @Column(nullable=false) String category; // "VENUE_LOGISTICS", "SPEAKER_HONORARIUM", "REFRESHMENTS", "AWARDS_PRIZES", "MARKETING"
    @Column(nullable=false) String description;
    @Column(nullable=false) BigDecimal amount;

    public Long getId() { return id; }
}

@Entity
class StaffAccount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable=false, unique=true) String staffId;
    @Column(nullable=false) String passwordHash;
    @Column(nullable=false) String role; // "DEAN" or "FINANCE"
    String fullName;
    String department;

    public Long getId() { return id; }
}

// -------------------------------------------------------------
// REPOSITORIES
// -------------------------------------------------------------
interface Students extends JpaRepository<Student, Long> {
    Optional<Student> findByUsername(String username);
    Optional<Student> findByRollNumber(String rollNumber);
    List<Student> findAllByOrderByIdDesc();
}

interface Clubs extends JpaRepository<Club, Long> {
    Optional<Club> findByCode(String code);
}

interface ClubOfficers extends JpaRepository<ClubOfficer, Long> {
    List<ClubOfficer> findByStudentUsername(String username);
    boolean existsByClubIdAndStudentUsernameAndRoleIn(Long clubId, String username, Collection<String> roles);
    List<ClubOfficer> findByClubId(Long clubId);
}

interface BudgetPools extends JpaRepository<SemesterBudgetPool, Long> {
    Optional<SemesterBudgetPool> findBySemester(String semester);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select b from SemesterBudgetPool b where b.semester = :semester")
    Optional<SemesterBudgetPool> lockBySemester(@Param("semester") String semester);
}

interface EventProposals extends JpaRepository<EventGrantProposal, Long> {
    List<EventGrantProposal> findByClubIdOrderByIdDesc(Long clubId);
    List<EventGrantProposal> findAllByOrderByIdDesc();
    List<EventGrantProposal> findByStatusOrderByIdDesc(String status);
    boolean existsByVenueAndEventDate(String venue, LocalDate eventDate);

    @org.springframework.data.jpa.repository.Query("select count(p) > 0 from EventGrantProposal p where p.club.id = :clubId and p.status = 'DISBURSED' and p.disbursedAt < :cutoffDate")
    boolean hasDelinquentGrants(@Param("clubId") Long clubId, @Param("cutoffDate") LocalDate cutoffDate);
}

interface BudgetItems extends JpaRepository<BudgetItem, Long> {
    List<BudgetItem> findByProposalIdOrderById(Long proposalId);
}

interface StaffAccounts extends JpaRepository<StaffAccount, Long> {
    Optional<StaffAccount> findByStaffId(String staffId);
    Optional<StaffAccount> findByStaffIdAndRole(String staffId, String role);
}
