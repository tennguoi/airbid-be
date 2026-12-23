package com.example.demo.repository;

import com.example.demo.entity.OrganizationVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrganizationVerificationRepository extends JpaRepository<OrganizationVerification, UUID> {
    List<OrganizationVerification> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    List<OrganizationVerification> findAllByOrganizationIdInAndDecisionIsNullOrderByCreatedAtAsc(
            List<UUID> organizationIds);
}
