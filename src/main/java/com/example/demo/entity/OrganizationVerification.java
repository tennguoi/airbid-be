package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Một lần gửi hồ sơ xác minh của tổ chức. Mỗi lần gửi tạo một dòng mới
 * để giữ lịch sử: hồ sơ, ghi chú người gửi và quyết định của reviewer.
 */
@Entity
@Table(name = "organization_verifications")
@Getter
@Setter
@NoArgsConstructor
public class OrganizationVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "submitted_by", nullable = false)
    private UUID submittedBy;

    @Column(name = "business_license_no", length = 64)
    private String businessLicenseNo;

    @Column(name = "document_url", nullable = false)
    private String documentUrl;

    @Column
    private String note;

    /** Quyết định của reviewer - null khi hồ sơ đang chờ xét duyệt. */
    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private OrganizationVerificationDecision decision;

    /** Lý do cần bổ sung / từ chối / tạm ngưng của reviewer. */
    @Column(name = "decision_note")
    private String decisionNote;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private OffsetDateTime reviewedAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}
