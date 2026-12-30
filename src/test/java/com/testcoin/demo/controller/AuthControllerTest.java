package com.testcoin.demo.controller;

import com.jayway.jsonpath.JsonPath;
import com.testcoin.demo.model.Role;
import com.testcoin.demo.model.TRefreshSession;
import com.testcoin.demo.model.TUser;
import com.testcoin.demo.repository.TRefreshSessionRepository;
import com.testcoin.demo.repository.TUserRepository;
import com.testcoin.demo.security.AuthProperties;
import com.testcoin.demo.security.JwtConfig;
import com.testcoin.demo.service.AuthService;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Uses its own database, because these tests add users.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:authtest",
        "app.demo.password=demo-password-1"})
@ExtendWith(OutputCaptureExtension.class)
class AuthControllerTest {

    private static final String AUTH = "/api/coin/auth";
    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private TUserRepository userRepository;
    @Autowired
    private TRefreshSessionRepository sessionRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private JwtDecoder jwtDecoder;

    private MockMvc mockMvc;
    private String email;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
        email = UUID.randomUUID() + "@example.com";
    }

    @Test
    void registerCreatesUserAndLogsIn() throws Exception {
        MvcResult result = register(email, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(120))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        TUser user = userRepository.findByEmail(email).orElseThrow();
        assertThat(user.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches(PASSWORD, user.getPasswordHash())).isTrue();

        Jwt jwt = jwtDecoder.decode(accessToken(result));
        assertThat(jwt.getSubject()).isEqualTo(String.valueOf(user.getId()));
        assertThat(jwt.getClaimAsString("role")).isEqualTo("USER");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(2));

        Cookie cookie = refreshCookie(result);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo(AUTH);
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
        assertThat(cookie.getMaxAge()).isCloseTo((int) Duration.ofDays(4).toSeconds(), within(5));
        assertThat(session(cookie).getTokenHash()).doesNotContain(cookie.getValue().split("\\.")[1]);
    }

    @Test
    void registerIgnoresRoleAndIdFromClient() throws Exception {
        MvcResult result = postJson("/register", """
                {"fullName": "Eve", "email": "%s", "password": "%s", "role": "ADMIN", "id": 1}
                """.formatted(email, PASSWORD)).andExpect(status().isCreated()).andReturn();

        assertThat(jwtDecoder.decode(accessToken(result)).getClaimAsString("role")).isEqualTo("USER");
        assertThat(userRepository.findByEmail(email).orElseThrow().getId()).isNotEqualTo(1);
    }

    @Test
    void registerRejectsTakenEmailInAnyCase() throws Exception {
        register(email, PASSWORD).andExpect(status().isCreated());

        register(email.toUpperCase(), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @ParameterizedTest
    @CsvSource({
            "'', valid@example.com, long-enough-password, fullName",
            "Ana, not-an-email, long-enough-password, email",
            "Ana, valid@example.com, short-pw, password",
            // 40 characters, but 80 bytes
            "Ana, valid@example.com, čččččččččččččččččččččččččččččččččččččččč, password"
    })
    void registerRejectsInvalidInput(String fullName, String address, String password, String field) throws Exception {
        postJson("/register", """
                {"fullName": "%s", "email": "%s", "password": "%s"}
                """.formatted(fullName, address, password))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString(field)))
                .andExpect(content().string(not(containsString(password))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "not json", ""})
    void loginRejectsInvalidBody(String body) throws Exception {
        postJson("/login", body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void loginAcceptsCorrectPasswordAndEmailInAnyCase() throws Exception {
        register(email, PASSWORD);

        login(email.toUpperCase(), PASSWORD, "10.0.0.1").andExpect(status().isOk());
    }

    @Test
    void loginGivesSameErrorForWrongPasswordAndUnknownEmail() throws Exception {
        register(email, PASSWORD);

        String wrongPassword = login(email, "wrong-password", "10.0.0.1")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownEmail = login("missing-" + email, "wrong-password", "10.0.0.1")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).isEqualTo(unknownEmail);
    }

    @Test
    void loginIsBlockedAfterFiveFailuresFromOneAddress() throws Exception {
        register(email, PASSWORD);
        for (int i = 0; i < 5; i++) {
            login(email, "wrong-password", "10.0.0.1").andExpect(status().isUnauthorized());
        }

        login(email, PASSWORD, "10.0.0.1").andExpect(status().isTooManyRequests());
        login(email, PASSWORD, "10.0.0.2").andExpect(status().isOk());
    }

    @Test
    void successfulLoginResetsTheFailureCount() throws Exception {
        register(email, PASSWORD);
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < 4; i++) {
                login(email, "wrong-password", "10.0.0.1").andExpect(status().isUnauthorized());
            }
            login(email, PASSWORD, "10.0.0.1").andExpect(status().isOk());
        }
    }

    @Test
    void seededAdminCanLogIn() throws Exception {
        MvcResult result = login("admin@example.com", "demo-password-1", "10.0.0.1")
                .andExpect(status().isOk()).andReturn();

        assertThat(jwtDecoder.decode(accessToken(result)).getClaimAsString("role")).isEqualTo("ADMIN");
    }

    @Test
    void refreshReplacesTokenAndKeepsOriginalExpiry() throws Exception {
        Cookie first = refreshCookie(register(email, PASSWORD).andReturn());
        TRefreshSession session = session(first);
        Instant expiry = Instant.now().plusSeconds(3600);
        session.setExpiresAt(expiry);
        sessionRepository.save(session);

        MvcResult result = refresh(first).andExpect(status().isOk()).andReturn();

        Cookie second = refreshCookie(result);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        assertThat(second.getMaxAge()).isCloseTo(3600, within(5));
        assertThat(jwtDecoder.decode(accessToken(result)).getSubject())
                .isEqualTo(String.valueOf(userRepository.findByEmail(email).orElseThrow().getId()));
        refresh(second).andExpect(status().isOk());
    }

    @Test
    void reusingAnOldRefreshTokenEndsOnlyThatSession() throws Exception {
        Cookie stolen = refreshCookie(register(email, PASSWORD).andReturn());
        Cookie otherDevice = refreshCookie(login(email, PASSWORD, "10.0.0.1").andReturn());
        Cookie current = refreshCookie(refresh(stolen).andReturn());

        refresh(stolen).andExpect(status().isUnauthorized());

        refresh(current).andExpect(status().isUnauthorized());
        refresh(otherDevice).andExpect(status().isOk());
    }

    @Test
    void parallelRefreshesCannotBothUseTheSameToken() throws Exception {
        Cookie cookie = refreshCookie(register(email, PASSWORD).andReturn());
        Callable<Integer> call = () -> refresh(cookie).andReturn().getResponse().getStatus();

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Integer> statuses = executor.invokeAll(List.of(call, call)).stream().map(Future::resultNow).toList();
            assertThat(statuses).containsExactlyInAnyOrder(200, 401);
        }
    }

    @Test
    void expiredRefreshTokenIsRejected() throws Exception {
        Cookie cookie = refreshCookie(register(email, PASSWORD).andReturn());
        TRefreshSession session = session(cookie);
        session.setExpiresAt(Instant.now().minusSeconds(1));
        sessionRepository.save(session);

        refresh(cookie).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"garbage", "not-a-uuid.secret", "00000000-0000-0000-0000-000000000000.secret", "."})
    void unknownRefreshTokenIsRejected(String token) throws Exception {
        refresh(new Cookie("refreshToken", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutCookieIsRejected() throws Exception {
        mockMvc.perform(post(AUTH + "/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void logoutEndsSessionAndClearsCookie() throws Exception {
        Cookie cookie = refreshCookie(register(email, PASSWORD).andReturn());

        MvcResult result = mockMvc.perform(post(AUTH + "/logout").cookie(cookie))
                .andExpect(status().isNoContent()).andReturn();

        assertThat(refreshCookie(result).getMaxAge()).isZero();
        refresh(cookie).andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/logout")).andExpect(status().isNoContent());
    }

    @Test
    void onlyTheAngularOriginMayUseTheCookie() throws Exception {
        Cookie cookie = refreshCookie(register(email, PASSWORD).andReturn());

        for (String path : List.of("/refresh", "/logout")) {
            mockMvc.perform(post(AUTH + path).cookie(cookie).header("Origin", "https://evil.example"))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post(AUTH + "/refresh").cookie(cookie).header("Origin", "http://localhost:4200"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void accessTokenIsCheckedForSignatureExpiryAndIssuer() throws Exception {
        String valid = accessToken(register(email, PASSWORD).andReturn());
        String[] parts = valid.split("\\.");
        String otherPayload = token(JwtConfig.ISSUER, Instant.now().plusSeconds(60)).split("\\.")[1];

        assertAccessTokenStatus(valid, 200);
        assertAccessTokenStatus(parts[0] + "." + otherPayload + "." + parts[2], 401);
        assertAccessTokenStatus(token(JwtConfig.ISSUER, Instant.now().minusSeconds(2)), 401);
        assertAccessTokenStatus(token("someone-else", Instant.now().plusSeconds(60)), 401);
    }

    @Test
    void parallelRegistrationsOfOneEmailCreateOneUser() throws Exception {
        Callable<Integer> call = () -> register(email, PASSWORD).andReturn().getResponse().getStatus();

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Integer> statuses = executor.invokeAll(List.of(call, call)).stream().map(Future::resultNow).toList();
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        }
    }

    @Test
    void duplicateEmailIsNotLogged(CapturedOutput output) throws Exception {
        register(email, PASSWORD);
        TUser duplicate = new TUser();
        duplicate.setEmail(email);
        duplicate.setRole(Role.USER);

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(output.getAll()).doesNotContain(email);
    }

    @Test
    void userWithoutPasswordCannotLogIn() throws Exception {
        TUser user = new TUser();
        user.setEmail(email);
        user.setRole(Role.USER);
        userRepository.save(user);

        login(email, "any-password", "10.0.0.3").andExpect(status().isUnauthorized());
    }

    @Test
    void refreshPicksUpRoleChange() throws Exception {
        Cookie cookie = refreshCookie(register(email, PASSWORD).andReturn());
        TUser user = userRepository.findByEmail(email).orElseThrow();
        user.setRole(Role.ADMIN);
        userRepository.save(user);

        MvcResult result = refresh(cookie).andExpect(status().isOk()).andReturn();

        assertThat(jwtDecoder.decode(accessToken(result)).getClaimAsString("role")).isEqualTo("ADMIN");
    }

    @Test
    void loginDeletesExpiredSessions() throws Exception {
        TRefreshSession expired = session(refreshCookie(register(email, PASSWORD).andReturn()));
        expired.setExpiresAt(Instant.now().minusSeconds(1));
        sessionRepository.save(expired);

        login(email, PASSWORD, "10.0.0.3").andExpect(status().isOk());

        assertThat(sessionRepository.existsById(expired.getId())).isFalse();
    }

    @Test
    void refreshCookieIsSecureWhenConfigured() {
        AuthProperties secure = new AuthProperties("", Duration.ofMinutes(2), Duration.ofDays(4), true);

        String cookie = new AuthController(mock(AuthService.class), secure).logout(null)
                .getHeaders().getFirst(HttpHeaders.SET_COOKIE);

        assertThat(cookie).contains("; Secure");
    }

    @Test
    void secretsAreNotLogged(CapturedOutput output) throws Exception {
        MvcResult result = register(email, PASSWORD).andReturn();
        login(email, PASSWORD, "10.0.0.1");
        register("other-" + email, "tiny-pw");
        postJson("/login", "{\"password\": \"malformed-pw\" oops");
        refresh(refreshCookie(result));

        assertThat(output.getAll())
                .doesNotContain(PASSWORD)
                .doesNotContain("tiny-pw")
                .doesNotContain("malformed-pw")
                .doesNotContain(accessToken(result))
                .doesNotContain(refreshCookie(result).getValue())
                .doesNotContain(userRepository.findByEmail(email).orElseThrow().getPasswordHash());
    }

    private void assertAccessTokenStatus(String token, int expected) throws Exception {
        mockMvc.perform(get("/api/coin/users").header("Authorization", "Bearer " + token))
                .andExpect(status().is(expected));
    }

    private String token(String issuer, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject("1").claim("role", "ADMIN")
                .issuedAt(expiresAt.minusSeconds(120)).expiresAt(expiresAt).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private ResultActions register(String address, String password) throws Exception {
        return postJson("/register", """
                {"fullName": "Ana Test", "email": "%s", "password": "%s"}
                """.formatted(address, password));
    }

    private ResultActions login(String address, String password, String clientAddress) throws Exception {
        return mockMvc.perform(post(AUTH + "/login")
                .with(request -> {
                    request.setRemoteAddr(clientAddress);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(address, password)));
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mockMvc.perform(post(AUTH + "/refresh").cookie(cookie));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mockMvc.perform(post(AUTH + path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private TRefreshSession session(Cookie cookie) {
        return sessionRepository.findById(UUID.fromString(cookie.getValue().split("\\.")[0])).orElseThrow();
    }

    private static Cookie refreshCookie(MvcResult result) {
        return result.getResponse().getCookie("refreshToken");
    }

    private static String accessToken(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
