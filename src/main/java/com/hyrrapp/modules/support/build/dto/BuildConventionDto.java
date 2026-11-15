package com.hyrrapp.modules.support.build.dto;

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
public class BuildConventionDto {
    private String javaVersion;
    private String springBootVersion;
    private List<String> compilerArgs;
    private Map<String, Object> surefireConfig;
    private Map<String, Object> sbomPlugin;
    private Map<String, Object> staticResourcePackaging;
}

