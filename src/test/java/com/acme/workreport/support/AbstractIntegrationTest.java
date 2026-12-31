package com.acme.workreport.support;

import com.acme.workreport.domain.Role;
import com.acme.workreport.domain.UserAccount;
import com.acme.workreport.repository.ReportingPeriodRepository;
import com.acme.workreport.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestBeans.class)
public abstract class AbstractIntegrationTest {

    public static final String ADMIN_EMAIL = "admin@example.com";
    public static final String ADMIN_PASSWORD = "AdminPass12345";
    public static final String EMPLOYEE_PASSWORD = "Welcome12345";

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
        r.add("app.security.jwt-secret", () -> "test-secret-test-secret-test-secret-123456");
        r.add("app.bootstrap.admin-email", () -> ADMIN_EMAIL);
        r.add("app.bootstrap.admin-password", () -> ADMIN_PASSWORD);
        r.add("app.whatsapp.max-attempts", () -> "3");
        r.add("app.whatsapp.initial-backoff-seconds", () -> "60");
        // The real scheduler stays idle in tests; tests call processDue() themselves at controlled times.
        r.add("app.schedule.poll-interval-ms", () -> "3600000");
        r.add("app.schedule.initial-delay-ms", () -> "3600000");
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MutableClock clock;
    @Autowired protected FakeWhatsAppGateway gateway;
    @Autowired protected UserAccountRepository accounts;
    @Autowired protected ReportingPeriodRepository periods;
    @Autowired protected PasswordEncoder encoder;

    @BeforeEach
    void resetState() {
        jdbc.execute("truncate table whatsapp_delivery_attempts, whatsapp_submission_logs, employee_reports, "
                + "user_accounts, employees restart identity cascade");
        UserAccount admin = new UserAccount();
        admin.setEmail(ADMIN_EMAIL);
        admin.setPasswordHash(encoder.encode(ADMIN_PASSWORD));
        admin.setRole(Role.ADMIN);
        accounts.save(admin);
        jdbc.update("update whatsapp_settings set recipient_type = 'PHONE', recipient = '917411379828', addressee = ?, team_name = ?",
                "@Anagha Ma'am Ma'am", "Java back-End Team");
        jdbc.update("update reporting_periods set work_start='09:30', work_end='11:30', submission_time='11:45' where code='R1'");
        jdbc.update("update reporting_periods set work_start='11:30', work_end='13:00', submission_time='13:30' where code='R2'");
        jdbc.update("update reporting_periods set work_start='14:00', work_end='16:00', submission_time='16:15' where code='R3'");
        jdbc.update("update reporting_periods set work_start='16:00', work_end='18:00', submission_time='18:10' where code='R4'");
        gateway.reset();
        clock.at(2026, 12, 18, 9, 35, 0); // Friday, Report 1 open
    }

    protected String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected String login(String email, String password) throws Exception {
        String body = json.writeValueAsString(java.util.Map.of("email", email, "password", password));
        String res = mvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("token").asText();
    }

    /** Creates an employee as admin, completes the forced password change and returns the employee's token. */
    protected String employeeToken(String name, String email) throws Exception {
        String admin = adminToken();
        String body = json.writeValueAsString(java.util.Map.of("name", name, "email", email));
        String res = mvc.perform(post("/api/admin/employees").header("Authorization", "Bearer " + admin)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String temp = json.readTree(res).get("temporaryPassword").asText();
        String first = login(email, temp);
        String change = json.writeValueAsString(java.util.Map.of("currentPassword", temp, "newPassword", EMPLOYEE_PASSWORD));
        mvc.perform(post("/api/auth/change-password").header("Authorization", "Bearer " + first)
                .contentType("application/json").content(change)).andExpect(status().isNoContent());
        return login(email, EMPLOYEE_PASSWORD);
    }

    protected ResultActions submit(String token, String periodCode, String text) throws Exception {
        long periodId = periods.findByCode(periodCode).orElseThrow().getId();
        return mvc.perform(post("/api/reports").header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content(json.writeValueAsString(java.util.Map.of("periodId", periodId, "workDescription", text))));
    }

    protected MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    protected JsonNode body(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
