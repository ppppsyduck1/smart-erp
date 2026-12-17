package com.smarterp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AccessTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String body(String name) {
        return "{\"username\":\"" + name + "\",\"password\":\"local-test-only-001\"}";
    }

    private String login(String name) throws Exception {
        var response = mvc.perform(post("/api/auth/login").contentType("application/json").content(body(name)))
                .andExpect(status().isOk()).andReturn().getResponse();
        return "Bearer " + json.readTree(response.getContentAsByteArray()).at("/data/token").asText();
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/api/auth/login").contentType("application/json").content(body("admin").replace("001", "002")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void roleChangesApplyToExistingTokens() throws Exception {
        String admin = login("admin");
        var created = mvc.perform(post("/api/users").header("Authorization", admin)
                        .contentType("application/json").content(body("staff01")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.roleCode").value("STAFF"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist()).andReturn().getResponse();
        long id = json.readTree(created.getContentAsByteArray()).at("/data/id").asLong();
        mvc.perform(post("/api/users").header("Authorization", admin).contentType("application/json").content(body("staff01")))
                .andExpect(status().isConflict());
        String staff = login("staff01");
        mvc.perform(put("/api/users/{id}/role", id).header("Authorization", staff)
                .contentType("application/json").content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/api/auth/me").header("Authorization", staff))
                .andExpect(jsonPath("$.data.permissions[0]").value("warehouse:read"));
        mvc.perform(get("/api/users").header("Authorization", staff)).andExpect(status().isForbidden());
        mvc.perform(put("/api/users/{id}/role", id).header("Authorization", admin)
                .contentType("application/json").content("{\"role\":\"ADMIN\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/users").header("Authorization", staff)).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("password"))));
        mvc.perform(put("/api/users/{id}/role", id).header("Authorization", admin)
                .contentType("application/json").content("{\"role\":\"STAFF\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/users").header("Authorization", staff)).andExpect(status().isForbidden());
    }
}
