const byId = id => document.getElementById(id);
let session;
let allProposals = [];
let allDeanProposals = [];
let allFinanceQueue = [];
let allClubs = [];

async function api(path, method = "GET", body) {
  const headers = {};
  if (method !== "GET") headers["X-CSRF-TOKEN"] = session.csrf;
  if (body && !(body instanceof URLSearchParams)) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(body);
  }
  const result = await fetch(path, {method, headers, body});
  if (!result.ok) {
    let msg = "";
    try {
      const errJson = await result.json();
      msg = errJson.message || "";
    } catch(e) {}

    const errorMap = {
      400: msg || "Please verify your input fields and itemized line items.",
      401: msg || "Invalid credentials or unauthorized Handover OTP.",
      403: msg || "Restricted access: Only authorized Club Presidents or Treasurers can perform this action.",
      404: "Requested proposal or club record was not found.",
      409: msg || "Conflict: Venue collision, treasury budget overdraw, or club delinquency lock."
    };
    throw Error(msg || errorMap[result.status] || "Request failed with error status " + result.status);
  }
  return result.headers.get("content-type")?.includes("application/json") ? result.json() : null;
}

function handle(fn) {
  return async event => {
    event?.preventDefault();
    const statusEl = byId("status");
    if (statusEl) statusEl.textContent = "";
    try {
      await fn(event);
    } catch(error) {
      if (statusEl) statusEl.textContent = error.message;
    }
  };
}

function element(tag, text, className) {
  const node = document.createElement(tag);
  if (text) node.textContent = text;
  if (className) node.className = className;
  return node;
}

// ==========================================
// AUTHENTICATION TAB CONTROLS & ROLE ROUTING
// ==========================================
function setupAuthTabs() {
  const tabs = [
    { btn: byId("tabStudent"), box: byId("studentAuthBox"), title: "Student Club Grants", sub: "Club executive grant application and event budget governance" },
    { btn: byId("tabDean"), box: byId("deanAuthBox"), title: "Dean of Student Affairs", sub: "University budget triage, atomic escrow commitments, and grant adjudication" },
    { btn: byId("tabFinance"), box: byId("financeAuthBox"), title: "University Finance Desk", sub: "Physical cash/cheque disbursement counter and OTP validation" }
  ];

  tabs.forEach(t => {
    if (!t.btn) return;
    t.btn.onclick = () => {
      tabs.forEach(other => {
        other.btn.classList.remove("active");
        if (other.box) other.box.style.display = "none";
      });
      t.btn.classList.add("active");
      if (t.box) t.box.style.display = "block";
      const titleEl = byId("authHeaderTitle");
      const subEl = byId("authHeaderSub");
      if (titleEl) titleEl.textContent = t.title;
      if (subEl) subEl.textContent = t.sub;
      const statusEl = byId("status");
      if (statusEl) statusEl.textContent = "";
    };
  });
}

window.selectAuthRole = function(role) {
  window.location.href = `/login.html?role=${encodeURIComponent(role)}`;
};

// ==========================================
// THEME MANAGEMENT (DARK / LIGHT MODE)
// ==========================================
function initTheme() {
  const savedTheme = localStorage.getItem("campus_portal_theme");
  const prefersDark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  const initialTheme = savedTheme || (prefersDark ? "dark" : "light");
  applyTheme(initialTheme);

  const toggleBtn = byId("themeToggleBtn");
  if (toggleBtn) {
    toggleBtn.onclick = () => {
      const current = document.documentElement.getAttribute("data-theme") || "light";
      const target = current === "dark" ? "light" : "dark";
      applyTheme(target);
      localStorage.setItem("campus_portal_theme", target);
    };
  }

  if (window.matchMedia) {
    window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", e => {
      if (!localStorage.getItem("campus_portal_theme")) {
        applyTheme(e.matches ? "dark" : "light");
      }
    });
  }
}

function applyTheme(theme) {
  document.documentElement.setAttribute("data-theme", theme);
  const toggleBtn = byId("themeToggleBtn");
  if (!toggleBtn) return;
  if (theme === "dark") {
    toggleBtn.innerHTML = '<i class="fa-solid fa-sun" style="color:#FBBF24;"></i> <span id="themeToggleText">Light</span>';
    toggleBtn.setAttribute("aria-label", "Switch to light theme");
  } else {
    toggleBtn.innerHTML = '<i class="fa-solid fa-moon"></i> <span id="themeToggleText">Dark</span>';
    toggleBtn.setAttribute("aria-label", "Switch to dark theme");
  }
}

// 1. Student / Club Officer Login & Register (if present on page)
if (byId("credentials")) {
  byId("credentials").onsubmit = handle(async event => {
    const form = event.target;
    const action = event.submitter?.value;
    const data = Object.fromEntries(new FormData(form));

    if (action === "register") {
      await api("/api/register", "POST", {
        username: data.username,
        password: data.password,
        rollNumber: data.rollNumber
      });
    }

    const body = new URLSearchParams();
    body.append("username", data.username);
    body.append("password", data.password);
    await api("/login", "POST", body);

    form.reset();
    await refresh();
  });
}

// 2. Dean Login (if present on page)
if (byId("deanForm")) {
  byId("deanForm").onsubmit = handle(async event => {
    const form = event.target;
    const data = Object.fromEntries(new FormData(form));
    await api("/api/staff-login", "POST", {
      staffId: data.staffId,
      passcode: data.passcode,
      role: "DEAN"
    });
    form.reset();
    await refresh();
  });
}

// 3. Finance Login (if present on page)
if (byId("financeForm")) {
  byId("financeForm").onsubmit = handle(async event => {
    const form = event.target;
    const data = Object.fromEntries(new FormData(form));
    await api("/api/staff-login", "POST", {
      staffId: data.staffId,
      passcode: data.passcode,
      role: "FINANCE"
    });
    form.reset();
    await refresh();
  });
}

// Sign Out
byId("logout").onclick = handle(async () => {
  await api("/logout", "POST");
  await refresh();
});

// ==========================================
// DYNAMIC BUDGET LINE ITEMS BUILDER
// ==========================================
function addBudgetLineItem(category = "VENUE_LOGISTICS", desc = "", amt = "") {
  const container = byId("budgetLineItemsContainer");
  if (!container) return;

  const row = element("div", "", "budget-line-row");
  row.style.display = "grid";
  row.style.gridTemplateColumns = "130px 1fr 90px 32px";
  row.style.gap = "8px";
  row.style.alignItems = "center";

  const catSelect = element("select", "");
  const cats = [
    { id: "VENUE_LOGISTICS", label: "Venue & AV" },
    { id: "SPEAKER_HONORARIUM", label: "Honorarium" },
    { id: "REFRESHMENTS", label: "Food / Drinks" },
    { id: "AWARDS_PRIZES", label: "Prizes / Cash" },
    { id: "MARKETING", label: "Banners / Kits" }
  ];
  cats.forEach(c => {
    const opt = element("option", c.label);
    opt.value = c.id;
    if (c.id === category) opt.selected = true;
    catSelect.append(opt);
  });

  const descInput = element("input", "");
  descInput.placeholder = "Item description...";
  descInput.value = desc;
  descInput.required = true;

  const amtInput = element("input", "");
  amtInput.type = "number";
  amtInput.min = "1";
  amtInput.placeholder = "₹ Amount";
  amtInput.value = amt;
  amtInput.required = true;
  amtInput.oninput = updateComputedTotal;

  const delBtn = element("button", "✕", "btn btn-outline");
  delBtn.type = "button";
  delBtn.style.padding = "4px 8px";
  delBtn.style.color = "#DC2626";
  delBtn.onclick = () => {
    row.remove();
    updateComputedTotal();
  };

  row.append(catSelect, descInput, amtInput, delBtn);
  container.append(row);
  updateComputedTotal();
}

function updateComputedTotal() {
  const container = byId("budgetLineItemsContainer");
  if (!container) return;
  const rows = container.querySelectorAll(".budget-line-row");
  let gross = 0;
  rows.forEach(r => {
    const amt = parseFloat(r.querySelectorAll("input")[1].value) || 0;
    gross += amt;
  });

  const buffer = parseFloat(byId("wizBuffer")?.value) || 0;
  const sponsor = parseFloat(byId("wizSponsorship")?.value) || 0;
  const net = Math.max(0, gross + buffer - sponsor);

  if (byId("summaryGrossDisplay")) byId("summaryGrossDisplay").textContent = "₹" + gross.toLocaleString("en-IN");
  if (byId("summaryBufferDisplay")) byId("summaryBufferDisplay").textContent = "+₹" + buffer.toLocaleString("en-IN");
  if (byId("summarySponsorDisplay")) byId("summarySponsorDisplay").textContent = "-₹" + sponsor.toLocaleString("en-IN");
  if (byId("computedTotalDisplay")) byId("computedTotalDisplay").textContent = "₹" + net.toLocaleString("en-IN");
}

if (byId("addBudgetRowBtn")) {
  byId("addBudgetRowBtn").onclick = () => addBudgetLineItem();
}

// ==========================================
// STUDENT WIZARD & VIEW CONTROLLER
// ==========================================
let currentWizardStep = 1;

function switchStudentView(view) {
  const proposalsView = byId("studentProposalsView");
  const wizardView = byId("studentWizardView");
  const tabProposals = byId("viewProposalsTabBtn");
  const tabWizard = byId("viewApplyWizardTabBtn");
  if (!proposalsView || !wizardView) return;

  if (view === "wizard") {
    proposalsView.style.display = "none";
    wizardView.style.display = "block";
    if (tabProposals) tabProposals.classList.remove("active");
    if (tabWizard) tabWizard.classList.add("active");
    goToWizardStep(1);
    refreshAllWordBadges();
    window.scrollTo({ top: 100, behavior: "smooth" });
  } else {
    proposalsView.style.display = "block";
    wizardView.style.display = "none";
    if (tabProposals) tabProposals.classList.add("active");
    if (tabWizard) tabWizard.classList.remove("active");
  }
}

