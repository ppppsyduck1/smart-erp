package com.smarterp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@AutoConfigureMockMvc
class SmartErpApplicationTests {
    @Test
    void calculationReturnsJsonAndRejectsZero(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/purchase/calculate").param("productName","鼠标")
                        .param("price","50000").param("quantity","50000"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalAmount").value(2500000000L));
        mvc.perform(get("/purchase/calculate").param("productName","鼠标")
                        .param("price","0").param("quantity","1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void healthReportsUp(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @Transactional
    void warehouseCodeMustBeUnique(@Autowired JdbcTemplate jdbc) {
        String insert = "INSERT INTO erp_warehouse(code, name) VALUES (?, ?)";
        jdbc.update(insert, "WH01", "主仓");
        assertThrows(DuplicateKeyException.class, () -> jdbc.update(insert, "WH01", "备用仓"));
    }
}
