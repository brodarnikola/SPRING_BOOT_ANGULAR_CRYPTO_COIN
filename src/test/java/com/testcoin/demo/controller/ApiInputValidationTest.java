package com.testcoin.demo.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ApiInputValidationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/exchange-rates?dateFrom=not-a-date&dateTo=2026-01-31",
            "/exchange-rates?dateFrom=2026-02-30&dateTo=2026-03-31",
            "/exchange-rates?dateFrom=&dateTo=2026-01-31",
            "/exchange-rates?dateTo=2026-01-31",
            "/exchange-rates?dateFrom=2026-02-01&dateTo=2026-01-01",
            "/exchange-rates-paginated?dateFrom=not-a-date&dateTo=2026-01-31&page=0&size=30",
            "/exchange-rates-paginated?dateFrom=2026-02-01&dateTo=2026-01-01&page=0&size=30",
            "/exchange-rates-paginated?dateFrom=2026-01-01&dateTo=2026-01-31&page=-1&size=30",
            "/exchange-rates-paginated?dateFrom=2026-01-01&dateTo=2026-01-31&page=0&size=0",
            "/exchange-rates-paginated?dateFrom=2026-01-01&dateTo=2026-01-31&page=0&size=101",
            "/exchange-rates-paginated?dateFrom=2026-01-01&dateTo=2026-01-31&page=2147483647&size=100",
            "/users/abc",
            "/users/0",
            "/wallets?idUser=-1",
            "/wallets/details?idUser=0",
            "/wallets?idUser=abc",
            "/wallets/details"
    })
    void invalidInputReturnsBadRequestProblem(String path) throws Exception {
        mockMvc.perform(get("/api/coin" + path))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void errorNamesTheInvalidParameter() throws Exception {
        mockMvc.perform(get("/api/coin/exchange-rates-paginated")
                        .param("dateFrom", "2026-01-01").param("dateTo", "2026-01-31")
                        .param("page", "0").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("size must be")));
    }

    @Test
    void unknownUserReturnsNotFoundProblem() throws Exception {
        mockMvc.perform(get("/api/coin/users/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void validRequestsStillSucceed() throws Exception {
        String today = LocalDate.now().toString();
        String lastYear = LocalDate.now().minusYears(1).toString();

        mockMvc.perform(get("/api/coin/exchange-rates").param("dateFrom", today).param("dateTo", today))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].excRateDate").value(today));
        mockMvc.perform(get("/api/coin/exchange-rates-paginated")
                        .param("dateFrom", lastYear).param("dateTo", today)
                        .param("page", "0").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(100));
    }
}
