package campus;

import java.math.BigDecimal;
import java.security.Principal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletRequest;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
class PortalApi {
    private final Students students;
    private final StaffAccounts staffAccounts;
    private final Clubs clubs;
    private final ClubOfficers clubOfficers;
    private final BudgetPools budgetPools;
    private final EventProposals eventProposals;
    private final BudgetItems budgetItems;
    private final BCryptPasswordEncoder encoder;
    private final SecureRandom random = new SecureRandom();

    @Value("${portal.active-semester:2025-SPRING}")
    private String activeSemester;

    static final Pattern ROLL_PATTERN = Pattern.compile("^(20[1-2][0-9])([A-Za-z]{2,4})([BMPbmp])(\\d{3})$");

    PortalApi(Students students, StaffAccounts staffAccounts, Clubs clubs, ClubOfficers clubOfficers,
              BudgetPools budgetPools, EventProposals eventProposals, BudgetItems budgetItems,
              BCryptPasswordEncoder encoder) {
        this.students = students;
        this.staffAccounts = staffAccounts;
        this.clubs = clubs;
        this.clubOfficers = clubOfficers;
        this.budgetPools = budgetPools;
        this.eventProposals = eventProposals;
        this.budgetItems = budgetItems;
        this.encoder = encoder;
    }

    // -------------------------------------------------------------
    // DATA TRANSFER OBJECTS (DTOs)
    // -------------------------------------------------------------
    record Account(String username, String rollNumber, String password, String cohort) {}
    record StaffLogin(String staffId, String passcode, String role) {}

    record BudgetItemDto(String category, String description, BigDecimal amount) {}
    record ProposalSubmission(
        Long clubId,
        // 1. Header & Approval Ask
        String title,
        String decisionRequested,
        String approvalDeadline,

        // 2. Purpose & Objectives
        String purpose,
        String description,
        String targetAudience,
        int expectedAttendees,
        String successGoals,

        // 3. Concept, Date & Venue
        String eventFormat,
        String eventTheme,
        String venue,
        String eventDate,
        String eventTime,
        String highLevelSchedule,

        // 4. Scope, Owners & Timeline
        String keyDeliverables,
        String teamResponsibilities,
        String planningMilestones,

        // 5. Budget & Funding
        BigDecimal contingencyBuffer,
        BigDecimal expectedSponsorship,
        List<BudgetItemDto> items,

        // 6. Risks & Mitigation
        String risksAndMitigation
    ) {}

    record DeanApproval(BigDecimal approvedAmount, String priority, String note, String signature) {}
    record DeanRejection(String reason) {}
    record PriorityUpdate(String priority) {}
    record FinanceDisbursement(String handoverOtp, String verifiedRoll) {}
    record ReconciliationDto(int actualAttendees, String invoiceSummary) {}

    record BudgetItemView(Long id, String category, String description, BigDecimal amount) {
        BudgetItemView(BudgetItem b) {
            this(b.id, b.category, b.description, b.amount);
        }
    }

