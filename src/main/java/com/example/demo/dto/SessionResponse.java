package com.example.demo.dto;

import java.time.Instant;
import java.util.UUID;

public record SessionResponse(UUID id, String userAgent, String ipAddress, Instant lastUsedAt,
                              Instant createdAt, boolean current) {
}
