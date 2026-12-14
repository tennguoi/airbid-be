package com.example.demo.service;

import com.example.demo.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Dev stand-in for real email delivery: verification/reset links are
 * logged instead of sent. Wire JavaMailSender here for production.
 * WARNING: raw tokens in logs are for local development only.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EmailService {

    private final AuthProperties authProperties;

    public void sendVerificationEmail(String to, String rawToken) {
        String link = authProperties.frontendBaseUrl() + "/verify-email?token=" + rawToken;
        log.info("[DEV-EMAIL] to={} subject='Verify your email' verificationLink={}", to, link);
    }

    public void sendPasswordResetEmail(String to, String rawToken) {
        String link = authProperties.frontendBaseUrl() + "/reset-password?token=" + rawToken;
        log.info("[DEV-EMAIL] to={} subject='Reset your password' resetLink={}", to, link);
    }
}
