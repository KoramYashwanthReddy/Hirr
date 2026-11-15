package com.hyrrapp.modules.support.notes.dto;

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
public class InternalNotesSummaryDto {
    private String ticketReference;
    private int totalNotes;
    private int totalReplies;
    
    @Builder.Default
    private List<InternalNoteDto> notes = new ArrayList<>();
}

