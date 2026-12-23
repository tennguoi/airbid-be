package com.example.demo.service;

import com.example.demo.dto.ChangePasswordRequest;
import com.example.demo.dto.LoginRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.dto.SessionResponse;
import com.example.demo.dto.UserResponse;
import com.example.demo.exception.ApiException;
import com.example.demo.config.AuthProperties;
import com.example.demo.entity.ActionTokenType;
import com.example.demo.entity.AuthSession;
import com.example.demo.entity.PlatformRole;
import com.example.demo.entity.User;
import com.example.demo.entity.UserActionToken;
import com.example.demo.entity.UserCredential;
import com.example.demo.entity.UserIdentity;
import com.example.demo.entity.UserStatus;
import com.example.demo.repository.AuthSessionRepository;
import com.example.demo.repository.UserActionTokenRepository;
import com.example.demo.repository.UserCredentialRepository;
import com.example.demo.repository.UserIdentityRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.util.TokenUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration EMAIL_VERIFICATION_TTL = Duration.ofHours(24);
    private static final Duration PASSWORD_RESET_TTL = Duration.ofHours(1);

    private final UserRepository users;
    private final UserCredentialRepository credentials;
    private final AuthSessionRepository sessions;
    private final UserIdentityRepository identities;
    private final UserActionTokenRepository actionTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final EmailService emailService;
    private final AuthProperties authProperties;


    public record LoginResult(String accessToken, long expiresIn, User user, String refreshToken) {
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("AUTH_EMAIL_EXISTS", "Email is already registered");
        }

        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPlatformRole(PlatformRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        users.saveAndFlush(user);

        UserCredential credential = new UserCredential();
        credential.setUserId(user.getId());
        credential.setPasswordHash(passwordEncoder.encode(request.password()));
        credential.setPasswordChangedAt(Instant.now());
        credentials.save(credential);

        String rawToken = issueActionToken(user.getId(), ActionTokenType.EMAIL_VERIFICATION, EMAIL_VERIFICATION_TTL);
        emailService.sendVerificationEmail(user.getEmail(), rawToken);

        return UserResponse.from(user);
    }

    @Transactional
    public LoginResult login(LoginRequest request, String userAgent, String ip) {
        User user = users.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .orElseThrow(AuthService::invalidCredentials);
        ensureActive(user);

        UserCredential credential = credentials.findByUserId(user.getId())
                .orElseThrow(AuthService::invalidCredentials);
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            throw invalidCredentials();
        }

        return issueTokensFor(user, userAgent, ip);
    }

    /**
     * Not @Transactional on purpose: the rotation commits in its own
     * transaction, so a reuse-revocation is never rolled back by this
     * method's outcome.
     */
    public LoginResult refresh(String rawRefreshToken, String userAgent, String ip) {
        RefreshTokenService.RotatedSession rotated = refreshTokenService.rotate(rawRefreshToken, userAgent, ip);

        User user = users.findById(rotated.newSession().getUserId())
                .orElseThrow(() -> ApiException.unauthorized("AUTH_REFRESH_INVALID", "Refresh token is invalid"));
        ensureActive(user);

        // Reuse the session created by the rotation - same familyId, no
        // extra session row, raw token goes straight into the cookie.
        String accessToken = jwtService.issueAccessToken(user.getId(), user.getPlatformRole().name(),
                rotated.newSession().getId());
        return new LoginResult(accessToken, jwtService.accessTokenTtlSeconds(), user, rotated.rawToken());
    }

    // ------------------------------------------------------------------
    // Session management
    // ------------------------------------------------------------------

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeByRawToken(rawRefreshToken);
    }

    @Transactional
    public void logoutAll(UUID userId) {
        sessions.revokeAllForUser(userId, Instant.now());
    }

    @Transactional(readOnly = true)
    public UserResponse me(UUID userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(UUID userId, UUID currentSessionId) {
        return sessions.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .map(session -> new SessionResponse(
                        session.getId(),
                        session.getUserAgent(),
                        session.getIpAddress(),
                        session.getLastUsedAt(),
                        session.getCreatedAt(),
                        session.getId().equals(currentSessionId)))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        AuthSession session = sessions.findById(sessionId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "Session not found"));
        if (!session.getUserId().equals(userId)) {
            throw ApiException.notFound("SESSION_NOT_FOUND", "Session not found");
        }
        if (session.getRevokedAt() == null) {
            session.setRevokedAt(Instant.now());
        }
    }

    // ------------------------------------------------------------------
    // Password management
    // ------------------------------------------------------------------

    @Transactional
    public void changePassword(UUID userId, UUID currentSessionId, ChangePasswordRequest request) {
        UserCredential credential = credentials.findByUserId(userId)
                .orElseThrow(() -> ApiException.badRequest("AUTH_NO_PASSWORD",
                        "This account has no password set (social login only)"));
        if (!passwordEncoder.matches(request.currentPassword(), credential.getPasswordHash())) {
            throw ApiException.badRequest("AUTH_WRONG_PASSWORD", "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), credential.getPasswordHash())) {
            throw ApiException.badRequest("AUTH_SAME_PASSWORD",
                    "New password must be different from the current password");
        }

        credential.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        credential.setPasswordChangedAt(Instant.now());

        // Force re-login on every other device; the current session stays alive.
        if (currentSessionId != null) {
            sessions.revokeAllForUserExcept(userId, currentSessionId, Instant.now());
        } else {
            sessions.revokeAllForUser(userId, Instant.now());
        }
    }

    @Transactional
    public void forgotPassword(String email) {
        users.findByEmailIgnoreCase(normalizeEmail(email)).ifPresent(user -> {
            String rawToken = issueActionToken(user.getId(), ActionTokenType.PASSWORD_RESET, PASSWORD_RESET_TTL);
            emailService.sendPasswordResetEmail(user.getEmail(), rawToken);
        });
        // Always a no-op response to avoid account enumeration.
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        UserActionToken token = findValidActionToken(rawToken, ActionTokenType.PASSWORD_RESET);
        token.setUsedAt(Instant.now());

        User user = users.findById(token.getUserId())
                .orElseThrow(() -> ApiException.badRequest("AUTH_ACTION_TOKEN_INVALID",
                        "Token is invalid, expired, or already used"));

        UserCredential credential = credentials.findByUserId(user.getId()).orElseGet(() -> {
            // Social-login user setting a password for the first time.
            UserCredential created = new UserCredential();
            created.setUserId(user.getId());
            return created;
        });
        credential.setPasswordHash(passwordEncoder.encode(newPassword));
        credential.setPasswordChangedAt(Instant.now());
        credentials.save(credential);

        // Password changed: every device must sign in again.
        sessions.revokeAllForUser(user.getId(), Instant.now());
    }

    // ------------------------------------------------------------------
    // Email verification
    // ------------------------------------------------------------------

    @Transactional
    public void verifyEmail(String rawToken) {
        UserActionToken token = findValidActionToken(rawToken, ActionTokenType.EMAIL_VERIFICATION);
        token.setUsedAt(Instant.now());

        users.findById(token.getUserId()).ifPresent(user -> {
            if (user.getEmailVerifiedAt() == null) {
                user.setEmailVerifiedAt(Instant.now());
            }
        });
    }

    // ------------------------------------------------------------------
    // Social login (Google / SSO)
    // ------------------------------------------------------------------

    @Transactional
    public LoginResult loginWithGoogle(String provider, String subject, String email, String fullName,
                                       boolean emailVerified, String userAgent, String ip) {
        User user = identities.findByProviderAndSubject(provider, subject)
                .map(UserIdentity::getUser)
                .orElseGet(() -> {
                    User existing = users.findByEmailIgnoreCase(normalizeEmail(email))
                            .orElseGet(() -> createSocialUser(email, fullName, emailVerified));
                    UserIdentity identity = new UserIdentity();
                    identity.setUser(existing);
                    identity.setProvider(provider);
                    identity.setSubject(subject);
                    identity.setProviderEmail(email);
                    identities.save(identity);
                    return existing;
                });

        if (emailVerified && user.getEmailVerifiedAt() == null) {
            user.setEmailVerifiedAt(Instant.now());
        }
        ensureActive(user);

        return issueTokensFor(user, userAgent, ip);
    }

    private User createSocialUser(String email, String fullName, boolean emailVerified) {
        User created = new User();
        created.setEmail(normalizeEmail(email));
        created.setFullName(fullName != null && !fullName.isBlank() ? fullName.trim() : email);
        created.setPlatformRole(PlatformRole.USER);
        created.setStatus(UserStatus.ACTIVE);
        if (emailVerified) {
            created.setEmailVerifiedAt(Instant.now());
        }
        return users.saveAndFlush(created);
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    private LoginResult issueTokensFor(User user, String userAgent, String ip) {
        RefreshTokenService.CreatedSession created = refreshTokenService.issue(user.getId(), userAgent, ip);
        String accessToken = jwtService.issueAccessToken(user.getId(), user.getPlatformRole().name(),
                created.session().getId());
        return new LoginResult(accessToken, jwtService.accessTokenTtlSeconds(), user, created.rawToken());
    }

    private String issueActionToken(UUID userId, ActionTokenType type, Duration ttl) {
        // Only one pending token of each type per user.
        actionTokens.invalidatePending(userId, type, Instant.now());

        String rawToken = TokenUtils.randomUrlSafeToken();
        UserActionToken token = new UserActionToken();
        token.setUserId(userId);
        token.setType(type);
        token.setTokenHash(TokenUtils.sha256Hex(rawToken));
        token.setExpiresAt(Instant.now().plus(ttl));
        actionTokens.save(token);
        return rawToken;
    }

    private UserActionToken findValidActionToken(String rawToken, ActionTokenType type) {
        UserActionToken token = actionTokens
                .findByTokenHashAndTypeAndUsedAtIsNull(TokenUtils.sha256Hex(rawToken), type)
                .orElseThrow(AuthService::invalidActionToken);
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw invalidActionToken();
        }
        return token;
    }

    private void ensureActive(User user) {
        if (user.getStatus() == UserStatus.LOCKED) {
            throw ApiException.forbidden("ACCOUNT_LOCKED", "This account is locked");
        }
        if (user.getStatus() == UserStatus.DISABLED) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "This account is disabled");
        }
    }

    private static ApiException invalidCredentials() {
        // Deliberately generic: no information about which part failed.
        return ApiException.unauthorized("AUTH_INVALID_CREDENTIALS", "Invalid email or password");
    }

    private static ApiException invalidActionToken() {
        return ApiException.badRequest("AUTH_ACTION_TOKEN_INVALID", "Token is invalid, expired, or already used");
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
