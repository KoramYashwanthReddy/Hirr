package com.hyrrapp.search.backfill;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of a bulk indexing operation for a single batch of documents.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchIndexResult {

    private int requestedCount;
    private int indexedCount;
    private int failedCount;

    @Builder.Default
    private List<String> errorMessages = new ArrayList<>();

    public boolean hasErrors() {
        return failedCount > 0 || (errorMessages != null && !errorMessages.isEmpty());
    }
}

