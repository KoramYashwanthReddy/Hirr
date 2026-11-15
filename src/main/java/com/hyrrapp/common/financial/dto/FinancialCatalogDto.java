package com.hyrrapp.common.financial.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class FinancialCatalogDto {
    private String system;
    private Integer phase;
    private ModuleMeta module;
    private GovernanceMeta governance;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ModuleMeta {
        private Integer id;
        private String code;
        private String name;
        private String canonicalTitle;
        private Integer phase;
        private String phaseName;
        private String status;
        private String version;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GovernanceMeta {
        private String architecturePattern;
        private String runtime;
        private String persistence;
        private String financialEngine;
        private List<String> supportedCurrencies;
        private MonetaryPrecision monetaryPrecision;
        private List<String> paymentLifecycleStates;
        private List<String> reconciliationOutcomes;
        private List<String> refundStatuses;
        private List<Map<String, String>> invariants;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class MonetaryPrecision {
        private Integer scale;
        private String roundingMode;
        private String storageType;
    }
}

