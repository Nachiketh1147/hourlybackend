package com.acme.workreport.it;

import com.acme.workreport.domain.ReportingPeriod;
import com.acme.workreport.service.PeriodProcessingService;
import com.acme.workreport.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReportTimingsIT extends AbstractIntegrationTest {

    @Autowired PeriodProcessingService processing;

    /** Builds a request for all four reports from "start,end,lock" triples. */
    private String timings(String r1, String r2, String r3, String r4) throws Exception {
        List<Map<String, Object>> items = new ArrayList<>();
        String[] triples = {r1, r2, r3, r4};
        List<ReportingPeriod> all = periods.findAllByOrderBySortOrderAsc();
        for (int i = 0; i < 4; i++) {
            String[] t = triples[i].split(",");
            items.add(Map.of("id", all.get(i).getId(), "workStart", t[0], "workEnd", t[1], "submissionTime", t[2]));
        }
        return json.writeValueAsString(Map.of("periods", items));
    }

    private static final String R2 = "11:30,13:00,13:30", R3 = "14:00,16:00,16:15", R4 = "16:00,18:00,18:10";

    @Test
    void adminCanChangeTimings_andTheNewLockTimeIsEnforced() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);

        mvc.perform(bearer(put("/api/admin/periods"), adminToken()).contentType("application/json")
                        .content(timings("09:30,11:30,12:00", R2.replace("11:30,", "12:00,"), R3, R4)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].submissionTime").value("12:00:00"));

        clock.at(2026, 12, 18, 11, 50, 0); // would have been locked under the old 11:45 deadline
        submit(alice, "R1", "still allowed").andExpect(status().isOk());
        clock.at(2026, 12, 18, 12, 0, 0);
        submit(alice, "R1", "locked now").andExpect(status().isConflict());
    }

    @Test
    void invalidTimingsAreRejected() throws Exception {
        String admin = adminToken();
        mvc.perform(bearer(put("/api/admin/periods"), admin).contentType("application/json")
                        .content(timings("11:30,09:30,11:45", R2, R3, R4)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIMES"));
        mvc.perform(bearer(put("/api/admin/periods"), admin).contentType("application/json")
                        .content(timings("09:30,11:30,11:00", R2, R3, R4)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIMES"));
        mvc.perform(bearer(put("/api/admin/periods"), admin).contentType("application/json")
                        .content(timings("09:30,11:30,11:45", "09:00,13:00,13:30", R3, R4)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TIMES"));
    }

    @Test
    void aReportThatAlreadyLockedTodayCanNeverBeReopenedByAnEdit() throws Exception {
        clock.at(2026, 12, 18, 13, 0, 0); // Report 1 locked at 11:45
        mvc.perform(bearer(put("/api/admin/periods"), adminToken()).contentType("application/json")
                        .content(timings("09:30,11:30,13:15", R2, R3, R4)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("WOULD_REOPEN"));
        // Moving a locked report to an earlier lock time is fine: it stays locked.
        mvc.perform(bearer(put("/api/admin/periods"), adminToken()).contentType("application/json")
                        .content(timings("09:30,11:30,11:40", R2, R3, R4)))
                .andExpect(status().isOk());
    }

    @Test
    void aLockTimeThatHasAlreadyPassedCannotBeSetForARunningReport() throws Exception {
        clock.at(2026, 12, 18, 10, 0, 0);
        mvc.perform(bearer(put("/api/admin/periods"), adminToken()).contentType("application/json")
                        .content(timings("09:30,09:45,09:50", R2, R3, R4)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TIME_PASSED"));
    }

    @Test
    void afterHoursChangesApplyFromTheNextMorning() throws Exception {
        clock.at(2026, 12, 18, 19, 0, 0);
        mvc.perform(bearer(put("/api/admin/periods"), adminToken()).contentType("application/json")
                        .content(timings("10:00,12:00,12:15", "12:15,13:30,14:00", "14:30,16:30,16:45", "16:45,18:30,18:40")))
                .andExpect(status().isOk());
        mvc.perform(bearer(get("/api/periods"), adminToken()))
                .andExpect(jsonPath("$[0].workStart").value("10:00:00"))
                .andExpect(jsonPath("$[3].submissionTime").value("18:40:00"));
    }

    @Test
    void employeesCannotChangeTimings() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(put("/api/admin/periods"), alice).contentType("application/json")
                .content(timings("09:30,11:30,11:45", R2, R3, R4))).andExpect(status().isForbidden());
    }

    @Test
    void adminCanCopyTheSentMessage() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "Copy me").andExpect(status().isOk());
        clock.at(2026, 12, 18, 11, 45, 10);
        processing.processDue();
        long id = jdbc.queryForObject("select id from whatsapp_submission_logs", Long.class);
        String text = body(mvc.perform(bearer(get("/api/admin/whatsapp/submissions/" + id + "/message"), adminToken()))
                .andExpect(status().isOk())).get("text").asText();
        assertThat(text).startsWith("Hi good morning ma'am").contains("Copy me");
        assertThat(text).isEqualTo(gateway.sent.get(0));
    }
}
