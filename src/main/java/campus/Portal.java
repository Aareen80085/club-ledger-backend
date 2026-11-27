package campus;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

@SpringBootApplication
@EnableScheduling
public class Portal {
    public static void main(String[] args) {
        loadDotEnv();
        SpringApplication.run(Portal.class, args);
    }

    private static void loadDotEnv() {
        Path envPath = Path.of(".env");
        if (Files.exists(envPath)) {
            try {
                for (String line : Files.readAllLines(envPath)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                    int eq = trimmed.indexOf('=');
                    if (eq > 0) {
                        String key = trimmed.substring(0, eq).trim();
                        String val = trimmed.substring(eq + 1).trim();
                        if (System.getenv(key) == null && System.getProperty(key) == null) {
                            System.setProperty(key, val);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    @org.springframework.stereotype.Controller
    static class SpaController {
        @org.springframework.web.bind.annotation.GetMapping({"/login", "/student", "/dean", "/finance"})
        String forward() {
            return "forward:/index.html";
        }
    }

    @Bean BCryptPasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

    @Bean UserDetailsService accounts(Students students, StaffAccounts staffAccounts) {
        return name -> {
            var optStaff = staffAccounts.findByStaffId(name);
            if (optStaff.isPresent()) {
                StaffAccount sa = optStaff.get();
                // Map DEAN -> DEAN, ADMIN; FINANCE -> FINANCE, STOREROOM for compatibility
                String role = sa.role.toUpperCase();
                String[] roles = switch (role) {
                    case "DEAN", "ADMIN" -> new String[]{"DEAN", "ADMIN"};
                    case "FINANCE", "STOREROOM" -> new String[]{"FINANCE", "STOREROOM"};
                    default -> new String[]{role};
                };
                return User.withUsername(sa.staffId).password(sa.passwordHash).roles(roles).build();
            }
            Student s = students.findByUsername(name).orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
            boolean disabled = s.accountStatus != null && !"APPROVED".equalsIgnoreCase(s.accountStatus);
            return User.withUsername(s.username).password(s.passwordHash).roles("STUDENT").disabled(disabled).build();
        };
    }

    @Bean SecurityFilterChain security(HttpSecurity http,
                                       @Value("${app.ratelimit.max-requests:10}") int maxRequests,
                                       @Value("${app.ratelimit.window-seconds:60}") int windowSeconds) throws Exception {
        return http.cors(c -> c.configurationSource(corsConfigurationSource()))
            .authorizeHttpRequests(a -> a.requestMatchers(
                "/", "/index.html", "/login.html", "/login", "/student", "/dean", "/finance",
                "/portal.js", "/*.js", "/*.css", "/favicon.ico", "/api/session",
                "/api/register", "/api/staff-login", "/api/classification",
                "/api/clubs", "/api/proposals", "/actuator/health", "/error", "/h2-console/**").permitAll()
                .requestMatchers("/api/dean/**").hasAnyRole("DEAN", "ADMIN")
                .requestMatchers("/api/finance/**").hasAnyRole("FINANCE", "STOREROOM")
                .anyRequest().authenticated())
            .addFilterBefore(new RateLimitFilter(maxRequests, windowSeconds), UsernamePasswordAuthenticationFilter.class)
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .csrf(c -> c.ignoringRequestMatchers("/h2-console/**"))
            .exceptionHandling(e -> e.authenticationEntryPoint((req,res,ex) -> res.setStatus(401)))
            .formLogin(f -> f.loginProcessingUrl("/login").successHandler((req,res,auth) -> res.setStatus(204))
                .failureHandler((req,res,ex) -> {
                    res.setStatus(401);
                    res.setContentType("application/json");
                    String msg = (ex instanceof org.springframework.security.authentication.DisabledException)
                        ? "Account is pending Admin/Dean approval. Please wait for an administrator to approve your registration."
                        : "Invalid username or password.";
                    res.getWriter().write("{\"message\":\"" + msg + "\"}");
                }))
            .logout(l -> l.logoutSuccessHandler((req,res,auth) -> res.setStatus(204))).build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    @Profile("dev")
    CommandLineRunner seedDemoData(Students students, StaffAccounts staffAccounts, Clubs clubs,
                                  ClubOfficers clubOfficers, BudgetPools budgetPools,
                                  EventProposals eventProposals, BudgetItems budgetItems,
                                  BCryptPasswordEncoder encoder,
                                  @Value("${portal.active-semester:2025-SPRING}") String activeSemester) {
        return args -> {
            // 1. Seed Staff Accounts
            if (staffAccounts.count() == 0) {
                // Dean Accounts
                StaffAccount dean = new StaffAccount();
                dean.staffId = "dean";
                dean.passwordHash = encoder.encode("admin123");
                dean.role = "DEAN";
                dean.fullName = "Dr. Robert Vance";
                dean.department = "Office of Student Affairs & Campus Grants";
                staffAccounts.save(dean);

                StaffAccount adminAlt = new StaffAccount();
                adminAlt.staffId = "admin";
                adminAlt.passwordHash = encoder.encode("admin123");
                adminAlt.role = "DEAN";
                adminAlt.fullName = "Dr. Robert Vance (Admin Alternate)";
                adminAlt.department = "Office of Student Affairs & Campus Grants";
                staffAccounts.save(adminAlt);

                // Finance Accounts
                StaffAccount finance = new StaffAccount();
                finance.staffId = "finance";
                finance.passwordHash = encoder.encode("store123");
                finance.role = "FINANCE";
                finance.fullName = "Mrs. Clara Oswald";
                finance.department = "University Treasury & Bursar Desk";
                staffAccounts.save(finance);

                StaffAccount storeAlt = new StaffAccount();
                storeAlt.staffId = "storeroom";
                storeAlt.passwordHash = encoder.encode("store123");
                storeAlt.role = "FINANCE";
                storeAlt.fullName = "Mrs. Clara Oswald (Finance Alternate)";
                storeAlt.department = "University Treasury & Bursar Desk";
                staffAccounts.save(storeAlt);
            }

            // 2. Seed Students
            if (students.count() == 0) {
                record DemoStudent(String username, String roll, String cohort, String dept, String batch) {}
                List<DemoStudent> dummyRoster = List.of(
                    new DemoStudent("aareen", "2025CSB001", "Larry Page Cohort (CS / 2025–29)", "Computer Science & Engineering", "2025–29"),
                    new DemoStudent("alex_bezos", "2025CSB014", "Jeff Bezos Cohort (CS / 2025–29)", "Computer Science & Engineering", "2025–29"),
                    new DemoStudent("sam_alt", "2025CSB022", "Sam Altman Cohort (CS / 2025–29)", "Computer Science & Engineering", "2025–29"),
                    new DemoStudent("demis_deep", "2025CSB030", "Demis Hassabis Cohort (CS / 2025–29)", "Computer Science & Engineering", "2025–29"),
                    new DemoStudent("elena_ece", "2025ECEB008", "Claude Shannon Cohort (ECE / 2025–29)", "Electronics & Communication Engineering", "2025–29"),
                    new DemoStudent("marcus_ee", "2025EEB012", "Nikola Tesla Cohort (EE / 2025–29)", "Electrical Engineering", "2025–29"),
                    new DemoStudent("liam_me", "2025MEB005", "James Watt Cohort (ME / 2025–29)", "Mechanical Engineering", "2025–29"),
                    new DemoStudent("sarah_ce", "2025CEB003", "Isambard Brunel Cohort (CE / 2025–29)", "Civil Engineering", "2025–29")
                );

                for (DemoStudent ds : dummyRoster) {
                    Student s = new Student();
                    s.username = ds.username;
                    s.passwordHash = encoder.encode("password123");
                    s.rollNumber = ds.roll;
                    s.cohort = ds.cohort;
                    s.department = ds.dept;
                    s.batchYear = ds.batch;
                    students.save(s);
                }
            }

            // 3. Seed Campus Clubs
            if (clubs.count() == 0) {
                Club acm = new Club();
                acm.code = "ACM";
                acm.name = "ACM Student Chapter";
                acm.category = "TECHNICAL";
                acm.facultyMentorName = "Dr. Alan Turing";
                acm.facultyMentorEmail = "turing@campus.edu";
                clubs.save(acm);

                Club robotics = new Club();
                robotics.code = "ROBOTICS";
                robotics.name = "Robotics & Automation Society";
                robotics.category = "TECHNICAL";
                robotics.facultyMentorName = "Dr. Nikola Tesla";
                robotics.facultyMentorEmail = "tesla@campus.edu";
                clubs.save(robotics);

                Club cultural = new Club();
                cultural.code = "CULTURAL";
                cultural.name = "University Cultural Council";
                cultural.category = "CULTURAL";
                cultural.facultyMentorName = "Prof. Grace Hopper";
                cultural.facultyMentorEmail = "hopper@campus.edu";
                clubs.save(cultural);

                Club sports = new Club();
                sports.code = "SPORTS";
                sports.name = "Campus Sports Committee";
                sports.category = "SPORTS";
                sports.facultyMentorName = "Coach James Watt";
                sports.facultyMentorEmail = "watt@campus.edu";
                clubs.save(sports);

                // 4. Assign Club Officers
                Student aareen = students.findByUsername("aareen").orElseThrow();
                ClubOfficer o1 = new ClubOfficer();
                o1.club = acm;
                o1.student = aareen;
                o1.role = "PRESIDENT";
                clubOfficers.save(o1);

                Student alex = students.findByUsername("alex_bezos").orElseThrow();
                ClubOfficer o2 = new ClubOfficer();
                o2.club = robotics;
                o2.student = alex;
                o2.role = "TREASURER";
                clubOfficers.save(o2);

                Student elena = students.findByUsername("elena_ece").orElseThrow();
                ClubOfficer o3 = new ClubOfficer();
                o3.club = cultural;
                o3.student = elena;
                o3.role = "PRESIDENT";
                clubOfficers.save(o3);

                Student liam = students.findByUsername("liam_me").orElseThrow();
                ClubOfficer o4 = new ClubOfficer();
                o4.club = sports;
                o4.student = liam;
                o4.role = "PRESIDENT";
                clubOfficers.save(o4);
            }

            // 5. Seed Semester Budget Pool (₹10,00,000 pool)
            if (budgetPools.count() == 0) {
                SemesterBudgetPool pool = new SemesterBudgetPool();
                pool.semester = activeSemester;
                pool.totalBudget = new BigDecimal("1000000.00");
                pool.committedBudget = new BigDecimal("50000.00"); // Escrow for approved Hackathon
                pool.disbursedBudget = BigDecimal.ZERO;
                budgetPools.save(pool);
            }

            // 6. Seed Sample Proposals
            if (eventProposals.count() == 0) {
                Club acm = clubs.findByCode("ACM").orElseThrow();
                Student aareen = students.findByUsername("aareen").orElseThrow();

                EventGrantProposal p1 = new EventGrantProposal();
                p1.club = acm;
                p1.submittedBy = aareen;
                // 1. Header & Approval Ask
                p1.title = "National 36-Hour Hackathon 2025";
                p1.decisionRequested = "Budget Grant of ₹50,000 & Main Auditorium Authorization";
                p1.approvalDeadline = LocalDate.now().plusDays(7);
                p1.submittedDate = LocalDate.now().minusDays(2);

                // 2. Purpose & Objectives
                p1.purpose = "Foster technical innovation across students in AI/ML, Cloud computing, and Open Source software engineering with real industry challenges.";
                p1.description = "Flagship inter-college software hackathon with tracks in AI/ML, Web3, and Open Source systems.";
                p1.targetAudience = "Undergraduate & Graduate Computer Science / Engineering Students";
                p1.expectedAttendees = 350;
                p1.successGoals = "Build 60+ working open-source prototypes; Host 3 industry sponsor mentors; 85%+ participant satisfaction.";

                // 3. Concept, Date & Venue
                p1.eventFormat = "IN_PERSON";
                p1.eventTheme = "Scalable & Resilient Systems for Social Good";
                p1.eventDate = LocalDate.now().plusDays(14);
                p1.eventTime = "Day 1 09:00 AM to Day 2 09:00 PM (Continuous 36 Hours)";
                p1.venue = "Campus Main Auditorium & Computer Lab Complex";
                p1.highLevelSchedule = "D1 09:00 Opening & Team Registration | D1 11:00 Hacking Commences | D1 20:00 Mentorship Checkpoint | D2 08:00 Mid-Eval | D2 17:00 Final Pitches | D2 20:00 Award Ceremony";

                // 4. Scope, Owners & Timeline
                p1.keyDeliverables = "Event portal & live leaderboard; Git repo submissions; High-bandwidth campus LAN switches; Catered overnight meals.";
                p1.teamResponsibilities = "Tech Ops: Aareen Dakway (Lead); Logistics: Rohan Joshi; Sponsorship: Ananya Sen; Hospitality: Campus volunteers.";
                p1.planningMilestones = "T-14: Venue & Power backup reserved | T-10: Problem statements finalized | T-5: Participant confirmation | T-1: Lab stress test";

                // 5. Budget & Funding
                p1.requestedAmount = new BigDecimal("65000.00");
                p1.contingencyBuffer = new BigDecimal("5000.00");
                p1.expectedSponsorship = new BigDecimal("20000.00");
                p1.approvedAmount = new BigDecimal("50000.00");
                p1.disbursedAmount = BigDecimal.ZERO;

                // 6. Risks & Mitigation
                p1.risksAndMitigation = "Risk: Auditorium power outage during peak build -> Mitigation: Standby 40kVA campus generator on auto-switch. Risk: Wi-Fi congestion -> Mitigation: 4 Dedicated wired VLAN switches deployed.";

                // 7. Sign-Off & Approval Log
                p1.priority = "HIGH";
                p1.status = "APPROVED";
                p1.handoverOtp = "719402"; // Pre-generated Handover OTP
                p1.approvedByStaffId = "dean";
                p1.approvedByName = "Dr. Robert Vance";
                p1.facultyMentorSignOff = "Endorsed by Dr. Alan Turing (ACM Faculty Sponsor): High pedagogical value.";
                p1.deanSignOff = "Approved by Dr. Robert Vance (dean): ₹50,000 escrow commitment allocated for track prizes and refreshments.";
                eventProposals.save(p1);

                BudgetItem b1 = new BudgetItem();
                b1.proposal = p1;
                b1.category = "AWARDS_PRIZES";
                b1.description = "1st & 2nd Place Track Prize Pool";
                b1.amount = new BigDecimal("25000.00");
                budgetItems.save(b1);

                BudgetItem b2 = new BudgetItem();
                b2.proposal = p1;
                b2.category = "REFRESHMENTS";
                b2.description = "Midnight Pizza, Coffee & Snacks for Participants";
                b2.amount = new BigDecimal("20000.00");
                budgetItems.save(b2);

                BudgetItem b3 = new BudgetItem();
                b3.proposal = p1;
                b3.category = "MARKETING";
                b3.description = "Badges, Vinyl Banners & Participant Kits";
                b3.amount = new BigDecimal("5000.00");
                budgetItems.save(b3);

                BudgetItem b3b = new BudgetItem();
                b3b.proposal = p1;
                b3b.category = "VENUE_LOGISTICS";
                b3b.description = "High-Bandwidth VLAN Switches & Power Backup Rental";
                b3b.amount = new BigDecimal("15000.00");
                budgetItems.save(b3b);

                // Proposal 2: Robotics Rover Workshop
                Club robotics = clubs.findByCode("ROBOTICS").orElseThrow();
                Student alex = students.findByUsername("alex_bezos").orElseThrow();

                EventGrantProposal p2 = new EventGrantProposal();
                p2.club = robotics;
                p2.submittedBy = alex;
                // 1. Header & Approval Ask
                p2.title = "Autonomous Rover & ROS2 Sensor Fusion Workshop";
                p2.decisionRequested = "Hardware Component Subsidy & Robotics Bay Access";
                p2.approvalDeadline = LocalDate.now().plusDays(10);
                p2.submittedDate = LocalDate.now().minusDays(1);

                // 2. Purpose & Objectives
                p2.purpose = "Bridge the gap between theoretical kinematics and hands-on autonomous robot assembly using Robot Operating System (ROS2) and LIDAR navigation.";
                p2.description = "Hands-on robotics hardware session assembling wheeled rovers with LIDAR sensors.";
                p2.targetAudience = "Robotics & Mechatronics Enthusiasts (Open to all engineering branches)";
                p2.expectedAttendees = 120;
                p2.successGoals = "Assemble and test 25 autonomous obstacle-avoiding rovers; 100% student code deployment on ROS2 nodes.";

                // 3. Concept, Date & Venue
                p2.eventFormat = "IN_PERSON";
                p2.eventTheme = "Autonomous Navigation & Embedded SLAM";
                p2.eventDate = LocalDate.now().plusDays(21);
                p2.eventTime = "Saturday 09:30 AM - 05:30 PM";
                p2.venue = "Mechanical Seminar Hall & Robotics Bay";
                p2.highLevelSchedule = "09:30 ROS2 Architecture Keynote | 11:00 Chassis & Motor Driver Wiring | 13:00 Lunch | 14:00 LIDAR SLAM Algorithm Lab | 16:30 Obstacle Course Demo Race";

                // 4. Scope, Owners & Timeline
                p2.keyDeliverables = "25 Rover hardware kits; Pre-configured Ubuntu ROS2 USB images; Test obstacle arena in Mechanical Bay.";
                p2.teamResponsibilities = "Hardware Lead: Alex Bezos; Software & ROS: Vikram K.; Inventory Manager: Neha Roy.";
                p2.planningMilestones = "T-15: Sensor procurement orders placed | T-7: Kit pre-assembly and testing | T-2: Seminar hall AV & power drop check";

                // 5. Budget & Funding
                p2.requestedAmount = new BigDecimal("22000.00");
                p2.contingencyBuffer = new BigDecimal("2000.00");
                p2.expectedSponsorship = new BigDecimal("5000.00");
                p2.approvedAmount = null;
                p2.disbursedAmount = BigDecimal.ZERO;

                // 6. Risks & Mitigation
                p2.risksAndMitigation = "Risk: Sensor kit delivery delays -> Mitigation: Backordered from 2 certified local suppliers. Risk: Short circuit damage -> Mitigation: Fuse-protected step-down buck converters on all kits.";

                // 7. Sign-Off & Approval Log
                p2.priority = "MEDIUM";
                p2.status = "SUBMITTED";
                p2.facultyMentorSignOff = "Endorsed by Dr. Nikola Tesla (Robotics Club Mentor): Recommended for mechanical department enrichment.";
                eventProposals.save(p2);

                BudgetItem b4 = new BudgetItem();
                b4.proposal = p2;
                b4.category = "SPEAKER_HONORARIUM";
                b4.description = "Visiting Industry Robotics Lead Honorarium";
                b4.amount = new BigDecimal("10000.00");
                budgetItems.save(b4);

                BudgetItem b5 = new BudgetItem();
                b5.proposal = p2;
                b5.category = "VENUE_LOGISTICS";
                b5.description = "Component Breadboards, Jumpers & Test Tracks";
                b5.amount = new BigDecimal("12000.00");
                budgetItems.save(b5);
            }
        };
    }
}

/**
 * In-memory fixed-window rate limiter protecting authentication and registration endpoints.
 */
class RateLimitFilter extends OncePerRequestFilter {
    private static final Set<String> PROTECTED_PATHS = Set.of("/login", "/api/staff-login", "/api/register");
    private final int maxRequests;
    private final long windowMillis;
    private final Map<String, Window> buckets = new ConcurrentHashMap<>();

    RateLimitFilter(int maxRequests, int windowSeconds) {
        this.maxRequests = Math.max(1, maxRequests);
        this.windowMillis = Math.max(1, windowSeconds) * 1000L;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        if (!"POST".equalsIgnoreCase(req.getMethod()) || !PROTECTED_PATHS.contains(path)) {
            chain.doFilter(req, res);
            return;
        }

        String forwarded = req.getHeader("X-Forwarded-For");
        String clientIp = (forwarded != null && !forwarded.isBlank())
            ? forwarded.split(",")[0].trim()
            : req.getRemoteAddr();
        String key = clientIp + ":" + path;

        long now = System.currentTimeMillis();
        Window window = buckets.computeIfAbsent(key, k -> new Window(now));
        boolean allowed;
        long retryAfterSeconds;

        synchronized (window) {
            if (now - window.startMillis >= windowMillis) {
                window.startMillis = now;
                window.count = 0;
            }
            window.count++;
            allowed = window.count <= maxRequests;
            retryAfterSeconds = Math.max(1L, (windowMillis - (now - window.startMillis)) / 1000L);
        }

        if (!allowed) {
            res.setStatus(429);
            res.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            res.setContentType("application/json");
            res.getWriter().write("{\"message\":\"Too many requests. Please try again in " + retryAfterSeconds + "s.\"}");
            return;
        }

        chain.doFilter(req, res);
    }

    private static final class Window {
        long startMillis;
        int count;
        Window(long startMillis) { this.startMillis = startMillis; }
    }
}

/**
 * Scheduled online H2 database backup task with automatic retention pruning.
 */
@Component
class DatabaseBackupScheduler {
    private static final Logger log = Logger.getLogger(DatabaseBackupScheduler.class.getName());
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private final Path backupDir;
    private final int retainCount;

    DatabaseBackupScheduler(DataSource dataSource, JdbcTemplate jdbc,
                            @Value("${app.backup.dir:./backups}") String backupDir,
                            @Value("${app.backup.retain:7}") int retainCount) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
        this.backupDir = Paths.get(backupDir).toAbsolutePath().normalize();
        this.retainCount = Math.max(1, retainCount);
    }

    @Scheduled(cron = "${app.backup.cron:0 0 2 * * *}")
    public void runScheduledBackup() {
        try {
            String jdbcUrl;
            try (Connection c = dataSource.getConnection()) {
                jdbcUrl = c.getMetaData().getURL();
            }
            if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:h2:file:")) {
                log.fine("Skipping file backup for non-file datasource: " + jdbcUrl);
                return;
            }

            Files.createDirectories(backupDir);
            String filename = "portal-backup-" + LocalDateTime.now().format(TS_FORMAT) + ".zip";
            Path target = backupDir.resolve(filename);
            String escapedPath = target.toString().replace("'", "''");
            jdbc.execute("BACKUP TO '" + escapedPath + "'");
            log.info("Database backup created: " + target);
            pruneOldBackups();
        } catch (Exception e) {
            log.warning("Scheduled database backup failed: " + e.getMessage());
        }
    }

    private void pruneOldBackups() throws IOException {
        List<Path> backups;
        try (var stream = Files.list(backupDir)) {
            backups = stream
                .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().startsWith("portal-backup-") && p.getFileName().toString().endsWith(".zip"))
                .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                .toList();
        }
        for (int i = retainCount; i < backups.size(); i++) {
            Files.deleteIfExists(backups.get(i));
        }
    }
}
