package com.example.demo.dto;

import com.example.demo.entity.OrganizationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrganizationRequest(
        @NotBlank(message = "Tên tổ chức không được để trống")
        @Size(max = 255, message = "Tên tổ chức tối đa 255 ký tự")
        String name,

        @NotNull(message = "Vui lòng chọn loại tổ chức (ADVERTISER hoặc STATION)")
        OrganizationType orgType,

        @Size(max = 64, message = "Mã số thuế tối đa 64 ký tự")
        String taxCode,

        @Size(max = 32, message = "Số điện thoại tối đa 32 ký tự")
        String contactPhone) {
}
