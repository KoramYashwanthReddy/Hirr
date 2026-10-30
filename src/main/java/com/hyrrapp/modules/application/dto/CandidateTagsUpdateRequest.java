package com.hyrrapp.modules.application.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateTagsUpdateRequest {
    private List<String> tags;
}

