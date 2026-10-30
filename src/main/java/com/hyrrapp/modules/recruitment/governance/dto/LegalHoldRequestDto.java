package com.hyrrapp.modules.recruitment.governance.dto;

import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldScopeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LegalHoldRequestDto {
    private String title;
    private String reasonCode;
    private LegalHoldScopeType scopeType;
    private Long targetId;
}