function goToWizardStep(step) {
  if (step < 1 || step > 6) return;
  currentWizardStep = step;

  // Toggle step panes
  for (let i = 1; i <= 6; i++) {
    const pane = byId(`wizardStep${i}`);
    if (pane) pane.classList.toggle("active", i === step);
  }

  // Update stepper navigation
  const nodes = document.querySelectorAll("#wizardStepperNav .step-node");
  nodes.forEach(node => {
    const n = parseInt(node.getAttribute("data-step"));
    node.classList.toggle("active", n === step);
    node.classList.toggle("completed", n < step);
    const bubble = node.querySelector(".step-bubble");
    if (bubble) {
      bubble.innerHTML = n < step ? '<i class="fa-solid fa-check"></i>' : n;
    }
  });

  // Toggle buttons
  const prevBtn = byId("wizPrevBtn");
  const nextBtn = byId("wizNextBtn");
  const submitBtn = byId("wizSubmitBtn");
  const indicator = byId("wizStepIndicator");

  if (prevBtn) prevBtn.style.visibility = step === 1 ? "hidden" : "visible";
  if (nextBtn) nextBtn.style.display = step === 6 ? "none" : "inline-flex";
  if (submitBtn) submitBtn.style.display = step === 6 ? "inline-flex" : "none";
  if (indicator) indicator.textContent = `Step ${step} of 6`;

  // Live Dossier Preview generation for Step 6
  if (step === 6) renderWizardDossierPreview();

  window.scrollTo({ top: 120, behavior: "smooth" });
}

// ==========================================
// WORD COUNTER & NARRATIVE RESTRICTIONS
// ==========================================
function countWords(str) {
  if (!str) return 0;
  return str.trim().split(/\s+/).filter(w => w.length > 0).length;
}

function updateWordCountBadge(textareaId, badgeId, minWords = 50) {
  const el = byId(textareaId);
  const badge = byId(badgeId);
  if (!el || !badge) return 0;

  const words = countWords(el.value);
  if (words >= minWords) {
    badge.className = "word-count-badge valid";
    badge.innerHTML = `<i class="fa-solid fa-circle-check"></i> ${words} words (Requirement met)`;
    el.classList.remove("invalid-field");
  } else {
    badge.className = "word-count-badge";
    badge.innerHTML = `<i class="fa-solid fa-pen-nib"></i> ${words} / ${minWords} words required`;
  }
  return words;
}

function refreshAllWordBadges() {
  updateWordCountBadge("wizPurpose", "wizPurposeWordBadge", 50);
  updateWordCountBadge("wizSchedule", "wizScheduleWordBadge", 50);
  updateWordCountBadge("wizMilestones", "wizMilestonesWordBadge", 50);
  updateWordCountBadge("wizRisks", "wizRisksWordBadge", 50);
}

["wizPurpose", "wizSchedule", "wizMilestones", "wizRisks"].forEach(id => {
  const el = byId(id);
  if (el) {
    el.addEventListener("input", refreshAllWordBadges);
  }
});

function validateStep(step) {
  const pane = byId(`wizardStep${step}`);
  if (!pane) return true;
  const requiredInputs = pane.querySelectorAll("[required]");
  for (const input of requiredInputs) {
    if (!input.value || !input.value.trim()) {
      input.focus();
      const labelText = input.closest(".input-field")?.querySelector("label")?.textContent?.replace("*", "").trim() || "required field";
      alert(`Please fill in "${labelText}" before proceeding.`);
      return false;
    }
  }

  // 50-Word Restrictions on narrative text areas
  if (step === 2) {
    const words = countWords(byId("wizPurpose")?.value);
    if (words < 50) {
      const el = byId("wizPurpose");
      if (el) {
        el.classList.add("invalid-field");
        el.focus();
      }
      alert(`Core Purpose & Rationale must contain at least 50 words.\n\nCurrent word count: ${words} words.\n\nPlease provide detailed pedagogical context, student benefits, and target learning outcomes.`);
      return false;
    }
  }

  if (step === 3) {
    const words = countWords(byId("wizSchedule")?.value);
    if (words < 50) {
      const el = byId("wizSchedule");
      if (el) {
        el.classList.add("invalid-field");
        el.focus();
      }
      alert(`High-Level Schedule / Agenda Outline must contain at least 50 words.\n\nCurrent word count: ${words} words.\n\nPlease detail the chronological sequence from registration, morning keynotes, lab sessions, through valedictory.`);
      return false;
    }
  }

  if (step === 4) {
    const words = countWords(byId("wizMilestones")?.value);
    if (words < 50) {
      const el = byId("wizMilestones");
      if (el) {
        el.classList.add("invalid-field");
        el.focus();
      }
      alert(`Planning Milestones must contain at least 50 words.\n\nCurrent word count: ${words} words.\n\nPlease detail key preparatory checkpoints leading up to event day (e.g. T-14 venue lock, T-7 quotes, T-2 dry run, T-0 execution).`);
      return false;
    }
  }

  if (step === 5) {
    const container = byId("budgetLineItemsContainer");
    const rows = container?.querySelectorAll(".budget-line-row") || [];
    if (!rows.length) {
      alert("Please add at least one itemized budget line item.");
      return false;
    }
  }

  if (step === 6) {
    const words = countWords(byId("wizRisks")?.value);
    if (words < 50) {
      const el = byId("wizRisks");
      if (el) {
        el.classList.add("invalid-field");
        el.focus();
      }
      alert(`Operational Risks & Mitigation must contain at least 50 words.\n\nCurrent word count: ${words} words.\n\nPlease detail operational hazards (power, Wi-Fi, attendance, safety) and your concrete backup mitigations.`);
      return false;
    }
  }

  return true;
}

function renderWizardDossierPreview() {
  const previewEl = byId("wizardDossierPreview");
  if (!previewEl) return;

  const title = byId("wizTitle")?.value || "Untitled Event";
  const clubText = byId("proposalClubSelect")?.selectedOptions[0]?.text || "Hosting Club";
  const decision = byId("wizDecisionRequested")?.value || "Full Budget Grant";
  const date = byId("wizEventDate")?.value || "Date Pending";
  const time = byId("wizEventTime")?.value || "09:00 AM - 05:00 PM";
  const venue = byId("wizVenue")?.value || "Venue Pending";
  const attendees = byId("wizExpectedAttendees")?.value || "50";
  const purpose = byId("wizPurpose")?.value || "Event purpose description pending.";
  const netGrant = byId("computedTotalDisplay")?.textContent || "₹0";

  previewEl.innerHTML = `
    <div style="display:grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap:12px; margin-bottom:14px; background:#FFFFFF; padding:12px; border-radius:8px; border:1px solid #EAEFE7;">
      <div><span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">EVENT TITLE</span><strong>${title}</strong></div>
      <div><span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">HOSTING CLUB</span><strong>${clubText}</strong></div>
      <div><span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">VENUE & DATE</span><strong>${venue} · ${date} (${time})</strong></div>
      <div><span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">EXPECTED FOOTFALL</span><strong>~${attendees} attendees</strong></div>
      <div><span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">DECISION REQUESTED</span><strong style="color:var(--brand-forest-green);">${decision}</strong></div>
      <div><span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">NET GRANT REQUEST</span><strong style="color:var(--brand-forest-green); font-size:1.15rem;">${netGrant}</strong></div>
    </div>
    <div style="background:#FFFFFF; padding:12px; border-radius:8px; border:1px solid #EAEFE7;">
      <span style="font-size:0.74rem; color:var(--text-muted); display:block; font-weight:700;">PEDAGOGICAL PURPOSE</span>
      <p style="margin:4px 0 0; font-size:0.88rem; color:var(--text-primary); line-height:1.45;">${purpose}</p>
    </div>
  `;
}

