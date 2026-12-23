package com.example.demo.controller;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.dto.PendingVerificationResponse;
import com.example.demo.dto.VerificationResponse;
import com.example.demo.entity.OrganizationRole;
import com.example.demo.entity.OrganizationType;
import com.example.demo.entity.OrganizationVerificationDecision;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
                "Cong ty Truyen thong ABC",
                OrganizationType.ADVERTISER,
                "0101234567",
                "0901234567",
                OrganizationVerificationStatus.UNVERIFIED,
                false,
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
                                  "name": "Cong ty Truyen thong ABC",
                                  "orgType": "ADVERTISER",
                                  "taxCode": "0101234567",
                                  "contactPhone": "0901234567"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orgId.toString()))
                .andExpect(jsonPath("$.name").value("Cong ty Truyen thong ABC"))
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
                        "Dai Phat Thanh XYZ",
                        OrganizationType.STATION,
                        null,
                        null,
                        OrganizationVerificationStatus.VERIFIED,
                        true,
                        OrganizationRole.OWNER,
                        OffsetDateTime.now()
                )
        ));

        mockMvc.perform(get("/api/organizations/me")
                        .with(jwt().jwt(j -> j.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Dai Phat Thanh XYZ"))
                .andExpect(jsonPath("$[0].orgType").value("STATION"))
                .andExpect(jsonPath("$[0].myRole").value("OWNER"))
                .andExpect(jsonPath("$[0].canBid").value(true));
    }

    // ===== P1-02: Gui ho so xac minh =====

    @Test
    void submitVerification_returnsCreatedAndPending() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        VerificationResponse response = new VerificationResponse(
                UUID.randomUUID(),
                orgId,
                "https://drive.example.com/license.pdf",
                "0101234567",
                "Giay phep kinh doanh",
                null,
                null,
                null,
                OffsetDateTime.now()
        );

        when(organizationService.submitVerification(eq(userId), eq(orgId), any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/organizations/{id}/verification", orgId)
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documentUrl": "https://drive.example.com/license.pdf",
                                  "businessLicenseNo": "0101234567",
                                  "note": "Giay phep kinh doanh"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.organizationId").value(orgId.toString()))
                .andExpect(jsonPath("$.documentUrl").value("https://drive.example.com/license.pdf"))
                .andExpect(jsonPath("$.decision").doesNotExist());
    }

    @Test
    void submitVerification_missingDocumentUrl_returnsBadRequest() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        mockMvc.perform(post("/api/organizations/{id}/verification", orgId)
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submitVerification_invalidDocumentUrl_returnsBadRequest() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        mockMvc.perform(post("/api/organizations/{id}/verification", orgId)
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documentUrl": "khong-phai-url",
                                  "note": "giay to"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listVerifications_returnsHistory() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        when(organizationService.listVerifications(userId, orgId)).thenReturn(List.of(
                new VerificationResponse(
                        UUID.randomUUID(),
                        orgId,
                        "https://drive.example.com/license.pdf",
                        null,
                        null,
                        OrganizationVerificationDecision.NEEDS_INFO,
                        "Anh giay phep mo",
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                )
        ));

        mockMvc.perform(get("/api/organizations/{id}/verification", orgId)
                        .with(jwt().jwt(j -> j.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].decision").value("NEEDS_INFO"))
                .andExpect(jsonPath("$[0].decisionNote").value("Anh giay phep mo"));
    }

    // ===== P1-02: Reviewer ra quyet dinh =====

    @Test
    void reviewVerification_asAdmin_returnsDecision() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        VerificationResponse response = new VerificationResponse(
                UUID.randomUUID(),
                orgId,
                "https://drive.example.com/license.pdf",
                null,
                null,
                OrganizationVerificationDecision.VERIFIED,
                "Ho so day du",
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );

        when(organizationService.reviewVerification(eq(adminId), eq(orgId), any()))
                .thenReturn(response);

        mockMvc.perform(patch("/api/organizations/{id}/verification/decision", orgId)
                        .with(jwt().jwt(j -> j.subject(adminId.toString()).claim("role", "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "VERIFIED",
                                  "decisionNote": "Ho so day du"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("VERIFIED"));
    }

    @Test
    void reviewVerification_asNormalUser_returnsForbidden() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        mockMvc.perform(patch("/api/organizations/{id}/verification/decision", orgId)
                        .with(jwt().jwt(j -> j.subject(userId.toString()).claim("role", "USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "VERIFIED"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void listPendingVerifications_asAdmin_returnsPendingOrganizations() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        when(organizationService.listPendingVerifications()).thenReturn(List.of(
                new PendingVerificationResponse(
                        UUID.randomUUID(),
                        orgId,
                        "Cong ty ABC",
                        OrganizationType.ADVERTISER,
                        "0101234567",
                        "0901234567",
                        "https://drive.example.com/license.pdf",
                        "0101234567",
                        "Ho so xac minh",
                        OffsetDateTime.now()
                )
        ));

        mockMvc.perform(get("/api/organizations/verifications/pending")
                        .with(jwt().jwt(j -> j.subject(adminId.toString()).claim("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].organizationId").value(orgId.toString()))
                .andExpect(jsonPath("$[0].organizationName").value("Cong ty ABC"))
                .andExpect(jsonPath("$[0].documentUrl").value("https://drive.example.com/license.pdf"));
    }

    @Test
    void listPendingVerifications_asNormalUser_returnsForbidden() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(get("/api/organizations/verifications/pending")
                        .with(jwt().jwt(j -> j.subject(userId.toString()).claim("role", "USER"))))
                .andExpect(status().isForbidden());
    }
}
