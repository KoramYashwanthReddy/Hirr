package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FiveWhysResponse {

    private String stepId;
    private Long problemId;
    private Integer whyOrder;
    private String question;
    private String answer;
    private String evidenceReferenceId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