// Preset Quick-Fill Templates (All narrative text boxes contain >= 50 words)
const PRESET_TEMPLATES = {
  hackathon: {
    title: "National 36-Hour Hackathon 2025",
    decisionRequested: "Full Budget Grant of ₹50,000 & Main Auditorium Authorization",
    purpose: "Foster technical software innovation across AI/ML, Cloud systems, and Open Source engineering with live mentor evaluations and hands-on project problem statements. This flagship inter-college competition equips student developers with industry-standard development workflows, git collaboration, architecture design, and competitive coding best practices, fostering interdisciplinary team problem-solving and institutional prestige across regional colleges.",
    targetAudience: "Undergraduate & Graduate Computer Science / Engineering Students",
    expectedAttendees: 300,
    successGoals: "Build 50+ open-source prototypes; 3 industry sponsor mentors; 85%+ satisfaction rating.",
    eventFormat: "IN_PERSON",
    eventTheme: "Scalable Distributed Systems for Social Good",
    eventTime: "Continuous 36 Hours (Day 1 09:00 AM to Day 2 09:00 PM)",
    venue: "Campus Main Auditorium & Computer Lab Complex",
    schedule: "Day 1 09:00 Participant registration, team badge distribution, and security access checks | Day 1 10:30 Opening keynote and track challenge statement unveiling | Day 1 11:30 Round-the-clock hacking begins across lab terminals | Day 1 20:00 Architectural mentor review and checkpoint 1 | Day 2 08:30 Morning breakfast and progress evaluation | Day 2 15:00 Final git submission freeze | Day 2 16:30 Top 10 team pitch presentations before jury | Day 2 19:30 Valedictory award ceremony and cash prize distribution.",
    deliverables: "Git repositories, live deployment links, winner prize kits, participant certificates",
    responsibilities: "Tech Infrastructure: Lead Officer; Hospitality & Food: Logistics Team; PR & Banners: Media Lead",
    milestones: "T-14: Auditorium and high-bandwidth computer lab access reserved with facilities director | T-10: Problem statements and jury evaluation rubric finalized with academic mentors | T-7: Sponsor kits, participant lanyard badges, and marketing banners ordered | T-4: Local vendor catering agreement confirmed for continuous meals | T-2: Core technical operations stress test on internal campus network VLAN | T-0: Event kickoff and 36-hour live operations.",
    buffer: 5000,
    sponsorship: 15000,
    items: [
      { category: "AWARDS_PRIZES", desc: "1st & 2nd Place Track Prize Pool", amt: 25000 },
      { category: "REFRESHMENTS", desc: "Midnight Pizza, Coffee & Breakfast for Hackers", amt: 20000 },
      { category: "MARKETING", desc: "Registration ID Badges & Vinyl Banners", amt: 5000 }
    ],
    risks: "Risk: Campus-wide Wi-Fi congestion during peak prototype deployment -> Mitigation: 4 Dedicated wired Gigabit switches deployed across lab rows with static IP allocations. Risk: Sudden municipal power outage -> Mitigation: Standby 40kVA generator on automatic switchover with campus electrical team present. Risk: Late arrival of industry judges -> Mitigation: Backup remote Zoom evaluation panel pre-briefed."
  },
  workshop: {
    title: "Autonomous Rover & ROS2 Sensor Fusion Workshop",
    decisionRequested: "Hardware Component Subsidy & Robotics Bay Access",
    purpose: "Bridge the critical curriculum gap between theoretical robotics kinematics and hands-on autonomous robot assembly using Robot Operating System (ROS2) and LIDAR navigation sensors. Participating engineering students gain applied experience in embedded Linux firmware configuration, micro-controller wiring, motor driver integration, sensor fusion algorithms, and closed-loop obstacle avoidance navigation, fostering technical competence for national robotics competitions and industry hardware engineering careers.",
    targetAudience: "Robotics, Mechatronics & Mechanical Students",
    expectedAttendees: 100,
    successGoals: "Assemble 20 obstacle-avoiding rovers; 100% code deployment on ROS2 nodes.",
    eventFormat: "IN_PERSON",
    eventTheme: "Autonomous Navigation & Embedded SLAM",
    eventTime: "Saturday 09:30 AM - 05:30 PM",
    venue: "Mechanical Seminar Hall & Robotics Bay",
    schedule: "09:30 Welcome address and introductory lecture on modern ROS2 computational graphs and node communication | 11:00 Chassis assembly, dual-bridge motor driver wiring, and battery safety checks | 13:00 Catered participant lunch break | 14:00 LIDAR integration and real-time Simultaneous Localization and Mapping (SLAM) lab | 16:00 Live obstacle course demonstration trials across seminar arena | 17:15 Concluding remarks, certificate distribution, and hardware kit sign-off.",
    deliverables: "20 Rover hardware kits, bootable Ubuntu USBs, test obstacle track",
    responsibilities: "Hardware Kit Procurement: Lead; Lab Demonstrators: Senior Robotics Members",
    milestones: "T-15: Sensor procurement orders and micro-controller shipments verified with suppliers | T-10: Laboratory workstation Linux images and ROS2 toolchains installed and tested | T-7: Chassis hardware kits pre-packaged with labeled jumper wires and fuses | T-3: Seminar hall audiovisual equipment and stage demo track constructed | T-1: Final safety walk-through and volunteer dry run conducted | T-0: Hands-on workshop execution.",
    buffer: 2000,
    sponsorship: 5000,
    items: [
      { category: "SPEAKER_HONORARIUM", desc: "Visiting Industry Robotics Lead Honorarium", amt: 10000 },
      { category: "VENUE_LOGISTICS", desc: "Breadboards, Jumpers, Motor Drivers & Test Arena", amt: 12000 },
      { category: "REFRESHMENTS", desc: "Workshop Lunch Catering", amt: 5000 }
    ],
    risks: "Risk: Unforeseen hardware component or sensor defects during live assembly -> Mitigation: 5 Complete backup rover hardware kits kept on standby. Risk: Inadvertent reverse polarity or short-circuits -> Mitigation: Inline fuse protection and voltage buck converters pre-soldered on all student power rails. Risk: Software package installation failures -> Mitigation: Fully pre-configured bootable USB drives distributed to every team."
  },
  keynote: {
    title: "Distinguished Lecture: Future of Distributed Cloud Systems",
    decisionRequested: "Distinguished Speaker Honorarium & Airfare Clearance",
    purpose: "Expose student software researchers and university faculty to real-world architectural challenges encountered in hyperscale distributed cloud systems and high-throughput microservices. By engaging directly with distinguished industry technology leaders, students learn architectural resilience, zero-downtime database migrations, consensus algorithms, and fault-tolerant cloud design principles, expanding academic horizons and encouraging cutting-edge undergraduate research initiatives in systems engineering.",
    targetAudience: "All Engineering Branches & Faculty Researchers",
    expectedAttendees: 200,
    successGoals: "200 attendees, interactive 45-min Q&A, recorded lecture archive for library",
    eventFormat: "HYBRID",
    eventTheme: "Cloud Computing & Planetary Scale Infrastructure",
    eventTime: "Friday 02:00 PM - 05:00 PM",
    venue: "Auditorium Hall B & YouTube Live Stream",
    schedule: "14:00 Opening address by Club President and faculty introduction of distinguished speaker | 14:20 Keynote presentation on distributed consensus protocols and cloud reliability engineering | 15:30 Moderated interactive student question-and-answer session with floor microphones | 16:15 Formal presentation of university memento, plaque, and vote of thanks | 16:30 High tea and professional networking session in the auditorium lounge for attendees.",
    deliverables: "Slide deck distribution, high-definition lecture recording, speaker plaque",
    responsibilities: "Speaker Escort: President; AV & Hybrid Streaming: Media Lead",
    milestones: "T-14: Formal university invitation accepted and guest travel logistics confirmed with Dean | T-10: Auditorium Hall B reserved with campus facilities and live-stream bandwidth allocated | T-7: Event promotional posters and digital banners distributed across campus notice boards | T-3: Audio microphone levels, projector display resolution, and slide clickers tested | T-1: Final briefing with student volunteer protocol escorts | T-0: Distinguished lecture execution.",
    buffer: 1500,
    sponsorship: 0,
    items: [
      { category: "SPEAKER_HONORARIUM", desc: "Guest Speaker Travel & Honorarium", amt: 15000 },
      { category: "REFRESHMENTS", desc: "High Tea & Snacks for Attendees", amt: 6000 },
      { category: "MARKETING", desc: "Campus Poster Boards & Event Programs", amt: 2000 }
    ],
    risks: "Risk: Flight delay or travel disruption affecting visiting guest speaker -> Mitigation: Hybrid high-definition Zoom conference link pre-configured on main auditorium projector with direct telephone hotline to speaker. Risk: Auditorium capacity overflow beyond seating capacity -> Mitigation: Overflow live stream broadcast arranged in adjacent seminar room with standby seating."
  },
  cultural: {
    title: "Annual Campus Acoustic Night & Open Mic",
    decisionRequested: "Acoustic Equipment Rental & Amphitheatre Authorization",
    purpose: "Provide a vibrant creative platform for student acoustic musicians, lyricists, vocalists, and performing artists to showcase original artistic compositions before the campus community. This cultural enrichment evening fosters campus artistic expression, inter-departmental collaboration, stage confidence, and student wellness, strengthening institutional cultural heritage and offering a professionally managed sound stage for rising musical and literary talents.",
    targetAudience: "Entire University Campus & Faculty",
    expectedAttendees: 400,
    successGoals: "25 student performances, zero sound delays, full campus participation",
    eventFormat: "IN_PERSON",
    eventTheme: "Acoustic Harmony & Student Expression",
    eventTime: "Saturday 06:00 PM - 10:00 PM",
    venue: "Campus Open Air Amphitheatre",
    schedule: "18:00 Welcome remarks and opening acoustic guitar duet performances | 18:45 Original poetry and spoken-word literature recitals by campus writers | 19:30 Inter-hostel instrumental ensemble and fusion band musical showcase | 20:30 Headlining student acoustic performance and collaborative jam session | 21:30 Audience choice voting, faculty appreciation address, award memento distribution, and concluding vote of thanks.",
    deliverables: "Stage lighting setup, PA speakers, sound engineer console, participant mementos",
    responsibilities: "Stage Manager: Cultural Sec; Sound Console: Audio Club; Security: Volunteers",
    milestones: "T-14: Campus Open Air Amphitheatre reserved with administrative estate clearance | T-10: Student acoustic audition screenings conducted and final performance schedule curated | T-7: Professional sound mixer, condenser microphones, and stage floodlights contracted | T-3: Rehearsal sound checks and electrical distribution boxes inspected | T-1: Stage safety and perimeter volunteer cordons established | T-0: Live acoustic evening performance.",
    buffer: 3000,
    sponsorship: 8000,
    items: [
      { category: "VENUE_LOGISTICS", desc: "Professional Sound Equipment & Stage Lights Rental", amt: 18000 },
      { category: "REFRESHMENTS", desc: "Hot Chocolate & Snacks for Performers and Crew", amt: 5000 },
      { category: "AWARDS_PRIZES", desc: "Best Performance Trophies & Certificates", amt: 4000 }
    ],
    risks: "Risk: Sudden adverse weather conditions or evening rainfall -> Mitigation: Covered Auditorium Hall A reserved on standby with immediate 15-minute equipment relocation protocol. Risk: Audio feedback or microphone technical failure during live set -> Mitigation: Professional external sound engineer present on-site with duplicate wired microphones and redundant acoustic amplifier channels."
  }
};

function applyTemplate(key) {
  const t = PRESET_TEMPLATES[key];
  if (!t) return;

  if (byId("wizTitle")) byId("wizTitle").value = t.title;
  if (byId("wizDecisionRequested")) byId("wizDecisionRequested").value = t.decisionRequested;
  if (byId("wizPurpose")) byId("wizPurpose").value = t.purpose;
  if (byId("wizTargetAudience")) byId("wizTargetAudience").value = t.targetAudience;
  if (byId("wizExpectedAttendees")) byId("wizExpectedAttendees").value = t.expectedAttendees;
  if (byId("wizSuccessGoals")) byId("wizSuccessGoals").value = t.successGoals;
  if (byId("wizEventFormat")) byId("wizEventFormat").value = t.eventFormat;
  if (byId("wizEventTheme")) byId("wizEventTheme").value = t.eventTheme;
  if (byId("wizEventTime")) byId("wizEventTime").value = t.eventTime;
  if (byId("wizVenue")) byId("wizVenue").value = t.venue;
  if (byId("wizSchedule")) byId("wizSchedule").value = t.schedule;
  if (byId("wizDeliverables")) byId("wizDeliverables").value = t.deliverables;
  if (byId("wizResponsibilities")) byId("wizResponsibilities").value = t.responsibilities;
  if (byId("wizMilestones")) byId("wizMilestones").value = t.milestones;
  if (byId("wizBuffer")) byId("wizBuffer").value = t.buffer;
  if (byId("wizSponsorship")) byId("wizSponsorship").value = t.sponsorship;
  if (byId("wizRisks")) byId("wizRisks").value = t.risks;

  // Set default dates if empty
  const today = new Date();
  const eventDate = new Date(today.getTime() + 20 * 24 * 60 * 60 * 1000);
  const deadlineDate = new Date(today.getTime() + 7 * 24 * 60 * 60 * 1000);
  if (byId("wizEventDate") && !byId("wizEventDate").value) {
    byId("wizEventDate").value = eventDate.toISOString().split("T")[0];
  }
  if (byId("wizApprovalDeadline") && !byId("wizApprovalDeadline").value) {
    byId("wizApprovalDeadline").value = deadlineDate.toISOString().split("T")[0];
  }

  // Populate line items
  const container = byId("budgetLineItemsContainer");
  if (container) {
    container.replaceChildren();
    t.items.forEach(i => addBudgetLineItem(i.category, i.desc, i.amt));
  }

  updateComputedTotal();
  refreshAllWordBadges();
  const statusEl = byId("status");
  if (statusEl) statusEl.textContent = `Applied "${t.title}" preset template across all 6 steps.`;
}

// Wire wizard events
document.querySelectorAll(".template-chip").forEach(btn => {
  btn.onclick = () => applyTemplate(btn.getAttribute("data-template"));
});

