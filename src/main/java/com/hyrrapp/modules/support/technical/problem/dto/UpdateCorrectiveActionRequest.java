package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCorrectiveActionRequest {

    private String status;
    private String priority;
    private LocalDate targetDate;
    private String blockers;
    private String completionNotes;
}
