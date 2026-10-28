package com.hyrrapp.modules.interviewer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewNoteResponse {
    private Long id;
    private String author;
    private String text;
    private String date;
    private Boolean isPrivate;
}