document.querySelectorAll("#wizardStepperNav .step-node").forEach(node => {
  node.onclick = () => {
    const targetStep = parseInt(node.getAttribute("data-step"));
    if (targetStep < currentWizardStep || validateStep(currentWizardStep)) {
      goToWizardStep(targetStep);
    }
  };
});

if (byId("wizNextBtn")) {
  byId("wizNextBtn").onclick = () => {
    if (validateStep(currentWizardStep)) {
      goToWizardStep(currentWizardStep + 1);
    }
  };
}

if (byId("wizPrevBtn")) {
  byId("wizPrevBtn").onclick = () => {
    goToWizardStep(currentWizardStep - 1);
  };
}

if (byId("viewProposalsTabBtn")) byId("viewProposalsTabBtn").onclick = () => switchStudentView("proposals");
if (byId("viewApplyWizardTabBtn")) byId("viewApplyWizardTabBtn").onclick = () => switchStudentView("wizard");
if (byId("btnLaunchWizardFromAside")) byId("btnLaunchWizardFromAside").onclick = () => switchStudentView("wizard");
if (byId("btnApplyHeaderShortcut")) byId("btnApplyHeaderShortcut").onclick = () => switchStudentView("wizard");
if (byId("btnExitWizard")) byId("btnExitWizard").onclick = () => switchStudentView("proposals");

// Submit Proposal Form
byId("proposalForm").onsubmit = handle(async event => {
  const form = event.target;
  const formData = new FormData(form);

  const container = byId("budgetLineItemsContainer");
  const rows = container.querySelectorAll(".budget-line-row");
  const items = [];
  rows.forEach(r => {
    const cat = r.querySelector("select").value;
    const desc = r.querySelectorAll("input")[0].value;
    const amt = parseFloat(r.querySelectorAll("input")[1].value);
    if (desc && amt > 0) items.push({ category: cat, description: desc, amount: amt });
  });

  if (!items.length) {
    throw Error("Please add at least one itemized expense breakdown item.");
  }

  const payload = {
    clubId: parseInt(formData.get("clubId")),
    // 1. Header & Approval Ask
    title: formData.get("title"),
    decisionRequested: formData.get("decisionRequested") || "Full Budget Grant & Venue Authorization",
    approvalDeadline: formData.get("approvalDeadline") || null,

    // 2. Purpose & Objectives
    purpose: formData.get("purpose") || formData.get("description"),
    description: formData.get("description") || formData.get("purpose"),
    targetAudience: formData.get("targetAudience") || "Campus Community",
    expectedAttendees: parseInt(formData.get("expectedAttendees")) || 50,
    successGoals: formData.get("successGoals") || "Full participant engagement and target milestone completion.",

    // 3. Concept, Date & Venue
    eventFormat: formData.get("eventFormat") || "IN_PERSON",
    eventTheme: formData.get("eventTheme") || formData.get("title"),
    venue: formData.get("venue"),
    eventDate: formData.get("eventDate"),
    eventTime: formData.get("eventTime") || "09:00 AM - 05:00 PM",
    highLevelSchedule: formData.get("highLevelSchedule") || "Schedule to be confirmed with guest speakers.",

    // 4. Scope, Owners & Timeline
    keyDeliverables: formData.get("keyDeliverables") || "Event execution, student certificates, and final report.",
    teamResponsibilities: formData.get("teamResponsibilities") || "Executive team assigned to tech, logistics, and hospitality.",
    planningMilestones: formData.get("planningMilestones") || "Planning -> Vendor confirmation -> Event day -> Reconciliation.",

    // 5. Budget & Funding
    contingencyBuffer: parseFloat(formData.get("contingencyBuffer")) || 0,
    expectedSponsorship: parseFloat(formData.get("expectedSponsorship")) || 0,
    items: items,

    // 6. Risks & Mitigation
    risksAndMitigation: formData.get("risksAndMitigation") || "Standard campus event safety protocols and equipment backup."
  };

  await api("/api/proposals", "POST", payload);
  form.reset();
  container.replaceChildren();
  addBudgetLineItem("AWARDS_PRIZES", "1st & 2nd Place Prizes", "20000");
  addBudgetLineItem("REFRESHMENTS", "Food & Snacks", "15000");
  switchStudentView("proposals");
  await refresh();
  byId("status").textContent = "Event proposal dossier submitted successfully for Dean review.";
});

// ==========================================
// STUDENT VIEW: PROPOSALS FEED
// ==========================================
function renderProposals(filterQuery = "") {
  const query = (filterQuery || "").trim().toLowerCase();
  const countEl = byId("userProposalsCount");
  if (countEl) countEl.textContent = allProposals.length;

  const filtered = allProposals.filter(p => {
    if (!query) return true;
    return (p.title || "").toLowerCase().includes(query) ||
           (p.clubName || "").toLowerCase().includes(query) ||
           (p.venue || "").toLowerCase().includes(query);
  });

  const stats = byId("proposalStats");
  if (stats) {
    stats.innerHTML = query 
      ? `<i class="fa-solid fa-filter"></i> Found <strong>${filtered.length}</strong> matching "<em>${filterQuery}</em>"` 
      : `<i class="fa-solid fa-list-check"></i> Displaying all ${allProposals.length} active campus grant proposal(s)`;
  }

  const feed = byId("proposalsFeed");
  feed.replaceChildren();

  if (!filtered.length) {
    const empty = element("div", "", "card");
    empty.style.textAlign = "center";
    empty.style.padding = "36px";
    empty.style.color = "var(--text-muted)";
    empty.innerHTML = `<i class="fa-solid fa-folder-open" style="font-size:32px; display:block; margin-bottom:10px;"></i> No event proposals found matching your filter.`;
    feed.append(empty);
    return;
  }

  for (const prop of filtered) {
    const card = element("article", "", "proposal-card");

    // Header: Title & Status Badge
    const header = element("div", "", "proposal-header");
    const title = element("h3", prop.title, "proposal-title");

    const statusBadge = element("span", "", `badge badge-${prop.status.toLowerCase()}`);
    statusBadge.innerHTML = getStatusIcon(prop.status) + " " + formatStatus(prop.status);
    header.append(title, statusBadge);

    // Meta Row
    const meta = element("div", "", "proposal-meta");
    meta.innerHTML = `
      <span><i class="fa-solid fa-users-viewfinder" style="color:var(--brand-forest-green);"></i> <strong>${prop.clubName}</strong></span>
      <span><i class="fa-solid fa-location-dot" style="color:var(--brand-forest-green);"></i> ${prop.venue}</span>
      <span><i class="fa-solid fa-calendar-day" style="color:var(--brand-forest-green);"></i> ${prop.eventDate}</span>
      <span><i class="fa-solid fa-user-group" style="color:var(--brand-forest-green);"></i> ~${prop.expectedAttendees} Attendees</span>
    `;

    // Description
    const desc = element("p", prop.description);
    desc.style.fontSize = "0.92rem";
    desc.style.color = "var(--text-secondary)";
    desc.style.marginBottom = "12px";

    // Itemized Budget Breakdown Table
    const table = element("table", "", "line-items-table");
    table.innerHTML = `
      <thead>
        <tr>
          <th>Category</th>
          <th>Item Purpose</th>
          <th style="text-align:right;">Estimate</th>
        </tr>
      </thead>
      <tbody>
        ${(prop.items || []).map(i => `
          <tr>
            <td><span class="badge badge-roll">${formatCategory(i.category)}</span></td>
            <td>${i.description}</td>
            <td style="text-align:right; font-weight:600;">₹${parseFloat(i.amount).toLocaleString("en-IN")}</td>
          </tr>
        `).join("")}
      </tbody>
    `;

    // Financial Summary Pill
    const finSummary = element("div", "");
    finSummary.style.display = "flex";
    finSummary.style.justifyContent = "space-between";
    finSummary.style.alignItems = "center";
    finSummary.style.marginTop = "10px";
    finSummary.style.paddingTop = "10px";
    finSummary.style.borderTop = "1px solid var(--border-subtle)";

    const reqAmt = parseFloat(prop.requestedAmount).toLocaleString("en-IN");
    const appAmt = prop.approvedAmount ? parseFloat(prop.approvedAmount).toLocaleString("en-IN") : null;
    const approverText = (prop.approvedByName || prop.approvedByStaffId)
      ? `<span style="margin-left:8px; font-size:0.82rem; color:var(--text-secondary);"><i class="fa-solid fa-user-check" style="color:var(--brand-forest-green);"></i> Approved by: <strong>${prop.approvedByName || ''}</strong> (${prop.approvedByStaffId || 'dean'})</span>`
      : '';

    finSummary.innerHTML = `
      <div style="font-size:0.9rem;">
        Requested: <strong>₹${reqAmt}</strong> 
        ${appAmt ? `· Approved Grant: <strong style="color:var(--brand-forest-green); font-size:1.05rem;">₹${appAmt}</strong>` : ''}
        ${approverText}
        ${prop.deanSignature ? `<span class="badge badge-approved" style="margin-left:6px;"><i class="fa-solid fa-signature"></i> Signed</span>` : ''}
      </div>
      <div>
        <span class="badge badge-${prop.priority.toLowerCase()}"><i class="fa-solid fa-flag"></i> ${prop.priority} Priority</span>
      </div>
    `;

    // Dossier button
    const dossierToolbar = element("div", "");
    dossierToolbar.style.marginTop = "12px";
    dossierToolbar.style.display = "flex";
    dossierToolbar.style.gap = "8px";

    const viewDossierBtn = element("button", "", "btn btn-outline");
    viewDossierBtn.style.fontSize = "0.83rem";
    viewDossierBtn.style.padding = "5px 12px";
    viewDossierBtn.innerHTML = `<i class="fa-solid fa-file-contract"></i> View Full Proposal Dossier (7 Sections)`;
    viewDossierBtn.onclick = () => openDossierModal(prop);
    dossierToolbar.append(viewDossierBtn);

    card.append(header, meta, desc, table, finSummary, dossierToolbar);

    // ANTI-EXPLOIT FEATURE: DYNAMIC HANDOVER OTP DISPLAY FOR APPROVED GRANTS
    if (prop.status === "APPROVED" && prop.handoverOtp) {
      const otpBox = element("div", "", "otp-handover-box");
      otpBox.innerHTML = `
        <div>
          <strong style="color:#92400E; display:block; font-size:0.92rem;"><i class="fa-solid fa-key"></i> Authorized Handover OTP for Treasury Collection:</strong>
          <span style="font-size:0.83rem; color:var(--text-secondary);">Present this single-use authorization code at the Finance Office window with your student ID.</span>
        </div>
        <div class="otp-code">${prop.handoverOtp}</div>
      `;
      card.append(otpBox);
    }

    // Reconcile Button if Disbursed
    if (prop.status === "DISBURSED") {
      const recDiv = element("div", "");
      recDiv.style.marginTop = "14px";
      const recBtn = element("button", "", "btn btn-outline");
      recBtn.innerHTML = `<i class="fa-solid fa-clipboard-check"></i> Submit Post-Event Bill Reconciliation`;
      recBtn.onclick = handle(async () => {
        const actual = prompt("Enter verified attendee count:", prop.expectedAttendees);
        if (!actual) return;
        const bills = prompt("Enter summary of invoices & bills attached (e.g. 'Catering invoice #402, Prize bank receipts'):", "Bills attached and signed.");
        if (!bills) return;
        await api(`/api/proposals/${prop.id}/reconcile`, "POST", { actualAttendees: parseInt(actual), invoiceSummary: bills });
        await refresh();
        byId("status").textContent = `Event #${prop.id} successfully reconciled and archived.`;
      });
      recDiv.append(recBtn);
      card.append(recDiv);
    }

    feed.append(card);
  }
}

