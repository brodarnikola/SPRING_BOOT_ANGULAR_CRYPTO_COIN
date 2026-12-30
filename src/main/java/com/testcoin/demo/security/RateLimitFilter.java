package com.testcoin.demo.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

/**
 * Runs after the access token is checked, so logged-in users are counted by ID.
 * Not a bean, because Spring Boot would then also run it outside the security filter chain.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter rateLimiter;
    private final SecurityProblemWriter problemWriter;

    RateLimitFilter(RateLimiter rateLimiter, SecurityProblemWriter problemWriter) {
        this.rateLimiter = rateLimiter;
        this.problemWriter = problemWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        if (allow(key(request), request, response)) {
            chain.doFilter(request, response);
        }
    }

    /** Answers a request with an invalid token, which never reaches this filter, and counts it for the address. */
    void rejectInvalidToken(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws ServletException, IOException {
        if (allow(addressKey(request), request, response)) {
            problemWriter.commence(request, response, e);
        }
    }

    /** Counts the request. Over the limit, it writes the 429 response and returns false. */
    private boolean allow(String key, HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<Duration> wait = rateLimiter.tryRequest(key);
        if (wait.isEmpty()) {
            return true;
        }
        long seconds = Math.max(1, wait.get().plusMillis(999).toSeconds());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
        problemWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS,
                "Too many requests. Try again in " + seconds + " seconds.");
        return false;
    }

    private static String key(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Auth requests always count for the address. Otherwise every newly registered account
        // would bring its own limit, which could be used to register even more accounts.
        boolean isAuthRequest = request.getRequestURI().startsWith("/api/coin/auth/");
        return authentication instanceof JwtAuthenticationToken token && !isAuthRequest
                ? "user:" + token.getName()
                : addressKey(request);
    }

    private static String addressKey(HttpServletRequest request) {
        // Not X-Forwarded-For: a client can put anything in that header.
        return "address:" + request.getRemoteAddr();
    }
}
