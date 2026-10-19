package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SwitchCompanyContextRequest {

    @NotNull(message = "Company ID cannot be null")
    private Long companyId;
}