function getStatusIcon(s) {
  switch(s) {
    case "APPROVED": return '<i class="fa-solid fa-circle-check"></i>';
    case "DISBURSED": return '<i class="fa-solid fa-hand-holding-dollar"></i>';
    case "RECONCILED": return '<i class="fa-solid fa-award"></i>';
    case "REJECTED": return '<i class="fa-solid fa-circle-xmark"></i>';
    default: return '<i class="fa-solid fa-hourglass-start"></i>';
  }
}

function formatStatus(s) {
  switch(s) {
    case "APPROVED": return "Approved (Escrow Locked)";
    case "DISBURSED": return "Funds Disbursed";
    case "RECONCILED": return "Reconciled & Closed";
    case "REJECTED": return "Rejected";
    default: return "Under Review";
  }
}

function formatCategory(c) {
  switch(c) {
    case "VENUE_LOGISTICS": return "Venue / AV";
    case "SPEAKER_HONORARIUM": return "Honorarium";
    case "REFRESHMENTS": return "Food / Catering";
    case "AWARDS_PRIZES": return "Prizes / Mementos";
    case "MARKETING": return "Marketing / Kits";
    default: return c;
  }
}

// ==========================================
// DEAN GOVERNANCE CONSOLE IMPLEMENTATION
// ==========================================
let latestDeanMetrics = { availableBudget: 0 };
let allDeanUsers = [];

async function loadDeanData() {
  const [metrics, props, users] = await Promise.all([
    api("/api/dean/metrics"),
    api("/api/dean/proposals"),
    api("/api/dean/users")
  ]);
  latestDeanMetrics = metrics;
  allDeanProposals = props;
  allDeanUsers = users || [];

  if (byId("metricTotalPool")) byId("metricTotalPool").textContent = "₹" + parseFloat(metrics.totalBudget || 0).toLocaleString("en-IN");
  if (byId("metricCommittedEscrow")) byId("metricCommittedEscrow").textContent = "₹" + parseFloat(metrics.committedBudget || 0).toLocaleString("en-IN");
  if (byId("metricDisbursed")) byId("metricDisbursed").textContent = "₹" + parseFloat(metrics.disbursedBudget || 0).toLocaleString("en-IN");
  if (byId("metricAvailable")) byId("metricAvailable").textContent = "₹" + parseFloat(metrics.availableBudget || 0).toLocaleString("en-IN");

  renderDeanUsers();
  renderDeanView();
}

function renderDeanUsers() {
  const tbody = byId("deanUsersTableBody");
  const badge = byId("pendingUsersBadge");
  if (!tbody) return;
  tbody.replaceChildren();

  const pendingCount = allDeanUsers.filter(u => u.accountStatus === "PENDING").length;
  if (badge) {
    badge.textContent = `${pendingCount} Pending`;
    badge.className = pendingCount > 0 ? "badge badge-disbursed" : "badge badge-approved";
  }

  if (!allDeanUsers.length) {
    tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:20px; color:var(--text-muted);">No registered student accounts found.</td></tr>`;
    return;
  }

  for (const u of allDeanUsers) {
    const tr = element("tr", "");
    const statusClass = u.accountStatus === "APPROVED" ? "badge-approved" : (u.accountStatus === "REJECTED" ? "badge-rejected" : "badge-disbursed");
    const approver = u.approvedByName ? `${u.approvedByName} (${u.approvedByStaffId || 'dean'})` : (u.accountStatus === "APPROVED" ? "University Roster" : "Pending");

    tr.innerHTML = `
      <td><strong>${u.username}</strong></td>
      <td><span class="badge badge-roll">${u.rollNumber}</span></td>
      <td style="font-size:0.84rem; color:var(--text-secondary);">${u.department || 'Engineering'}</td>
      <td style="font-size:0.84rem; color:var(--text-muted);">${u.registeredAt || 'Seeded'}</td>
      <td><span class="badge ${statusClass}">${u.accountStatus}</span></td>
      <td style="font-size:0.84rem; color:var(--text-secondary);">${approver}</td>
      <td style="text-align:right;"></td>
    `;

    const actionTd = tr.lastElementChild;
    const btnGroup = element("div", "");
    btnGroup.style.display = "inline-flex";
    btnGroup.style.gap = "6px";

    if (u.accountStatus !== "APPROVED") {
      const approveBtn = element("button", "Approve", "btn btn-primary");
      approveBtn.style.padding = "4px 10px";
      approveBtn.style.fontSize = "0.8rem";
      approveBtn.onclick = handle(async () => {
        await api(`/api/dean/users/${u.id}/approve`, "POST");
        await loadDeanData();
        byId("status").textContent = `User "${u.username}" approved for portal access.`;
      });
      btnGroup.append(approveBtn);
    }

    if (u.accountStatus !== "REJECTED") {
      const rejectBtn = element("button", "Reject", "btn btn-danger");
      rejectBtn.style.padding = "4px 10px";
      rejectBtn.style.fontSize = "0.8rem";
      rejectBtn.onclick = handle(async () => {
        await api(`/api/dean/users/${u.id}/reject`, "POST");
        await loadDeanData();
        byId("status").textContent = `User "${u.username}" rejected.`;
      });
      btnGroup.append(rejectBtn);
    }

    actionTd.append(btnGroup);
    tbody.append(tr);
  }
}

function renderDeanView() {
  const catFilter = byId("deanCategoryFilter")?.value || "";
  const priFilter = byId("deanPriorityFilter")?.value || "";
  const staFilter = byId("deanStatusFilter")?.value || "";

  const container = byId("deanProposalsList");
  if (!container) return;
  container.replaceChildren();

  const filtered = allDeanProposals.filter(p => {
    if (catFilter && p.clubCategory !== catFilter) return false;
    if (priFilter && p.priority !== priFilter) return false;
    if (staFilter && p.status !== staFilter) return false;
    return true;
  });

  if (!filtered.length) {
    const empty = element("div", "", "card");
    empty.style.textAlign = "center";
    empty.style.padding = "36px";
    empty.style.color = "var(--text-muted)";
    empty.innerHTML = `<i class="fa-solid fa-check-double" style="font-size:30px; display:block; margin-bottom:8px; color:var(--brand-forest-green);"></i> No event grant proposals match current filters.`;
    container.append(empty);
    return;
  }

  for (const prop of filtered) {
    const card = element("div", "", "proposal-card");

    const header = element("div", "", "proposal-header");
    const titleArea = element("div", "");
    const title = element("h3", `#${prop.id}: ${prop.title}`, "proposal-title");
    const sub = element("div", "", "proposal-meta");
    sub.innerHTML = `
      <span><i class="fa-solid fa-users"></i> ${prop.clubName} (${prop.clubCategory})</span>
      <span><i class="fa-solid fa-user-pen"></i> Submitter: ${prop.submittedByUsername} (${prop.submittedByRoll || 'Student'})</span>
      <span><i class="fa-solid fa-location-dot"></i> ${prop.venue} · ${prop.eventDate}</span>
      ${(prop.approvedByName || prop.approvedByStaffId) ? `<span><i class="fa-solid fa-user-check" style="color:var(--brand-forest-green);"></i> Approved by: <strong>${prop.approvedByName || ''}</strong> (${prop.approvedByStaffId || 'dean'})</span>` : ''}
      ${prop.deanSignature ? `<span class="badge badge-approved"><i class="fa-solid fa-signature"></i> Digitally Signed</span>` : ''}
    `;
    titleArea.append(title, sub);

    const controls = element("div", "");
    controls.style.display = "flex";
    controls.style.alignItems = "center";
    controls.style.gap = "8px";

    // Priority Dropdown
    const prioritySelect = element("select", "");
    prioritySelect.style.padding = "5px 8px";
    prioritySelect.style.fontSize = "0.85rem";
    prioritySelect.style.fontWeight = "600";
    ["HIGH", "MEDIUM", "LOW"].forEach(p => {
      const opt = element("option", `${p} Priority`);
      opt.value = p;
      if (prop.priority === p) opt.selected = true;
      prioritySelect.append(opt);
    });
    prioritySelect.onchange = handle(async () => {
      await api(`/api/dean/proposals/${prop.id}/priority`, "POST", { priority: prioritySelect.value });
      await loadDeanData();
      byId("status").textContent = `Priority for proposal #${prop.id} updated to ${prioritySelect.value}.`;
    });

    controls.append(prioritySelect);
    header.append(titleArea, controls);
    card.append(header);

    // Itemized table
    const table = element("table", "", "line-items-table");
    table.innerHTML = `
      <thead>
        <tr>
          <th>Category</th>
          <th>Description</th>
          <th style="text-align:right;">Amount</th>
        </tr>
      </thead>
      <tbody>
        ${(prop.items || []).map(i => `
          <tr>
            <td><span class="badge badge-roll">${formatCategory(i.category)}</span></td>
            <td>${i.description}</td>
            <td style="text-align:right; font-weight:600;">₹${parseFloat(i.amount).toLocaleString("en-IN")}</td>
          </tr>
        `).join("")}
      </tbody>
    `;
    card.append(table);

    // Action Controls
    const actionRow = element("div", "");
    actionRow.style.display = "flex";
    actionRow.style.justifyContent = "space-between";
    actionRow.style.alignItems = "center";
    actionRow.style.marginTop = "14px";
    actionRow.style.paddingTop = "12px";
    actionRow.style.borderTop = "1px solid var(--border-subtle)";

    const statusPill = element("span", "", `badge badge-${prop.status.toLowerCase()}`);
    statusPill.innerHTML = getStatusIcon(prop.status) + " " + formatStatus(prop.status);

    const buttons = element("div", "");
    buttons.style.display = "flex";
    buttons.style.gap = "8px";

    if (prop.status === "SUBMITTED" || prop.status === "APPROVED") {
      const approveBtn = element("button", "", "btn btn-primary");
      approveBtn.style.padding = "6px 14px";
      approveBtn.style.fontSize = "0.85rem";
      approveBtn.innerHTML = `<i class="fa-solid fa-sliders"></i> ${prop.status === 'APPROVED' ? 'Adjust / Adjudicate' : 'Approve & Adjust'}`;
      approveBtn.onclick = () => openGrantAdjudicationModal(prop);

      const rejectBtn = element("button", "", "btn btn-danger");
      rejectBtn.innerHTML = `<i class="fa-solid fa-ban"></i> Reject`;
      rejectBtn.onclick = handle(async () => {
        const reason = prompt(`Enter administrative rejection rationale for "${prop.title}":`, "Budget cap exceeded or non-standard line items.");
        if (reason === null) return;
        await api(`/api/dean/proposals/${prop.id}/reject`, "POST", { reason });
        await loadDeanData();
        byId("status").textContent = `Proposal #${prop.id} was rejected.`;
      });

      buttons.append(approveBtn, rejectBtn);
    }

    const deanDossierBtn = element("button", "", "btn btn-outline");
    deanDossierBtn.style.padding = "6px 12px";
    deanDossierBtn.style.fontSize = "0.85rem";
    deanDossierBtn.innerHTML = `<i class="fa-solid fa-file-contract"></i> View Dossier`;
    deanDossierBtn.onclick = () => openDossierModal(prop);
    buttons.append(deanDossierBtn);

    actionRow.append(statusPill, buttons);
    card.append(actionRow);

    container.append(card);
  }
}

