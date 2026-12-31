package com.acme.workreport.it;

import com.acme.workreport.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthAndPrivacyIT extends AbstractIntegrationTest {

    @Test
    void adminCreatesEmployee_employeeMustChangeTemporaryPasswordBeforeReporting() throws Exception {
        String admin = adminToken();
        String res = mvc.perform(bearer(post("/api/admin/employees"), admin).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "Alice", "email", "Alice@Example.com"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employee.email").value("alice@example.com"))
                .andReturn().getResponse().getContentAsString();
        String temp = json.readTree(res).get("temporaryPassword").asText();

        String token = login("alice@example.com", temp);
        mvc.perform(bearer(get("/api/reports/workspace"), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        mvc.perform(bearer(post("/api/auth/change-password"), token).contentType("application/json")
                .content(json.writeValueAsString(Map.of("currentPassword", temp, "newPassword", EMPLOYEE_PASSWORD))))
                .andExpect(status().isNoContent());

        String fresh = login("alice@example.com", EMPLOYEE_PASSWORD);
        mvc.perform(bearer(get("/api/reports/workspace"), fresh)).andExpect(status().isOk());
    }

    @Test
    void everyNewEmployeeStartsWithTheDefaultPassword() throws Exception {
        String admin = adminToken();
        for (String email : new String[]{"one@example.com", "two@example.com"}) {
            mvc.perform(bearer(post("/api/admin/employees"), admin).contentType("application/json")
                            .content(json.writeValueAsString(Map.of("name", "Emp", "email", email))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.temporaryPassword").value("12345678"));
            login(email, "12345678");
        }
    }

    @Test
    void eachSignInDoorOnlyAcceptsItsOwnRole() throws Exception {
        employeeToken("Alice", "alice@example.com");
        String asAdminDoor = json.writeValueAsString(Map.of("email", "alice@example.com", "password", EMPLOYEE_PASSWORD, "role", "ADMIN"));
        mvc.perform(post("/api/auth/login").contentType("application/json").content(asAdminDoor)).andExpect(status().isUnauthorized());
        String adminAtEmployeeDoor = json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASSWORD, "role", "EMPLOYEE"));
        mvc.perform(post("/api/auth/login").contentType("application/json").content(adminAtEmployeeDoor)).andExpect(status().isUnauthorized());
        String adminOk = json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASSWORD, "role", "ADMIN"));
        mvc.perform(post("/api/auth/login").contentType("application/json").content(adminOk)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        String employeeOk = json.writeValueAsString(Map.of("email", "alice@example.com", "password", EMPLOYEE_PASSWORD, "role", "EMPLOYEE"));
        mvc.perform(post("/api/auth/login").contentType("application/json").content(employeeOk)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("EMPLOYEE"));
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(post("/api/admin/employees"), adminToken()).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "Other", "email", "ALICE@example.com"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_IN_USE"));
    }

    @Test
    void invalidEmployeeInputIsRejectedWithFieldErrors() throws Exception {
        mvc.perform(bearer(post("/api/admin/employees"), adminToken()).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", " ", "email", "not-an-email"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void wrongPasswordIsRejectedAndRepeatedFailuresAreThrottled() throws Exception {
        employeeToken("Throttle", "throttle@example.com");
        String bad = json.writeValueAsString(Map.of("email", "throttle@example.com", "password", "WrongPassword1"));
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType("application/json").content(bad))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType("application/json").content(bad))
                .andExpect(status().isTooManyRequests());
        // Even the right password is refused while locked.
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content(json.writeValueAsString(Map.of("email", "throttle@example.com", "password", EMPLOYEE_PASSWORD))))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/reports/workspace")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/employees")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void employeeCannotUseAdminEndpoints() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        mvc.perform(bearer(get("/api/admin/employees"), alice)).andExpect(status().isForbidden());
        mvc.perform(bearer(get("/api/admin/reports"), alice)).andExpect(status().isForbidden());
        mvc.perform(bearer(get("/api/admin/dashboard"), alice)).andExpect(status().isForbidden());
        mvc.perform(bearer(post("/api/admin/employees"), alice).contentType("application/json")
                .content(json.writeValueAsString(Map.of("name", "X", "email", "x@example.com")))).andExpect(status().isForbidden());
        mvc.perform(bearer(delete("/api/admin/employees/1"), alice)).andExpect(status().isForbidden());
    }

    @Test
    void adminCannotUseEmployeeReportEndpoints() throws Exception {
        mvc.perform(bearer(get("/api/reports/workspace"), adminToken())).andExpect(status().isForbidden());
    }

    @Test
    void employeesOnlySeeTheirOwnReports_andAdminSeesAll() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        String bob = employeeToken("Bob", "bob@example.com");
        submit(alice, "R1", "Alice private work").andExpect(status().isOk());
        submit(bob, "R1", "Bob private work").andExpect(status().isOk());

        JsonNode aliceHistory = body(mvc.perform(bearer(get("/api/reports/history"), alice)).andExpect(status().isOk()));
        assertThat(aliceHistory.get("content")).hasSize(1);
        assertThat(aliceHistory.get("content").get(0).get("workDescription").asText()).isEqualTo("Alice private work");

        // Trying to ask for Bob's rows by id has no effect: the employee comes from the token.
        long bobId = jdbc.queryForObject("select id from employees where email = 'bob@example.com'", Long.class);
        JsonNode attempt = body(mvc.perform(bearer(get("/api/reports/history").param("employeeId", String.valueOf(bobId)), alice))
                .andExpect(status().isOk()));
        assertThat(attempt.get("content")).hasSize(1);
        assertThat(attempt.get("content").get(0).get("employeeEmail").asText()).isEqualTo("alice@example.com");

        JsonNode all = body(mvc.perform(bearer(get("/api/admin/reports"), adminToken())).andExpect(status().isOk()));
        assertThat(all.get("content")).hasSize(2);
        JsonNode onlyBob = body(mvc.perform(bearer(get("/api/admin/reports").param("employeeId", String.valueOf(bobId)), adminToken()))
                .andExpect(status().isOk()));
        assertThat(onlyBob.get("content")).hasSize(1);
    }

    @Test
    void deactivatedEmployeeLosesAccessImmediately_andCanBeReactivated() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        long id = jdbc.queryForObject("select id from employees where email = 'alice@example.com'", Long.class);

        mvc.perform(bearer(patch("/api/admin/employees/" + id + "/active"), adminToken()).contentType("application/json")
                .content("{\"active\":false}")).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        // Existing token no longer works for reporting, and a new login is refused.
        submit(alice, "R1", "still here?").andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", "alice@example.com", "password", EMPLOYEE_PASSWORD))))
                .andExpect(status().isUnauthorized());

        mvc.perform(bearer(patch("/api/admin/employees/" + id + "/active"), adminToken()).contentType("application/json")
                .content("{\"active\":true}")).andExpect(status().isOk());
        submit(login("alice@example.com", EMPLOYEE_PASSWORD), "R1", "back").andExpect(status().isOk());
    }

    @Test
    void deletingEmployeeKeepsHistoryAndFreesTheEmail() throws Exception {
        String alice = employeeToken("Alice", "alice@example.com");
        submit(alice, "R1", "kept forever").andExpect(status().isOk());
        long id = jdbc.queryForObject("select id from employees where email = 'alice@example.com'", Long.class);

        mvc.perform(bearer(delete("/api/admin/employees/" + id), adminToken())).andExpect(status().isNoContent());

        mvc.perform(bearer(get("/api/admin/employees"), adminToken())).andExpect(jsonPath("$.length()").value(0));
        JsonNode all = body(mvc.perform(bearer(get("/api/admin/reports"), adminToken())).andExpect(status().isOk()));
        assertThat(all.get("content")).hasSize(1);
        assertThat(all.get("content").get(0).get("workDescription").asText()).isEqualTo("kept forever");

        // The deleted employee's login is gone, so even a still-valid token is refused.
        submit(alice, "R1", "ghost").andExpect(status().isUnauthorized());
        employeeToken("Alice Again", "alice@example.com"); // email can be reused for a new employee
    }

    @Test
    void employeeUpdateChangesLoginEmail() throws Exception {
        employeeToken("Alice", "alice@example.com");
        long id = jdbc.queryForObject("select id from employees where email = 'alice@example.com'", Long.class);
        mvc.perform(bearer(put("/api/admin/employees/" + id), adminToken()).contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "Alice B", "email", "alice.b@example.com"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Alice B"));
        login("alice.b@example.com", EMPLOYEE_PASSWORD);
    }
}
