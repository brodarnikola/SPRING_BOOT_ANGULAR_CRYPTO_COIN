package com.testcoin.demo.controller;

import com.testcoin.demo.model.Role;
import com.testcoin.demo.model.TUser;
import com.testcoin.demo.service.AccessTokenService;
import jakarta.servlet.Filter;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** MockMvc with the real security filters. Each instance gets its own rate limit. */
final class SecuredMockMvc {

    private static final AtomicInteger NEXT_ADMIN_ID = new AtomicInteger(1_000_000);

    private SecuredMockMvc() {
    }

    static MockMvc anonymous(WebApplicationContext context) {
        return build(context, get("/"));
    }

    static MockMvc asAdmin(WebApplicationContext context) {
        return as(context, NEXT_ADMIN_ID.incrementAndGet(), Role.ADMIN);
    }

    static MockMvc as(WebApplicationContext context, int idUser, Role role) {
        return build(context, get("/").header(HttpHeaders.AUTHORIZATION, bearer(context, idUser, role)));
    }

    static String bearer(WebApplicationContext context, int idUser, Role role) {
        TUser user = new TUser();
        user.setId(idUser);
        user.setRole(role);
        return "Bearer " + context.getBean(AccessTokenService.class).create(user).accessToken();
    }

    private static MockMvc build(WebApplicationContext context, MockHttpServletRequestBuilder defaults) {
        String clientAddress = "test-" + UUID.randomUUID();
        return MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .defaultRequest(defaults.with(request -> {
                    request.setRemoteAddr(clientAddress);
                    return request;
                }))
                .build();
    }
}
