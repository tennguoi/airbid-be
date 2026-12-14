package com.example.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param refreshTokenTtl     refresh token / session lifetime
 * @param refreshCookieName   HttpOnly cookie name carrying the raw refresh token
 * @param cookieSameSite      Lax by default; use Strict or None (with Secure) as needed
 * @param cookieSecure        must be true in production (HTTPS)
 * @param frontendBaseUrl     base URL used to build email verification / reset links
 * @param frontendRedirectUrl where the OAuth2 success handler redirects after login
 */
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(Duration refreshTokenTtl, String refreshCookieName, String cookieSameSite,
                             Boolean cookieSecure, String frontendBaseUrl, String frontendRedirectUrl) {

    public AuthProperties {
        if (refreshTokenTtl == null) {
            refreshTokenTtl = Duration.ofDays(7);
        }
        if (refreshCookieName == null || refreshCookieName.isBlank()) {
            refreshCookieName = "refresh_token";
        }
        if (cookieSameSite == null || cookieSameSite.isBlank()) {
            cookieSameSite = "Lax";
        }
        if (cookieSecure == null) {
            cookieSecure = true;
        }
        if (frontendBaseUrl == null || frontendBaseUrl.isBlank()) {
            frontendBaseUrl = "http://localhost:3000";
        }
        if (frontendRedirectUrl == null || frontendRedirectUrl.isBlank()) {
            frontendRedirectUrl = frontendBaseUrl + "/auth/callback";
        }
    }
}