["deanCategoryFilter", "deanPriorityFilter", "deanStatusFilter"].forEach(id => {
  const el = byId(id);
  if (el) el.onchange = () => renderDeanView();
});
if (byId("deanRefreshBtn")) {
  byId("deanRefreshBtn").onclick = handle(async () => {
    await loadDeanData();
    byId("status").textContent = "Dean console refreshed.";
  });
}

// ==========================================
// FINANCE DESK IMPLEMENTATION
// ==========================================
async function loadFinanceData() {
  allFinanceQueue = await api("/api/finance/disbursements");
  renderFinanceView();
}

function renderFinanceView() {
  const tbody = byId("financeTableBody");
  if (!tbody) return;
  tbody.replaceChildren();

  if (!allFinanceQueue.length) {
    const tr = element("tr", "");
    tr.innerHTML = `<td colspan="7" style="text-align:center; padding:32px; color:var(--text-muted);"><i class="fa-solid fa-inbox" style="font-size:26px; display:block; margin-bottom:8px;"></i> No active grants waiting for treasury release.</td>`;
    tbody.append(tr);
    return;
  }

  for (const prop of allFinanceQueue) {
    const tr = element("tr", "");

    // ID
    const tdId = element("td", "#" + prop.id);
    tdId.style.fontWeight = "600";
    tdId.style.fontFamily = "var(--font-mono)";

    // Title & Club
    const tdTitle = element("td", "");
    tdTitle.innerHTML = `<strong>${prop.title}</strong><div style="font-size:0.82rem; color:var(--text-muted);"><i class="fa-solid fa-users"></i> ${prop.clubName}</div>`;

    // Venue & Date
    const tdVenue = element("td", "");
    tdVenue.innerHTML = `${prop.venue}<div style="font-size:0.8rem; color:var(--text-muted);">${prop.eventDate}</div>`;

    // Treasurer / Submitter
    const tdOfficer = element("td", "");
    tdOfficer.innerHTML = `<strong>${prop.submittedByUsername}</strong><div style="font-size:0.8rem; color:var(--brand-forest-green);"><i class="fa-solid fa-id-badge"></i> ${prop.submittedByRoll || 'Verified'}</div>`;

    // Approved Amount
    const tdAmt = element("td", "₹" + parseFloat(prop.approvedAmount || prop.requestedAmount).toLocaleString("en-IN"));
    tdAmt.style.fontWeight = "700";
    tdAmt.style.color = "var(--brand-forest-green)";

    // Status
    const tdStatus = element("td", "");
    const statusPill = element("span", "", `badge badge-${prop.status.toLowerCase()}`);
    statusPill.innerHTML = getStatusIcon(prop.status) + " " + formatStatus(prop.status);
    tdStatus.append(statusPill);

    // Action (OTP Validation Counter)
    const tdAction = element("td", "");
    tdAction.style.textAlign = "right";

    if (prop.status === "APPROVED") {
      const box = element("div", "");
      box.style.display = "inline-flex";
      box.style.gap = "6px";
      box.style.alignItems = "center";

      const otpInput = element("input", "");
      otpInput.placeholder = "6-Digit OTP";
      otpInput.maxLength = 6;
      otpInput.style.width = "105px";
      otpInput.style.padding = "5px 8px";
      otpInput.style.fontFamily = "var(--font-mono)";
      otpInput.style.fontSize = "0.9rem";
      otpInput.style.textAlign = "center";

      const disburseBtn = element("button", "", "btn btn-finance");
      disburseBtn.style.padding = "6px 12px";
      disburseBtn.style.fontSize = "0.85rem";
      disburseBtn.innerHTML = `<i class="fa-solid fa-money-bill-transfer"></i> Disburse Advance`;
      disburseBtn.onclick = handle(async () => {
        const otpVal = otpInput.value.trim();
        if (!otpVal || otpVal.length !== 6) return alert("Please enter the 6-digit Handover OTP presented by the club officer.");
        await api(`/api/finance/proposals/${prop.id}/disburse`, "POST", { handoverOtp: otpVal, verifiedRoll: prop.submittedByRoll });
        await loadFinanceData();
        byId("status").textContent = `Grant #${prop.id} successfully disbursed and recorded in treasury ledger.`;
      });

      const financeDossierBtn = element("button", "", "btn btn-outline");
      financeDossierBtn.style.padding = "6px 10px";
      financeDossierBtn.style.fontSize = "0.85rem";
      financeDossierBtn.innerHTML = `<i class="fa-solid fa-file-contract"></i>`;
      financeDossierBtn.title = "View Proposal Dossier";
      financeDossierBtn.onclick = () => openDossierModal(prop);

      box.append(otpInput, disburseBtn, financeDossierBtn);
      tdAction.append(box);
    } else {
      const financeDossierBtn = element("button", "", "btn btn-outline");
      financeDossierBtn.style.padding = "4px 8px";
      financeDossierBtn.style.fontSize = "0.8rem";
      financeDossierBtn.innerHTML = `<i class="fa-solid fa-file-lines"></i> Dossier`;
      financeDossierBtn.onclick = () => openDossierModal(prop);

      tdAction.innerHTML = `<span style="font-size:0.85rem; color:var(--text-muted); margin-right:8px;"><i class="fa-solid fa-receipt"></i> Ledger Closed</span>`;
      tdAction.append(financeDossierBtn);
    }

    tr.append(tdId, tdTitle, tdVenue, tdOfficer, tdAmt, tdStatus, tdAction);
    tbody.append(tr);
  }
}

// Search bar input
const searchInput = byId("proposalSearch");
if (searchInput) {
  searchInput.addEventListener("input", e => {
    renderProposals(e.target.value);
  });
}

// ==========================================
// SESSION DISPATCH & INITIALIZATION
// ==========================================
async function refresh() {
  session = await api("/api/session");

  const accountView = byId("account");
  const publicLandingView = byId("publicLandingView");
  const navSignInBtn = byId("navSignInBtn");
  const studentBoard = byId("studentBoard");
  const deanBoard = byId("deanBoard");
  const financeBoard = byId("financeBoard");
  const userBadge = byId("userBadge");
  const whoSpan = byId("who");
  const roleIndicator = byId("roleIndicator");

  if (!session.username) {
    if (publicLandingView) publicLandingView.style.display = "block";
    if (navSignInBtn) navSignInBtn.style.display = "inline-flex";
    if (accountView) accountView.hidden = false;
    studentBoard.hidden = true;
    deanBoard.hidden = true;
    financeBoard.hidden = true;
    userBadge.style.display = "none";
    return;
  }

  if (publicLandingView) publicLandingView.style.display = "none";
  if (navSignInBtn) navSignInBtn.style.display = "none";
  if (accountView) accountView.hidden = true;
  userBadge.style.display = "flex";
  whoSpan.textContent = session.fullName || session.username;

  if (session.role === "DEAN") {
    roleIndicator.innerHTML = `<span class="badge" style="background:#E0F2FE; color:#0369A1; font-weight:700;"><i class="fa-solid fa-building-columns"></i> Dean (Student Affairs)</span>`;
    studentBoard.hidden = true;
    deanBoard.hidden = false;
    financeBoard.hidden = true;
    await loadDeanData();
  } else if (session.role === "FINANCE") {
    roleIndicator.innerHTML = `<span class="badge" style="background:#FEF3C7; color:#B45309; font-weight:700;"><i class="fa-solid fa-vault"></i> Finance & Bursar</span>`;
    studentBoard.hidden = true;
    deanBoard.hidden = true;
    financeBoard.hidden = false;
    await loadFinanceData();
  } else {
    roleIndicator.innerHTML = `<span class="badge badge-roll"><i class="fa-solid fa-graduation-cap"></i> ${session.rollNumber || 'Student'}</span>`;
    studentBoard.hidden = false;
    deanBoard.hidden = true;
    financeBoard.hidden = true;

    // Student summary card
    const officerEl = byId("officerSummary");
    if (officerEl) {
      const officesList = (session.offices && session.offices.length) 
        ? session.offices.map(o => `<div><i class="fa-solid fa-award" style="color:var(--brand-forest-green);"></i> <strong>${o.clubName}</strong> [${o.role}]</div>`).join("")
        : '<div><i class="fa-solid fa-user"></i> General Student Member</div>';

      officerEl.innerHTML = `
        <div><i class="fa-solid fa-id-badge" style="color:var(--brand-forest-green); width:20px;"></i> <strong>User:</strong> ${session.username} (${session.rollNumber || '2025CSB001'})</div>
        <div><i class="fa-solid fa-building-columns" style="color:var(--brand-forest-green); width:20px;"></i> <strong>Cohort:</strong> <span class="badge badge-club">${session.cohort || 'General'}</span></div>
        <div style="margin-top:4px; padding-top:6px; border-top:1px dashed var(--border-subtle);">${officesList}</div>
        <div style="margin-top:4px;"><span class="badge badge-approved"><i class="fa-solid fa-circle-check"></i> Eligible for Grants</span></div>
      `;
    }

    // Populate club select
    allClubs = await api("/api/clubs");
    const clubSelect = byId("proposalClubSelect");
    if (clubSelect) {
      clubSelect.replaceChildren();
      allClubs.forEach(c => {
        const opt = element("option", `${c.name} (${c.category})`);
        opt.value = c.id;
        clubSelect.append(opt);
      });
    }

    // Load line items template if empty
    const itemsContainer = byId("budgetLineItemsContainer");
    if (itemsContainer && !itemsContainer.children.length) {
      addBudgetLineItem("AWARDS_PRIZES", "1st & 2nd Place Prize Pool", "25000");
      addBudgetLineItem("REFRESHMENTS", "Participant Catering & Drinks", "20000");
      addBudgetLineItem("MARKETING", "Banners & Registration Badges", "5000");
    }

    allProposals = await api("/api/proposals");
    renderProposals(byId("proposalSearch")?.value || "");
  }
}

