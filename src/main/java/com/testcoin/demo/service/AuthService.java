package com.testcoin.demo.service;

import com.testcoin.demo.model.Role;
import com.testcoin.demo.model.TUser;
import com.testcoin.demo.model.request.LoginRequest;
import com.testcoin.demo.model.request.RegisterRequest;
import com.testcoin.demo.model.response.TokenResponse;
import com.testcoin.demo.repository.TUserRepository;
import com.testcoin.demo.security.BcryptLimit;
import com.testcoin.demo.security.LoginAttemptLimiter;
import com.testcoin.demo.service.RefreshSessionService.IssuedToken;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    public record AuthResult(TokenResponse accessToken, IssuedToken refreshToken) {
    }

    private final TUserRepository tUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenService accessTokenService;
    private final RefreshSessionService refreshSessionService;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final String unknownUserHash;

    public AuthService(TUserRepository tUserRepository, PasswordEncoder passwordEncoder,
                       AccessTokenService accessTokenService, RefreshSessionService refreshSessionService,
                       LoginAttemptLimiter loginAttemptLimiter) {
        this.tUserRepository = tUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenService = accessTokenService;
        this.refreshSessionService = refreshSessionService;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public AuthResult register(RegisterRequest request) {
        if (BcryptLimit.isExceededBy(request.password())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "password must be at most " + BcryptLimit.MAX_BYTES + " bytes long.");
        }
        String email = normalize(request.email());
        if (tUserRepository.findByEmail(email).isPresent()) {
            throw emailTaken();
        }

        TUser user = new TUser();
        user.setFullName(request.fullName().strip());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        // The apps expect text here, not null.
        user.setAddress("");
        user.setPostal("");
        user.setCity("");
        try {
            user = tUserRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw emailTaken(); // Another request registered the same email at the same moment
        }
        return startSession(user);
    }

    public AuthResult login(LoginRequest request, String clientAddress) {
        String email = normalize(request.email());
        if (!loginAttemptLimiter.tryAttempt(email, clientAddress)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many login attempts. Try again later.");
        }

        TUser user = tUserRepository.findByEmail(email).orElse(null);
        // Always check a hash, so the response time doesn't reveal whether the email exists.
        String hash = user != null && user.getPasswordHash() != null ? user.getPasswordHash() : unknownUserHash;
        if (!passwordEncoder.matches(request.password(), hash) || user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        loginAttemptLimiter.recordSuccess(email, clientAddress);
        return startSession(user);
    }

    public AuthResult refresh(String refreshToken) {
        IssuedToken rotated = refreshSessionService.rotate(refreshToken).orElseThrow(AuthService::loginRequired);
        // Loading the user again picks up role changes.
        TUser user = tUserRepository.findById(rotated.idUser()).orElseThrow(AuthService::loginRequired);
        return new AuthResult(accessTokenService.create(user), rotated);
    }

    public void logout(String refreshToken) {
        refreshSessionService.end(refreshToken);
    }

    private AuthResult startSession(TUser user) {
        return new AuthResult(accessTokenService.create(user), refreshSessionService.start(user.getId()));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException emailTaken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "This email is already registered.");
    }

    private static ResponseStatusException loginRequired() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in again.");
    }
}
