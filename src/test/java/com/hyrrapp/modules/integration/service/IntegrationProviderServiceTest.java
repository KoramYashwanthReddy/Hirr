package com.hyrrapp.modules.integration.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.CatalogPageResponse;
import com.hyrrapp.modules.integration.dto.CategoryCountDto;
import com.hyrrapp.modules.integration.dto.ChangeProviderStatusRequest;
import com.hyrrapp.modules.integration.dto.CreateProviderRequest;
import com.hyrrapp.modules.integration.dto.IntegrationProviderDto;
import com.hyrrapp.modules.integration.dto.UpdateProviderRequest;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ProviderLifecycleStatus;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IntegrationProviderServiceTest {

    @Autowired
    private IntegrationProviderService providerService;

    @Autowired
    private IntegrationProviderRepository providerRepository;

    @Autowired
    private UserRepository userRepository;

    private UserPrincipal adminPrincipal;
    private UserPrincipal regularUserPrincipal;

    @BeforeEach
    void setUp() {
        providerRepository.deleteAll();
        User adminUser = userRepository.findByEmail("admin@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("admin@hyrrapp.com")
                        .password("TestPassword123!")
                        .firstName("Admin")
                        .lastName("Platform")
                        .role(Role.SUPER_ADMIN)
                        .enabled(true)
                        .build()));
        adminPrincipal = UserPrincipal.create(adminUser);

        User regularUser = userRepository.findByEmail("user@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("user@hyrrapp.com")
                        .password("TestPassword123!")
                        .firstName("Regular")
                        .lastName("Candidate")
                        .role(Role.USER)
                        .enabled(true)
                        .build()));
        regularUserPrincipal = UserPrincipal.create(regularUser);

        // Seed default providers
        providerService.initializeDefaultProviders();
    }

    @Test
    @DisplayName("getCatalog returns paginated results and filters by category")
    void testGetCatalogFacetedSearch() {
        CatalogPageResponse<IntegrationProviderDto> page = providerService.getCatalog(
                regularUserPrincipal,
                null,
                IntegrationCategory.COMMUNICATIONS,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertThat(page).isNotNull();
        assertThat(page.getItems()).isNotEmpty();
        assertThat(page.getItems()).allMatch(p -> p.getCategory() == IntegrationCategory.COMMUNICATIONS);
    }

    @Test
    @DisplayName("Search by name or keyword returns matched providers case-insensitively")
    void testGetCatalogSearchKeyword() {
        CatalogPageResponse<IntegrationProviderDto> page = providerService.getCatalog(
                regularUserPrincipal,
                "Slack",
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertThat(page.getItems()).hasSize(1);
        assertThat(page.getItems().getFirst().getProviderId()).isEqualTo("slack");
    }

    @Test
    @DisplayName("Regular users cannot see DRAFT or DISABLED providers")
    void testOrdinaryUserCannotSeeDraftOrDisabledProviders() {
        // Create draft provider using admin
        CreateProviderRequest draftReq = CreateProviderRequest.builder()
                .providerKey("draft-service")
                .name("Draft Service")
                .description("Internal test draft connector")
                .category(IntegrationCategory.PRODUCTIVITY_STORAGE)
                .authType(IntegrationAuthType.API_KEY)
                .supportedScopes(List.of(IntegrationScope.PERSONAL_USER))
                .lifecycleStatus(ProviderLifecycleStatus.DRAFT)
                .build();
        providerService.createProvider(adminPrincipal, draftReq);

        // Regular user searches for draft-service
        CatalogPageResponse<IntegrationProviderDto> userPage = providerService.getCatalog(
                regularUserPrincipal,
                "draft-service",
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );
        assertThat(userPage.getItems()).isEmpty();

        // Regular user directly requesting details receives ResourceNotFoundException
        assertThatThrownBy(() -> providerService.getProviderDetails(regularUserPrincipal, "draft-service"))
                .isInstanceOf(ResourceNotFoundException.class);

        // Admin can find draft provider
        CatalogPageResponse<IntegrationProviderDto> adminPage = providerService.getCatalog(
                adminPrincipal,
                "draft-service",
                null,
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );
        assertThat(adminPage.getItems()).hasSize(1);
        assertThat(adminPage.getItems().getFirst().getStatus()).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("Platform Admin can create, update, and change lifecycle of provider")
    void testAdminCreateUpdateAndLifecycleTransition() {
        CreateProviderRequest createReq = CreateProviderRequest.builder()
                .providerKey("workday-hcm")
                .name("Workday Enterprise HCM")
                .description("HRIS enterprise sync")
                .category(IntegrationCategory.RECRUITMENT_ATS)
                .authType(IntegrationAuthType.OAUTH2)
                .supportedScopes(List.of(IntegrationScope.COMPANY))
                .lifecycleStatus(ProviderLifecycleStatus.DRAFT)
                .build();

        IntegrationProviderDto created = providerService.createProvider(adminPrincipal, createReq);
        assertThat(created).isNotNull();
        assertThat(created.getProviderId()).isEqualTo("workday-hcm");
        assertThat(created.getStatus()).isEqualTo("DRAFT");

        // Update provider
        UpdateProviderRequest updateReq = UpdateProviderRequest.builder()
                .name("Workday HCM Pro")
                .description("Updated enterprise HRIS connector")
                .category(IntegrationCategory.RECRUITMENT_ATS)
                .authType(IntegrationAuthType.OAUTH2)
                .supportedScopes(List.of(IntegrationScope.COMPANY, IntegrationScope.PLATFORM))
                .adapterImplemented(true)
                .build();

        IntegrationProviderDto updated = providerService.updateProvider(adminPrincipal, "workday-hcm", updateReq);
        assertThat(updated.getName()).isEqualTo("Workday HCM Pro");
        assertThat(updated.getAdapterImplemented()).isTrue();

        // Transition lifecycle to ACTIVE
        ChangeProviderStatusRequest statusReq = ChangeProviderStatusRequest.builder()
                .targetStatus(ProviderLifecycleStatus.ACTIVE)
                .reason("Security review and adapter compliance complete")
                .build();

        IntegrationProviderDto activated = providerService.changeProviderStatus(adminPrincipal, "workday-hcm", statusReq);
        assertThat(activated.getStatus()).isEqualTo("ACTIVE");
        assertThat(activated.getConnectionSupported()).isTrue(); // adapterImplemented && ACTIVE
    }

    @Test
    @DisplayName("Ordinary user cannot create provider and receives AccessDeniedException")
    void testOrdinaryUserCannotCreateProvider() {
        CreateProviderRequest req = CreateProviderRequest.builder()
                .providerKey("unauthorized-tool")
                .name("Unauthorized Tool")
                .description("Description")
                .category(IntegrationCategory.SYSTEM_INFRASTRUCTURE)
                .authType(IntegrationAuthType.API_KEY)
                .supportedScopes(List.of(IntegrationScope.PERSONAL_USER))
                .build();

        assertThatThrownBy(() -> providerService.createProvider(regularUserPrincipal, req))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Duplicate provider key is rejected with DuplicateResourceException")
    void testDuplicateProviderKeyRejection() {
        CreateProviderRequest req = CreateProviderRequest.builder()
                .providerKey("slack") // Already seeded in setup
                .name("Duplicate Slack")
                .description("Duplicate")
                .category(IntegrationCategory.COMMUNICATIONS)
                .authType(IntegrationAuthType.OAUTH2)
                .supportedScopes(List.of(IntegrationScope.COMPANY))
                .build();

        assertThatThrownBy(() -> providerService.createProvider(adminPrincipal, req))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("Invalid lifecycle transition directly from DISABLED to ACTIVE is rejected")
    void testInvalidLifecycleTransitionRejection() {
        // Disable slack
        providerService.changeProviderStatus(
                adminPrincipal,
                "slack",
                ChangeProviderStatusRequest.builder()
                        .targetStatus(ProviderLifecycleStatus.DISABLED)
                        .reason("Temporary outage")
                        .build()
        );

        // Attempt direct jump back to ACTIVE without reviewing in DRAFT
        assertThatThrownBy(() -> providerService.changeProviderStatus(
                adminPrincipal,
                "slack",
                ChangeProviderStatusRequest.builder()
                        .targetStatus(ProviderLifecycleStatus.ACTIVE)
                        .build()
        )).isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("getCategoriesWithCounts returns faceted counts for all categories")
    void testGetCategoriesWithCounts() {
        List<CategoryCountDto> counts = providerService.getCategoriesWithCounts(regularUserPrincipal);
        assertThat(counts).isNotEmpty();
        CategoryCountDto comm = counts.stream()
                .filter(c -> c.getCategory() == IntegrationCategory.COMMUNICATIONS)
                .findFirst()
                .orElse(null);
        assertThat(comm).isNotNull();
        assertThat(comm.getProviderCount()).isGreaterThanOrEqualTo(2); // slack & smtp-relay
    }
}
