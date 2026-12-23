package com.example.demo.repository;

import com.example.demo.entity.Organization;
import com.example.demo.entity.OrganizationVerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
    boolean existsByTaxCode(String taxCode);

    List<Organization> findAllByVerificationStatusOrderByCreatedAtAsc(
            OrganizationVerificationStatus verificationStatus);
}
