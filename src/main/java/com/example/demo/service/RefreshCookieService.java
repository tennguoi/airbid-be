package com.example.demo.service;

import com.example.demo.config.AuthProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * The raw refresh token never lives in the browser's JS - it is only
 * transported in an HttpOnly cookie scoped to /api/auth, so it is
 * automatically attached to refresh/logout calls and invisible to
 * JavaScript (XSS mitigation).
 */
@Service
@RequiredArgsConstructor
public class RefreshCookieService {

    private static final String COOKIE_PATH = "/api/auth";

    private final AuthProperties properties;

    public ResponseCookie build(String rawRefreshToken) {
        return baseCookie()
                .value(rawRefreshToken)
                .maxAge(properties.refreshTokenTtl())
                .build();
    }

    public ResponseCookie clear() {
        return baseCookie()
                .value("")
                .maxAge(0)
                .build();
    }

    public Optional<String> extract(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (properties.refreshCookieName().equals(cookie.getName())) {
                return Optional.ofNullable(cookie.getValue()).filter(value -> !value.isBlank());
            }
        }
        return Optional.empty();
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie() {
        return ResponseCookie.from(properties.refreshCookieName())
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite(properties.cookieSameSite())
                .path(COOKIE_PATH);
    }
}
