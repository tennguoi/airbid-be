package com.example.demo.dto;

import com.example.demo.entity.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        String platformRole,
        String status,
        Instant emailVerifiedAt,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPlatformRole().name(),
                user.getStatus().name(),
                user.getEmailVerifiedAt(),
                user.getCreatedAt());
    }
}
