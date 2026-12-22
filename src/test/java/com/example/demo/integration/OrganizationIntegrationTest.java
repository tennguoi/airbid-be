package com.example.demo.integration;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.entity.OrganizationRole;
import com.example.demo.entity.OrganizationType;
import com.example.demo.entity.PlatformRole;
import com.example.demo.entity.User;
import com.example.demo.entity.UserStatus;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.OrganizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class OrganizationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationService organizationService;

    @Test
    void createAndListOrganization_persistsInPostgresWithOwnerRole() {
        User user = new User();
        user.setEmail("owner-test@airbid.local");
        user.setFullName("Owner Test");
        user.setPlatformRole(PlatformRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        User savedUser = userRepository.save(user);

        OrganizationResponse created = organizationService.createOrganization(
                savedUser.getId(),
                new CreateOrganizationRequest(
                        "Đài Tiếng Nói Demo",
                        OrganizationType.STATION,
                        "0109998888",
                        "0988777666"
                )
        );

        assertThat(created.id()).isNotNull();
        assertThat(created.myRole()).isEqualTo(OrganizationRole.OWNER);
        assertThat(created.orgType()).isEqualTo(OrganizationType.STATION);

        List<OrganizationResponse> mine = organizationService.listMyOrganizations(savedUser.getId());
        assertThat(mine).hasSize(1);
        assertThat(mine.getFirst().name()).isEqualTo("Đài Tiếng Nói Demo");
    }
}
