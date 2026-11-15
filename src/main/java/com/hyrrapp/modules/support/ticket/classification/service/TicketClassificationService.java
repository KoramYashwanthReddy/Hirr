package com.hyrrapp.modules.support.ticket.classification.service;

import com.hyrrapp.modules.support.ticket.classification.dto.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TicketClassificationService {

    ClassificationSummaryDto getSummary();

    // Categories
    List<CategoryDto> getCategories(boolean activeOnly, String scope);
    Optional<CategoryDto> getCategoryById(Long id);
    CategoryDto createCategory(CreateCategoryRequest request);
    CategoryDto updateCategoryStatus(Long id, boolean active);

    // Subcategories
    List<SubcategoryDto> getSubcategoriesByCategory(Long categoryId, boolean activeOnly);
    Optional<SubcategoryDto> getSubcategoryById(Long id);
    SubcategoryDto createSubcategory(CreateSubcategoryRequest request);
    SubcategoryDto updateSubcategoryStatus(Long id, boolean active);

    // Tags
    List<TagDto> getTags(boolean activeOnly, String scope);
    Optional<TagDto> getTagByKey(String tagKey);
    TagDto createTag(CreateTagRequest request);
    TagDto updateTagStatus(Long id, boolean active);
    void recordTagUsage(List<String> tagKeys);

    // Custom Fields
    List<CustomFieldDefinitionDto> getApplicableCustomFields(Long categoryId, Long subcategoryId, String audience, boolean activeOnly);
    List<CustomFieldDefinitionDto> getAllCustomFields();
    Optional<CustomFieldDefinitionDto> getCustomFieldById(Long id);
    CustomFieldDefinitionDto createCustomFieldDefinition(CreateCustomFieldDefinitionRequest request);
    CustomFieldDefinitionDto updateCustomFieldStatus(Long id, boolean active);

    // Validation
    void validateCategoryAndSubcategory(Long categoryId, Long subcategoryId);
    List<String> validateAndNormalizeTags(List<String> tagKeys);
    List<CustomFieldValueDto> validateAndPrepareCustomFieldValues(Long categoryId, Long subcategoryId, Map<String, Object> submittedValues, String audience);
}

