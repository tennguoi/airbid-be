package com.example.demo.controller;

import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.ChangePasswordRequest;
import com.example.demo.dto.ForgotPasswordRequest;
import com.example.demo.dto.LoginRequest;
import com.example.demo.dto.MessageResponse;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.dto.ResetPasswordRequest;
import com.example.demo.dto.SessionResponse;
import com.example.demo.dto.UserResponse;
import com.example.demo.dto.VerifyEmailRequest;
import com.example.demo.exception.ApiException;
import com.example.demo.service.AuthService;
import com.example.demo.service.RefreshCookieService;
import com.example.demo.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshCookieService refreshCookieService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /**
     * Body: access token (client keeps it in memory).
     * Cookie: refresh token (HttpOnly).
     */
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request,
                              HttpServletRequest http, HttpServletResponse response) {
        AuthService.LoginResult result = authService.login(request,
                RequestUtils.userAgent(http), RequestUtils.clientIp(http));
        setRefreshCookie(response, result.refreshToken());
        return AuthResponse.of(result);
    }

    /**
     * Rotates the refresh token (new cookie + new access token) and
     * detects reuse of already-rotated tokens.
     */
    @PostMapping("/refresh")
    public AuthResponse refresh(HttpServletRequest http, HttpServletResponse response) {
        String rawToken = refreshCookieService.extract(http).orElse(null);
        if (rawToken == null) {
            clearRefreshCookie(response);
            throw ApiException.unauthorized("AUTH_REFRESH_MISSING", "Missing refresh token");
        }
        try {
            AuthService.LoginResult result = authService.refresh(rawToken,
                    RequestUtils.userAgent(http), RequestUtils.clientIp(http));
            setRefreshCookie(response, result.refreshToken());
            return AuthResponse.of(result);
        } catch (ApiException ex) {
            clearRefreshCookie(response);
            throw ex;
        }
    }

    /** Revokes the current device's session. Does not require a valid access token. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest http, HttpServletResponse response) {
        refreshCookieService.extract(http).ifPresent(authService::logout);
        clearRefreshCookie(response);
    }

    /** Revokes every session of the authenticated user. */
    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(@AuthenticationPrincipal Jwt principal) {
        authService.logoutAll(userIdOf(principal));
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt principal) {
        return authService.me(userIdOf(principal));
    }

    @GetMapping("/sessions")
    public List<SessionResponse> sessions(@AuthenticationPrincipal Jwt principal) {
        return authService.listSessions(userIdOf(principal), sessionIdOf(principal));
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeSession(@PathVariable UUID id, @AuthenticationPrincipal Jwt principal) {
        authService.revokeSession(userIdOf(principal), id);
    }

    /** Changes the password and revokes every other device's session. */
    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request,
                               @AuthenticationPrincipal Jwt principal) {
        authService.changePassword(userIdOf(principal), sessionIdOf(principal), request);
    }

    @PostMapping("/verify-email")
    public MessageResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request.token());
        return new MessageResponse("Email verified successfully");
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.email());
        return new MessageResponse("If the email exists, a password reset link has been sent");
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return new MessageResponse("Password has been reset, please sign in again");
    }

    private void setRefreshCookie(HttpServletResponse response, String rawToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookieService.build(rawToken).toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookieService.clear().toString());
    }

    private static UUID userIdOf(Jwt principal) {
        return UUID.fromString(principal.getSubject());
    }

    private static UUID sessionIdOf(Jwt principal) {
        String sid = principal.getClaimAsString("sid");
        return sid == null ? null : UUID.fromString(sid);
    }
}
