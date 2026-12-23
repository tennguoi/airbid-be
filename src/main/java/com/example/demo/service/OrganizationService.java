package com.example.demo.service;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.dto.PendingVerificationResponse;
import com.example.demo.dto.ReviewVerificationRequest;
import com.example.demo.dto.SubmitVerificationRequest;
import com.example.demo.dto.VerificationResponse;
import com.example.demo.entity.OrganizationVerification;
import com.example.demo.repository.OrganizationVerificationRepository;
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

import java.time.OffsetDateTime;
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
    private final OrganizationVerificationRepository verificationRepository;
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

    @Transactional(readOnly = true)
    public List<PendingVerificationResponse> listPendingVerifications() {
        List<Organization> pendingOrganizations =
                organizationRepository.findAllByVerificationStatusOrderByCreatedAtAsc(
                        OrganizationVerificationStatus.PENDING);
        if (pendingOrganizations.isEmpty()) {
            return List.of();
        }

        List<UUID> organizationIds = pendingOrganizations.stream()
                .map(Organization::getId)
                .toList();
        Map<UUID, Organization> organizationsById = pendingOrganizations.stream()
                .collect(Collectors.toMap(Organization::getId, Function.identity()));

        return verificationRepository
                .findAllByOrganizationIdInAndDecisionIsNullOrderByCreatedAtAsc(organizationIds)
                .stream()
                .filter(verification -> organizationsById.containsKey(verification.getOrganizationId()))
                .map(verification -> PendingVerificationResponse.of(
                        organizationsById.get(verification.getOrganizationId()), verification))
                .toList();
    }


    @Transactional
    public VerificationResponse submitVerification(UUID userId, UUID organizationId,
                                                   SubmitVerificationRequest request) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tổ chức"));
        requireRole(org, userId, OrganizationRole.OWNER, OrganizationRole.MANAGER);

        OrganizationVerificationStatus status = org.getVerificationStatus();
        if (status == OrganizationVerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hồ sơ đang chờ xét duyệt, không thể gửi lại lúc này");
        }
        if (status == OrganizationVerificationStatus.VERIFIED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tổ chức đã được xác minh, không cần gửi hồ sơ");
        }
        if (status == OrganizationVerificationStatus.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tổ chức đang bị tạm ngưng, vui lòng liên hệ bộ phận hỗ trợ");
        }
        OrganizationVerification submission = new OrganizationVerification();
        submission.setOrganizationId(org.getId());
        submission.setSubmittedBy(userId);
        submission.setDocumentUrl(request.documentUrl().trim());
        submission.setBusinessLicenseNo(trimOrNull(request.businessLicenseNo()));
        submission.setNote(trimOrNull(request.note()));
        verificationRepository.save(submission);

        org.setVerificationStatus(OrganizationVerificationStatus.PENDING);

        return VerificationResponse.of(submission);
    }

    @Transactional(readOnly = true)
    public List<VerificationResponse> listVerifications(UUID userId, UUID organizationId) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tổ chức"));
        requireRole(org, userId, OrganizationRole.OWNER, OrganizationRole.MANAGER, OrganizationRole.MEMBER);

        return verificationRepository.findAllByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(VerificationResponse::of)
                .toList();
    }

   
    @Transactional
    public VerificationResponse reviewVerification(UUID reviewerId, UUID organizationId,
                                                   ReviewVerificationRequest request) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tổ chức"));
        if (org.getVerificationStatus() != OrganizationVerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tổ chức không có hồ sơ nào đang chờ xét duyệt");
        }

        OrganizationVerification latest = verificationRepository
                .findAllByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .filter(v -> v.getDecision() == null)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Không tìm thấy hồ sơ đang chờ xét duyệt"));

        if (request.requiresNote() && (request.decisionNote() == null || request.decisionNote().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Vui lòng nhập lý do khi yêu cầu bổ sung, từ chối hoặc tạm ngưng");
        }

        latest.setDecision(request.decision());
        latest.setDecisionNote(trimOrNull(request.decisionNote()));
        latest.setReviewedBy(reviewerId);
        latest.setReviewedAt(OffsetDateTime.now());

        org.setVerificationStatus(OrganizationVerificationStatus.valueOf(request.decision().name()));

        return VerificationResponse.of(latest);
    }

    private void requireRole(Organization org, UUID userId, OrganizationRole... allowed) {
        OrganizationMember member = memberRepository.findByOrganizationIdAndUserId(org.getId(), userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không thuộc tổ chức này"));
        for (OrganizationRole role : allowed) {
            if (member.getRole() == role) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện hành động này");
    }

    private String trimOrNull(String value) {
        if (value == null)
            return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
