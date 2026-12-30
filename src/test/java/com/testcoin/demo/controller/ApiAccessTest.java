package com.testcoin.demo.controller;

import com.testcoin.demo.model.Role;
import com.testcoin.demo.repository.TUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ApiAccessTest {

    private static final int USER_ID = 2;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private TUserRepository userRepository;

    @ParameterizedTest
    @ValueSource(strings = {
            "/users", "/users/2", "/users/me",
            "/wallets?idUser=2", "/wallets/details?idUser=2", "/wallets/me", "/wallets/me/details",
            "/exchange-rates?dateFrom=2026-01-01&dateTo=2026-01-02",
            "/exchange-rates-paginated?dateFrom=2026-01-01&dateTo=2026-01-02&page=0&size=1",
            "/does-not-exist"
    })
    void everythingRequiresLogin(String path) throws Exception {
        SecuredMockMvc.anonymous(context).perform(get("/api/coin" + path))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    // User 2 may not even read their own data through these, because the ID comes from the client.
    @ParameterizedTest
    @ValueSource(strings = {
            "/users", "/users/1", "/users/2",
            "/wallets?idUser=1", "/wallets?idUser=2", "/wallets/details?idUser=1", "/wallets/details?idUser=2"
    })
    void adminEndpointsRejectNormalUsers(String path) throws Exception {
        SecuredMockMvc.as(context, USER_ID, Role.USER).perform(get("/api/coin" + path))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
        SecuredMockMvc.asAdmin(context).perform(get("/api/coin" + path)).andExpect(status().isOk());
    }

    @Test
    void usersReadOnlyTheirOwnDataThroughMe() throws Exception {
        MockMvc user = SecuredMockMvc.as(context, USER_ID, Role.USER);

        user.perform(get("/api/coin/users/me").param("id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.fullName").value(userRepository.findById(USER_ID).orElseThrow().getFullName()));
        user.perform(get("/api/coin/wallets/me").param("idUser", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(500))
                .andExpect(jsonPath("$[*].idUser", everyItem(is(USER_ID))));
        user.perform(get("/api/coin/wallets/me/details").param("idUser", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wallets.length()").value(500))
                .andExpect(jsonPath("$.wallets[*].idUser", everyItem(is(USER_ID))));
    }

    @Test
    void normalUsersReadExchangeRates() throws Exception {
        SecuredMockMvc.as(context, USER_ID, Role.USER)
                .perform(get("/api/coin/exchange-rates?dateFrom=2026-01-01&dateTo=2026-01-02"))
                .andExpect(status().isOk());
    }

    @Test
    void preflightWorksWithoutLogin() throws Exception {
        SecuredMockMvc.anonymous(context).perform(options("/api/coin/users")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void requestsOverTheLimitAreRejectedPerAddress() throws Exception {
        MockMvc client = SecuredMockMvc.anonymous(context);
        for (int i = 0; i < 40; i++) {
            client.perform(post("/api/coin/auth/logout").header("X-Forwarded-For", "10.0.0." + i))
                    .andExpect(status().isNoContent());
        }

        client.perform(post("/api/coin/auth/logout").header("X-Forwarded-For", "10.0.0.99")
                        .header("Origin", "http://localhost:4200"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429));
        SecuredMockMvc.anonymous(context).perform(post("/api/coin/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void newAccountsDoNotResetTheLimitOnAuthEndpoints() throws Exception {
        MockMvc client = SecuredMockMvc.anonymous(context);
        for (int i = 0; i < 40; i++) {
            client.perform(post("/api/coin/auth/logout").header("Authorization", SecuredMockMvc.bearer(context, 3_000_000 + i, Role.USER)))
                    .andExpect(status().isNoContent());
        }

        client.perform(post("/api/coin/auth/logout").header("Authorization", SecuredMockMvc.bearer(context, 3_000_040, Role.USER)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void requestsWithInvalidTokenAreLimitedPerAddress() throws Exception {
        MockMvc client = SecuredMockMvc.anonymous(context);
        for (int i = 0; i < 40; i++) {
            client.perform(get("/api/coin/users/me").header("Authorization", "Bearer a.b.c"))
                    .andExpect(status().isUnauthorized());
        }

        client.perform(get("/api/coin/users/me").header("Authorization", "Bearer a.b.c"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void angularCanReadErrorsAndRetryAfter() throws Exception {
        MockMvc user = SecuredMockMvc.as(context, 2_000_010, Role.USER);
        String origin = "http://localhost:4200";

        SecuredMockMvc.anonymous(context).perform(get("/api/coin/users").header("Origin", origin))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Expose-Headers", "Retry-After"));
        user.perform(get("/api/coin/users").header("Origin", origin))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Access-Control-Allow-Origin", origin));
    }

    @Test
    void meReturnsNotFoundWhenTheUserNoLongerExists() throws Exception {
        SecuredMockMvc.as(context, 2_000_011, Role.USER).perform(get("/api/coin/users/me"))
                .andExpect(status().isNotFound());
    }

    @Test
    void loggedInUsersAreLimitedByIdFromAnyAddress() throws Exception {
        int id = 2_000_001;
        for (int i = 0; i < 40; i++) {
            // Each instance has a different address
            SecuredMockMvc.as(context, id, Role.USER).perform(get("/api/coin/wallets/me")).andExpect(status().isOk());
        }

        SecuredMockMvc.as(context, id, Role.USER).perform(get("/api/coin/wallets/me"))
                .andExpect(status().isTooManyRequests());
        SecuredMockMvc.as(context, id + 1, Role.USER).perform(get("/api/coin/wallets/me")).andExpect(status().isOk());
    }
}
