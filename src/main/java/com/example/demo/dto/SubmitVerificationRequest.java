package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SubmitVerificationRequest(
        @NotBlank(message = "Vui lòng đính kèm link giấy tờ pháp lý")
        @Size(max = 2048, message = "Link giấy tờ tối đa 2048 ký tự")
        @Pattern(regexp = "^https?://\\S+$", message = "Link giấy tờ phải là URL http/https hợp lệ")
        String documentUrl,

        @Size(max = 64, message = "Số giấy phép kinh doanh tối đa 64 ký tự")
        String businessLicenseNo,

        @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
        String note) {
}
