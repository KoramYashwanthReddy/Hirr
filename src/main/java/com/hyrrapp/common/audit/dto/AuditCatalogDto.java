package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditCatalogDto {
    private String system;
    private int phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
}

