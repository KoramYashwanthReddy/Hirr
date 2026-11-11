package com.hyrrapp.modules.referral.currency.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CurrencyMetadataDto {

    private String currencyCode;
    private String currencyName;
    private String currencySymbol;
    private Integer minorUnitPrecision;
    private Boolean isOperational;
    private Boolean isActive;
    private LocalDateTime updatedAt;
}

