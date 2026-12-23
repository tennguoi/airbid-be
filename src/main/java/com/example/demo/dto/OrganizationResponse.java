package com.example.demo.dto;

import com.example.demo.entity.Organization;
import com.example.demo.entity.OrganizationRole;
import com.example.demo.entity.OrganizationType;
import com.example.demo.entity.OrganizationVerificationStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        OrganizationType orgType,
        String taxCode,
        String contactPhone,
        OrganizationVerificationStatus verificationStatus,
        boolean canBid,
        OrganizationRole myRole,
        OffsetDateTime createdAt) {

    public static OrganizationResponse of(Organization org, OrganizationRole myRole) {
        return new OrganizationResponse(
                org.getId(),
                org.getName(),
                org.getOrgType(),
                org.getTaxCode(),
                org.getContactPhone(),
                org.getVerificationStatus(),
                org.getVerificationStatus() == OrganizationVerificationStatus.VERIFIED,
                myRole,
                org.getCreatedAt()
        );
    }
}
