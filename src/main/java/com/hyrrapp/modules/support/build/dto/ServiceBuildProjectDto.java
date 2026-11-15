package com.hyrrapp.modules.support.build.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceBuildProjectDto {
    private String id;
    private String name;
    private String classification;
    private String repositoryPath;
    private String basePackage;
    private String javaVersion;
    private String frameworkVersion;
    private String packaging;
    private String entryPoint;
    private String buildCommand;
    private String testCommand;
    private String status;
    private String databaseOwnership;
    private String securityBoundary;
    private String description;
}

