package com.example.demo.repository;

import com.example.demo.entity.ActionTokenType;
import com.example.demo.entity.UserActionToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserActionTokenRepository extends JpaRepository<UserActionToken, UUID> {

    Optional<UserActionToken> findByTokenHashAndTypeAndUsedAtIsNull(String tokenHash, ActionTokenType type);

    @Modifying
    @Query("update UserActionToken t set t.usedAt = :usedAt where t.userId = :userId and t.type = :type and t.usedAt is null")
    int invalidatePending(@Param("userId") UUID userId, @Param("type") ActionTokenType type, @Param("usedAt") Instant usedAt);

    @Modifying
    @Query("delete from UserActionToken t where t.expiresAt < :cutoff or t.usedAt < :cutoff")
    int deleteStaleBefore(@Param("cutoff") Instant cutoff);
}
