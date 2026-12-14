package com.example.demo.service;

import com.example.demo.config.AuthProperties;
import com.example.demo.exception.ApiException;
import com.example.demo.entity.AuthSession;
import com.example.demo.repository.AuthSessionRepository;
import com.example.demo.util.TokenUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

/**
 * Refresh token lifecycle: issue -> rotate -> revoke, with reuse
 * detection per rotation family.
 *
 * Transactional structure is deliberate:
 * - the reuse-revocation runs in a REQUIRES_NEW template so it commits
 *   even though rotate() then throws a 401;
 * - the rotation itself runs in a plain template (no outer transaction
 *   from the caller that could roll it back).
 */
@Service
@Slf4j
public class RefreshTokenService {

    private final AuthSessionRepository sessions;
    private final AuthProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final TransactionTemplate reuseRevocationTemplate;

    public RefreshTokenService(AuthSessionRepository sessions,
                               AuthProperties properties,
                               TransactionTemplate transactionTemplate,
                               @Qualifier("reuseRevocationTemplate") TransactionTemplate reuseRevocationTemplate) {
        this.sessions = sessions;
        this.properties = properties;
        this.transactionTemplate = transactionTemplate;
        this.reuseRevocationTemplate = reuseRevocationTemplate;
    }

    public record CreatedSession(AuthSession session, String rawToken) {
    }

    public record RotatedSession(AuthSession oldSession, AuthSession newSession, String rawToken) {
    }

    /**
     * New login -> new rotation family (familyId).
     */
    @Transactional
    public CreatedSession issue(UUID userId, String userAgent, String ip) {
        String rawToken = TokenUtils.randomUrlSafeToken();
        Instant now = Instant.now();

        AuthSession session = new AuthSession();
        session.setUserId(userId);
        session.setFamilyId(UUID.randomUUID());
        session.setRefreshTokenHash(TokenUtils.sha256Hex(rawToken));
        session.setExpiresAt(now.plus(properties.refreshTokenTtl()));
        session.setUserAgent(truncate(userAgent, 512));
        session.setIpAddress(truncate(ip, 45));
        session.setLastUsedAt(now);

        return new CreatedSession(sessions.save(session), rawToken);
    }

    /**
     * Rotation on every refresh: create a new session row in the same
     * family, revoke the old row and link them via replaced_by_session_id.
     * If a revoked (already rotated) token is presented again, assume it
     * was stolen and revoke the entire family - in a transaction that
     * survives the exception thrown below.
     */
    public RotatedSession rotate(String rawToken, String userAgent, String ip) {
        String hash = TokenUtils.sha256Hex(rawToken);

        // Plain (unlocked) read: a revoked token always ends up here, so
        // the family revocation happens without holding any row lock.
        AuthSession snapshot = sessions.findByRefreshTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("AUTH_REFRESH_INVALID", "Refresh token is invalid"));

        if (snapshot.getRevokedAt() != null) {
            revokeFamily(snapshot.getFamilyId());
            throw reuseException();
        }
        if (snapshot.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("AUTH_REFRESH_EXPIRED", "Refresh token has expired");
        }

        return transactionTemplate.execute(status -> rotateUnderLock(hash, userAgent, ip));
    }

    private RotatedSession rotateUnderLock(String hash, String userAgent, String ip) {
        AuthSession current = sessions.findByHashForUpdate(hash)
                .orElseThrow(() -> ApiException.unauthorized("AUTH_REFRESH_INVALID", "Refresh token is invalid"));

        if (current.getRevokedAt() != null) {
            // Lost a race against a concurrent rotation. No side effects
            // are written here; replaying this token hits the revoked
            // branch above, which revokes the whole family.
            log.warn("Refresh token rotation race lost: familyId={}, userId={}",
                    current.getFamilyId(), current.getUserId());
            throw reuseException();
        }

        Instant now = Instant.now();
        // Same family: rows sharing family_id form one rotation chain.
        CreatedSession next = buildSession(current.getUserId(), current.getFamilyId(), userAgent, ip);
        current.setRevokedAt(now);
        current.setReplacedBySessionId(next.session().getId());
        sessions.save(current);

        return new RotatedSession(current, next.session(), next.rawToken());
    }

    /** Logout of a single device (idempotent). */
    @Transactional
    public void revokeByRawToken(String rawToken) {
        sessions.findByRefreshTokenHash(TokenUtils.sha256Hex(rawToken)).ifPresent(session -> {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(Instant.now());
            }
        });
    }

    private void revokeFamily(UUID familyId) {
        int revoked = reuseRevocationTemplate.execute(status ->
                sessions.revokeFamily(familyId, Instant.now()));
        log.warn("Refresh token reuse detected: familyId={}, revoked {} session(s)", familyId, revoked);
    }

    private static ApiException reuseException() {
        return ApiException.unauthorized("AUTH_REFRESH_REUSE",
                "Refresh token reuse detected. All sessions in this family have been revoked, please sign in again.");
    }

    private CreatedSession buildSession(UUID userId, UUID familyId, String userAgent, String ip) {
        String rawToken = TokenUtils.randomUrlSafeToken();
        Instant now = Instant.now();

        AuthSession session = new AuthSession();
        session.setUserId(userId);
        session.setFamilyId(familyId);
        session.setRefreshTokenHash(TokenUtils.sha256Hex(rawToken));
        session.setExpiresAt(now.plus(properties.refreshTokenTtl()));
        session.setUserAgent(truncate(userAgent, 512));
        session.setIpAddress(truncate(ip, 45));
        session.setLastUsedAt(now);

        return new CreatedSession(sessions.save(session), rawToken);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
