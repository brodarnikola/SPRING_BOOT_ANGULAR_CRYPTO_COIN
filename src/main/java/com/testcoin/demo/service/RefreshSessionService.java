package com.testcoin.demo.service;

import com.testcoin.demo.model.TRefreshSession;
import com.testcoin.demo.repository.TRefreshSessionRepository;
import com.testcoin.demo.security.AuthProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues refresh tokens in the form "sessionId.secret". Every refresh replaces the secret, so an
 * old secret for an existing session means the token was used twice and may be stolen.
 */
@Service
public class RefreshSessionService {

    /** Not a record, so the token can't end up in a log through toString. */
    public static final class IssuedToken {
        private final int idUser;
        private final String token;
        private final Instant expiresAt;

        private IssuedToken(int idUser, String token, Instant expiresAt) {
            this.idUser = idUser;
            this.token = token;
            this.expiresAt = expiresAt;
        }

        public int idUser() {
            return idUser;
        }

        public String token() {
            return token;
        }

        public Instant expiresAt() {
            return expiresAt;
        }
    }

    private static final Logger log = LoggerFactory.getLogger(RefreshSessionService.class);
    private static final int SECRET_BYTES = 32;

    private final TRefreshSessionRepository refreshSessionRepository;
    private final AuthProperties properties;
    private final SecureRandom random = new SecureRandom();

    public RefreshSessionService(TRefreshSessionRepository refreshSessionRepository, AuthProperties properties) {
        this.refreshSessionRepository = refreshSessionRepository;
        this.properties = properties;
    }

    @Transactional
    public IssuedToken start(int idUser) {
        Instant now = Instant.now();
        refreshSessionRepository.deleteExpiredBefore(now);

        String secret = newSecret();
        TRefreshSession session = new TRefreshSession();
        session.setIdUser(idUser);
        session.setTokenHash(hash(secret));
        session.setExpiresAt(now.plus(properties.refreshTokenTtl()));
        return issue(refreshSessionRepository.save(session), secret);
    }

    /**
     * Replaces the token but keeps the original expiry. Returns empty if the token is not valid.
     * It must not throw in that case, because that would roll back the deletion of the session.
     */
    @Transactional
    public Optional<IssuedToken> rotate(String token) {
        Optional<TRefreshSession> found = sessionId(token).flatMap(refreshSessionRepository::findByIdForUpdate);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        TRefreshSession session = found.get();
        if (!Instant.now().isBefore(session.getExpiresAt())) {
            refreshSessionRepository.delete(session);
            return Optional.empty();
        }
        String presentedHash = hash(token.substring(token.indexOf('.') + 1));
        if (!MessageDigest.isEqual(bytes(presentedHash), bytes(session.getTokenHash()))) {
            log.warn("An old refresh token was reused. Ending session of user {}.", session.getIdUser());
            refreshSessionRepository.delete(session);
            return Optional.empty();
        }
        String secret = newSecret();
        session.setTokenHash(hash(secret));
        return Optional.of(issue(session, secret));
    }

    @Transactional
    public void end(String token) {
        sessionId(token).ifPresent(refreshSessionRepository::deleteSession);
    }

    private static IssuedToken issue(TRefreshSession session, String secret) {
        return new IssuedToken(session.getIdUser(), session.getId() + "." + secret, session.getExpiresAt());
    }

    private static Optional<UUID> sessionId(String token) {
        int separator = token == null ? -1 : token.indexOf('.');
        if (separator < 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(token.substring(0, separator)));
        } catch (IllegalArgumentException e) {
            return Optional.empty(); // Not a token from this application
        }
    }

    private String newSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }

    /** A fast hash is enough here, because the secret is random and can't be guessed like a password. */
    private static String hash(String secret) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes(secret)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
