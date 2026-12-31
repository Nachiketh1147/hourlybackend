package com.acme.workreport.it;

import com.acme.workreport.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LiveTrackingIT extends AbstractIntegrationTest {

    @org.springframework.beans.factory.annotation.Autowired
    com.acme.workreport.service.PeriodProcessingService processing;

    @Test
    void periodsExposeTheirTimingsAndDeliveryStatus() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "work").andExpect(status().isOk());
        clock.at(2026, 12, 18, 11, 46, 0);
        processing.processDue();
        mvc.perform(bearer(get("/api/admin/live"), adminToken()))
                .andExpect(jsonPath("$.periods[0].workStart").value("09:30:00"))
                .andExpect(jsonPath("$.periods[0].workEnd").value("11:30:00"))
                .andExpect(jsonPath("$.periods[0].whatsappStatus").value("SENT"))
                .andExpect(jsonPath("$.periods[0].whatsappSentAt").exists())
                .andExpect(jsonPath("$.periods[1].whatsappStatus").doesNotExist());
    }

    @Test
    void boardFollowsSubmissionsAndDeadlinesInRealTime() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        employeeToken("Bob", "bob@example.com");
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "Reviewed the release checklist").andExpect(status().isOk());

        mvc.perform(bearer(get("/api/admin/live"), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periods[0].state").value("OPEN"))
                .andExpect(jsonPath("$.periods[0].submitted").value(1))
                .andExpect(jsonPath("$.periods[0].pending").value(1))
                .andExpect(jsonPath("$.periods[1].state").value("UPCOMING"))
                .andExpect(jsonPath("$.employees[0].name").value("Alice"))
                .andExpect(jsonPath("$.employees[0].cells[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.employees[0].cells[0].workDescription").value("Reviewed the release checklist"))
                .andExpect(jsonPath("$.employees[1].cells[0].status").value("PENDING"));

        // 11:45:01 - Report 1 is locked and Bob is already shown as missed, before the scheduler even runs.
        clock.at(2026, 12, 18, 11, 45, 1);
        mvc.perform(bearer(get("/api/admin/live"), adminToken()))
                .andExpect(jsonPath("$.periods[0].state").value("CLOSED"))
                .andExpect(jsonPath("$.periods[0].missed").value(1))
                .andExpect(jsonPath("$.periods[1].state").value("OPEN"))
                .andExpect(jsonPath("$.employees[1].cells[0].status").value("MISSED"))
                .andExpect(jsonPath("$.employees[1].cells[1].status").value("PENDING"));
    }

    @Test
    void onlyAdminsCanSeeTheLiveBoard() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(get("/api/admin/live"), alice)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/live")).andExpect(status().isUnauthorized());
    }

    @Test
    void serverTimeEndpointReportsTheLiveClockInIndiaTime() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        clock.at(2026, 12, 18, 11, 38, 5);
        mvc.perform(bearer(get("/api/time"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.serverTime").value("2026-12-18T06:08:05Z"));
        mvc.perform(get("/api/time")).andExpect(status().isOk()); // public: the home page shows the live clock
    }
}
