package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.TransactionClassificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionClassificationDto {
    private Long id;
    private String classificationCode;
    private String name;
    private String description;
    private String sourceModule;
    private TransactionClassificationStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

