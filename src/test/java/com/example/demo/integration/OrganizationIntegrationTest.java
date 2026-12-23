package com.example.demo.integration;

import com.example.demo.dto.CreateOrganizationRequest;
import com.example.demo.dto.OrganizationResponse;
import com.example.demo.dto.ReviewVerificationRequest;
import com.example.demo.dto.SubmitVerificationRequest;
import com.example.demo.entity.OrganizationRole;
import com.example.demo.entity.OrganizationVerificationDecision;
import com.example.demo.entity.OrganizationType;
import com.example.demo.entity.PlatformRole;
import com.example.demo.entity.User;
import com.example.demo.entity.UserStatus;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.OrganizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
class OrganizationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    private static final AtomicInteger TAX_SEQUENCE = new AtomicInteger(200_000_000);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationService organizationService;

    // ===== Helpers =====

    private User newUser(UserStatus status) {
        User user = new User();
        user.setEmail(UUID.randomUUID() + "@airbid.local");
        user.setFullName("Test User");
        user.setPlatformRole(PlatformRole.USER);
        user.setStatus(status);
        return userRepository.save(user);
    }

    private User newUser() {
        return newUser(UserStatus.ACTIVE);
    }

    private static String newTaxCode() {
        return "0" + TAX_SEQUENCE.incrementAndGet();
    }

    private static CreateOrganizationRequest request(String name, OrganizationType type, String taxCode) {
        return new CreateOrganizationRequest(name, type, taxCode, "0988777666");
    }

    private static CreateOrganizationRequest request(String taxCode) {
        return request("Org " + taxCode, OrganizationType.STATION, taxCode);
    }

    // ===== Tạo và liệt kê =====

    @ParameterizedTest
    @EnumSource(OrganizationType.class)
    void create_everyType_returnsOwner(OrganizationType type) {
        User user = newUser();

        OrganizationResponse created = organizationService.createOrganization(
                user.getId(), request("Đài Tiếng Nói Demo", type, newTaxCode()));

        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Đài Tiếng Nói Demo");
        assertThat(created.orgType()).isEqualTo(type);
        assertThat(created.myRole()).isEqualTo(OrganizationRole.OWNER);
    }

    @Test
    void list_newUser_isEmpty() {
        assertThat(organizationService.listMyOrganizations(newUser().getId())).isEmpty();
    }

    @Test
    void list_multipleOrganizations_returnsAllWithoutDuplicates() {
        User user = newUser();
        var first = organizationService.createOrganization(user.getId(), request(newTaxCode()));
        var second = organizationService.createOrganization(user.getId(), request(newTaxCode()));

        assertThat(organizationService.listMyOrganizations(user.getId()))
                .extracting(OrganizationResponse::id)
                .containsExactlyInAnyOrder(first.id(), second.id());
    }

    @Test
    void list_doesNotLeakOtherUsersOrganizations() {
        User first = newUser();
        User second = newUser();
        var mine = organizationService.createOrganization(first.getId(), request(newTaxCode()));
        var theirs = organizationService.createOrganization(second.getId(), request(newTaxCode()));

        assertThat(organizationService.listMyOrganizations(first.getId()))
                .extracting(OrganizationResponse::id)
                .containsExactly(mine.id());
        assertThat(organizationService.listMyOrganizations(second.getId()))
                .extracting(OrganizationResponse::id)
                .containsExactly(theirs.id());
    }

    // ===== Quy tắc nghiệp vụ (giả định, xóa test nếu dự án không có quy tắc đó) =====

    @Test
    void create_unknownUser_throws() {
        User user = newUser();
        userRepository.delete(user);

        assertThatThrownBy(() -> organizationService.createOrganization(user.getId(), request(newTaxCode())))
                .isInstanceOf(RuntimeException.class);
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
    void create_inactiveUser_throws(UserStatus status) {
        User user = newUser(status);

        assertThatThrownBy(() -> organizationService.createOrganization(user.getId(), request(newTaxCode())))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void create_duplicateTaxCode_throwsAndLeavesNoMembership() {
        String taxCode = newTaxCode();
        organizationService.createOrganization(newUser().getId(), request(taxCode));
        User other = newUser();

        assertThatThrownBy(() -> organizationService.createOrganization(other.getId(), request(taxCode)))
                .isInstanceOf(RuntimeException.class);
        assertThat(organizationService.listMyOrganizations(other.getId())).isEmpty();
    }

    @Test
    void create_concurrentDuplicateTaxCode_onlyOneSucceeds() throws InterruptedException {
        String taxCode = newTaxCode();
        List<User> users = List.of(newUser(), newUser());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        int succeeded = 0;

        try (var executor = Executors.newFixedThreadPool(2)) {
            for (User user : users) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return organizationService.createOrganization(user.getId(), request(taxCode));
                }));
            }
            start.countDown();

            for (Future<?> future : futures) {
                try {
                    future.get();
                    succeeded++;
                } catch (ExecutionException expected) {
                    // request thua phải bị từ chối
                }
            }
        }

        assertThat(succeeded).isEqualTo(1);
    }

    // ===== Xac minh to chuc (P1-02) =====

    @Test
    void verificationFlow_submitThenReview_updatesStatusAndHistory() {
        User owner = newUser();
        OrganizationResponse org = organizationService.createOrganization(
                owner.getId(), request(newTaxCode()));

        var submitted = organizationService.submitVerification(owner.getId(), org.id(),
                new SubmitVerificationRequest("https://example.com/license.pdf", "0101234567", "Giấy phép kinh doanh"));
        assertThat(submitted.decision()).isNull();

        // Dang PENDING khong cho gui tiep
        assertThatThrownBy(() -> organizationService.submitVerification(owner.getId(), org.id(),
                new SubmitVerificationRequest("https://example.com/license2.pdf", null, null)))
                .isInstanceOf(ResponseStatusException.class);

        // Reviewer yeu cau bo sung -> trang thai NEEDS_INFO, co ly do
        var decision = organizationService.reviewVerification(java.util.UUID.randomUUID(), org.id(),
                new ReviewVerificationRequest(OrganizationVerificationDecision.NEEDS_INFO, "Ảnh giấy phép bị mờ"));
        assertThat(decision.decision()).isEqualTo(OrganizationVerificationDecision.NEEDS_INFO);

        // Sau khi bo sung co the gui lai
        var resubmitted = organizationService.submitVerification(owner.getId(), org.id(),
                new SubmitVerificationRequest("https://example.com/license3.pdf", null, "Đã chụp rõ hơn"));
        assertThat(resubmitted.decision()).isNull();

        var history = organizationService.listVerifications(owner.getId(), org.id());
        assertThat(history).hasSize(2);
    }

    @Test
    void verification_nonMember_throws() {
        User owner = newUser();
        User outsider = newUser();
        OrganizationResponse org = organizationService.createOrganization(
                owner.getId(), request(newTaxCode()));

        assertThatThrownBy(() -> organizationService.submitVerification(outsider.getId(), org.id(),
                new SubmitVerificationRequest("https://example.com/license.pdf", null, null)))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(organizationService.listVerifications(outsider.getId(), org.id()))
                .isEqualTo(java.util.List.of());
    }
}