    record ProposalView(
        Long id, Long clubId, String clubCode, String clubName, String clubCategory,
        String submittedByUsername, String submittedByRoll,
        // 1. Header & Approval Ask
        String title, String decisionRequested, String approvalDeadline, String submittedDate,
        // 2. Purpose & Objectives
        String purpose, String description, String targetAudience, int expectedAttendees, String successGoals,
        // 3. Concept, Date & Venue
        String eventFormat, String eventTheme, String eventDate, String eventTime, String venue, String highLevelSchedule,
        // 4. Scope, Owners & Timeline
        String keyDeliverables, String teamResponsibilities, String planningMilestones,
        // 5. Budget & Funding
        BigDecimal requestedAmount, BigDecimal contingencyBuffer, BigDecimal expectedSponsorship,
        BigDecimal approvedAmount, BigDecimal disbursedAmount,
        // 6. Risks & Mitigation
        String risksAndMitigation,
        // 7. Sign-Off & Approval Log
        String priority, String status, String handoverOtp,
        String facultyMentorSignOff, String deanSignOff, String financeSignOff,
        String approvedByStaffId, String approvedByName, String deanSignature,
        String rejectionReason, String disbursedAt,
        List<BudgetItemView> items
    ) {
        ProposalView(EventGrantProposal p, List<BudgetItem> itemsList, boolean showOtp) {
            this(
                p.id, p.club.id, p.club.code, p.club.name, p.club.category,
                p.submittedBy.username, p.submittedBy.rollNumber,
                p.title, p.decisionRequested, p.approvalDeadline != null ? p.approvalDeadline.toString() : null, p.submittedDate != null ? p.submittedDate.toString() : null,
                p.purpose, p.description, p.targetAudience, p.expectedAttendees, p.successGoals,
                p.eventFormat, p.eventTheme, p.eventDate != null ? p.eventDate.toString() : null, p.eventTime, p.venue, p.highLevelSchedule,
                p.keyDeliverables, p.teamResponsibilities, p.planningMilestones,
                p.requestedAmount, p.contingencyBuffer, p.expectedSponsorship,
                p.approvedAmount, p.disbursedAmount,
                p.risksAndMitigation,
                p.priority, p.status, showOtp ? p.handoverOtp : null,
                p.facultyMentorSignOff, p.deanSignOff, p.financeSignOff,
                p.approvedByStaffId, p.approvedByName, p.deanSignature,
                p.rejectionReason, p.disbursedAt != null ? p.disbursedAt.toString() : null,
                itemsList.stream().map(BudgetItemView::new).toList()
            );
        }
    }

    record ClubView(Long id, String code, String name, String category, String facultyMentorName, String facultyMentorEmail) {
        ClubView(Club c) {
            this(c.id, c.code, c.name, c.category, c.facultyMentorName, c.facultyMentorEmail);
        }
    }

    record OfficerView(String clubCode, String clubName, String role) {}

    record BudgetMetricsView(BigDecimal totalBudget, BigDecimal committedBudget, BigDecimal disbursedBudget,
                             BigDecimal availableBudget, long totalProposals, long approvedProposals, long disbursedProposals) {}

