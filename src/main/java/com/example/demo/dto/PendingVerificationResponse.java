package com.example.demo.dto;

import com.example.demo.entity.Organization;
import com.example.demo.entity.OrganizationType;
import com.example.demo.entity.OrganizationVerification;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PendingVerificationResponse(
        UUID verificationId,
        UUID organizationId,
        String organizationName,
        OrganizationType organizationType,
        String taxCode,
        String contactPhone,
        String documentUrl,
        String businessLicenseNo,
        String submitterNote,
        OffsetDateTime submittedAt) {

    public static PendingVerificationResponse of(Organization organization, OrganizationVerification verification) {
        return new PendingVerificationResponse(
                verification.getId(),
                organization.getId(),
                organization.getName(),
                organization.getOrgType(),
                organization.getTaxCode(),
                organization.getContactPhone(),
                verification.getDocumentUrl(),
                verification.getBusinessLicenseNo(),
                verification.getNote(),
                verification.getCreatedAt()
        );
    }
}
