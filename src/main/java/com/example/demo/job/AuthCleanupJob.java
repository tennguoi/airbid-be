package com.example.demo.job;

import com.example.demo.repository.AuthSessionRepository;
import com.example.demo.repository.UserActionTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Housekeeping: purge sessions and one-time tokens that have been
 * expired/revoked/used for more than 30 days.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class AuthCleanupJob {

    private static final Duration RETENTION = Duration.ofDays(30);

    private final AuthSessionRepository sessions;
    private final UserActionTokenRepository actionTokens;

    @Scheduled(cron = "${app.auth.cleanup-cron:0 0 3 * * *}")
    @Transactional
    public void cleanup() {
        Instant cutoff = Instant.now().minus(RETENTION);
        int removedSessions = sessions.deleteStaleBefore(cutoff);
        int removedTokens = actionTokens.deleteStaleBefore(cutoff);
        if (removedSessions > 0 || removedTokens > 0) {
            log.info("Auth cleanup: removed {} stale sessions and {} action tokens", removedSessions, removedTokens);
        }
    }
}
