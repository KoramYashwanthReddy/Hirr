package com.hyrrapp.modules.support.ticket.classification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTagRequest {

    @NotBlank(message = "Tag key is required")
    @Pattern(regexp = "^[a-z0-9\\-]{2,64}$", message = "Tag key must be lowercase alphanumeric with hyphens (2-64 chars)")
    private String tagKey;

    @NotBlank(message = "Tag name is required")
    @Size(min = 2, max = 128, message = "Tag name must be between 2 and 128 characters")
    private String name;

    private String description;

    @Builder.Default
    @JsonProperty("isActive")
    private Boolean isActive = true;

    @Builder.Default
    private String scope = "GLOBAL";

    public boolean isActive() {
        return isActive != null && isActive;
    }
}