    private String field(String value, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max) throw new ResponseStatusException(BAD_REQUEST);
        return value.strip();
    }

    // -------------------------------------------------------------
    // AUTHENTICATION & SESSION
    // -------------------------------------------------------------
    @GetMapping("/session")
    Map<String, Object> session(CsrfToken token, Principal p, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        res.put("csrf", token.getToken());
        if (p == null) {
            res.put("username", "");
            res.put("role", "ANONYMOUS");
        } else {
            res.put("username", p.getName());
            boolean isDean = auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_DEAN") || a.getAuthority().equals("ROLE_ADMIN"));
            boolean isFinance = auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_FINANCE") || a.getAuthority().equals("ROLE_STOREROOM"));

            if (isDean) {
                res.put("role", "DEAN");
                staffAccounts.findByStaffId(p.getName()).ifPresent(sa -> {
                    res.put("fullName", sa.fullName);
                    res.put("department", sa.department);
                });
            } else if (isFinance) {
                res.put("role", "FINANCE");
                staffAccounts.findByStaffId(p.getName()).ifPresent(sa -> {
                    res.put("fullName", sa.fullName);
                    res.put("department", sa.department);
                });
            } else {
                res.put("role", "STUDENT");
                students.findByUsername(p.getName()).ifPresent(s -> {
                    res.put("rollNumber", s.rollNumber);
                    res.put("department", s.department);
                    res.put("cohort", s.cohort);
                    res.put("batchYear", s.batchYear);

                    // Fetch club offices held by this student
                    List<OfficerView> offices = clubOfficers.findByStudentUsername(s.username).stream()
                        .map(o -> new OfficerView(o.club.code, o.club.name, o.role))
                        .toList();
                    res.put("offices", offices);
                });
            }
        }
        return res;
    }

    @PostMapping("/staff-login")
    Map<String, Object> staffLogin(@RequestBody StaffLogin req, HttpServletRequest request) {
        if (req.staffId == null || req.passcode == null || req.role == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Staff ID, role, and passcode required");
        }
        String id = req.staffId.trim();
        StaffAccount staff = staffAccounts.findByStaffId(id)
            .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid staff credentials"));

        String requestedRole = req.role.trim().toUpperCase();
        String staffRole = staff.role.trim().toUpperCase();

        // Support DEAN / ADMIN and FINANCE / STOREROOM equivalences
        boolean roleMatches = staffRole.equals(requestedRole)
            || (requestedRole.equals("ADMIN") && staffRole.equals("DEAN"))
            || (requestedRole.equals("DEAN") && staffRole.equals("ADMIN"))
            || (requestedRole.equals("STOREROOM") && staffRole.equals("FINANCE"))
            || (requestedRole.equals("FINANCE") && staffRole.equals("STOREROOM"));

        if (!roleMatches) {
            throw new ResponseStatusException(FORBIDDEN, "Staff account role mismatch");
        }

        if (!encoder.matches(req.passcode, staff.passwordHash)) {
            throw new ResponseStatusException(UNAUTHORIZED, "Invalid staff credentials");
        }

        var auth = new UsernamePasswordAuthenticationToken(
            staff.staffId, null, List.of(
                new SimpleGrantedAuthority("ROLE_" + staffRole),
                new SimpleGrantedAuthority("ROLE_" + (staffRole.equals("DEAN") ? "ADMIN" : "STOREROOM"))
            )
        );
        SecurityContext sc = SecurityContextHolder.createEmptyContext();
        sc.setAuthentication(auth);
        SecurityContextHolder.setContext(sc);
        request.getSession(true).setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, sc);

        return Map.of(
            "username", staff.staffId,
            "role", staff.role,
            "fullName", staff.fullName != null ? staff.fullName : "",
            "department", staff.department != null ? staff.department : ""
        );
    }

    @PostMapping("/register") @ResponseStatus(CREATED)
    Map<String, Object> register(@RequestBody Account a) {
        String name = field(a.username, 32);
        if (!name.matches("[A-Za-z0-9_]{3,32}") || a.password == null || a.password.isBlank() || a.password.length() < 8
            || a.password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) throw new ResponseStatusException(BAD_REQUEST);

        String rawRoll = a.rollNumber != null ? a.rollNumber.strip().toUpperCase() : "";
        String roll;
        String batchYear = "2025-29";
        String department = "Computer Science & Engineering";

        if (rawRoll.isBlank()) {
            roll = "2025CSB" + String.format("%03d", (Math.abs(name.hashCode()) % 899) + 100);
        } else {
            Matcher m = ROLL_PATTERN.matcher(rawRoll);
            if (!m.matches()) throw new ResponseStatusException(BAD_REQUEST);
            roll = rawRoll;
        }

        if (students.findByRollNumber(roll).isPresent()) throw new ResponseStatusException(CONFLICT);

        Student s = new Student();
        s.username = name;
        s.passwordHash = encoder.encode(a.password);
        s.rollNumber = roll;
        s.batchYear = batchYear;
        s.department = department;
        s.cohort = (a.cohort != null && !a.cohort.isBlank()) ? a.cohort.trim() : "Larry Page Cohort (CS / 2025-29)";
        s.accountStatus = "PENDING";
        s.registeredAt = LocalDate.now();

        try { students.saveAndFlush(s); } catch(DataIntegrityViolationException e) { throw new ResponseStatusException(CONFLICT); }

        return Map.of(
            "status", s.accountStatus,
            "username", s.username,
            "rollNumber", s.rollNumber,
            "message", "Registration submitted for " + s.username + ". Awaiting Admin/Dean approval before sign-in."
        );
    }

    // -------------------------------------------------------------
    // CLUB & PROPOSAL OPERATIONS (STUDENT / CLUB LEAD)
    // -------------------------------------------------------------
    @GetMapping("/clubs") @Transactional(readOnly=true)
    List<ClubView> listClubs() {
        return clubs.findAll().stream().map(ClubView::new).toList();
    }

    @GetMapping("/proposals") @Transactional(readOnly=true)
    List<ProposalView> publicProposals(@RequestParam(name="q", required=false) String q, Principal p) {
        String query = (q != null) ? q.strip().toLowerCase() : "";
        String username = (p != null) ? p.getName() : null;

        return eventProposals.findAllByOrderByIdDesc().stream()
            .filter(prop -> {
                if (query.isEmpty()) return true;
                return prop.title.toLowerCase().contains(query) ||
                       prop.club.name.toLowerCase().contains(query) ||
                       prop.club.code.toLowerCase().contains(query) ||
                       prop.venue.toLowerCase().contains(query);
            })
            .map(prop -> {
                var itemsList = budgetItems.findByProposalIdOrderById(prop.id);
                // Reveal OTP only to the student who submitted it or club officers of that club
                boolean canViewOtp = (username != null && (
                    prop.submittedBy.username.equals(username) ||
                    clubOfficers.existsByClubIdAndStudentUsernameAndRoleIn(prop.club.id, username, List.of("PRESIDENT", "TREASURER"))
                ));
                return new ProposalView(prop, itemsList, canViewOtp);
            }).toList();
    }

    @PostMapping("/proposals") @ResponseStatus(CREATED) @Transactional
    ProposalView submitProposal(@RequestBody ProposalSubmission req, Principal p) {
        if (req.clubId == null || req.title == null || req.venue == null || req.eventDate == null || req.items == null || req.items.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Incomplete proposal parameters or missing budget line items.");
        }

        Club club = clubs.findById(req.clubId).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Club not found"));
        Student student = students.findByUsername(p.getName()).orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED));

        // ANTI-EXPLOIT GUARD 1: Must be whitelisted President or Treasurer
        boolean isOfficer = clubOfficers.existsByClubIdAndStudentUsernameAndRoleIn(club.id, student.username, List.of("PRESIDENT", "TREASURER"));
        if (!isOfficer) {
            throw new ResponseStatusException(FORBIDDEN, "Only the verified Club President or Treasurer can submit budget proposals for " + club.name);
        }

        // ANTI-EXPLOIT GUARD 2: Automatic Delinquency Lockout
        // If club has past grants older than 14 days without reconciliation
        LocalDate cutoff = LocalDate.now().minusDays(14);
        if (eventProposals.hasDelinquentGrants(club.id, cutoff)) {
            throw new ResponseStatusException(CONFLICT, "Club is locked: Outstanding event advances older than 14 days must be reconciled before submitting new requests.");
        }

        // ANTI-EXPLOIT GUARD 3: Venue & Date Collision Lock (Prevents double-dipping on venue)
        LocalDate date = LocalDate.parse(req.eventDate.trim());
        if (eventProposals.existsByVenueAndEventDate(req.venue.trim(), date)) {
            throw new ResponseStatusException(CONFLICT, "Venue collision: '" + req.venue + "' is already reserved for " + date);
        }

        // Calculate total requested budget from line items
        BigDecimal totalRequested = BigDecimal.ZERO;
        for (BudgetItemDto itemDto : req.items) {
            if (itemDto.amount == null || itemDto.amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(BAD_REQUEST, "Line item amount must be positive");
            }
            totalRequested = totalRequested.add(itemDto.amount);
        }

        EventGrantProposal proposal = new EventGrantProposal();
        proposal.club = club;
        proposal.submittedBy = student;
        // 1. Header & Approval Ask
        proposal.title = field(req.title, 120);
        proposal.decisionRequested = (req.decisionRequested != null && !req.decisionRequested.isBlank()) 
            ? req.decisionRequested.trim() : "Budget Grant & Venue Authorization";
        if (req.approvalDeadline != null && !req.approvalDeadline.isBlank()) {
            proposal.approvalDeadline = LocalDate.parse(req.approvalDeadline.trim());
        } else {
            proposal.approvalDeadline = date.minusDays(3);
        }
        proposal.submittedDate = LocalDate.now();

        // 2. Purpose & Objectives
        String summary = (req.description != null && !req.description.isBlank()) ? req.description.trim() : "";
        proposal.purpose = (req.purpose != null && !req.purpose.isBlank()) ? req.purpose.trim() : (summary.isBlank() ? "Club academic & technical enrichment event." : summary);
        proposal.description = !summary.isBlank() ? summary : proposal.purpose;
        proposal.targetAudience = (req.targetAudience != null && !req.targetAudience.isBlank()) ? req.targetAudience.trim() : "Campus Students & Faculty";
        proposal.expectedAttendees = Math.max(1, req.expectedAttendees);
        proposal.successGoals = (req.successGoals != null && !req.successGoals.isBlank()) ? req.successGoals.trim() : "Achieve target attendance and smooth event operations.";

        // 3. Concept, Date & Venue
        proposal.eventFormat = (req.eventFormat != null && !req.eventFormat.isBlank()) ? req.eventFormat.trim() : "IN_PERSON";
        proposal.eventTheme = (req.eventTheme != null && !req.eventTheme.isBlank()) ? req.eventTheme.trim() : proposal.title;
        proposal.venue = field(req.venue, 120);
        proposal.eventDate = date;
        proposal.eventTime = (req.eventTime != null && !req.eventTime.isBlank()) ? req.eventTime.trim() : "09:00 AM - 05:00 PM";
        proposal.highLevelSchedule = (req.highLevelSchedule != null && !req.highLevelSchedule.isBlank()) ? req.highLevelSchedule.trim() : "Detailed agenda pending schedule confirmation.";

        // 4. Scope, Owners & Timeline
        proposal.keyDeliverables = (req.keyDeliverables != null && !req.keyDeliverables.isBlank()) ? req.keyDeliverables.trim() : "Event execution, logistics, certificates, and report.";
        proposal.teamResponsibilities = (req.teamResponsibilities != null && !req.teamResponsibilities.isBlank()) ? req.teamResponsibilities.trim() : "Organized by " + club.name + " Executive Committee.";
        proposal.planningMilestones = (req.planningMilestones != null && !req.planningMilestones.isBlank()) ? req.planningMilestones.trim() : "Planning phase -> Vendor confirmation -> Event day -> Post-event reconciliation.";

        // 5. Budget & Funding
        proposal.requestedAmount = totalRequested;
        proposal.contingencyBuffer = req.contingencyBuffer != null ? req.contingencyBuffer : BigDecimal.ZERO;
        proposal.expectedSponsorship = req.expectedSponsorship != null ? req.expectedSponsorship : BigDecimal.ZERO;

        // 6. Risks & Mitigation
        proposal.risksAndMitigation = (req.risksAndMitigation != null && !req.risksAndMitigation.isBlank()) ? req.risksAndMitigation.trim() : "Standard campus event safety protocols and backup facilities in place.";

        // 7. Sign-Off & Approval Log
        proposal.priority = "MEDIUM";
        proposal.status = "SUBMITTED";
        proposal.facultyMentorSignOff = "Faculty endorsement verified via Club Mentor (" + club.facultyMentorName + ")";

        EventGrantProposal savedProp = eventProposals.save(proposal);

        List<BudgetItem> savedItems = new ArrayList<>();
        for (BudgetItemDto itemDto : req.items) {
            BudgetItem bi = new BudgetItem();
            bi.proposal = savedProp;
            bi.category = field(itemDto.category != null ? itemDto.category : "VENUE_LOGISTICS", 50);
            bi.description = field(itemDto.description, 200);
            bi.amount = itemDto.amount;
            savedItems.add(budgetItems.save(bi));
        }

        return new ProposalView(savedProp, savedItems, true);
    }

    @PostMapping("/proposals/{id}/reconcile") @Transactional
    ProposalView reconcileProposal(@PathVariable Long id, @RequestBody ReconciliationDto req, Principal p) {
        EventGrantProposal prop = eventProposals.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (!prop.status.equals("DISBURSED")) {
            throw new ResponseStatusException(CONFLICT, "Only disbursed proposals can be reconciled.");
        }

        boolean isAuthorized = prop.submittedBy.username.equals(p.getName()) ||
            clubOfficers.existsByClubIdAndStudentUsernameAndRoleIn(prop.club.id, p.getName(), List.of("PRESIDENT", "TREASURER"));
        if (!isAuthorized) throw new ResponseStatusException(FORBIDDEN);

        prop.status = "RECONCILED";
        prop.expectedAttendees = req.actualAttendees > 0 ? req.actualAttendees : prop.expectedAttendees;
        EventGrantProposal updated = eventProposals.save(prop);
        return new ProposalView(updated, budgetItems.findByProposalIdOrderById(id), true);
    }

    // -------------------------------------------------------------
    // DEAN OF STUDENT AFFAIRS (ADMINISTRATION)
    // -------------------------------------------------------------
    @GetMapping("/dean/metrics") @Transactional(readOnly=true)
    BudgetMetricsView getDeanMetrics() {
        SemesterBudgetPool pool = budgetPools.findBySemester(activeSemester).orElse(new SemesterBudgetPool());
        BigDecimal total = pool.totalBudget != null ? pool.totalBudget : BigDecimal.ZERO;
        BigDecimal committed = pool.committedBudget != null ? pool.committedBudget : BigDecimal.ZERO;
        BigDecimal disbursed = pool.disbursedBudget != null ? pool.disbursedBudget : BigDecimal.ZERO;
        BigDecimal available = total.subtract(committed).subtract(disbursed);

        long totalCount = eventProposals.count();
        long approvedCount = eventProposals.findAll().stream().filter(p -> p.status.equals("APPROVED")).count();
        long disbursedCount = eventProposals.findAll().stream().filter(p -> p.status.equals("DISBURSED") || p.status.equals("RECONCILED")).count();

        return new BudgetMetricsView(total, committed, disbursed, available, totalCount, approvedCount, disbursedCount);
    }

    @GetMapping("/dean/proposals") @Transactional(readOnly=true)
    List<ProposalView> getDeanProposals() {
        return eventProposals.findAllByOrderByIdDesc().stream()
            .map(p -> new ProposalView(p, budgetItems.findByProposalIdOrderById(p.id), true))
            .toList();
    }

    @PostMapping("/dean/proposals/{id}/approve") @Transactional
    ProposalView approveProposal(@PathVariable Long id, @RequestBody DeanApproval req, Principal principal) {
        EventGrantProposal prop = eventProposals.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (prop.status.equals("DISBURSED") || prop.status.equals("RECONCILED")) {
            throw new ResponseStatusException(CONFLICT, "Proposal is already disbursed.");
        }

        BigDecimal amount = (req.approvedAmount != null && req.approvedAmount.compareTo(BigDecimal.ZERO) > 0)
            ? req.approvedAmount : prop.requestedAmount;

        // ANTI-EXPLOIT GUARD: Pessimistic Lock on Budget Pool to avoid treasury race condition
        SemesterBudgetPool pool = budgetPools.lockBySemester(activeSemester)
            .orElseThrow(() -> new ResponseStatusException(INTERNAL_SERVER_ERROR, "Active budget pool not configured."));

        BigDecimal previousCommitted = (prop.status.equals("APPROVED") && prop.approvedAmount != null)
            ? prop.approvedAmount : BigDecimal.ZERO;
        BigDecimal delta = amount.subtract(previousCommitted);

        BigDecimal currentAvailable = pool.getAvailableForApproval();
        if (currentAvailable.compareTo(delta) < 0) {
            throw new ResponseStatusException(CONFLICT, "Treasury Cap Exceeded: Available budget (₹" + currentAvailable + ") is less than additional escrow needed (₹" + delta + ").");
        }

        // Commit funds to Escrow (adjusting delta if re-adjudicating an approved grant)
        pool.committedBudget = pool.committedBudget.add(delta);
        budgetPools.save(pool);

        // Generate dynamic 6-digit Handover OTP if not already generated
        String otp = (prop.handoverOtp != null && !prop.handoverOtp.isBlank())
            ? prop.handoverOtp
            : String.format("%06d", random.nextInt(900000) + 100000);

        String staffId = principal != null ? principal.getName() : "dean";
        String staffName = staffAccounts.findByStaffId(staffId)
            .map(s -> s.fullName != null && !s.fullName.isBlank() ? s.fullName : staffId)
            .orElse("Dean of Student Affairs");

        prop.approvedAmount = amount;
        prop.status = "APPROVED";
        prop.handoverOtp = otp;
        prop.approvedByStaffId = staffId;
        prop.approvedByName = staffName;
        if (req.signature != null && !req.signature.isBlank()) {
            if (!req.signature.startsWith("data:image/png;base64,") || req.signature.length() > 100_000) {
                throw new ResponseStatusException(BAD_REQUEST, "Signature must be a valid PNG image under 100KB.");
            }
            prop.deanSignature = req.signature;
        }
        String noteSuffix = (req.note != null && !req.note.isBlank()) ? " Note: " + req.note.trim() : "";
        prop.deanSignOff = "Approved by " + staffName + " (" + staffId + "): Authorized ₹" + amount + " grant on " + LocalDate.now() + "." + noteSuffix;
        if (req.priority != null && !req.priority.isBlank()) {
            prop.priority = req.priority.toUpperCase();
        }

        EventGrantProposal saved = eventProposals.save(prop);
        return new ProposalView(saved, budgetItems.findByProposalIdOrderById(id), true);
    }

    @PostMapping("/dean/proposals/{id}/reject") @Transactional
    ProposalView rejectProposal(@PathVariable Long id, @RequestBody DeanRejection req) {
        EventGrantProposal prop = eventProposals.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (prop.status.equals("DISBURSED") || prop.status.equals("RECONCILED")) {
            throw new ResponseStatusException(CONFLICT, "Cannot reject a disbursed grant.");
        }

        // If previously approved, release committed escrow funds back to available pool
        if (prop.status.equals("APPROVED") && prop.approvedAmount != null) {
            budgetPools.lockBySemester(activeSemester).ifPresent(pool -> {
                pool.committedBudget = pool.committedBudget.subtract(prop.approvedAmount);
                if (pool.committedBudget.compareTo(BigDecimal.ZERO) < 0) pool.committedBudget = BigDecimal.ZERO;
                budgetPools.save(pool);
            });
        }

        prop.status = "REJECTED";
        prop.handoverOtp = null;
        prop.rejectionReason = (req.reason != null && !req.reason.isBlank()) ? req.reason.trim() : "Rejected by Student Affairs committee.";
        prop.deanSignOff = "Rejected by Dean of Student Affairs on " + LocalDate.now() + ": " + prop.rejectionReason;

        EventGrantProposal saved = eventProposals.save(prop);
        return new ProposalView(saved, budgetItems.findByProposalIdOrderById(id), true);
    }

    @PostMapping("/dean/proposals/{id}/priority") @Transactional
    void updatePriority(@PathVariable Long id, @RequestBody PriorityUpdate req) {
        EventGrantProposal prop = eventProposals.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (req.priority != null && List.of("HIGH", "MEDIUM", "LOW").contains(req.priority.toUpperCase())) {
            prop.priority = req.priority.toUpperCase();
            eventProposals.save(prop);
        } else {
            throw new ResponseStatusException(BAD_REQUEST);
        }
    }

    // -------------------------------------------------------------
    // ADMIN / DEAN USER REGISTRATION APPROVALS
    // -------------------------------------------------------------
    record StudentAccountView(
        Long id, String username, String rollNumber, String department,
        String cohort, String batchYear, String accountStatus,
        String approvedByStaffId, String approvedByName, String registeredAt
    ) {
        StudentAccountView(Student s) {
            this(
                s.id, s.username, s.rollNumber, s.department,
                s.cohort, s.batchYear, s.accountStatus != null ? s.accountStatus : "APPROVED",
                s.approvedByStaffId, s.approvedByName,
                s.registeredAt != null ? s.registeredAt.toString() : null
            );
        }
    }

    @GetMapping("/dean/users") @Transactional(readOnly=true)
    List<StudentAccountView> listRegisteredUsers() {
        return students.findAllByOrderByIdDesc().stream().map(StudentAccountView::new).toList();
    }

    @PostMapping("/dean/users/{id}/approve") @Transactional
    StudentAccountView approveRegisteredUser(@PathVariable Long id, Principal principal) {
        Student s = students.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        String staffId = principal != null ? principal.getName() : "dean";
        String staffName = staffAccounts.findByStaffId(staffId)
            .map(sa -> sa.fullName != null && !sa.fullName.isBlank() ? sa.fullName : staffId)
            .orElse("Dean / Admin");
        s.accountStatus = "APPROVED";
        s.approvedByStaffId = staffId;
        s.approvedByName = staffName;
        return new StudentAccountView(students.save(s));
    }

    @PostMapping("/dean/users/{id}/reject") @Transactional
    StudentAccountView rejectRegisteredUser(@PathVariable Long id, Principal principal) {
        Student s = students.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        String staffId = principal != null ? principal.getName() : "dean";
        String staffName = staffAccounts.findByStaffId(staffId)
            .map(sa -> sa.fullName != null && !sa.fullName.isBlank() ? sa.fullName : staffId)
            .orElse("Dean / Admin");
        s.accountStatus = "REJECTED";
        s.approvedByStaffId = staffId;
        s.approvedByName = staffName;
        return new StudentAccountView(students.save(s));
    }

    // -------------------------------------------------------------
    // FINANCE OFFICE & CASHIER (BURSAR)
    // -------------------------------------------------------------
    @GetMapping("/finance/disbursements") @Transactional(readOnly=true)
    List<ProposalView> getFinanceQueue() {
        return eventProposals.findAllByOrderByIdDesc().stream()
            .filter(p -> p.status.equals("APPROVED") || p.status.equals("DISBURSED") || p.status.equals("RECONCILED"))
            .map(p -> new ProposalView(p, budgetItems.findByProposalIdOrderById(p.id), false)) // Hide OTP in cashier queue list
            .toList();
    }

    @PostMapping("/finance/proposals/{id}/disburse") @Transactional
    ProposalView disburseFunds(@PathVariable Long id, @RequestBody FinanceDisbursement req) {
        if (req.handoverOtp == null || req.handoverOtp.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "6-Digit Handover OTP is required for fund disbursement.");
        }

        EventGrantProposal prop = eventProposals.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (!prop.status.equals("APPROVED")) {
            throw new ResponseStatusException(CONFLICT, "Grant proposal is not in APPROVED state.");
        }

        // ANTI-EXPLOIT GUARD: Dynamic Handover OTP Verification
        if (!req.handoverOtp.trim().equals(prop.handoverOtp)) {
            throw new ResponseStatusException(UNAUTHORIZED, "Invalid Handover OTP. Verify the code presented by the club officer.");
        }

        // Atomically transfer funds from Escrow (committed) to Disbursed
        SemesterBudgetPool pool = budgetPools.lockBySemester(activeSemester)
            .orElseThrow(() -> new ResponseStatusException(INTERNAL_SERVER_ERROR));

        BigDecimal amount = (prop.approvedAmount != null) ? prop.approvedAmount : prop.requestedAmount;
        pool.committedBudget = pool.committedBudget.subtract(amount);
        if (pool.committedBudget.compareTo(BigDecimal.ZERO) < 0) pool.committedBudget = BigDecimal.ZERO;
        pool.disbursedBudget = pool.disbursedBudget.add(amount);
        budgetPools.save(pool);

        prop.status = "DISBURSED";
        prop.disbursedAmount = amount;
        prop.disbursedAt = LocalDate.now();
        prop.financeSignOff = "Disbursed by Finance Bursar on " + LocalDate.now() + " against verified OTP. Recipient Student Roll: " + (req.verifiedRoll != null ? req.verifiedRoll : "Verified");

        EventGrantProposal saved = eventProposals.save(prop);
        return new ProposalView(saved, budgetItems.findByProposalIdOrderById(id), true);
    }
}
