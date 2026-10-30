package com.hyrrapp.modules.interview.dto;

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
public class InterviewConflictCheckResponse {

    private boolean hasConflict;
    private int conflictCount;

    @Builder.Default
    private List<InterviewConflictItemDto> conflicts = new ArrayList<>();

    @Builder.Default
    private List<String> suggestedSlots = new ArrayList<>();

    public static InterviewConflictCheckResponse noConflict() {
        return InterviewConflictCheckResponse.builder()
                .hasConflict(false)
                .conflictCount(0)
                .conflicts(new ArrayList<>())
                .suggestedSlots(new ArrayList<>())
                .build();
    }

    public static InterviewConflictCheckResponse ofConflicts(List<InterviewConflictItemDto> conflicts) {
        return InterviewConflictCheckResponse.builder()
                .hasConflict(!conflicts.isEmpty())
                .conflictCount(conflicts.size())
                .conflicts(conflicts)
                .suggestedSlots(new ArrayList<>())
                .build();
    }
}

