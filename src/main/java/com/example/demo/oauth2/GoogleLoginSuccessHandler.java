package com.example.demo.oauth2;

import com.example.demo.service.AuthService;
import com.example.demo.service.RefreshCookieService;
import com.example.demo.util.RequestUtils;
import com.example.demo.config.AuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * After Google authorizes the user: upsert users/user_identities,
 * create an auth session and hand out the standard token pair - the
 * refresh token goes into the HttpOnly cookie, the browser is
 * redirected to the SPA which then calls /api/auth/refresh to pick up
 * its in-memory access token.
 */
@Component
@ConditionalOnProperty(name = "app.oauth2.google.enabled", havingValue = "true")
@RequiredArgsConstructor
public class GoogleLoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final AuthService authService;
    private final RefreshCookieService refreshCookieService;
    private final AuthProperties authProperties;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser) || oidcUser.getEmail() == null) {
            getRedirectStrategy().sendRedirect(request, response,
                    authProperties.frontendRedirectUrl() + "?error=oauth2_no_email");
            return;
        }

        AuthService.LoginResult result = authService.loginWithGoogle(
                "google",
                oidcUser.getSubject(),
                oidcUser.getEmail(),
                oidcUser.getFullName(),
                Boolean.TRUE.equals(oidcUser.getEmailVerified()),
                RequestUtils.userAgent(request),
                RequestUtils.clientIp(request));

        response.addHeader(HttpHeaders.SET_COOKIE,
                refreshCookieService.build(result.refreshToken()).toString());
        getRedirectStrategy().sendRedirect(request, response, authProperties.frontendRedirectUrl());
    }
}
