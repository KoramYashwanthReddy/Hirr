package com.hyrrapp.modules.support.ticket.classification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomFieldDefinitionRequest {

    @NotBlank(message = "Field key is required")
    @Pattern(regexp = "^[a-z0-9_]{2,64}$", message = "Field key must be lowercase alphanumeric with underscores (2-64 chars)")
    private String fieldKey;

    @NotBlank(message = "Field label is required")
    @Size(min = 2, max = 128, message = "Field label must be between 2 and 128 characters")
    private String label;

    private String helpText;

    @NotBlank(message = "Field type is required")
    @Pattern(regexp = "^(TEXT|LONG_TEXT|NUMBER|BOOLEAN|DATE|SINGLE_SELECT)$", message = "Field type must be one of: TEXT, LONG_TEXT, NUMBER, BOOLEAN, DATE, SINGLE_SELECT")
    private String fieldType;

    @Builder.Default
    @JsonProperty("isRequired")
    private Boolean isRequired = false;

    @Builder.Default
    @JsonProperty("isActive")
    private Boolean isActive = true;

    @Builder.Default
    private int displayOrder = 0;

    private Long categoryId;
    private Long subcategoryId;

    @Builder.Default
    private String audience = "ALL"; // ALL, CUSTOMER, AGENT

    private List<CustomFieldOptionDto> options;
    private Integer minLength;
    private Integer maxLength;
    private Double minValue;
    private Double maxValue;
    private String defaultValue;

    public boolean isRequired() {
        return isRequired != null && isRequired;
    }

    public boolean isActive() {
        return isActive != null && isActive;
    }
}
