package com.hyrrapp.modules.integration.consent.dto;

import com.hyrrapp.modules.integration.consent.model.ScopeSensitivity;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScopeDefinitionDto {

    private String scope;
    private String name;
    private String description;
    private ScopeSensitivity sensitivity;
    private boolean readOnly;
}
