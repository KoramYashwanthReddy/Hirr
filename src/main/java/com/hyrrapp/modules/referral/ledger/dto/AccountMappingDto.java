package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.MappingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountMappingDto {
    private Long id;
    private String classificationCode;
    private Long companyId;
    private Integer versionNumber;
    private MappingStatus status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private String debitAccountCode;
    private String creditAccountCode;
    private String currency;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

