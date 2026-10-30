package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtsBulkOperationResponse {

    private int totalRequested;
    private int successCount;
    private int failureCount;

    @Builder.Default
    private List<AtsBulkItemResult> results = new ArrayList<>();
}

