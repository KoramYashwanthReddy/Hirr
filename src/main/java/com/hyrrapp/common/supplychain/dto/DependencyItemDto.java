package com.hyrrapp.common.supplychain.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DependencyItemDto {
    private Long id;
    private String componentPurl;
    private String ecosystem;
    private String groupId;
    private String artifactId;
    private String version;
    private String scope;
    private Boolean isDirect;
    private String license;
    private String sha256Checksum;
    private Instant createdAt;
}

