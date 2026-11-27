package campus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.*;
import org.springframework.mock.web.MockHttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:portal;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PortalTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Students students;
    @Autowired Clubs clubs;
    @Autowired ClubOfficers clubOfficers;
    @Autowired BudgetPools budgetPools;
    @Autowired EventProposals eventProposals;

    String account() throws Exception {
        String name = "u" + UUID.randomUUID().toString().substring(0, 8);
        register(name).andExpect(status().isCreated());
        return name;
    }

    ResultActions register(String name) throws Exception {
        return mvc.perform(post("/api/register").with(csrf()).contentType("application/json")
            .content(json.writeValueAsString(Map.of("username", name, "password", "samplePass12"))));
    }

    ResultActions registerWithRoll(String name, String roll) throws Exception {
        Map<String, String> body = new HashMap<>();
        body.put("username", name);
        body.put("password", "samplePass12");
        if (roll != null) body.put("rollNumber", roll);
        return mvc.perform(post("/api/register").with(csrf()).contentType("application/json")
            .content(json.writeValueAsString(body)));
    }

    @Test
    void accountAndSession() throws Exception {
        String who = account();
        Student created = students.findByUsername(who).orElseThrow();
        assertNotEquals("samplePass12", created.passwordHash);
        assertEquals("PENDING", created.accountStatus);
        register(who).andExpect(status().isConflict());

        // Newly registered user cannot log in until approved by Admin/Dean
        mvc.perform(post("/login").with(csrf())
            .param("username", who).param("password", "samplePass12"))
            .andExpect(status().isUnauthorized());

        // Admin/Dean approves the newly registered user
        mvc.perform(post("/api/dean/users/" + created.id + "/approve")
            .with(user("dean").roles("DEAN")).with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("APPROVED"))
            .andExpect(jsonPath("$.approvedByStaffId").value("dean"));

        var session = (MockHttpSession) mvc.perform(post("/login").with(csrf())
            .param("username", who).param("password", "samplePass12"))
            .andExpect(status().isNoContent())
            .andReturn().getRequest().getSession(false);

        mvc.perform(get("/api/session").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(who))
            .andExpect(jsonPath("$.role").value("STUDENT"));

        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertTrue(session.isInvalid());

        mvc.perform(post("/login").with(csrf()).param("username", who).param("password", "incorrect"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rollNumberVerification() throws Exception {
        String u1 = "u" + UUID.randomUUID().toString().substring(0, 8);
        registerWithRoll(u1, "2025CSB099").andExpect(status().isCreated());
        assertEquals("2025CSB099", students.findByUsername(u1).orElseThrow().rollNumber);

        // Invalid roll formats
        String u2 = "u" + UUID.randomUUID().toString().substring(0, 8);
        registerWithRoll(u2, "INVALID_ROLL").andExpect(status().isBadRequest());
    }

    @Test
    void staffLoginDeanAndFinance() throws Exception {
        // 1. Dean login via /api/staff-login
        var deanPayload = Map.of("staffId", "dean", "passcode", "admin123", "role", "DEAN");
        var deanResult = mvc.perform(post("/api/staff-login").with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(deanPayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("DEAN"))
            .andReturn();

        var deanSession = (MockHttpSession) deanResult.getRequest().getSession(false);
        assertNotNull(deanSession);

        mvc.perform(get("/api/session").session(deanSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("dean"))
            .andExpect(jsonPath("$.role").value("DEAN"));

        // Dean can access dean endpoints
        mvc.perform(get("/api/dean/metrics").session(deanSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalBudget").exists());

        // 2. Finance login via /api/staff-login
        var financePayload = Map.of("staffId", "finance", "passcode", "store123", "role", "FINANCE");
        var financeResult = mvc.perform(post("/api/staff-login").with(csrf())
            .contentType("application/json")
            .content(json.writeValueAsString(financePayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("FINANCE"))
            .andReturn();

        var financeSession = (MockHttpSession) financeResult.getRequest().getSession(false);
        assertNotNull(financeSession);

        mvc.perform(get("/api/session").session(financeSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("FINANCE"));

        // Finance can access finance queue
        mvc.perform(get("/api/finance/disbursements").session(financeSession))
            .andExpect(status().isOk());

        // 3. Password / Role rejection
        var badPass = Map.of("staffId", "dean", "passcode", "wrong", "role", "DEAN");
        mvc.perform(post("/api/staff-login").with(csrf()).contentType("application/json").content(json.writeValueAsString(badPass)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void proposalLifecycleAndAntiExploitGuards() throws Exception {
        // Ensure ACM club exists
        Club acm = clubs.findByCode("ACM").orElseThrow();
        Student aareen = students.findByUsername("aareen").orElseThrow(); // ACM President

        // 1. Authorized Officer submits proposal with line items
        Map<String, Object> submission = Map.of(
            "clubId", acm.id,
            "title", "ACM Cloud Summit 2025",
            "description", "Technical keynotes on microservices and distributed systems.",
            "venue", "Auditorium Hall B",
            "eventDate", LocalDate.now().plusDays(25).toString(),
            "expectedAttendees", 200,
            "items", List.of(
                Map.of("category", "SPEAKER_HONORARIUM", "description", "Keynote honorarium", "amount", 15000),
                Map.of("category", "REFRESHMENTS", "description", "Lunch catering", "amount", 10000)
            )
        );

        var submitResult = mvc.perform(post("/api/proposals").with(user(aareen.username)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(submission)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("ACM Cloud Summit 2025"))
            .andExpect(jsonPath("$.requestedAmount").value(25000))
            .andExpect(jsonPath("$.status").value("SUBMITTED"))
            .andReturn();

        Long proposalId = json.readTree(submitResult.getResponse().getContentAsString()).get("id").asLong();

        // 2. ANTI-EXPLOIT GUARD: Non-officer student cannot submit for this club
        String stranger = account();
        Map<String, Object> unauthorizedSubmission = Map.of(
            "clubId", acm.id,
            "title", "Unauthorized Social",
            "description", "Unauthorized",
            "venue", "Grounds",
            "eventDate", LocalDate.now().plusDays(28).toString(),
            "items", List.of(Map.of("category", "REFRESHMENTS", "description", "Pizza", "amount", 5000))
        );
        mvc.perform(post("/api/proposals").with(user(stranger)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(unauthorizedSubmission)))
            .andExpect(status().isForbidden());

        // 3. ANTI-EXPLOIT GUARD: Venue & Date Collision Lock (Double-dipping prevention)
        Map<String, Object> collidingSubmission = Map.of(
            "clubId", acm.id,
            "title", "Duplicate Venue Booking",
            "description", "Should collide",
            "venue", "Auditorium Hall B", // Same venue
            "eventDate", LocalDate.now().plusDays(25).toString(), // Same date
            "items", List.of(Map.of("category", "REFRESHMENTS", "description", "Tea", "amount", 2000))
        );
        mvc.perform(post("/api/proposals").with(user(aareen.username)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(collidingSubmission)))
            .andExpect(status().isConflict());

        // 4. Dean approves proposal -> Atomic escrow committed and 6-digit Handover OTP generated
        var approvePayload = Map.of("approvedAmount", 25000, "priority", "HIGH");
        var approveResult = mvc.perform(post("/api/dean/proposals/" + proposalId + "/approve")
            .with(user("dean").roles("DEAN", "ADMIN")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(approvePayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.approvedAmount").value(25000))
            .andExpect(jsonPath("$.handoverOtp").isNotEmpty())
            .andReturn();

        String otp = json.readTree(approveResult.getResponse().getContentAsString()).get("handoverOtp").asText();
        assertEquals(6, otp.length());

        // 5. ANTI-EXPLOIT GUARD: Finance disbursement requires valid OTP
        var badOtpPayload = Map.of("handoverOtp", "000000", "verifiedRoll", aareen.rollNumber);
        mvc.perform(post("/api/finance/proposals/" + proposalId + "/disburse")
            .with(user("finance").roles("FINANCE")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(badOtpPayload)))
            .andExpect(status().isUnauthorized());

        // Valid OTP -> Disbursed
        var goodOtpPayload = Map.of("handoverOtp", otp, "verifiedRoll", aareen.rollNumber);
        mvc.perform(post("/api/finance/proposals/" + proposalId + "/disburse")
            .with(user("finance").roles("FINANCE")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(goodOtpPayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DISBURSED"))
            .andExpect(jsonPath("$.disbursedAmount").value(25000));

        // 6. Post-Event Bill Reconciliation by Club Officer
        var recPayload = Map.of("actualAttendees", 185, "invoiceSummary", "Catering bill #882, Keynote receipt #14");
        mvc.perform(post("/api/proposals/" + proposalId + "/reconcile")
            .with(user(aareen.username)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(recPayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECONCILED"));
    }

    @Test
    void treasuryOverdrawPrevention() throws Exception {
        Club acm = clubs.findByCode("ACM").orElseThrow();
        Student aareen = students.findByUsername("aareen").orElseThrow();

        // Submit proposal requesting huge amount
        Map<String, Object> bigSubmission = Map.of(
            "clubId", acm.id,
            "title", "Over-budget Mega Fest",
            "description", "Exceeds total pool",
            "venue", "Mega Stadium",
            "eventDate", LocalDate.now().plusDays(40).toString(),
            "expectedAttendees", 1000,
            "items", List.of(Map.of("category", "VENUE_LOGISTICS", "description", "Stage", "amount", 5000000))
        );

        var res = mvc.perform(post("/api/proposals").with(user(aareen.username)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(bigSubmission)))
            .andExpect(status().isCreated())
            .andReturn();

        Long id = json.readTree(res.getResponse().getContentAsString()).get("id").asLong();

        // Dean attempts to approve ₹50,00,000 (pool is only ₹10,00,000)
        var approvePayload = Map.of("approvedAmount", 5000000, "priority", "HIGH");
        mvc.perform(post("/api/dean/proposals/" + id + "/approve")
            .with(user("dean").roles("DEAN")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(approvePayload)))
            .andExpect(status().isConflict()); // Rejected with 409 CONFLICT: Treasury Cap Exceeded
    }

    @Test
    void deanRejectionFlow() throws Exception {
        Club acm = clubs.findByCode("ACM").orElseThrow();
        Student aareen = students.findByUsername("aareen").orElseThrow();

        Map<String, Object> sub = Map.of(
            "clubId", acm.id,
            "title", "Informal Gaming Night",
            "description", "Late night gaming party",
            "venue", "Room 404",
            "eventDate", LocalDate.now().plusDays(10).toString(),
            "expectedAttendees", 30,
            "items", List.of(Map.of("category", "REFRESHMENTS", "description", "Snacks", "amount", 6000))
        );

        var res = mvc.perform(post("/api/proposals").with(user(aareen.username)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(sub)))
            .andExpect(status().isCreated())
            .andReturn();

        Long id = json.readTree(res.getResponse().getContentAsString()).get("id").asLong();

        // Dean rejects with reason
        var rej = Map.of("reason", "Informal recreational parties are ineligible for university academic grants.");
        mvc.perform(post("/api/dean/proposals/" + id + "/reject")
            .with(user("dean").roles("DEAN")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(rej)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Informal recreational parties are ineligible for university academic grants."));
    }

    @Test
    void comprehensiveSevenSectionDocumentationValidation() throws Exception {
        Club acm = clubs.findByCode("ACM").orElseThrow();
        Student aareen = students.findByUsername("aareen").orElseThrow();

        Map<String, Object> fullDocPayload = Map.ofEntries(
            Map.entry("clubId", acm.id),
            // 1. Header & Approval Ask
            Map.entry("title", "AI Systems & Scalability Symposium 2025"),
            Map.entry("decisionRequested", "Full Budget Grant of ₹35,000 & Main Auditorium Authorization"),
            Map.entry("approvalDeadline", LocalDate.now().plusDays(5).toString()),

            // 2. Purpose & Objectives
            Map.entry("purpose", "Introduce students to distributed inference pipelines and LLM serving infrastructure."),
            Map.entry("targetAudience", "Undergraduates & Graduate Systems Researchers"),
            Map.entry("expectedAttendees", 180),
            Map.entry("successGoals", "180 verified attendees, 3 open-source demos, 90% positive survey"),

            // 3. Concept, Date & Venue
            Map.entry("eventFormat", "HYBRID"),
            Map.entry("eventTheme", "High-Throughput Deep Learning Systems"),
            Map.entry("venue", "Auditorium Hall C"),
            Map.entry("eventDate", LocalDate.now().plusDays(30).toString()),
            Map.entry("eventTime", "10:00 AM - 04:30 PM"),
            Map.entry("highLevelSchedule", "10:00 Keynote | 11:30 Distributed Lab | 13:30 Lunch | 14:30 Lightning Talks | 16:00 Q&A"),

            // 4. Scope, Owners & Timeline
            Map.entry("keyDeliverables", "Cloud sandbox access, speaker mementos, participant digital credentials"),
            Map.entry("teamResponsibilities", "Logistics: Aareen; Speaker Escort: Rohan; AV & Hybrid Stream: Tech Committee"),
            Map.entry("planningMilestones", "T-15: Cloud credits secured; T-7: Speaker travel finalized; T-1: Rehearsal"),

            // 5. Budget & Funding
            Map.entry("contingencyBuffer", 3000),
            Map.entry("expectedSponsorship", 5000),
            Map.entry("items", List.of(
                Map.of("category", "SPEAKER_HONORARIUM", "description", "Visiting Scientist Honorarium", "amount", 20000),
                Map.of("category", "REFRESHMENTS", "description", "Networking Lunch and Coffee", "amount", 15000)
            )),

            // 6. Risks & Mitigation
            Map.entry("risksAndMitigation", "Risk: Cloud GPU quota limits -> Mitigation: Pre-warmed local nodes on fallback cluster.")
        );

        var createRes = mvc.perform(post("/api/proposals").with(user(aareen.username)).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(fullDocPayload)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("AI Systems & Scalability Symposium 2025"))
            .andExpect(jsonPath("$.decisionRequested").value("Full Budget Grant of ₹35,000 & Main Auditorium Authorization"))
            .andExpect(jsonPath("$.purpose").value("Introduce students to distributed inference pipelines and LLM serving infrastructure."))
            .andExpect(jsonPath("$.targetAudience").value("Undergraduates & Graduate Systems Researchers"))
            .andExpect(jsonPath("$.expectedAttendees").value(180))
            .andExpect(jsonPath("$.eventFormat").value("HYBRID"))
            .andExpect(jsonPath("$.highLevelSchedule").isNotEmpty())
            .andExpect(jsonPath("$.keyDeliverables").isNotEmpty())
            .andExpect(jsonPath("$.contingencyBuffer").value(3000))
            .andExpect(jsonPath("$.expectedSponsorship").value(5000))
            .andExpect(jsonPath("$.risksAndMitigation").isNotEmpty())
            .andExpect(jsonPath("$.facultyMentorSignOff").isNotEmpty())
            .andReturn();

        Long proposalId = json.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Dean Approves -> Verify Section 7 Dean Sign-Off
        var approvePayload = Map.of("approvedAmount", 35000, "priority", "HIGH");
        var approveRes = mvc.perform(post("/api/dean/proposals/" + proposalId + "/approve")
            .with(user("dean").roles("DEAN", "ADMIN")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(approvePayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deanSignOff").isNotEmpty())
            .andExpect(jsonPath("$.handoverOtp").isNotEmpty())
            .andReturn();

        String otp = json.readTree(approveRes.getResponse().getContentAsString()).get("handoverOtp").asText();

        // Finance Disburses -> Verify Section 7 Finance Sign-Off
        var disbursePayload = Map.of("handoverOtp", otp, "verifiedRoll", aareen.rollNumber);
        mvc.perform(post("/api/finance/proposals/" + proposalId + "/disburse")
            .with(user("finance").roles("FINANCE")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(disbursePayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DISBURSED"))
            .andExpect(jsonPath("$.financeSignOff").isNotEmpty())
            .andExpect(jsonPath("$.disbursedAt").isNotEmpty());
    }

    @Test
    void healthEndpointAndRateLimiting() throws Exception {
        // 1. Actuator health endpoint is publicly accessible
        mvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));

        // 2. Rate limiting blocks excessive attempts (>10 per minute per IP+endpoint)
        String testIp = "10.99.99.99";
        String badPayload = json.writeValueAsString(Map.of("staffId", "dean", "passcode", "wrongpass", "role", "DEAN"));
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/staff-login").with(csrf())
                .header("X-Forwarded-For", testIp)
                .contentType("application/json").content(badPayload))
                .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/staff-login").with(csrf())
            .header("X-Forwarded-For", testIp)
            .contentType("application/json").content(badPayload))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"));
    }
}
