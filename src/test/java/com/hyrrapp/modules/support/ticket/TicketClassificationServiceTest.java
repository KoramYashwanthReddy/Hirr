package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.classification.dto.*;
import com.hyrrapp.modules.support.ticket.classification.service.impl.TicketClassificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketClassificationServiceTest {

    private TicketClassificationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TicketClassificationServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Test 1: Initialization loads baseline categories, subcategories, tags, and custom fields")
    void testInitializationAndSummaryMetrics() {
        ClassificationSummaryDto summary = service.getSummary();
        assertThat(summary).isNotNull();
        assertThat(summary.getTotalCategories()).isEqualTo(8);
        assertThat(summary.getActiveCategories()).isEqualTo(8);
        assertThat(summary.getTotalSubcategories()).isEqualTo(18);
        assertThat(summary.getTotalTags()).isEqualTo(6);
        assertThat(summary.getTotalCustomFields()).isEqualTo(6);
        assertThat(summary.getSecurityInvariants()).isNotEmpty();
    }

    @Test
    @DisplayName("Test 2: Category creation and duplicate code rejection")
    void testCategoryCreationAndDuplicateRejection() {
        CreateCategoryRequest req = CreateCategoryRequest.builder()
                .code("NEW_CATEGORY")
                .name("New Test Category")
                .description("Test description")
                .isActive(true)
                .displayOrder(10)
                .applicableScope("ALL")
                .build();

        CategoryDto created = service.createCategory(req);
        assertThat(created).isNotNull();
        assertThat(created.getId()).isNotNull();
        assertThat(created.getCode()).isEqualTo("NEW_CATEGORY");
        assertThat(created.getName()).isEqualTo("New Test Category");

        // Attempt duplicate code creation
        assertThatThrownBy(() -> service.createCategory(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Test 3: Subcategory creation with valid parent category and parent-child association")
    void testSubcategoryCreationAndParentAssociation() {
        CreateSubcategoryRequest req = CreateSubcategoryRequest.builder()
                .categoryId(1L) // Account & Profile
                .code("NEW_SUB_CAT")
                .name("New Subcategory")
                .description("Subcategory test description")
                .isActive(true)
                .displayOrder(5)
                .build();

        SubcategoryDto created = service.createSubcategory(req);
        assertThat(created).isNotNull();
        assertThat(created.getCategoryId()).isEqualTo(1L);
        assertThat(created.getCategoryCode()).isEqualTo("ACCOUNT_PROFILE");
        assertThat(created.getCode()).isEqualTo("NEW_SUB_CAT");

        // Query subcategories by parent category
        List<SubcategoryDto> subs = service.getSubcategoriesByCategory(1L, false);
        assertThat(subs).anyMatch(s -> "NEW_SUB_CAT".equals(s.getCode()));
    }

    @Test
    @DisplayName("Test 4: Subcategory creation rejects nonexistent parent category")
    void testSubcategoryCreation_RejectsNonexistentParent() {
        CreateSubcategoryRequest req = CreateSubcategoryRequest.builder()
                .categoryId(999L)
                .code("ORPHAN_SUB")
                .name("Orphan Subcategory")
                .build();

        assertThatThrownBy(() -> service.createSubcategory(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not exist");
    }

    @Test
    @DisplayName("Test 5: Subcategory validation rejects parent-child mismatch")
    void testValidateCategoryAndSubcategory_RejectsMismatch() {
        // Subcategory #12 (PAYMENT_FAILURE) belongs to Category #6 (PAYMENTS_SUBSCRIPTIONS)
        // Attempting to pair Category #1 (ACCOUNT_PROFILE) with Subcategory #12 must fail
        assertThatThrownBy(() -> service.validateCategoryAndSubcategory(1L, 12L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong to category");
    }

    @Test
    @DisplayName("Test 6: Category and subcategory validation rejects inactive classifications for new tickets")
    void testValidateCategoryAndSubcategory_RejectsInactive() {
        // Deactivate Category #8 (TRUST_SAFETY)
        service.updateCategoryStatus(8L, false);

        assertThatThrownBy(() -> service.validateCategoryAndSubcategory(8L, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("is inactive and cannot be used for new tickets");
    }

    @Test
    @DisplayName("Test 7: Tag creation normalizes tag key to lowercase and rejects duplicates")
    void testTagCreationAndNormalization() {
        CreateTagRequest req = CreateTagRequest.builder()
                .tagKey("security-alert")
                .name("Security Alert")
                .description("Urgent security-related incidents")
                .isActive(true)
                .scope("GLOBAL")
                .build();

        TagDto created = service.createTag(req);
        assertThat(created).isNotNull();
        assertThat(created.getTagKey()).isEqualTo("security-alert");

        // Duplicate rejection
        assertThatThrownBy(() -> service.createTag(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Test 8: Tag normalization, validation and deduplication on ticket association")
    void testValidateAndNormalizeTags() {
        List<String> rawTags = List.of("login-issue", "PAYMENT-FAILURE", "login-issue");

        List<String> validated = service.validateAndNormalizeTags(rawTags);
        assertThat(validated).hasSize(2); // Deduplicated
        assertThat(validated).containsExactly("login-issue", "payment-failure");
    }

    @Test
    @DisplayName("Test 9: Tag validation rejects unknown and inactive tags")
    void testValidateAndNormalizeTags_RejectsUnknownAndInactive() {
        assertThatThrownBy(() -> service.validateAndNormalizeTags(List.of("unknown-tag-xyz")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not a recognized support tag");

        // Deactivate tag #1 (login-issue)
        service.updateTagStatus(1L, false);
        assertThatThrownBy(() -> service.validateAndNormalizeTags(List.of("login-issue")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("currently inactive");
    }

    @Test
    @DisplayName("Test 10: Custom field definition creation and type constraints")
    void testCreateCustomFieldDefinition() {
        CreateCustomFieldDefinitionRequest req = CreateCustomFieldDefinitionRequest.builder()
                .fieldKey("client_version")
                .label("Client Version")
                .helpText("Desktop app version e.g. v2.4.1")
                .fieldType("TEXT")
                .isRequired(true)
                .isActive(true)
                .displayOrder(1)
                .categoryId(7L) // Technical Issues
                .minLength(2)
                .maxLength(32)
                .build();

        CustomFieldDefinitionDto created = service.createCustomFieldDefinition(req);
        assertThat(created).isNotNull();
        assertThat(created.getFieldKey()).isEqualTo("client_version");
        assertThat(created.isRequired()).isTrue();
        assertThat(created.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Test 11: Custom field applicability resolution by category and audience")
    void testGetApplicableCustomFields() {
        // Global fields + Category #6 (PAYMENTS_SUBSCRIPTIONS) fields
        List<CustomFieldDefinitionDto> fields = service.getApplicableCustomFields(6L, null, "CUSTOMER", true);
        assertThat(fields).isNotEmpty();
        // Should contain global field 'deployment_env' and category #6 fields 'invoice_number', 'affected_amount', 'is_urgent_billing'
        assertThat(fields).extracting(CustomFieldDefinitionDto::getFieldKey)
                .contains("deployment_env", "invoice_number", "affected_amount", "is_urgent_billing");
    }

    @Test
    @DisplayName("Test 12: Custom field validation enforces valid types: NUMBER, BOOLEAN, DATE, SINGLE_SELECT")
    void testCustomFieldValidation_ValidValues() {
        Map<String, Object> submitted = Map.of(
                "deployment_env", "PROD",
                "invoice_number", "INV-2026-9999",
                "affected_amount", 450.75,
                "is_urgent_billing", true
        );

        List<CustomFieldValueDto> validated = service.validateAndPrepareCustomFieldValues(6L, null, submitted, "CUSTOMER");
        assertThat(validated).hasSize(4);

        CustomFieldValueDto envVal = validated.stream().filter(v -> "deployment_env".equals(v.getFieldKey())).findFirst().orElseThrow();
        assertThat(envVal.getValueText()).isEqualTo("PROD");

        CustomFieldValueDto amtVal = validated.stream().filter(v -> "affected_amount".equals(v.getFieldKey())).findFirst().orElseThrow();
        assertThat(amtVal.getValueNumber()).isEqualTo(450.75);

        CustomFieldValueDto urgentVal = validated.stream().filter(v -> "is_urgent_billing".equals(v.getFieldKey())).findFirst().orElseThrow();
        assertThat(urgentVal.getValueBoolean()).isTrue();
    }

    @Test
    @DisplayName("Test 13: Custom field validation rejects out-of-range number and invalid date")
    void testCustomFieldValidation_RejectsInvalidNumberAndDate() {
        // affected_amount maxValue is 1,000,000.0
        Map<String, Object> outOfRange = Map.of("affected_amount", 5000000.0);
        assertThatThrownBy(() -> service.validateAndPrepareCustomFieldValues(6L, null, outOfRange, "CUSTOMER"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cannot exceed 1000000.0");

        // incident_date invalid date string
        Map<String, Object> invalidDate = Map.of("incident_date", "not-a-date");
        assertThatThrownBy(() -> service.validateAndPrepareCustomFieldValues(7L, null, invalidDate, "CUSTOMER"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must be a valid ISO-8601 date");
    }

    @Test
    @DisplayName("Test 14: Custom field validation rejects invalid select options")
    void testCustomFieldValidation_RejectsInvalidSelectOption() {
        Map<String, Object> invalidSelect = Map.of("deployment_env", "INVALID_ENV");
        assertThatThrownBy(() -> service.validateAndPrepareCustomFieldValues(1L, null, invalidSelect, "CUSTOMER"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("is not a valid option");
    }

    @Test
    @DisplayName("Test 15: Custom field validation rejects unknown field keys and inapplicable fields")
    void testCustomFieldValidation_RejectsUnknownAndInapplicableFields() {
        Map<String, Object> unknown = Map.of("completely_unknown_key", "value");
        assertThatThrownBy(() -> service.validateAndPrepareCustomFieldValues(1L, null, unknown, "CUSTOMER"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unknown custom field key");

        // invoice_number belongs to Category #6; attempting to submit it for Category #1 (ACCOUNT_PROFILE) must fail
        Map<String, Object> inapplicable = Map.of("invoice_number", "INV-1234");
        assertThatThrownBy(() -> service.validateAndPrepareCustomFieldValues(1L, null, inapplicable, "CUSTOMER"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not applicable to selected category");
    }
}

