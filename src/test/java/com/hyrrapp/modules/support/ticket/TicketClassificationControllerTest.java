package com.hyrrapp.modules.support.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.ticket.classification.controller.TicketClassificationController;
import com.hyrrapp.modules.support.ticket.classification.dto.*;
import com.hyrrapp.modules.support.ticket.classification.service.TicketClassificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TicketClassificationControllerTest {

    @Mock
    private TicketClassificationService classificationService;

    @InjectMocks
    private TicketClassificationController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/classification/summary returns 200 OK with summary KPIs")
    void testGetSummary() throws Exception {
        ClassificationSummaryDto summary = ClassificationSummaryDto.builder()
                .totalCategories(8)
                .activeCategories(8)
                .totalSubcategories(18)
                .activeSubcategories(18)
                .totalTags(6)
                .activeTags(6)
                .totalCustomFields(6)
                .activeCustomFields(6)
                .securityInvariants(List.of("Hierarchical Category/Subcategory Validation"))
                .build();

        when(classificationService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/classification/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCategories").value(8))
                .andExpect(jsonPath("$.activeCategories").value(8))
                .andExpect(jsonPath("$.totalSubcategories").value(18))
                .andExpect(jsonPath("$.totalTags").value(6));
    }

    @Test
    @DisplayName("GET /api/v1/support/classification/categories returns 200 OK with active categories")
    void testGetActiveCategories() throws Exception {
        CategoryDto cat = CategoryDto.builder()
                .id(1L)
                .code("ACCOUNT_PROFILE")
                .name("Account & Profile")
                .isActive(true)
                .subcategoriesCount(2)
                .build();

        when(classificationService.getCategories(eq(true), any())).thenReturn(List.of(cat));

        mockMvc.perform(get("/api/v1/support/classification/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("ACCOUNT_PROFILE"))
                .andExpect(jsonPath("$[0].name").value("Account & Profile"));
    }

    @Test
    @DisplayName("GET /api/v1/support/classification/categories/{categoryId}/subcategories returns 200 OK")
    void testGetSubcategories() throws Exception {
        SubcategoryDto sub = SubcategoryDto.builder()
                .id(1L)
                .categoryId(1L)
                .code("PROFILE_UPDATES")
                .name("Profile Updates")
                .isActive(true)
                .build();

        when(classificationService.getSubcategoriesByCategory(eq(1L), eq(true))).thenReturn(List.of(sub));

        mockMvc.perform(get("/api/v1/support/classification/categories/1/subcategories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("PROFILE_UPDATES"))
                .andExpect(jsonPath("$[0].name").value("Profile Updates"));
    }

    @Test
    @DisplayName("GET /api/v1/support/classification/tags returns 200 OK with active tags")
    void testGetActiveTags() throws Exception {
        TagDto tag = TagDto.builder()
                .id(1L)
                .tagKey("login-issue")
                .name("Login Issue")
                .isActive(true)
                .scope("GLOBAL")
                .build();

        when(classificationService.getTags(eq(true), any())).thenReturn(List.of(tag));

        mockMvc.perform(get("/api/v1/support/classification/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tagKey").value("login-issue"));
    }

    @Test
    @DisplayName("GET /api/v1/support/classification/fields returns 200 OK with applicable custom fields")
    void testGetApplicableFields() throws Exception {
        CustomFieldDefinitionDto field = CustomFieldDefinitionDto.builder()
                .id(1L)
                .fieldKey("error_code")
                .label("Error Code")
                .fieldType("TEXT")
                .isRequired(false)
                .isActive(true)
                .build();

        when(classificationService.getApplicableCustomFields(any(), any(), anyString(), eq(true)))
                .thenReturn(List.of(field));

        mockMvc.perform(get("/api/v1/support/classification/fields?categoryId=7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fieldKey").value("error_code"))
                .andExpect(jsonPath("$[0].label").value("Error Code"));
    }

    @Test
    @DisplayName("POST /api/v1/support/classification/admin/categories creates category and returns 201 Created")
    void testCreateCategory() throws Exception {
        CreateCategoryRequest req = CreateCategoryRequest.builder()
                .code("BILLING_DISPUTES")
                .name("Billing Disputes")
                .description("Customer billing inquiries")
                .isActive(true)
                .displayOrder(1)
                .build();

        CategoryDto created = CategoryDto.builder()
                .id(10L)
                .code("BILLING_DISPUTES")
                .name("Billing Disputes")
                .isActive(true)
                .build();

        when(classificationService.createCategory(any(CreateCategoryRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/support/classification/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.code").value("BILLING_DISPUTES"));
    }

    @Test
    @DisplayName("POST /api/v1/support/classification/admin/tags creates tag and returns 201 Created")
    void testCreateTag() throws Exception {
        CreateTagRequest req = CreateTagRequest.builder()
                .tagKey("security-breach")
                .name("Security Breach")
                .description("Urgent security incident")
                .isActive(true)
                .scope("GLOBAL")
                .build();

        TagDto created = TagDto.builder()
                .id(20L)
                .tagKey("security-breach")
                .name("Security Breach")
                .isActive(true)
                .build();

        when(classificationService.createTag(any(CreateTagRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/support/classification/admin/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.tagKey").value("security-breach"));
    }

    @Test
    @DisplayName("POST /api/v1/support/classification/admin/fields creates custom field definition and returns 201 Created")
    void testCreateCustomFieldDefinition() throws Exception {
        CreateCustomFieldDefinitionRequest req = CreateCustomFieldDefinitionRequest.builder()
                .fieldKey("client_os")
                .label("Client Operating System")
                .fieldType("TEXT")
                .isRequired(false)
                .isActive(true)
                .displayOrder(1)
                .build();

        CustomFieldDefinitionDto created = CustomFieldDefinitionDto.builder()
                .id(30L)
                .fieldKey("client_os")
                .label("Client Operating System")
                .fieldType("TEXT")
                .version(1L)
                .build();

        when(classificationService.createCustomFieldDefinition(any(CreateCustomFieldDefinitionRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/support/classification/admin/fields")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(30))
                .andExpect(jsonPath("$.fieldKey").value("client_os"));
    }
}
