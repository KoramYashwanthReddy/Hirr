package com.hyrrapp.modules.recruitment.governance.dto;

import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldScopeType;
import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LegalHoldDto {
    private Long id;
    private String holdRef;
    private String title;
    private String reasonCode;
    private LegalHoldScopeType scopeType;
    private Long targetId;
    private LegalHoldStatus status;
    private String placedByEmail;
    private String releasedByEmail;
    private LocalDateTime placedAt;
    private LocalDateTime releasedAt;
}

