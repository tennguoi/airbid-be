package com.example.demo.controller;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.entity.OrganizationRole;
import com.example.demo.entity.OrganizationType;
import com.example.demo.entity.OrganizationVerificationStatus;
import com.example.demo.service.OrganizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrganizationController.class)
class OrganizationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrganizationService organizationService;

    @Test
    void createOrganization_returnsCreatedAndOwnerRole() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        OrganizationResponse response = new OrganizationResponse(
                orgId,
                "Công ty Truyền thông ABC",
                OrganizationType.ADVERTISER,
                "0101234567",
                "0901234567",
                OrganizationVerificationStatus.UNVERIFIED,
                OrganizationRole.OWNER,
                OffsetDateTime.now()
        );

        when(organizationService.createOrganization(eq(userId), any(CreateOrganizationRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/organizations")
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Công ty Truyền thông ABC",
                                  "orgType": "ADVERTISER",
                                  "taxCode": "0101234567",
                                  "contactPhone": "0901234567"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orgId.toString()))
                .andExpect(jsonPath("$.name").value("Công ty Truyền thông ABC"))
                .andExpect(jsonPath("$.orgType").value("ADVERTISER"))
                .andExpect(jsonPath("$.myRole").value("OWNER"));
    }

    @Test
    void createOrganization_blankName_returnsBadRequest() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/organizations")
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "orgType": "STATION"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listMyOrganizations_returnsList() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        when(organizationService.listMyOrganizations(userId)).thenReturn(List.of(
                new OrganizationResponse(
                        orgId,
                        "Đài Phát Thanh XYZ",
                        OrganizationType.STATION,
                        null,
                        null,
                        OrganizationVerificationStatus.UNVERIFIED,
                        OrganizationRole.OWNER,
                        OffsetDateTime.now()
                )
        ));

        mockMvc.perform(get("/api/organizations/me")
                        .with(jwt().jwt(j -> j.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Đài Phát Thanh XYZ"))
                .andExpect(jsonPath("$[0].orgType").value("STATION"))
                .andExpect(jsonPath("$[0].myRole").value("OWNER"));
    }
}
