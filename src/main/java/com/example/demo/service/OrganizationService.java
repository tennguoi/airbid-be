package com.example.demo.service;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.entity.Organization;
import com.example.demo.entity.OrganizationMember;
import com.example.demo.entity.OrganizationRole;
import com.example.demo.entity.OrganizationVerificationStatus;
import com.example.demo.entity.User;
import com.example.demo.entity.UserStatus;
import com.example.demo.repository.OrganizationMemberRepository;
import com.example.demo.repository.OrganizationRepository;
import com.example.demo.repository.UserRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final UserRepository userRepository;

    @Transactional
    public OrganizationResponse createOrganization(UUID userId, CreateOrganizationRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy user"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không hoạt động");
        }

        String taxCode = trimOrNull(request.taxCode());
        if (taxCode != null && organizationRepository.existsByTaxCode(taxCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã số thuế đã tồn tại");
        }

        Organization org = new Organization();
        org.setName(request.name().trim());
        org.setOrgType(request.orgType());
        org.setTaxCode(taxCode);
        org.setContactPhone(trimOrNull(request.contactPhone()));
        org.setVerificationStatus(OrganizationVerificationStatus.UNVERIFIED);
        org.setCreatedBy(userId);

        Organization saved = organizationRepository.save(org);

        OrganizationMember owner = new OrganizationMember();
        owner.setOrganizationId(saved.getId());
        owner.setUserId(userId);
        owner.setRole(OrganizationRole.OWNER);
        memberRepository.save(owner);

        return OrganizationResponse.of(saved, OrganizationRole.OWNER);
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> listMyOrganizations(UUID userId) {
        List<OrganizationMember> memberships = memberRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        if (memberships.isEmpty()) {
            return List.of();
        }
        List<UUID> orgIds = memberships.stream()
                .map(OrganizationMember::getOrganizationId)
                .toList();
        Map<UUID, Organization> orgMap = organizationRepository.findAllById(orgIds).stream()
                .collect(Collectors.toMap(Organization::getId, Function.identity()));

        return memberships.stream()
                .filter(m -> orgMap.containsKey(m.getOrganizationId()))
                .map(m -> OrganizationResponse.of(orgMap.get(m.getOrganizationId()), m.getRole()))
                .toList();
    }

    private String trimOrNull(String value) {
        if (value == null)
            return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
