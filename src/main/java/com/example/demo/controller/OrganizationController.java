package com.example.demo.controller;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.dto.PendingVerificationResponse;
import com.example.demo.dto.ReviewVerificationRequest;
import com.example.demo.dto.SubmitVerificationRequest;
import com.example.demo.dto.VerificationResponse;
import com.example.demo.service.OrganizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations")
@RequiredArgsConstructor
public class OrganizationController {

    private final OrganizationService organizationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationResponse createOrganization(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateOrganizationRequest request) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return organizationService.createOrganization(userId, request);
    }

    @GetMapping("/me")
    public List<OrganizationResponse> listMyOrganizations(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return organizationService.listMyOrganizations(userId);
    }

    /** Danh sách hồ sơ đang chờ xét duyệt, chỉ dành cho reviewer cấp sàn. */
    @GetMapping("/verifications/pending")
    public List<PendingVerificationResponse> listPendingVerifications(
            @AuthenticationPrincipal Jwt jwt) {
        if (!isPlatformReviewer(jwt)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ reviewer của sàn mới có quyền xem hồ sơ chờ duyệt");
        }
        return organizationService.listPendingVerifications();
    }

    /** Gửi hồ sơ xác minh (chỉ OWNER/MANAGER, khi tổ chức chưa chờ/đã duyệt). */
    @PostMapping("/{id}/verification")
    @ResponseStatus(HttpStatus.CREATED)
    public VerificationResponse submitVerification(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SubmitVerificationRequest request) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return organizationService.submitVerification(userId, id, request);
    }

    /** Lịch sử gửi hồ sơ + quyết định xét duyệt của tổ chức. */
    @GetMapping("/{id}/verification")
    public List<VerificationResponse> listVerifications(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return organizationService.listVerifications(userId, id);
    }

    /** Reviewer của sàn (ADMIN/SUPER_ADMIN) ra quyết định cho hồ sơ đang chờ. */
    @PatchMapping("/{id}/verification/decision")
    public VerificationResponse reviewVerification(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ReviewVerificationRequest request) {
        if (!isPlatformReviewer(jwt)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ reviewer của sàn mới có quyền xét duyệt");
        }
        UUID reviewerId = UUID.fromString(jwt.getSubject());
        return organizationService.reviewVerification(reviewerId, id, request);
    }

    private static boolean isPlatformReviewer(Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        return "ADMIN".equals(role) || "SUPER_ADMIN".equals(role);
    }
}
