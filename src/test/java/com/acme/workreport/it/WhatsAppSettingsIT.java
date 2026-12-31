package com.acme.workreport.it;

import com.acme.workreport.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WhatsAppSettingsIT extends AbstractIntegrationTest {

    private String body(String type, String recipient) throws Exception {
        return json.writeValueAsString(Map.of("recipientType", type, "recipient", recipient,
                "addressee", "@Anagha Ma'am Ma'am", "teamName", "Java back-End Team"));
    }

    @Test
    void defaultsToTheConfiguredPhoneNumber() throws Exception {
        mvc.perform(bearer(get("/api/admin/settings/whatsapp"), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientType").value("PHONE"))
                .andExpect(jsonPath("$.recipient").value("917411379828"))
                .andExpect(jsonPath("$.addressee").value("@Anagha Ma'am Ma'am"))
                .andExpect(jsonPath("$.teamName").value("Java back-End Team"));
    }

    @Test
    void adminCanEditTheNumber_andTenDigitNumbersGetTheIndiaCode() throws Exception {
        mvc.perform(bearer(put("/api/admin/settings/whatsapp"), adminToken()).contentType("application/json")
                        .content(body("PHONE", "+91 98450-12345")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recipient").value("919845012345"));
        mvc.perform(bearer(put("/api/admin/settings/whatsapp"), adminToken()).contentType("application/json")
                        .content(body("PHONE", "9845012346")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recipient").value("919845012346"));
    }

    @Test
    void invalidNumbersAreRejected() throws Exception {
        mvc.perform(bearer(put("/api/admin/settings/whatsapp"), adminToken()).contentType("application/json")
                        .content(body("PHONE", "12345")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PHONE"));
        mvc.perform(bearer(put("/api/admin/settings/whatsapp"), adminToken()).contentType("application/json")
                        .content(body("PHONE", "abc")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void newNumberIsUsedForTheNextDelivery() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(put("/api/admin/settings/whatsapp"), adminToken()).contentType("application/json")
                .content(body("PHONE", "9845012345"))).andExpect(status().isOk());
        clock.at(2026, 12, 18, 10, 0, 0);
        submit(alice, "R1", "work").andExpect(status().isOk());
        clock.at(2026, 12, 18, 11, 45, 10);
        processing.processDue();
        org.assertj.core.api.Assertions.assertThat(gateway.lastTo).isEqualTo("919845012345");
    }

    @Test
    void employeesCannotReadOrChangeSettings() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(get("/api/admin/settings/whatsapp"), alice)).andExpect(status().isForbidden());
        mvc.perform(bearer(put("/api/admin/settings/whatsapp"), alice).contentType("application/json")
                .content(body("PHONE", "9845012345"))).andExpect(status().isForbidden());
    }

    @org.springframework.beans.factory.annotation.Autowired
    com.acme.workreport.service.PeriodProcessingService processing;
}
