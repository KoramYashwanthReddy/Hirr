package com.hyrrapp.common.operations.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsCatalogDto {
    private String system;
    private int phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
}

