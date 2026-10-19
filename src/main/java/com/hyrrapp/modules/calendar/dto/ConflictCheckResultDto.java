package com.hyrrapp.modules.calendar.dto;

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
public class ConflictCheckResultDto {

    private boolean hasConflict;
    private int conflictCount;

    @Builder.Default
    private List<ConflictDetailDto> conflicts = new ArrayList<>();

    @Builder.Default
    private List<AvailabilityIntervalDto> suggestedSlots = new ArrayList<>();

    public static ConflictCheckResultDto noConflict() {
        return ConflictCheckResultDto.builder()
                .hasConflict(false)
                .conflictCount(0)
                .conflicts(new ArrayList<>())
                .suggestedSlots(new ArrayList<>())
                .build();
    }

    public static ConflictCheckResultDto ofConflicts(List<ConflictDetailDto> conflicts, List<AvailabilityIntervalDto> suggestedSlots) {
        return ConflictCheckResultDto.builder()
                .hasConflict(!conflicts.isEmpty())
                .conflictCount(conflicts.size())
                .conflicts(conflicts)
                .suggestedSlots(suggestedSlots != null ? suggestedSlots : new ArrayList<>())
                .build();
    }
}
