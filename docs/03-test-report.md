# 3. Final test report — Campus Lost and Found Portal

## 3.1 Summary and scope

Version 1.0.0 passed all five automated integration tests. A separate smoke test launched the packaged JAR and completed a return over HTTP with two independent student sessions. These results support the local classroom demonstration.

The integration suite uses JUnit, Spring Boot, MockMvc, Spring Security and in-memory H2. The smoke test uses the embedded HTTP server and a fresh temporary file-backed H2 database. Both exercised the application’s actual persistence logic.

## 3.2 Execution environment and evidence

Maven 3.9.16 ran on OpenJDK 21.0.12 with Spring Boot 3.3.5. The project targets Java 17. The final Maven package build succeeded. Surefire reported **5 tests, 0 failures, 0 errors, 0 skipped** in **3.035 seconds**. Test methods group related assertions into scenarios.

To reproduce, run `mvn package` in the project directory. Maven writes the execution details to `target/surefire-reports/TEST-campus.PortalTest.xml`. The [test source](../src/test/java/campus/PortalTest.java) contains the individual assertions.

## 3.3 Executed cases

| Case | Requirements | Inputs and expected outcome | Observed result |
|---|---|---|---|
| T1 Account and session | FR1 | Register a student, repeat the username, log in, inspect the session, log out and try a wrong password | Passed. A hash was stored, the duplicate returned 409, the session identified the student and was invalidated, and bad credentials returned 401. |
| T2 Access and validation | FR1–FR2 | Browse as a guest, submit without CSRF, register an invalid name and post without item fields | Passed. Received 401, 403, 400 and 400 respectively. |
| T3 Evidence and ownership | FR4–FR6 | Read a request under three identities, attempt another finder’s handover, self-request, duplicate a request and confirm against the wrong item | Passed. Only finder and requester saw the detail. Forbidden actions, duplicates and mismatched records returned the expected errors. |
| T4 Handover and retry | FR3–FR4, FR6–FR7 | Confirm the same request twice, submit after closure and inspect open listings | Passed. Both confirmations returned the closed item, the late request returned 409 and the listing disappeared. |
| T5 Competing handovers | FR7 | Release two confirmations for different recipients together and reread the stored requests | Passed. One response was 200, the other was 409, and exactly one request was accepted. |
| S1 Packaged application | FR1–FR7, primary path | Launch the JAR, load its home page, register and sign in two users, post a calculator, browse, submit and read evidence, then confirm its return | Passed over localhost with real session cookies and CSRF tokens. The requester’s open board was empty after the handover. |

The browser script also passed a JavaScript syntax check. S1 exercised live HTTP and the served home page. Browser interactions, visual accessibility, restart recovery, and sustained load were outside the executed test scope.

## 3.4 Defect summary and conclusion

An ambiguous Java annotation import prevented the initial compile. An explicit Spring Data import resolved it, and the final build compiled and packaged the application. The first offline packaging attempt lacked Maven plugin dependencies; fetching them allowed the same project to package successfully. The completed test runs produced no outstanding failures.

The verified workflow covers the main demonstration risk: two students can request the same item, but only the finder can record its handover, and only one request can be accepted. Use the [README walkthrough](../README.md) to present that workflow.
