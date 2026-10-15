package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationPermissionMatrixDto {

    private Set<String> allPermissions;
    private Map<String, List<String>> permissionCategories;
    private Map<String, List<String>> roleDefaults;
}
