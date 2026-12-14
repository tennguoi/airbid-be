package com.example.demo.repository;

import com.example.demo.entity.AuthSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {

    /** Row-level lock so concurrent rotations of the same token serialize. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AuthSession s where s.refreshTokenHash = :hash")
    Optional<AuthSession> findByHashForUpdate(@Param("hash") String hash);

    Optional<AuthSession> findByRefreshTokenHash(String hash);

    List<AuthSession> findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(UUID userId);

    @Modifying
    @Query("update AuthSession s set s.revokedAt = :revokedAt where s.familyId = :familyId and s.revokedAt is null")
    int revokeFamily(@Param("familyId") UUID familyId, @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("update AuthSession s set s.revokedAt = :revokedAt where s.userId = :userId and s.revokedAt is null")
    int revokeAllForUser(@Param("userId") UUID userId, @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("update AuthSession s set s.revokedAt = :revokedAt where s.userId = :userId and s.revokedAt is null and s.id <> :keepSessionId")
    int revokeAllForUserExcept(@Param("userId") UUID userId, @Param("keepSessionId") UUID keepSessionId,
                               @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query("delete from AuthSession s where s.expiresAt < :cutoff or (s.revokedAt is not null and s.revokedAt < :cutoff)")
    int deleteStaleBefore(@Param("cutoff") Instant cutoff);
}
