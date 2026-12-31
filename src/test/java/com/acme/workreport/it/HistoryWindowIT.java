package com.acme.workreport.it;

import com.acme.workreport.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HistoryWindowIT extends AbstractIntegrationTest {

    private void insertReport(long employeeId, long periodId, String date, String text) {
        jdbc.update("insert into employee_reports (employee_id, period_id, report_date, status, work_description, submitted_at) "
                + "values (?, ?, cast(? as date), 'SUBMITTED', ?, now())", employeeId, periodId, date, text);
    }

    @Test
    void onlyTheLastSevenDaysAreVisibleToEmployeesAndAdmin() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        long emp = jdbc.queryForObject("select id from employees", Long.class);
        long r1 = periods.findByCode("R1").orElseThrow().getId();
        // Today is Fri 18 Dec: the window is 12 Dec to 18 Dec.
        insertReport(emp, r1, "2026-12-11", "eight days ago, hidden");
        insertReport(emp, r1, "2026-12-12", "oldest visible day");
        insertReport(emp, r1, "2026-12-17", "yesterday");

        JsonNode mine = body(mvc.perform(bearer(get("/api/reports/history"), alice)).andExpect(status().isOk()));
        assertThat(mine.get("content")).hasSize(2);
        assertThat(mine.get("content").findValuesAsText("workDescription")).containsExactlyInAnyOrder("oldest visible day", "yesterday");

        // Asking for older dates explicitly does not get around the window.
        JsonNode asked = body(mvc.perform(bearer(get("/api/reports/history").param("from", "2026-01-01"), alice)).andExpect(status().isOk()));
        assertThat(asked.get("content")).hasSize(2);

        JsonNode admin = body(mvc.perform(bearer(get("/api/admin/reports").param("from", "2026-01-01"), adminToken())).andExpect(status().isOk()));
        assertThat(admin.get("content").findValuesAsText("workDescription")).doesNotContain("eight days ago, hidden");
    }
}
