package com.acme.workreport.it;

import com.acme.workreport.domain.SubmissionStatus;
import com.acme.workreport.domain.WhatsAppSubmissionLog;
import com.acme.workreport.repository.WhatsAppSubmissionLogRepository;
import com.acme.workreport.service.PeriodProcessingService;
import com.acme.workreport.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DeadlineAndProcessingIT extends AbstractIntegrationTest {

    @Autowired PeriodProcessingService processing;
    @Autowired WhatsAppSubmissionLogRepository logs;

    private WhatsAppSubmissionLog logFor(String code, String date) {
        return logs.findByPeriodIdAndReportDate(periods.findByCode(code).orElseThrow().getId(), java.time.LocalDate.parse(date)).orElseThrow();
    }

    // ---------- deadline enforcement ----------

    @Test
    void submissionAllowedUntilTheLastSecondBeforeTheDeadline_thenLockedForever() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");

        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "first draft").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));

        clock.at(2026, 12, 18, 11, 44, 59);
        submit(alice, "R1", "final version").andExpect(status().isOk()).andExpect(jsonPath("$.workDescription").value("final version"));

        clock.at(2026, 12, 18, 11, 45, 0);
        submit(alice, "R1", "too late edit").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_CLOSED"));

        clock.at(2026, 12, 18, 15, 0, 0);
        submit(alice, "R1", "much later").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_CLOSED"));

        String stored = jdbc.queryForObject("select work_description from employee_reports", String.class);
        assertThat(stored).isEqualTo("final version");
    }

    @Test
    void reportCannotBeSubmittedBeforeItsPeriodOpens_orOnWeekendsAndHolidays() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");

        clock.at(2026, 12, 18, 9, 29, 59);
        submit(alice, "R1", "too early").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_NOT_OPEN"));

        clock.at(2026, 12, 18, 12, 0, 0);
        submit(alice, "R3", "afternoon already?").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PERIOD_NOT_OPEN"));

        clock.at(2026, 12, 19, 10, 0, 0); // Saturday
        submit(alice, "R1", "weekend").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_WORKING_DAY"));
    }

    @Test
    void overlappingWindowsBothAcceptSubmissions_andNextPeriodOpensAutomatically() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 11, 40, 0); // R1 still open (until 11:45) and R2 opened at 11:30
        mvc.perform(bearer(get("/api/reports/workspace"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openPeriods.length()").value(2))
                .andExpect(jsonPath("$.openPeriods[0].code").value("R1"))
                .andExpect(jsonPath("$.openPeriods[1].code").value("R2"));
        submit(alice, "R1", "morning work").andExpect(status().isOk());
        submit(alice, "R2", "late morning work").andExpect(status().isOk());

        clock.at(2026, 12, 18, 11, 50, 0);
        mvc.perform(bearer(get("/api/reports/workspace"), alice))
                .andExpect(jsonPath("$.openPeriods.length()").value(1))
                .andExpect(jsonPath("$.openPeriods[0].code").value("R2"));
    }

    @Test
    void emptyDescriptionIsRejected() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        submit(alice, "R1", "   ").andExpect(status().isBadRequest());
    }

    // ---------- processing, missed handling, clearing ----------

    @Test
    void atDeadlineMissingEmployeesAreLocked_messageIsSentOnce_andHistoryIsKept() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        employeeToken("Bob", "bob@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "Fixed the invoice export").andExpect(status().isOk());

        clock.at(2026, 12, 18, 11, 45, 2); // inside the 5s grace window: nothing happens yet
        processing.processDue();
        assertThat(gateway.sent).isEmpty();

        clock.at(2026, 12, 18, 11, 45, 10);
        processing.processDue();

        assertThat(gateway.sent).hasSize(1);
        String message = gateway.sent.get(0);
        assertThat(message).startsWith("Hi good morning ma'am\n@Anagha Ma'am Ma'am\nJava back-End Team Report | Friday | 18/12/2026 |\nReport Time: 9:30 to 11:30")
                .contains("Alice").contains("Fixed the invoice export").contains("Not submitted (1)").contains("Bob");
        assertThat(gateway.lastTo).isEqualTo("917411379828");
        assertThat(gateway.lastType.name()).isEqualTo("PHONE");

        WhatsAppSubmissionLog entry = logFor("R1", "2026-12-18");
        assertThat(entry.getStatus()).isEqualTo(SubmissionStatus.SENT);
        assertThat(entry.getWhatsappMessageIds()).isEqualTo("wamid.TEST1");
        assertThat(entry.isWorkspaceCleared()).isTrue();
        assertThat(entry.getSubmittedCount()).isEqualTo(1);
        assertThat(entry.getMissedCount()).isEqualTo(1);

        // Duplicate prevention: ticking again (also across "restarts") never re-sends.
        processing.processDue();
        clock.advance(Duration.ofMinutes(10));
        processing.processDue();
        assertThat(gateway.sent).hasSize(1);

        // History is permanent; Bob's row is MISSED.
        assertThat(jdbc.queryForObject("select count(*) from employee_reports where status='SUBMITTED'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from employee_reports where status='MISSED'", Integer.class)).isEqualTo(1);

        // Bob cannot submit the missed report later.
        String bob = login("bob@example.com", EMPLOYEE_PASSWORD);
        submit(bob, "R1", "sneaky late report").andExpect(status().isConflict());

        // The active workspace no longer exposes Report 1's content; history still does.
        mvc.perform(bearer(get("/api/reports/workspace"), alice))
                .andExpect(jsonPath("$.timeline[0].code").value("R1"))
                .andExpect(jsonPath("$.timeline[0].state").value("CLOSED"))
                .andExpect(jsonPath("$.timeline[0].reportStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.timeline[0].report").doesNotExist());
        JsonNode history = body(mvc.perform(bearer(get("/api/reports/history"), alice)).andExpect(status().isOk()));
        assertThat(history.get("content").get(0).get("workDescription").asText()).isEqualTo("Fixed the invoice export");
        JsonNode bobHistory = body(mvc.perform(bearer(get("/api/reports/history"), bob)).andExpect(status().isOk()));
        assertThat(bobHistory.get("content").get(0).get("status").asText()).isEqualTo("MISSED");
    }

    @Test
    void databaseRefusesToChangeMissedReportsOrDeleteHistory() throws Exception {
        employeeToken("Bob", "bob@example.com");
        clock.at(2026, 12, 18, 11, 46, 0);
        processing.processDue();

        assertThatThrownBy(() -> jdbc.update("update employee_reports set status='SUBMITTED', work_description='x', submitted_at=now()"))
                .hasMessageContaining("locked");
        assertThatThrownBy(() -> jdbc.update("delete from employee_reports")).hasMessageContaining("permanent");
    }

    @Test
    void employeeCreatedAfterADeadlineIsNotMarkedMissedForIt() throws Exception {
        clock.at(2026, 12, 18, 12, 0, 0);
        employeeToken("Late Joiner", "late@example.com");
        clock.at(2026, 12, 18, 13, 31, 0); // R1 and R2 are over
        processing.processDue();
        // Only periods that closed after the employee was created count (R2 closes 13:30 > 12:00).
        assertThat(jdbc.queryForObject("select count(*) from employee_reports where status='MISSED'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select p.code from employee_reports r join reporting_periods p on p.id=r.period_id", String.class)).isEqualTo("R2");
    }

    @Test
    void noEmployeesMeansNothingIsSent() {
        clock.at(2026, 12, 18, 11, 50, 0);
        processing.processDue();
        assertThat(gateway.sent).isEmpty();
        assertThat(logs.count()).isZero();
    }

    @Test
    void weekendsAndHolidaysProduceNoSubmissions() throws Exception {
        employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 19, 12, 0, 0); // Saturday; the catch-up still covers Friday, which is processed once
        processing.processDue();
        assertThat(logs.findByReportDate(java.time.LocalDate.parse("2026-12-19"))).isEmpty();
    }

    @Test
    void downtimeIsCaughtUpOnRestart_everyMissedPeriodIsDeliveredExactlyOnce() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "work before the outage").andExpect(status().isOk());

        // The application was down all day; it restarts on Monday morning.
        clock.at(2026, 12, 21, 9, 40, 0);
        processing.processDue();

        assertThat(gateway.sent).hasSize(4);
        assertThat(gateway.sent.get(0)).contains("Report Time: 9:30 to 11:30").contains("work before the outage");
        assertThat(gateway.sent.get(1)).contains("Report Time: 11:30 to 1:00").contains("Not submitted (1)");

        processing.processDue();
        assertThat(gateway.sent).hasSize(4);
        assertThat(logs.count()).isEqualTo(4);
    }

    // ---------- WhatsApp failure handling ----------

    @Test
    void failedDeliveriesAreRetriedWithBackoff_andNeverDuplicated() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "work").andExpect(status().isOk());
        gateway.failuresRemaining.set(2);

        clock.at(2026, 12, 18, 11, 45, 10);
        processing.processDue(); // attempt 1 fails -> retry in 60s
        WhatsAppSubmissionLog entry = logFor("R1", "2026-12-18");
        assertThat(entry.getStatus()).isEqualTo(SubmissionStatus.FAILED);
        assertThat(entry.getAttempts()).isEqualTo(1);
        assertThat(entry.getLastError()).contains("simulated");
        assertThat(entry.getNextAttemptAt()).isEqualTo(clock.instant().plusSeconds(60));

        clock.advance(Duration.ofSeconds(30));
        processing.processDue(); // not due yet
        assertThat(logFor("R1", "2026-12-18").getAttempts()).isEqualTo(1);

        clock.advance(Duration.ofSeconds(31));
        processing.processDue(); // attempt 2 fails -> retry in 120s
        entry = logFor("R1", "2026-12-18");
        assertThat(entry.getAttempts()).isEqualTo(2);
        assertThat(entry.getNextAttemptAt()).isEqualTo(clock.instant().plusSeconds(120));

        clock.advance(Duration.ofSeconds(121));
        processing.processDue(); // attempt 3 succeeds
        entry = logFor("R1", "2026-12-18");
        assertThat(entry.getStatus()).isEqualTo(SubmissionStatus.SENT);
        assertThat(entry.getAttempts()).isEqualTo(3);
        assertThat(entry.getLastError()).isNull();
        assertThat(gateway.sent).hasSize(1);

        Integer logged = jdbc.queryForObject("select count(*) from whatsapp_delivery_attempts where submission_log_id = ?", Integer.class, entry.getId());
        assertThat(logged).isEqualTo(3);
    }

    @Test
    void afterTheRetryBudgetIsUsedTheSubmissionIsExhausted_andAdminCanRetryButNeverResendASentOne() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "work").andExpect(status().isOk());
        gateway.alwaysFail = true;

        clock.at(2026, 12, 18, 11, 45, 10);
        for (int i = 0; i < 3; i++) {
            processing.processDue();
            clock.advance(Duration.ofMinutes(10));
        }
        WhatsAppSubmissionLog entry = logFor("R1", "2026-12-18");
        assertThat(entry.getStatus()).isEqualTo(SubmissionStatus.EXHAUSTED);
        assertThat(entry.getAttempts()).isEqualTo(3);
        assertThat(entry.isWorkspaceCleared()).isFalse(); // never claims success

        processing.processDue();
        assertThat(logFor("R1", "2026-12-18").getAttempts()).isEqualTo(3); // exhausted stays put

        gateway.alwaysFail = false;
        mvc.perform(bearer(post("/api/admin/whatsapp/submissions/" + entry.getId() + "/retry"), adminToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FAILED"));
        processing.processDue();
        assertThat(logFor("R1", "2026-12-18").getStatus()).isEqualTo(SubmissionStatus.SENT);
        assertThat(gateway.sent).hasSize(1);

        mvc.perform(bearer(post("/api/admin/whatsapp/submissions/" + entry.getId() + "/retry"), adminToken()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_RETRYABLE"));
    }

    @Test
    void employeesCannotTriggerOrReadWhatsAppSubmissions() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(get("/api/admin/whatsapp/submissions"), alice)).andExpect(status().isForbidden());
        mvc.perform(bearer(post("/api/admin/whatsapp/submissions/1/retry"), alice)).andExpect(status().isForbidden());
    }

    // ---------- admin views ----------

    @Test
    void adminDashboardAndFilteredHistory() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        employeeToken("Bob", "bob@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "dashboard work").andExpect(status().isOk());

        mvc.perform(bearer(get("/api/admin/dashboard"), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees").value(2))
                .andExpect(jsonPath("$.submittedReports").value(1))
                .andExpect(jsonPath("$.missedReports").value(0))
                .andExpect(jsonPath("$.pendingReports").value(7)) // 4 periods x 2 employees - 1 submitted
                .andExpect(jsonPath("$.currentPeriods[0].code").value("R1"))
                .andExpect(jsonPath("$.nextSubmission.code").value("R1"))
                .andExpect(jsonPath("$.workingDay").value(true));

        clock.at(2026, 12, 18, 11, 46, 0);
        processing.processDue();

        mvc.perform(bearer(get("/api/admin/dashboard"), adminToken()))
                .andExpect(jsonPath("$.missedReports").value(1))
                .andExpect(jsonPath("$.todaySubmissions[0].status").value("SENT"))
                .andExpect(jsonPath("$.nextSubmission.code").value("R2"));

        JsonNode missedOnly = body(mvc.perform(bearer(get("/api/admin/reports").param("status", "MISSED")
                .param("from", "2026-12-18").param("to", "2026-12-18"), adminToken())).andExpect(status().isOk()));
        assertThat(missedOnly.get("content")).hasSize(1);
        assertThat(missedOnly.get("content").get(0).get("employeeName").asText()).isEqualTo("Bob");
        assertThat(missedOnly.get("content").get(0).get("whatsappStatus").asText()).isEqualTo("SENT");

        long r2 = periods.findByCode("R2").orElseThrow().getId();
        JsonNode none = body(mvc.perform(bearer(get("/api/admin/reports").param("periodId", String.valueOf(r2)), adminToken()))
                .andExpect(status().isOk()));
        assertThat(none.get("content")).isEmpty();

        JsonNode otherDay = body(mvc.perform(bearer(get("/api/admin/reports").param("from", "2026-12-17").param("to", "2026-12-17"), adminToken()))
                .andExpect(status().isOk()));
        assertThat(otherDay.get("content")).isEmpty();
    }
}