// ==========================================
// INSTITUTIONAL PROPOSAL DOSSIER (7 SECTIONS)
// ==========================================
function openDossierModal(prop) {
  const modal = byId("proposalDossierModal");
  if (!modal) return;

  byId("dossierModalTitle").textContent = prop.title || "Event Proposal Dossier";
  byId("dossierModalSubtitle").textContent = `${prop.clubName || 'Club'} · Ref #${prop.id} · Submitted ${prop.submittedDate || 'Recently'}`;

  const content = byId("dossierModalContent");
  content.replaceChildren();

  // 1. Header & Approval Ask
  const s1 = element("div", "", "dossier-block");
  s1.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-heading"></i> 1. Header & Approval Ask</div>
    <div class="dossier-pill-grid">
      <div class="dossier-pill"><strong>Event Title</strong>${prop.title}</div>
      <div class="dossier-pill"><strong>Hosting Club</strong>${prop.clubName} (${prop.clubCategory || 'Campus Club'})</div>
      <div class="dossier-pill"><strong>Submitted By</strong>${prop.submittedByUsername} · Roll: ${prop.submittedByRoll || 'N/A'}</div>
      <div class="dossier-pill"><strong>Date Submitted</strong>${prop.submittedDate || 'N/A'}</div>
      <div class="dossier-pill"><strong>Decision Requested</strong><span style="color:var(--brand-forest-green); font-weight:600;">${prop.decisionRequested || 'Budget Grant & Venue Auth'}</span></div>
      <div class="dossier-pill"><strong>Approval Deadline</strong>${prop.approvalDeadline || 'Prior to event date'}</div>
      <div class="dossier-pill"><strong>Priority & Status</strong><span class="badge badge-${prop.priority.toLowerCase()}">${prop.priority}</span> <span class="badge badge-${prop.status.toLowerCase()}">${prop.status}</span></div>
      ${(prop.approvedByName || prop.approvedByStaffId) ? `<div class="dossier-pill"><strong>Approved By</strong>${prop.approvedByName || 'Dean'} (${prop.approvedByStaffId || 'dean'})</div>` : ''}
    </div>
  `;

  // 2. Purpose & Objectives
  const s2 = element("div", "", "dossier-block");
  s2.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-bullseye"></i> 2. Purpose & Objectives</div>
    <div style="margin-bottom:12px;">
      <strong style="font-size:0.82rem; color:var(--text-muted); display:block; text-transform:uppercase;">Core Rationale & Purpose</strong>
      <p style="font-size:0.92rem; margin:4px 0 0; line-height:1.5;">${prop.purpose || prop.description || 'N/A'}</p>
    </div>
    <div class="dossier-pill-grid">
      <div class="dossier-pill"><strong>Target Audience</strong>${prop.targetAudience || 'Campus Students'}</div>
      <div class="dossier-pill"><strong>Expected Attendance</strong>~${prop.expectedAttendees || 50} attendees</div>
      <div class="dossier-pill" style="grid-column: span 2;"><strong>Measurable Success Goals / KPIs</strong>${prop.successGoals || 'Full participant turnout and delivery of key learning milestones.'}</div>
    </div>
  `;

  // 3. Concept, Date & Venue
  const s3 = element("div", "", "dossier-block");
  s3.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-map-location-dot"></i> 3. Concept, Date & Venue</div>
    <div class="dossier-pill-grid" style="margin-bottom:12px;">
      <div class="dossier-pill"><strong>Event Format</strong>${prop.eventFormat || 'IN_PERSON'}</div>
      <div class="dossier-pill"><strong>Event Theme / Track</strong>${prop.eventTheme || prop.title}</div>
      <div class="dossier-pill"><strong>Event Date & Time</strong>${prop.eventDate} · ${prop.eventTime || '09:00 AM - 05:00 PM'}</div>
      <div class="dossier-pill"><strong>Allocated Venue</strong>${prop.venue}</div>
    </div>
    <div>
      <strong style="font-size:0.82rem; color:var(--text-muted); display:block; text-transform:uppercase;">High-Level Schedule / Agenda</strong>
      <p style="font-size:0.9rem; margin:6px 0 0; background:var(--bg-subtle); color:var(--text-primary); padding:12px; border-radius:8px; border:1px solid var(--border-subtle); line-height:1.55;">
        ${prop.highLevelSchedule || 'Schedule to be coordinated with campus timetable and speakers.'}
      </p>
    </div>
  `;

  // 4. Scope, Owners & Timeline
  const s4 = element("div", "", "dossier-block");
  s4.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-timeline"></i> 4. Scope, Owners & Timeline</div>
    <div style="display:grid; gap:10px;">
      <div>
        <strong style="font-size:0.82rem; color:var(--text-muted); text-transform:uppercase;">Key Deliverables</strong>
        <p style="font-size:0.9rem; margin:2px 0 0;">${prop.keyDeliverables || 'Event badges, kits, competition problem statements, and final report.'}</p>
      </div>
      <div>
        <strong style="font-size:0.82rem; color:var(--text-muted); text-transform:uppercase;">Team & Vendor Responsibilities</strong>
        <p style="font-size:0.9rem; margin:2px 0 0;">${prop.teamResponsibilities || 'Executive committee assigned to technical operations, logistics, catering, and guest coordination.'}</p>
      </div>
      <div>
        <strong style="font-size:0.82rem; color:var(--text-muted); text-transform:uppercase;">Planning Milestones Leading to Event Day</strong>
        <p style="font-size:0.9rem; margin:2px 0 0;">${prop.planningMilestones || 'T-14: Venue lock; T-7: Guest confirm; T-2: Kit distribution; Event day: Live execution.'}</p>
      </div>
    </div>
  `;

  // 5. Budget & Funding
  const s5 = element("div", "", "dossier-block");
  const lineRows = (prop.items || []).map(i => `
    <tr>
      <td><span class="badge badge-roll">${formatCategory(i.category)}</span></td>
      <td>${i.description}</td>
      <td style="text-align:right; font-weight:600;">₹${parseFloat(i.amount).toLocaleString("en-IN")}</td>
    </tr>
  `).join("");

  s5.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-coins"></i> 5. Budget & Funding</div>
    <table class="line-items-table" style="margin-bottom:12px;">
      <thead>
        <tr><th>Expense Category</th><th>Item Description & Vendor Purpose</th><th style="text-align:right;">Estimated Cost</th></tr>
      </thead>
      <tbody>${lineRows}</tbody>
    </table>
    <div class="dossier-pill-grid">
      <div class="dossier-pill"><strong>Gross Line Items</strong>₹${parseFloat(prop.requestedAmount).toLocaleString("en-IN")}</div>
      <div class="dossier-pill"><strong>Contingency Buffer</strong>₹${parseFloat(prop.contingencyBuffer || 0).toLocaleString("en-IN")}</div>
      <div class="dossier-pill"><strong>Expected Sponsorship Offset</strong>₹${parseFloat(prop.expectedSponsorship || 0).toLocaleString("en-IN")}</div>
      <div class="dossier-pill"><strong>Approved Grant (Escrow)</strong><span style="color:var(--brand-forest-green); font-weight:700;">₹${prop.approvedAmount ? parseFloat(prop.approvedAmount).toLocaleString("en-IN") : 'Pending'}</span></div>
      <div class="dossier-pill"><strong>Disbursed Funds</strong>₹${parseFloat(prop.disbursedAmount || 0).toLocaleString("en-IN")}</div>
    </div>
  `;

  // 6. Risks & Mitigation
  const s6 = element("div", "", "dossier-block");
  s6.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-shield-halved"></i> 6. Operational Risks & Mitigation Plans</div>
    <p style="font-size:0.9rem; line-height:1.5; margin:0;">
      ${prop.risksAndMitigation || 'Operational risks monitored under campus security standards. Standby facilities and medical room notified.'}
    </p>
  `;

  // 7. Sign-Off & Official Audit Trail
  const s7 = element("div", "", "dossier-block");
  s7.innerHTML = `
    <div class="dossier-block-title"><i class="fa-solid fa-stamp"></i> 7. Sign-Off & Official Audit Trail</div>
    <div style="display:grid; gap:10px;">
      <div style="background:var(--bg-subtle); padding:10px 14px; border-radius:6px; border-left:4px solid var(--brand-forest-green);">
        <strong style="font-size:0.83rem; color:var(--brand-forest-green); display:block;"><i class="fa-solid fa-user-tie"></i> Faculty Club Mentor Sign-Off</strong>
        <span style="font-size:0.88rem; color:var(--text-primary);">${prop.facultyMentorSignOff || 'Pending club faculty endorsement.'}</span>
      </div>
      <div style="background:var(--bg-subtle); padding:10px 14px; border-radius:6px; border-left:4px solid var(--brand-dean-navy);">
        <strong style="font-size:0.83rem; color:var(--brand-dean-navy); display:block;"><i class="fa-solid fa-building-columns"></i> Dean of Student Affairs Review</strong>
        <span style="font-size:0.88rem; color:var(--text-primary);">${prop.deanSignOff || (prop.rejectionReason ? 'Rejected: ' + prop.rejectionReason : 'Awaiting administrative review.')}</span>
        ${prop.deanSignature ? `
          <div style="margin-top:10px; padding:10px; background:#FFFFFF; border:1px solid var(--border-subtle); border-radius:6px; display:inline-block;">
            <img src="${prop.deanSignature}" alt="Dean Approval Signature" style="max-height:70px; display:block;">
            <span style="font-size:0.74rem; color:#475569; display:block; margin-top:4px; border-top:1px solid #E2E8F0; padding-top:3px;">
              Digitally Signed by ${prop.approvedByName || 'Dean'} (${prop.approvedByStaffId || 'dean'})
            </span>
          </div>
        ` : ''}
      </div>
      <div style="background:var(--bg-subtle); padding:10px 14px; border-radius:6px; border-left:4px solid var(--brand-finance-amber);">
        <strong style="font-size:0.83rem; color:var(--brand-finance-amber); display:block;"><i class="fa-solid fa-receipt"></i> University Treasury & Cashier Log</strong>
        <span style="font-size:0.88rem; color:var(--text-primary);">${prop.financeSignOff || (prop.status === 'APPROVED' ? 'Grant ready for cashier pickup. Dynamic OTP generated.' : 'No disbursement issued yet.')}</span>
      </div>
    </div>
  `;

  content.append(s1, s2, s3, s4, s5, s6, s7);
  modal.classList.add("open");
}

