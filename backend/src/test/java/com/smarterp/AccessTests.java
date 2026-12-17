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
    @Transactional
    void receiveAndCompareInvoice() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        String auth = login("admin");
        for (String type : new String[]{"warehouses","skus","partners"}) {
            mvc.perform(post("/api/erp/catalog/"+type).header("Authorization",auth)
                    .contentType("application/json").content("{\"code\":\"INVTEST\",\"name\":\"测试\"}"))
                    .andExpect(status().isOk());
        }
        mvc.perform(post("/api/erp/orders").header("Authorization",auth).contentType("application/json").content("""
                {"doc":"D01","kind":"BUY","wh":"INVTEST","partner":"INVTEST","sku":"INVTEST","qty":"100","price":"100.00"}
                """)).andExpect(status().isOk());
        mvc.perform(post("/api/erp/orders/D01/post").header("Authorization",auth).contentType("application/json")
                .content("{\"ref\":\"I01\",\"qty\":\"95\"}")).andExpect(status().isConflict());
        mvc.perform(post("/api/erp/batches/D01/approve").header("Authorization",auth)).andExpect(status().isOk());
        mvc.perform(post("/api/erp/orders/D01/post").header("Authorization",auth).contentType("application/json")
                .content("{\"ref\":\"I01\",\"qty\":\"95\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/erp/invoices").header("Authorization",auth).contentType("application/json")
                .content("{\"invoice\":\"B01\",\"doc\":\"D01\",\"billed\":100,\"price\":100}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/erp/reconciliation").header("Authorization",auth))
                .andExpect(status().isOk()).andExpect(content().string(containsString("MISMATCH")))
                .andExpect(content().string(containsString("500.00")));
    }

    @Test
    @Transactional
    void credentialsAreRevoked() throws Exception {
        String admin = login("admin");
        var created = mvc.perform(post("/api/users").header("Authorization", admin)
                .contentType("application/json").content(body("staff02"))).andReturn().getResponse();
        long id = json.readTree(created.getContentAsByteArray()).at("/data/id").asLong();
        String staff = login("staff02");
        String replacement = "{\"next\":\"changed-test-002\"}";
        mvc.perform(put("/api/users/{id}/password",id).header("Authorization",staff)
                .contentType("application/json").content(replacement)).andExpect(status().isForbidden());
        mvc.perform(put("/api/users/{id}/password",id).header("Authorization",admin)
                .contentType("application/json").content(replacement)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization",staff)).andExpect(status().isUnauthorized());
        String change = "{\"current\":\"local-test-only-001\",\"next\":\"changed-test-003\"}";
        mvc.perform(put("/api/auth/password").header("Authorization",admin)
                .contentType("application/json").content(change.replace("001","000"))).andExpect(status().isBadRequest());
        mvc.perform(put("/api/auth/password").header("Authorization",admin)
                .contentType("application/json").content(change)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization",admin)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json").content(body("admin")))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(body("admin").replace("local-test-only-001","changed-test-003"))).andExpect(status().isOk());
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
        mvc.perform(get("/api/erp/reports/stock").header("Authorization",staff)).andExpect(status().isOk());
        mvc.perform(post("/api/erp/catalog/skus").header("Authorization",staff).contentType("application/json")
                .content("{\"code\":\"X\",\"name\":\"x\"}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/erp/reconciliation").header("Authorization",staff)).andExpect(status().isForbidden());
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
