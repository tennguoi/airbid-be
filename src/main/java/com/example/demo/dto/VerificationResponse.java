package com.example.demo.dto;

import com.example.demo.entity.OrganizationVerification;
import com.example.demo.entity.OrganizationVerificationDecision;

import java.time.OffsetDateTime;
import java.util.UUID;

public record VerificationResponse(
        UUID id,
        UUID organizationId,
        String documentUrl,
        String businessLicenseNo,
        String note,
        OrganizationVerificationDecision decision,
        String decisionNote,
        OffsetDateTime reviewedAt,
        OffsetDateTime createdAt) {

    public static VerificationResponse of(OrganizationVerification v) {
        return new VerificationResponse(
                v.getId(),
                v.getOrganizationId(),
                v.getDocumentUrl(),
                v.getBusinessLicenseNo(),
                v.getNote(),
                v.getDecision(),
                v.getDecisionNote(),
                v.getReviewedAt(),
                v.getCreatedAt()
        );
    }
}
