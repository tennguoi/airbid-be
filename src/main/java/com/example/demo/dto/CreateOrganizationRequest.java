package com.example.demo.dto;

import com.example.demo.entity.OrganizationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateOrganizationRequest(
        @NotBlank(message = "Tên tổ chức không được để trống")
        @Size(max = 255, message = "Tên tổ chức tối đa 255 ký tự")
        String name,

        @NotNull(message = "Vui lòng chọn loại tổ chức (ADVERTISER hoặc STATION)")
        OrganizationType orgType,

        @Size(max = 64, message = "Mã số thuế tối đa 64 ký tự")
        @Pattern(regexp = "^\\d{10}(-\\d{3})?$", message = "Mã số thuế gồm 10 chữ số hoặc 13 chữ số dạng NNNNNNNNNN-NNN")
        String taxCode,

        @Size(max = 32, message = "Số điện thoại tối đa 32 ký tự")
        @Pattern(regexp = "^0\\d{9,10}$", message = "Số điện thoại không hợp lệ (ví dụ: 0901234567)")
        String contactPhone) {
}
