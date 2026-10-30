package com.hyrrapp.modules.application.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NextActionUpdateRequest {
    private String nextAction;
    private LocalDateTime dueAt;
}

