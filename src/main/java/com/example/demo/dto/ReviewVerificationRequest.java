package com.example.demo.dto;

import com.example.demo.entity.OrganizationVerificationDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewVerificationRequest(
        @NotNull(message = "Vui lòng chọn quyết định (VERIFIED, NEEDS_INFO, REJECTED hoặc SUSPENDED)")
        OrganizationVerificationDecision decision,

        @Size(max = 1000, message = "Lý do quyết định tối đa 1000 ký tự")
        String decisionNote) {

    public boolean requiresNote() {
        return decision != OrganizationVerificationDecision.VERIFIED;
    }
}
