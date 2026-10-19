package com.hyrrapp.modules.billing.permission.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingPermissionCatalogItemDto {
    private String permission;
    private String category;
    private String description;
    private boolean highRisk;
}