function closeDossierModal() {
  const modal = byId("proposalDossierModal");
  if (modal) modal.classList.remove("open");
}

if (byId("closeDossierBtn")) byId("closeDossierBtn").onclick = closeDossierModal;
if (byId("closeDossierFooterBtn")) byId("closeDossierFooterBtn").onclick = closeDossierModal;
if (byId("printDossierBtn")) byId("printDossierBtn").onclick = () => window.print();

const modalBackdrop = byId("proposalDossierModal");
if (modalBackdrop) {
  modalBackdrop.onclick = (e) => {
    if (e.target === modalBackdrop) closeDossierModal();
  };
}

// ==========================================
// GRANT APPROVAL & BUDGET ADJUSTMENT MODAL
// ==========================================
let activeAdjProposal = null;
let adjRejectMode = false;

let hasDeanSignature = false;
let isDrawingSig = false;

function initDeanSignaturePad() {
  const canvas = byId("deanSignatureCanvas");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  ctx.lineWidth = 2.4;
  ctx.lineCap = "round";
  ctx.lineJoin = "round";
  ctx.strokeStyle = "#0F172A";

  const getPos = (e) => {
    const rect = canvas.getBoundingClientRect();
    const clientX = e.touches ? e.touches[0].clientX : e.clientX;
    const clientY = e.touches ? e.touches[0].clientY : e.clientY;
    return {
      x: ((clientX - rect.left) / rect.width) * canvas.width,
      y: ((clientY - rect.top) / rect.height) * canvas.height
    };
  };

  const startDraw = (e) => {
    isDrawingSig = true;
    hasDeanSignature = true;
    const pos = getPos(e);
    ctx.beginPath();
    ctx.moveTo(pos.x, pos.y);
    const hint = byId("sigStatusHint");
    if (hint) hint.textContent = "Signature captured";
  };

  const moveDraw = (e) => {
    if (!isDrawingSig) return;
    if (e.touches) e.preventDefault();
    const pos = getPos(e);
    ctx.lineTo(pos.x, pos.y);
    ctx.stroke();
  };

  const endDraw = () => {
    isDrawingSig = false;
  };

  canvas.onmousedown = startDraw;
  canvas.onmousemove = moveDraw;
  window.addEventListener("mouseup", endDraw);
  canvas.ontouchstart = startDraw;
  canvas.ontouchmove = moveDraw;
  canvas.ontouchend = endDraw;

  if (byId("clearSignBtn")) {
    byId("clearSignBtn").onclick = clearDeanSignature;
  }
  if (byId("autoSignBtn")) {
    byId("autoSignBtn").onclick = () => {
      clearDeanSignature();
      const signer = (session && (session.fullName || session.username)) ? (session.fullName || session.username) : "Dean of Student Affairs";
      ctx.save();
      ctx.fillStyle = "#0F172A";
      ctx.font = "italic 34px Georgia, 'Brush Script MT', cursive";
      ctx.textBaseline = "middle";
      ctx.fillText(signer, 24, canvas.height / 2 - 4);
      ctx.strokeStyle = "#00684A";
      ctx.lineWidth = 1.6;
      ctx.beginPath();
      ctx.moveTo(22, canvas.height / 2 + 22);
      ctx.lineTo(Math.min(canvas.width - 24, 24 + ctx.measureText(signer).width + 18), canvas.height / 2 + 18);
      ctx.stroke();
      ctx.restore();
      hasDeanSignature = true;
      const hint = byId("sigStatusHint");
      if (hint) hint.textContent = `Auto-signed as ${signer}`;
    };
  }
}

function clearDeanSignature() {
  const canvas = byId("deanSignatureCanvas");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  hasDeanSignature = false;
  const hint = byId("sigStatusHint");
  if (hint) hint.textContent = 'Draw your signature above or click "Auto-Sign Name"';
}

initDeanSignaturePad();

function openGrantAdjudicationModal(prop) {
  const modal = byId("grantAdjudicationModal");
  if (!modal) return;
  activeAdjProposal = prop;
  adjRejectMode = false;

  const requested = parseFloat(prop.requestedAmount) || 0;
  const currentApproved = prop.approvedAmount ? parseFloat(prop.approvedAmount) : requested;
  const previousLocked = (prop.status === "APPROVED" && prop.approvedAmount) ? parseFloat(prop.approvedAmount) : 0;
  const availableBase = (parseFloat(latestDeanMetrics.availableBudget) || 0) + previousLocked;

  byId("adjModalTitle").textContent = `Adjudicate Proposal #${prop.id}: ${prop.title}`;
  byId("adjModalSubtitle").textContent = `${prop.clubName} (${prop.clubCategory}) | ${prop.venue} on ${prop.eventDate}`;
  byId("adjRequestedDisplay").textContent = "₹" + requested.toLocaleString("en-IN");
  byId("adjAvailablePoolDisplay").textContent = "₹" + availableBase.toLocaleString("en-IN");

  const maxSlider = Math.max(requested * 1.25, currentApproved, 10000);
  const slider = byId("adjAmountSlider");
  const input = byId("adjAmountInput");
  slider.max = Math.ceil(maxSlider);
  slider.value = currentApproved;
  input.value = currentApproved;
  byId("adjMaxSliderLabel").textContent = "Max: ₹" + Math.ceil(maxSlider).toLocaleString("en-IN");

  byId("adjPrioritySelect").value = prop.priority || "MEDIUM";
  byId("adjNoteInput").value = "";
  byId("adjRejectPanel").style.display = "none";
  byId("adjRejectActionBtn").innerHTML = '<i class="fa-solid fa-ban"></i> Reject Proposal';

  const refreshAdjMath = () => {
    const val = parseFloat(input.value) || 0;
    const delta = val - requested;
    const pct = requested > 0 ? Math.round((delta / requested) * 100) : 0;
    const deltaEl = byId("adjDeltaDisplay");
    if (delta === 0) {
      deltaEl.textContent = "Full Request (0%)";
      deltaEl.style.color = "var(--brand-forest-green)";
    } else if (delta < 0) {
      deltaEl.textContent = `-₹${Math.abs(delta).toLocaleString("en-IN")} (${pct}%)`;
      deltaEl.style.color = "var(--brand-finance-amber)";
    } else {
      deltaEl.textContent = `+₹${delta.toLocaleString("en-IN")} (+${pct}%)`;
      deltaEl.style.color = "var(--brand-dean-navy)";
    }
    const remaining = availableBase - val;
    const remHint = byId("adjPoolRemainingHint");
    remHint.textContent = `Remaining pool after lock: ₹${remaining.toLocaleString("en-IN")}`;
    remHint.style.color = remaining < 0 ? "#EF4444" : "var(--text-muted)";
  };

  input.oninput = () => {
    slider.value = input.value;
    refreshAdjMath();
  };
  slider.oninput = () => {
    input.value = slider.value;
    refreshAdjMath();
  };

  document.querySelectorAll(".adj-pct-btn").forEach(btn => {
    btn.onclick = () => {
      const pct = parseInt(btn.getAttribute("data-pct"), 10);
      const calc = Math.max(100, Math.round((requested * pct) / 100));
      input.value = calc;
      slider.value = calc;
      refreshAdjMath();
    };
  });

  refreshAdjMath();
  clearDeanSignature();
  if (prop.deanSignature) {
    const canvas = byId("deanSignatureCanvas");
    if (canvas) {
      const img = new Image();
      img.onload = () => {
        canvas.getContext("2d").drawImage(img, 0, 0, canvas.width, canvas.height);
        hasDeanSignature = true;
        const hint = byId("sigStatusHint");
        if (hint) hint.textContent = "Existing approval signature loaded (draw or clear to replace)";
      };
      img.src = prop.deanSignature;
    }
  }
  modal.classList.add("open");
}

function closeGrantAdjudicationModal() {
  const modal = byId("grantAdjudicationModal");
  if (modal) modal.classList.remove("open");
  activeAdjProposal = null;
}

if (byId("closeAdjModalBtn")) byId("closeAdjModalBtn").onclick = closeGrantAdjudicationModal;
if (byId("cancelAdjModalBtn")) byId("cancelAdjModalBtn").onclick = closeGrantAdjudicationModal;

if (byId("confirmAdjApproveBtn")) {
  byId("confirmAdjApproveBtn").onclick = handle(async () => {
    if (!activeAdjProposal) return;
    const amt = parseFloat(byId("adjAmountInput").value);
    if (isNaN(amt) || amt <= 0) {
      throw Error("Please enter a valid positive grant amount.");
    }
    const priority = byId("adjPrioritySelect").value;
    const note = byId("adjNoteInput").value;
    const canvas = byId("deanSignatureCanvas");
    const signature = (hasDeanSignature && canvas) ? canvas.toDataURL("image/png") : null;
    await api(`/api/dean/proposals/${activeAdjProposal.id}/approve`, "POST", {
      approvedAmount: amt,
      priority,
      note,
      signature
    });
    const pid = activeAdjProposal.id;
    closeGrantAdjudicationModal();
    await loadDeanData();
    byId("status").textContent = `Grant #${pid} approved for ₹${amt.toLocaleString("en-IN")} (${priority} Priority) and locked into escrow.`;
  });
}

if (byId("adjRejectActionBtn")) {
  byId("adjRejectActionBtn").onclick = handle(async () => {
    if (!activeAdjProposal) return;
    if (!adjRejectMode) {
      adjRejectMode = true;
      byId("adjRejectPanel").style.display = "block";
      byId("adjRejectActionBtn").innerHTML = '<i class="fa-solid fa-check"></i> Confirm Rejection';
      byId("adjRejectReasonInput").focus();
      return;
    }
    const reason = byId("adjRejectReasonInput").value.trim() || "Rejected by Dean of Student Affairs.";
    await api(`/api/dean/proposals/${activeAdjProposal.id}/reject`, "POST", { reason });
    const pid = activeAdjProposal.id;
    closeGrantAdjudicationModal();
    await loadDeanData();
    byId("status").textContent = `Proposal #${pid} was rejected.`;
  });
}

const adjBackdrop = byId("grantAdjudicationModal");
if (adjBackdrop) {
  adjBackdrop.onclick = (e) => {
    if (e.target === adjBackdrop) closeGrantAdjudicationModal();
  };
}

// Init
initTheme();
setupAuthTabs();
refresh();
