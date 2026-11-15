package com.hyrrapp.modules.support.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchitectureInventoryDto {

    private String generatedAt;
    private List<ComponentInventoryItem> components;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComponentInventoryItem {
        private String category;
        private String componentName;
        private String status;
        private String implementationType; // VERIFIED_EXISTING vs PROPOSED
        private String location;
        private String evidence;
        private String notes;
    }
}

