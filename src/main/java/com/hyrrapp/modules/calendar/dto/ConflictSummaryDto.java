package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConflictSummaryDto {
    private long totalPending;
    private long totalResolved;
    private List<CalendarSyncConflictDto> latestConflicts;

    public long getUnresolvedCount() {
        return totalPending;
    }

    public long getTotalConflicts() {
        return totalPending + totalResolved;
    }
}
