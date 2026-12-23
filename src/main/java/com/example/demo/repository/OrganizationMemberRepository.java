package com.example.demo.repository;

import com.example.demo.entity.OrganizationMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, UUID> {
    List<OrganizationMember> findAllByUserIdOrderByCreatedAtDesc(UUID userId);

    java.util.Optional<OrganizationMember> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);
}
