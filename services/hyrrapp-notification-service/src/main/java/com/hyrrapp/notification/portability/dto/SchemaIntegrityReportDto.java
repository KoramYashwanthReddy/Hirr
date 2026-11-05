package com.hyrrapp.notification.portability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemaIntegrityReportDto {

    private String schemaVersion;
    private boolean integrityPassed;
    private int totalTablesChecked;
    private int totalConstraintsChecked;

    @Builder.Default
    private List<String> verifiedTables = new ArrayList<>();

    @Builder.Default
    private List<String> issuesFound = new ArrayList<>();

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}

